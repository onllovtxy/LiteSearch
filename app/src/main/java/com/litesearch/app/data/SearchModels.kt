package com.litesearch.app.data

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class WebSearchEngine(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val accentColorHex: Long,
    val badgeBgLightHex: Long,
    val badgeBgDarkHex: Long,
    private val queryUrlTemplate: String
) {
    BAIDU(
        id = "baidu",
        displayName = "百度",
        shortBadge = "度",
        accentColorHex = 0xFF2932E1,
        badgeBgLightHex = 0xFFEEF0FF,
        badgeBgDarkHex = 0xFF1D2246,
        queryUrlTemplate = "https://www.baidu.com/s?wd=%s"
    ),
    GOOGLE(
        id = "google",
        displayName = "谷歌",
        shortBadge = "G",
        accentColorHex = 0xFF1A73E8,
        badgeBgLightHex = 0xFFEBF3FE,
        badgeBgDarkHex = 0xFF1B2B44,
        queryUrlTemplate = "https://www.google.com/search?q=%s"
    ),
    BING(
        id = "bing",
        displayName = "必应",
        shortBadge = "B",
        accentColorHex = 0xFF008373,
        badgeBgLightHex = 0xFFE7F6F4,
        badgeBgDarkHex = 0xFF16322E,
        queryUrlTemplate = "https://www.bing.com/search?q=%s"
    );

    fun buildSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        return String.format(queryUrlTemplate, encoded)
    }
}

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

enum class SearchScope(val label: String) {
    ALL("聚合"),
    EXA("Exa"),
    FIRECRAWL("Firecrawl"),
    ANYSEARCH("AnySearch"),
    KEENABLE("Keenable"),
    BAIDU("百度"),
    GOOGLE("谷歌"),
    BING("必应");

    fun toProviderOrNull(): SearchProvider? = when (this) {
        EXA -> SearchProvider.EXA
        FIRECRAWL -> SearchProvider.FIRECRAWL
        ANYSEARCH -> SearchProvider.ANYSEARCH
        KEENABLE -> SearchProvider.KEENABLE
        else -> null
    }

    fun toWebEngineOrNull(): WebSearchEngine? = when (this) {
        BAIDU -> WebSearchEngine.BAIDU
        GOOGLE -> WebSearchEngine.GOOGLE
        BING -> WebSearchEngine.BING
        else -> null
    }

    val isWebEngine: Boolean
        get() = toWebEngineOrNull() != null

    companion object {
        fun fromProvider(provider: SearchProvider): SearchScope = when (provider) {
            SearchProvider.EXA -> EXA
            SearchProvider.FIRECRAWL -> FIRECRAWL
            SearchProvider.ANYSEARCH -> ANYSEARCH
            SearchProvider.KEENABLE -> KEENABLE
        }
    }
}
