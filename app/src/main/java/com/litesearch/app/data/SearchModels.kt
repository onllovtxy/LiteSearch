package com.litesearch.app.data

data class SearchResult(
    val title: String,
    val url: String,
    val snippet: String,
    val provider: SearchProvider,
    val publishedDate: String? = null,
    val rank: Int = 0
)

data class MergedSearchResult(
    val canonicalUrl: String,
    val title: String,
    val url: String,
    val host: String,
    val snippet: String,
    val publishedDate: String?,
    val sources: List<SearchProvider>,
    val score: Double
)

sealed interface ProviderRunState {
    data object Idle : ProviderRunState
    data object Loading : ProviderRunState
    data class Success(val results: List<SearchResult>, val elapsedMs: Long) : ProviderRunState
    data class Error(val message: String, val needsKey: Boolean = false) : ProviderRunState
}

sealed interface ProviderTestState {
    data object NotTested : ProviderTestState
    data object Testing : ProviderTestState
    data class Connected(val latencyMs: Long, val toolCount: Int) : ProviderTestState
    data class NeedsKey(val message: String) : ProviderTestState
    data class Failed(val message: String) : ProviderTestState
}

enum class SearchScope {
    ALL,
    EXA,
    FIRECRAWL,
    ANYSEARCH,
    KEENABLE;

    fun toProviderOrNull(): SearchProvider? = when (this) {
        ALL -> null
        EXA -> SearchProvider.EXA
        FIRECRAWL -> SearchProvider.FIRECRAWL
        ANYSEARCH -> SearchProvider.ANYSEARCH
        KEENABLE -> SearchProvider.KEENABLE
    }

    companion object {
        fun fromProvider(provider: SearchProvider): SearchScope = when (provider) {
            SearchProvider.EXA -> EXA
            SearchProvider.FIRECRAWL -> FIRECRAWL
            SearchProvider.ANYSEARCH -> ANYSEARCH
            SearchProvider.KEENABLE -> KEENABLE
        }
    }
}
