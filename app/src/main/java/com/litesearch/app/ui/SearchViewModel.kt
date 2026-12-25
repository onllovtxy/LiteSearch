package com.litesearch.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.litesearch.app.data.MergedSearchResult
import com.litesearch.app.data.ProviderConfig
import com.litesearch.app.data.ProviderRunState
import com.litesearch.app.data.ProviderTestState
import com.litesearch.app.data.ResultAggregator
import com.litesearch.app.data.SearchProvider
import com.litesearch.app.data.SearchResult
import com.litesearch.app.data.SearchScope
import com.litesearch.app.data.SettingsStore
import com.litesearch.app.mcp.McpException
import com.litesearch.app.mcp.McpHttpClient
import com.litesearch.app.mcp.ProviderKeyRequiredException
import com.litesearch.app.mcp.SearchAdapters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val queryInput: String = "",
    val submittedQuery: String = "",
    val selectedScope: SearchScope = SearchScope.ALL,
    val providerConfigs: Map<SearchProvider, ProviderConfig> = emptyMap(),
    val providerStates: Map<SearchProvider, ProviderRunState> = SearchProvider.entries.associateWith { ProviderRunState.Idle },
    val testStates: Map<SearchProvider, ProviderTestState> = SearchProvider.entries.associateWith { ProviderTestState.NotTested },
    val history: List<String> = emptyList(),
    val showProvidersSheet: Boolean = false,
    val editingProvider: SearchProvider? = null
) {
    val isSearching: Boolean
        get() {
            val target = selectedScope.toProviderOrNull()
            return if (target != null) {
                providerStates[target] is ProviderRunState.Loading
            } else {
                providerStates.values.any { it is ProviderRunState.Loading }
            }
        }

    val visibleResults: List<MergedSearchResult>
        get() {
            val byProvider = providerStates.mapNotNull { (provider, state) ->
                if (state is ProviderRunState.Success && state.results.isNotEmpty()) {
                    provider to state.results
                } else {
                    null
                }
            }.toMap()
            return ResultAggregator.aggregate(byProvider, selectedScope.toProviderOrNull())
        }

    val allMergedCount: Int
        get() {
            val byProvider = providerStates.mapNotNull { (provider, state) ->
                if (state is ProviderRunState.Success && state.results.isNotEmpty()) {
                    provider to state.results
                } else {
                    null
                }
            }.toMap()
            return ResultAggregator.aggregate(byProvider, null).size
        }

    val enabledProviders: List<SearchProvider>
        get() = SearchProvider.entries.filter { providerConfigs[it]?.enabled != false }
}

class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SettingsStore(application)
    private var activeSearchJob: Job? = null
    private val singleProviderJobs = mutableMapOf<SearchProvider, Job>()

    private val _uiState = MutableStateFlow(
        SearchUiState(
            providerConfigs = store.loadProviderConfigs(),
            history = store.loadHistory()
        )
    )
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    fun updateQueryInput(value: String) {
        _uiState.update { it.copy(queryInput = value) }
    }

    fun clearToHome() {
        cancelAllSearchJobs()
        _uiState.update {
            it.copy(
                queryInput = "",
                submittedQuery = "",
                providerStates = SearchProvider.entries.associateWith { ProviderRunState.Idle }
            )
        }
    }

    fun selectScope(scope: SearchScope) {
        val current = _uiState.value
        _uiState.update { it.copy(selectedScope = scope) }

        val activeQuery = current.submittedQuery
        if (activeQuery.isBlank()) return

        val targetProvider = scope.toProviderOrNull()
        if (targetProvider != null) {
            // If that single provider hasn't been fetched yet for this query, fetch it on demand!
            val state = current.providerStates[targetProvider]
            if (state is ProviderRunState.Idle || state == null) {
                launchSingleProviderSearch(targetProvider, activeQuery)
            }
        } else {
            // Switched back to ALL: kick off any enabled provider still Idle
            val toFetch = current.enabledProviders.filter { p ->
                current.providerStates[p] is ProviderRunState.Idle
            }
            toFetch.forEach { launchSingleProviderSearch(it, activeQuery) }
        }
    }

    fun submitSearch(rawQuery: String = _uiState.value.queryInput) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return

        cancelAllSearchJobs()
        recordHistory(query)

        val snapshot = _uiState.value
        val targetProvider = snapshot.selectedScope.toProviderOrNull()
        val providersToRun = if (targetProvider != null) {
            listOf(targetProvider)
        } else {
            snapshot.enabledProviders.ifEmpty { SearchProvider.entries.toList() }
        }

        val initialStates = SearchProvider.entries.associateWith { p ->
            if (p in providersToRun) ProviderRunState.Loading else ProviderRunState.Idle
        }

        _uiState.update {
            it.copy(
                queryInput = query,
                submittedQuery = query,
                providerStates = initialStates
            )
        }

        activeSearchJob = viewModelScope.launch {
            providersToRun.forEach { provider ->
                launch {
                    executeProviderSearch(provider, query)
                }
            }
        }
    }

    fun retryProvider(provider: SearchProvider) {
        val query = _uiState.value.submittedQuery
        if (query.isBlank()) return
        launchSingleProviderSearch(provider, query)
    }

    private fun launchSingleProviderSearch(provider: SearchProvider, query: String) {
        singleProviderJobs[provider]?.cancel()
        setProviderRunState(provider, ProviderRunState.Loading)
        singleProviderJobs[provider] = viewModelScope.launch {
            executeProviderSearch(provider, query)
        }
    }

    private suspend fun executeProviderSearch(provider: SearchProvider, query: String) {
        val config = _uiState.value.providerConfigs[provider] ?: ProviderConfig(provider)
        val startNs = System.nanoTime()
        try {
            val results: List<SearchResult> = SearchAdapters.search(config, query, maxResults = 8)
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            setProviderRunState(provider, ProviderRunState.Success(results, elapsedMs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: ProviderKeyRequiredException) {
            setProviderRunState(provider, ProviderRunState.Error(e.message ?: "需要 API Key", needsKey = true))
        } catch (e: McpException) {
            setProviderRunState(provider, ProviderRunState.Error(e.message ?: "请求失败", needsKey = e.isAuthError))
        } catch (e: Exception) {
            val readable = when {
                e.message?.contains("Unable to resolve host", ignoreCase = true) == true -> "无法连接网络"
                e.message?.contains("timeout", ignoreCase = true) == true -> "请求超时"
                else -> e.message?.take(100) ?: "连接异常"
            }
            setProviderRunState(provider, ProviderRunState.Error(readable, needsKey = false))
        }
    }

    private fun setProviderRunState(provider: SearchProvider, state: ProviderRunState) {
        _uiState.update { current ->
            current.copy(providerStates = current.providerStates + (provider to state))
        }
    }

    fun clearHistory() {
        store.saveHistory(emptyList())
        _uiState.update { it.copy(history = emptyList()) }
    }

    private fun recordHistory(query: String) {
        val updated = (listOf(query) + _uiState.value.history.filterNot { it.equals(query, ignoreCase = true) })
            .take(8)
        store.saveHistory(updated)
        _uiState.update { it.copy(history = updated) }
    }

    fun openProvidersSheet() {
        _uiState.update { it.copy(showProvidersSheet = true) }
    }

    fun closeProvidersSheet() {
        _uiState.update { it.copy(showProvidersSheet = false, editingProvider = null) }
    }

    fun openProviderConfig(provider: SearchProvider) {
        _uiState.update { it.copy(showProvidersSheet = true, editingProvider = provider) }
    }

    fun closeProviderConfig() {
        _uiState.update { it.copy(editingProvider = null) }
    }

    fun saveProviderConfig(updated: ProviderConfig) {
        val sanitized = updated.copy(
            endpointUrl = updated.endpointUrl.trim().ifEmpty { updated.provider.defaultUrl },
            apiKey = updated.apiKey.trim()
        )
        store.saveProviderConfig(sanitized)
        _uiState.update { current ->
            current.copy(
                providerConfigs = current.providerConfigs + (sanitized.provider to sanitized),
                testStates = current.testStates + (sanitized.provider to ProviderTestState.NotTested),
                editingProvider = null
            )
        }
    }

    fun testProvider(provider: SearchProvider, overrideConfig: ProviderConfig? = null) {
        val config = overrideConfig ?: _uiState.value.providerConfigs[provider] ?: ProviderConfig(provider)
        setProviderTestState(provider, ProviderTestState.Testing)

        viewModelScope.launch {
            try {
                val health = McpHttpClient.testConnection(
                    endpointUrl = config.endpointUrl.trim().ifEmpty { provider.defaultUrl },
                    extraHeaders = provider.buildAuthHeaders(config.apiKey)
                )
                // For Firecrawl without key, verify whether keyless search actually works or needs a key
                if (provider == SearchProvider.FIRECRAWL && config.apiKey.isBlank()) {
                    try {
                        SearchAdapters.search(config, "test", maxResults = 1)
                        setProviderTestState(provider, ProviderTestState.Connected(health.latencyMs, health.toolNames.size))
                    } catch (e: ProviderKeyRequiredException) {
                        setProviderTestState(provider, ProviderTestState.NeedsKey("需要 API Key"))
                    } catch (_: Exception) {
                        setProviderTestState(provider, ProviderTestState.Connected(health.latencyMs, health.toolNames.size))
                    }
                } else {
                    setProviderTestState(provider, ProviderTestState.Connected(health.latencyMs, health.toolNames.size))
                }
            } catch (e: McpException) {
                if (e.isAuthError) {
                    setProviderTestState(provider, ProviderTestState.NeedsKey(e.message ?: "认证失败"))
                } else {
                    setProviderTestState(provider, ProviderTestState.Failed(e.message ?: "连接失败"))
                }
            } catch (e: Exception) {
                setProviderTestState(provider, ProviderTestState.Failed(e.message?.take(60) ?: "连接异常"))
            }
        }
    }

    fun testAllProviders() {
        SearchProvider.entries.forEach { testProvider(it) }
    }

    private fun setProviderTestState(provider: SearchProvider, state: ProviderTestState) {
        _uiState.update { current ->
            current.copy(testStates = current.testStates + (provider to state))
        }
    }

    private fun cancelAllSearchJobs() {
        activeSearchJob?.cancel()
        activeSearchJob = null
        singleProviderJobs.values.forEach { it.cancel() }
        singleProviderJobs.clear()
    }
}
