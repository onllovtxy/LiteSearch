package com.litesearch.app.data

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class WebSearchEngine(
    val id: String,
    val displayName: String,
    private val queryUrlTemplate: String
) {
    BAIDU(
        id = "baidu",
        displayName = "百度",
        queryUrlTemplate = "https://www.baidu.com/s?wd=%s"
    ),
    GOOGLE(
        id = "google",
        displayName = "谷歌",
        queryUrlTemplate = "https://www.google.com/search?q=%s"
    ),
    BING(
        id = "bing",
        displayName = "必应",
        queryUrlTemplate = "https://www.bing.com/search?q=%s"
    );

    fun buildSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        return String.format(queryUrlTemplate, encoded)
    }
}

data class CustomWebEngine(
    val id: String,
    val name: String,
    val urlTemplate: String
) {
    fun buildSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        val tpl = urlTemplate.trim()
        return when {
            tpl.contains("%s") -> tpl.replace("%s", encoded)
            tpl.contains("{query}") -> tpl.replace("{query}", encoded)
            else -> tpl + encoded
        }
    }
}

data class CustomMcpEngine(
    val id: String,
    val name: String,
    val endpointUrl: String,
    val apiKey: String = "",
    val toolName: String = "",
    val enabled: Boolean = true
) {
    fun buildAuthHeaders(): Map<String, String> {
        val trimmed = apiKey.trim()
        return if (trimmed.isNotEmpty()) {
            mapOf("Authorization" to "Bearer $trimmed")
        } else {
            emptyMap()
        }
    }
}

data class SourceBadge(
    val id: String,
    val label: String,
    val builtInProvider: SearchProvider? = null
)

data class SearchResult(
    val title: String,
    val url: String,
    val snippet: String,
    val source: SourceBadge,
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
    val sources: List<SourceBadge>,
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

sealed interface SearchTarget {
    val key: String

    data object AllMcp : SearchTarget {
        override val key: String = "all"
    }

    data class BuiltInMcp(val provider: SearchProvider) : SearchTarget {
        override val key: String = "mcp:${provider.id}"
    }

    data class CustomMcp(val id: String) : SearchTarget {
        override val key: String = "cmcp:$id"
    }

    data class BuiltInWeb(val engine: WebSearchEngine) : SearchTarget {
        override val key: String = "web:${engine.id}"
    }

    data class CustomWeb(val id: String) : SearchTarget {
        override val key: String = "cweb:$id"
    }

    val isWebTarget: Boolean
        get() = this is BuiltInWeb || this is CustomWeb

    companion object {
        fun fromKey(raw: String?): SearchTarget {
            if (raw.isNullOrBlank() || raw == "all") return AllMcp
            if (raw.startsWith("mcp:")) {
                val id = raw.removePrefix("mcp:")
                SearchProvider.entries.firstOrNull { it.id == id }?.let { return BuiltInMcp(it) }
            }
            if (raw.startsWith("cmcp:")) {
                val id = raw.removePrefix("cmcp:")
                if (id.isNotBlank()) return CustomMcp(id)
            }
            if (raw.startsWith("web:")) {
                val id = raw.removePrefix("web:")
                WebSearchEngine.entries.firstOrNull { it.id == id }?.let { return BuiltInWeb(it) }
            }
            if (raw.startsWith("cweb:")) {
                val id = raw.removePrefix("cweb:")
                if (id.isNotBlank()) return CustomWeb(id)
            }
            return AllMcp
        }
    }
}
