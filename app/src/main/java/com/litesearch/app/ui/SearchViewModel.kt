package com.litesearch.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.litesearch.app.data.AppLanguage
import com.litesearch.app.data.AppThemePreset
import com.litesearch.app.data.AppUpdater
import com.litesearch.app.data.CustomMcpEngine
import com.litesearch.app.data.CustomThemeConfig
import com.litesearch.app.data.CustomWebEngine
import com.litesearch.app.data.MergedSearchResult
import com.litesearch.app.data.ProviderConfig
import com.litesearch.app.data.ProviderRunState
import com.litesearch.app.data.ProviderTestState
import com.litesearch.app.data.ReleaseInfo
import com.litesearch.app.data.ResultAggregator
import com.litesearch.app.data.SearchProvider
import com.litesearch.app.data.SearchResult
import com.litesearch.app.data.SearchTarget
import com.litesearch.app.data.SettingsStore
import com.litesearch.app.data.UiStylePreset
import com.litesearch.app.download.DownloadStore
import java.io.File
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
import java.util.UUID

sealed interface ProviderEditorState {
    data object None : ProviderEditorState
    data class BuiltInMcp(val provider: SearchProvider) : ProviderEditorState
    data class CustomMcp(val engine: CustomMcpEngine?) : ProviderEditorState
    data class CustomWeb(val engine: CustomWebEngine?) : ProviderEditorState
    data object AddPicker : ProviderEditorState
}

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val release: ReleaseInfo) : UpdateUiState
    data class TestingMirrors(val release: ReleaseInfo) : UpdateUiState
    data class Downloading(
        val release: ReleaseInfo,
        val sourceName: String,
        val latencyMs: Long?,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateUiState
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File, val sourceName: String) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

data class SearchUiState(
    val queryInput: String = "",
    val submittedQuery: String = "",
    val selectedTarget: SearchTarget = SearchTarget.AllMcp,
    val providerConfigs: Map<SearchProvider, ProviderConfig> = emptyMap(),
    val customMcpEngines: List<CustomMcpEngine> = emptyList(),
    val customWebEngines: List<CustomWebEngine> = emptyList(),
    val sourceStates: Map<String, ProviderRunState> = emptyMap(),
    val testStates: Map<String, ProviderTestState> = emptyMap(),
    val history: List<String> = emptyList(),
    val language: AppLanguage = AppLanguage.SYSTEM,
    val themePreset: AppThemePreset = AppThemePreset.MINIMAL,
    val customTheme: CustomThemeConfig = CustomThemeConfig(),
    val uiStyle: UiStylePreset = UiStylePreset.NATIVE,
    val updateState: UpdateUiState = UpdateUiState.Idle,
    val showUpdateDialog: Boolean = false,
    val activeBrowserUrl: String? = null,
    val settingsRoute: SettingsRoute = SettingsRoute.NONE,
    val editorState: ProviderEditorState = ProviderEditorState.None
) {
    val isSearching: Boolean
        get() = when (val t = selectedTarget) {
            SearchTarget.AllMcp -> sourceStates.values.any { it is ProviderRunState.Loading }
            is SearchTarget.BuiltInMcp -> sourceStates[t.key] is ProviderRunState.Loading
            is SearchTarget.CustomMcp -> sourceStates[t.key] is ProviderRunState.Loading
            is SearchTarget.BuiltInWeb, is SearchTarget.CustomWeb -> false
        }

    val visibleResults: List<MergedSearchResult>
        get() {
            if (selectedTarget.isWebTarget) return emptyList()
            val bySource = sourceStates.mapNotNull { (sourceId, state) ->
                if (state is ProviderRunState.Success && state.results.isNotEmpty()) {
                    sourceId to state.results
                } else {
                    null
                }
            }.toMap()
            val filterId = when (val t = selectedTarget) {
                SearchTarget.AllMcp -> null
                is SearchTarget.BuiltInMcp -> t.key
                is SearchTarget.CustomMcp -> t.key
                else -> null
            }
            return ResultAggregator.aggregate(bySource, filterId)
        }

    fun targetLabel(target: SearchTarget): String = when (target) {
        SearchTarget.AllMcp -> "聚合"
        is SearchTarget.BuiltInMcp -> target.provider.shortName
        is SearchTarget.CustomMcp -> customMcpEngines.firstOrNull { it.id == target.id }?.name ?: "MCP"
        is SearchTarget.BuiltInWeb -> target.engine.displayName
        is SearchTarget.CustomWeb -> customWebEngines.firstOrNull { it.id == target.id }?.name ?: "网页"
    }

    val enabledBuiltInProviders: List<SearchProvider>
        get() = SearchProvider.entries.filter { providerConfigs[it]?.enabled != false }

    val enabledCustomMcps: List<CustomMcpEngine>
        get() = customMcpEngines.filter { it.enabled }
}

class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SettingsStore(application)
    init {
        DownloadStore.init(application)
    }
    private var activeSearchJob: Job? = null
    private var updateJob: Job? = null
    private val singleSourceJobs = mutableMapOf<String, Job>()

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private fun loadInitialState(): SearchUiState {
        val customMcps = store.loadCustomMcpEngines()
        val customWebs = store.loadCustomWebEngines()
        val rawTarget = store.loadSelectedTarget()
        val validTarget = when (rawTarget) {
            is SearchTarget.CustomMcp -> if (customMcps.any { it.id == rawTarget.id }) rawTarget else SearchTarget.AllMcp
            is SearchTarget.CustomWeb -> if (customWebs.any { it.id == rawTarget.id }) rawTarget else SearchTarget.AllMcp
            else -> rawTarget
        }
        return SearchUiState(
            selectedTarget = validTarget,
            providerConfigs = store.loadProviderConfigs(),
            customMcpEngines = customMcps,
            customWebEngines = customWebs,
            history = store.loadHistory(),
            language = store.loadLanguage(),
            themePreset = store.loadThemePreset(),
            customTheme = store.loadCustomTheme(),
            uiStyle = store.loadUiStyle()
        )
    }

    fun updateQueryInput(value: String) {
        _uiState.update { it.copy(queryInput = value) }
    }

    fun clearToHome() {
        cancelAllSearchJobs()
        _uiState.update {
            it.copy(
                queryInput = "",
                submittedQuery = "",
                activeBrowserUrl = null,
                sourceStates = emptyMap()
            )
        }
    }

    fun openInAppUrl(url: String) {
        if (url.isBlank()) return
        _uiState.update { it.copy(activeBrowserUrl = url) }
    }

    fun closeInAppBrowser() {
        _uiState.update { it.copy(activeBrowserUrl = null) }
    }

    fun selectTarget(target: SearchTarget) {
        store.saveSelectedTarget(target)
        val current = _uiState.value
        _uiState.update { it.copy(selectedTarget = target) }

        val activeQuery = current.submittedQuery
        if (activeQuery.isBlank()) return

        when (target) {
            is SearchTarget.BuiltInWeb -> {
                _uiState.update { it.copy(activeBrowserUrl = target.engine.buildSearchUrl(activeQuery)) }
            }
            is SearchTarget.CustomWeb -> {
                val engine = current.customWebEngines.firstOrNull { it.id == target.id } ?: return
                _uiState.update { it.copy(activeBrowserUrl = engine.buildSearchUrl(activeQuery)) }
            }
            is SearchTarget.BuiltInMcp -> {
                if (current.sourceStates[target.key] == null || current.sourceStates[target.key] is ProviderRunState.Idle) {
                    launchBuiltInMcp(target.provider, activeQuery)
                }
            }
            is SearchTarget.CustomMcp -> {
                val engine = current.customMcpEngines.firstOrNull { it.id == target.id } ?: return
                if (current.sourceStates[target.key] == null || current.sourceStates[target.key] is ProviderRunState.Idle) {
                    launchCustomMcp(engine, activeQuery)
                }
            }
            SearchTarget.AllMcp -> {
                current.enabledBuiltInProviders.forEach { p ->
                    val k = p.sourceId
                    if (current.sourceStates[k] == null || current.sourceStates[k] is ProviderRunState.Idle) {
                        launchBuiltInMcp(p, activeQuery)
                    }
                }
                current.enabledCustomMcps.forEach { c ->
                    val k = "cmcp:${c.id}"
                    if (current.sourceStates[k] == null || current.sourceStates[k] is ProviderRunState.Idle) {
                        launchCustomMcp(c, activeQuery)
                    }
                }
            }
        }
    }

    fun submitSearch(rawQuery: String = _uiState.value.queryInput) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return

        cancelAllSearchJobs()
        recordHistory(query)

        val snapshot = _uiState.value
        when (val target = snapshot.selectedTarget) {
            is SearchTarget.BuiltInWeb -> {
                _uiState.update {
                    it.copy(
                        queryInput = query,
                        activeBrowserUrl = target.engine.buildSearchUrl(query)
                    )
                }
                return
            }
            is SearchTarget.CustomWeb -> {
                val engine = snapshot.customWebEngines.firstOrNull { it.id == target.id }
                if (engine != null) {
                    _uiState.update {
                        it.copy(
                            queryInput = query,
                            activeBrowserUrl = engine.buildSearchUrl(query)
                        )
                    }
                    return
                }
            }
            else -> Unit
        }

        val builtInsToRun = mutableListOf<SearchProvider>()
        val customsToRun = mutableListOf<CustomMcpEngine>()

        when (val target = snapshot.selectedTarget) {
            is SearchTarget.BuiltInMcp -> builtInsToRun.add(target.provider)
            is SearchTarget.CustomMcp -> {
                snapshot.customMcpEngines.firstOrNull { it.id == target.id }?.let { customsToRun.add(it) }
            }
            else -> {
                builtInsToRun.addAll(snapshot.enabledBuiltInProviders)
                customsToRun.addAll(snapshot.enabledCustomMcps)
                if (builtInsToRun.isEmpty() && customsToRun.isEmpty()) {
                    builtInsToRun.addAll(SearchProvider.entries)
                }
            }
        }

        val initialStates = buildMap {
            builtInsToRun.forEach { put(it.sourceId, ProviderRunState.Loading) }
            customsToRun.forEach { put("cmcp:${it.id}", ProviderRunState.Loading) }
        }

        _uiState.update {
            it.copy(
                queryInput = query,
                submittedQuery = query,
                activeBrowserUrl = null,
                sourceStates = initialStates
            )
        }

        activeSearchJob = viewModelScope.launch {
            builtInsToRun.forEach { provider ->
                launch { executeBuiltInMcp(provider, query) }
            }
            customsToRun.forEach { custom ->
                launch { executeCustomMcp(custom, query) }
            }
        }
    }

    fun retryCurrentTarget() {
        val state = _uiState.value
        val query = state.submittedQuery
        if (query.isBlank()) return
        when (val t = state.selectedTarget) {
            is SearchTarget.BuiltInMcp -> launchBuiltInMcp(t.provider, query)
            is SearchTarget.CustomMcp -> state.customMcpEngines.firstOrNull { it.id == t.id }?.let { launchCustomMcp(it, query) }
            else -> submitSearch(query)
        }
    }

    private fun launchBuiltInMcp(provider: SearchProvider, query: String) {
        val key = provider.sourceId
        singleSourceJobs[key]?.cancel()
        setSourceRunState(key, ProviderRunState.Loading)
        singleSourceJobs[key] = viewModelScope.launch {
            executeBuiltInMcp(provider, query)
        }
    }

    private fun launchCustomMcp(engine: CustomMcpEngine, query: String) {
        val key = "cmcp:${engine.id}"
        singleSourceJobs[key]?.cancel()
        setSourceRunState(key, ProviderRunState.Loading)
        singleSourceJobs[key] = viewModelScope.launch {
            executeCustomMcp(engine, query)
        }
    }

    private suspend fun executeBuiltInMcp(provider: SearchProvider, query: String) {
        val key = provider.sourceId
        val config = _uiState.value.providerConfigs[provider] ?: ProviderConfig(provider)
        val startNs = System.nanoTime()
        try {
            val results: List<SearchResult> = SearchAdapters.search(config, query, maxResults = 8)
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            setSourceRunState(key, ProviderRunState.Success(results, elapsedMs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: ProviderKeyRequiredException) {
            setSourceRunState(key, ProviderRunState.Error("需 Key", needsKey = true))
        } catch (e: McpException) {
            setSourceRunState(key, ProviderRunState.Error(e.message ?: "失败", needsKey = e.isAuthError))
        } catch (e: Exception) {
            setSourceRunState(key, ProviderRunState.Error(formatNetworkError(e)))
        }
    }

    private suspend fun executeCustomMcp(engine: CustomMcpEngine, query: String) {
        val key = "cmcp:${engine.id}"
        val startNs = System.nanoTime()
        try {
            val results = SearchAdapters.searchCustomMcp(engine, query, maxResults = 8)
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            setSourceRunState(key, ProviderRunState.Success(results, elapsedMs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: ProviderKeyRequiredException) {
            setSourceRunState(key, ProviderRunState.Error("需 Key", needsKey = true))
        } catch (e: McpException) {
            setSourceRunState(key, ProviderRunState.Error(e.message ?: "失败", needsKey = e.isAuthError))
        } catch (e: Exception) {
            setSourceRunState(key, ProviderRunState.Error(formatNetworkError(e)))
        }
    }

    private fun formatNetworkError(e: Exception): String = when {
        e.message?.contains("Unable to resolve host", ignoreCase = true) == true -> "无网络"
        e.message?.contains("timeout", ignoreCase = true) == true -> "超时"
        else -> "连接异常"
    }

    private fun setSourceRunState(key: String, state: ProviderRunState) {
        _uiState.update { current ->
            current.copy(sourceStates = current.sourceStates + (key to state))
        }
    }

    fun clearHistory() {
        store.saveHistory(emptyList())
        _uiState.update { it.copy(history = emptyList()) }
    }

    fun removeHistoryItem(item: String) {
        val updated = _uiState.value.history.filterNot { it == item }
        store.saveHistory(updated)
        _uiState.update { it.copy(history = updated) }
    }

    private fun recordHistory(query: String) {
        val updated = (listOf(query) + _uiState.value.history.filterNot { it.equals(query, ignoreCase = true) })
            .take(8)
        store.saveHistory(updated)
        _uiState.update { it.copy(history = updated) }
    }

    fun setLanguage(language: AppLanguage) {
        store.saveLanguage(language)
        _uiState.update { it.copy(language = language) }
    }

    fun setThemePreset(preset: AppThemePreset) {
        store.saveThemePreset(preset)
        _uiState.update { it.copy(themePreset = preset) }
    }

    fun updateCustomTheme(config: CustomThemeConfig) {
        store.saveCustomTheme(config)
        store.saveThemePreset(AppThemePreset.CUSTOM)
        _uiState.update { it.copy(customTheme = config, themePreset = AppThemePreset.CUSTOM) }
    }

    fun setUiStyle(style: UiStylePreset) {
        store.saveUiStyle(style)
        _uiState.update { it.copy(uiStyle = style) }
    }

    fun openSettings(route: SettingsRoute = SettingsRoute.MAIN) {
        _uiState.update { it.copy(settingsRoute = route) }
    }

    fun navigateSettingsBack() {
        _uiState.update { current ->
            when (current.settingsRoute) {
                SettingsRoute.ENGINES, SettingsRoute.ABOUT, SettingsRoute.CUSTOM_THEME -> current.copy(
                    settingsRoute = SettingsRoute.MAIN,
                    editorState = ProviderEditorState.None
                )
                else -> current.copy(
                    settingsRoute = SettingsRoute.NONE,
                    editorState = ProviderEditorState.None
                )
            }
        }
    }

    fun openEditor(editor: ProviderEditorState) {
        _uiState.update { it.copy(settingsRoute = SettingsRoute.ENGINES, editorState = editor) }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editorState = ProviderEditorState.None) }
    }

    fun saveBuiltInProviderConfig(updated: ProviderConfig) {
        val sanitized = updated.copy(
            endpointUrl = updated.endpointUrl.trim().ifEmpty { updated.provider.defaultUrl },
            apiKey = updated.apiKey.trim()
        )
        store.saveProviderConfig(sanitized)
        _uiState.update { current ->
            current.copy(
                providerConfigs = current.providerConfigs + (sanitized.provider to sanitized),
                testStates = current.testStates + (sanitized.provider.sourceId to ProviderTestState.NotTested),
                editorState = ProviderEditorState.None
            )
        }
    }

    fun saveCustomWebEngine(existingId: String?, name: String, urlTemplate: String) {
        val cleanName = name.trim()
        val cleanUrl = urlTemplate.trim()
        if (cleanName.isEmpty() || cleanUrl.isEmpty()) return
        val normalizedUrl = if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            cleanUrl
        } else {
            "https://$cleanUrl"
        }

        val currentList = _uiState.value.customWebEngines
        val updatedList = if (existingId == null) {
            currentList + CustomWebEngine(
                id = UUID.randomUUID().toString().take(8),
                name = cleanName,
                urlTemplate = normalizedUrl
            )
        } else {
            currentList.map {
                if (it.id == existingId) it.copy(name = cleanName, urlTemplate = normalizedUrl) else it
            }
        }
        store.saveCustomWebEngines(updatedList)
        _uiState.update { it.copy(customWebEngines = updatedList, editorState = ProviderEditorState.None) }
    }

    fun deleteCustomWebEngine(id: String) {
        val updatedList = _uiState.value.customWebEngines.filterNot { it.id == id }
        store.saveCustomWebEngines(updatedList)
        val fallbackTarget = if (_uiState.value.selectedTarget == SearchTarget.CustomWeb(id)) {
            store.saveSelectedTarget(SearchTarget.AllMcp)
            SearchTarget.AllMcp
        } else {
            _uiState.value.selectedTarget
        }
        _uiState.update {
            it.copy(
                customWebEngines = updatedList,
                selectedTarget = fallbackTarget,
                editorState = ProviderEditorState.None
            )
        }
    }

    fun saveCustomMcpEngine(
        existingId: String?,
        name: String,
        endpointUrl: String,
        apiKey: String,
        toolName: String,
        enabled: Boolean
    ) {
        val cleanName = name.trim()
        val cleanEndpoint = endpointUrl.trim()
        if (cleanName.isEmpty() || cleanEndpoint.isEmpty()) return
        val normalizedEndpoint = if (cleanEndpoint.startsWith("http://") || cleanEndpoint.startsWith("https://")) {
            cleanEndpoint
        } else {
            "https://$cleanEndpoint"
        }

        val currentList = _uiState.value.customMcpEngines
        val updatedList = if (existingId == null) {
            currentList + CustomMcpEngine(
                id = UUID.randomUUID().toString().take(8),
                name = cleanName,
                endpointUrl = normalizedEndpoint,
                apiKey = apiKey.trim(),
                toolName = toolName.trim(),
                enabled = enabled
            )
        } else {
            currentList.map {
                if (it.id == existingId) {
                    it.copy(
                        name = cleanName,
                        endpointUrl = normalizedEndpoint,
                        apiKey = apiKey.trim(),
                        toolName = toolName.trim(),
                        enabled = enabled
                    )
                } else {
                    it
                }
            }
        }
        store.saveCustomMcpEngines(updatedList)
        _uiState.update { it.copy(customMcpEngines = updatedList, editorState = ProviderEditorState.None) }
    }

    fun deleteCustomMcpEngine(id: String) {
        val updatedList = _uiState.value.customMcpEngines.filterNot { it.id == id }
        store.saveCustomMcpEngines(updatedList)
        val fallbackTarget = if (_uiState.value.selectedTarget == SearchTarget.CustomMcp(id)) {
            store.saveSelectedTarget(SearchTarget.AllMcp)
            SearchTarget.AllMcp
        } else {
            _uiState.value.selectedTarget
        }
        _uiState.update {
            it.copy(
                customMcpEngines = updatedList,
                selectedTarget = fallbackTarget,
                editorState = ProviderEditorState.None
            )
        }
    }

    fun testBuiltInProvider(provider: SearchProvider, draft: ProviderConfig) {
        val key = provider.sourceId
        setTestState(key, ProviderTestState.Testing)
        viewModelScope.launch {
            try {
                val health = McpHttpClient.testConnection(
                    endpointUrl = draft.endpointUrl.trim().ifEmpty { provider.defaultUrl },
                    extraHeaders = provider.buildAuthHeaders(draft.apiKey)
                )
                if (provider == SearchProvider.FIRECRAWL && draft.apiKey.isBlank()) {
                    try {
                        SearchAdapters.search(draft, "test", maxResults = 1)
                        setTestState(key, ProviderTestState.Connected(health.latencyMs, health.toolNames.size))
                    } catch (_: ProviderKeyRequiredException) {
                        setTestState(key, ProviderTestState.NeedsKey("Key"))
                    } catch (_: Exception) {
                        setTestState(key, ProviderTestState.Connected(health.latencyMs, health.toolNames.size))
                    }
                } else {
                    setTestState(key, ProviderTestState.Connected(health.latencyMs, health.toolNames.size))
                }
            } catch (e: McpException) {
                if (e.isAuthError) {
                    setTestState(key, ProviderTestState.NeedsKey("Key"))
                } else {
                    setTestState(key, ProviderTestState.Failed(e.message ?: "Error"))
                }
            } catch (_: Exception) {
                setTestState(key, ProviderTestState.Failed("Error"))
            }
        }
    }

    fun testCustomMcp(testKey: String, endpointUrl: String, apiKey: String) {
        val cleanUrl = endpointUrl.trim()
        if (cleanUrl.isEmpty()) return
        setTestState(testKey, ProviderTestState.Testing)
        viewModelScope.launch {
            try {
                val headers = if (apiKey.isNotBlank()) mapOf("Authorization" to "Bearer ${apiKey.trim()}") else emptyMap()
                val health = McpHttpClient.testConnection(cleanUrl, headers)
                setTestState(testKey, ProviderTestState.Connected(health.latencyMs, health.toolNames.size))
            } catch (e: McpException) {
                if (e.isAuthError) {
                    setTestState(testKey, ProviderTestState.NeedsKey("Key"))
                } else {
                    setTestState(testKey, ProviderTestState.Failed(e.message ?: "Error"))
                }
            } catch (_: Exception) {
                setTestState(testKey, ProviderTestState.Failed("Error"))
            }
        }
    }

    fun checkForUpdates(currentVersion: String) {
        val current = _uiState.value.updateState
        if (current is UpdateUiState.Checking || current is UpdateUiState.TestingMirrors || current is UpdateUiState.Downloading) {
            _uiState.update { it.copy(showUpdateDialog = true) }
            return
        }
        if (current is UpdateUiState.ReadyToInstall && current.apkFile.exists()) {
            _uiState.update { it.copy(showUpdateDialog = true) }
            return
        }

        updateJob?.cancel()
        _uiState.update { it.copy(updateState = UpdateUiState.Checking) }
        updateJob = viewModelScope.launch {
            try {
                val latest = AppUpdater.checkLatestRelease()
                if (AppUpdater.compareVersions(latest.versionName, currentVersion) > 0) {
                    _uiState.update {
                        it.copy(
                            updateState = UpdateUiState.Available(latest),
                            showUpdateDialog = true
                        )
                    }
                } else {
                    _uiState.update { it.copy(updateState = UpdateUiState.UpToDate) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(updateState = UpdateUiState.Error(e.message?.take(60) ?: "检查失败"))
                }
            }
        }
    }

    fun startUpdateDownload(release: ReleaseInfo, onReadyToInstall: (File) -> Unit) {
        updateJob?.cancel()
        _uiState.update {
            it.copy(
                updateState = UpdateUiState.TestingMirrors(release),
                showUpdateDialog = true
            )
        }
        updateJob = viewModelScope.launch {
            try {
                val ranked = AppUpdater.benchmarkMirrors(release.apkUrl)
                var activeMirrorName = ranked.firstOrNull()?.mirror?.name ?: "GitHub"
                var activeLatencyMs = ranked.firstOrNull()?.elapsedMs

                val apkFile = AppUpdater.downloadApk(
                    context = getApplication(),
                    release = release,
                    rankedMirrors = ranked,
                    onSourceSelected = { mirror, latency ->
                        activeMirrorName = mirror.name
                        activeLatencyMs = latency
                        _uiState.update {
                            it.copy(
                                updateState = UpdateUiState.Downloading(
                                    release = release,
                                    sourceName = mirror.name,
                                    latencyMs = latency,
                                    downloadedBytes = 0L,
                                    totalBytes = release.expectedSizeBytes
                                )
                            )
                        }
                    },
                    onProgress = { downloaded, total ->
                        _uiState.update {
                            it.copy(
                                updateState = UpdateUiState.Downloading(
                                    release = release,
                                    sourceName = activeMirrorName,
                                    latencyMs = activeLatencyMs,
                                    downloadedBytes = downloaded,
                                    totalBytes = total
                                )
                            )
                        }
                    }
                )

                _uiState.update {
                    it.copy(
                        updateState = UpdateUiState.ReadyToInstall(release, apkFile, activeMirrorName),
                        showUpdateDialog = true
                    )
                }
                onReadyToInstall(apkFile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        updateState = UpdateUiState.Error(e.message?.take(80) ?: "下载失败"),
                        showUpdateDialog = true
                    )
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        val current = _uiState.value.updateState
        if (current is UpdateUiState.TestingMirrors || current is UpdateUiState.Downloading) {
            updateJob?.cancel()
            _uiState.update { it.copy(showUpdateDialog = false, updateState = UpdateUiState.Idle) }
        } else {
            _uiState.update { it.copy(showUpdateDialog = false) }
        }
    }

    private fun setTestState(key: String, state: ProviderTestState) {
        _uiState.update { current ->
            current.copy(testStates = current.testStates + (key to state))
        }
    }

    private fun cancelAllSearchJobs() {
        activeSearchJob?.cancel()
        activeSearchJob = null
        singleSourceJobs.values.forEach { it.cancel() }
        singleSourceJobs.clear()
    }
}
