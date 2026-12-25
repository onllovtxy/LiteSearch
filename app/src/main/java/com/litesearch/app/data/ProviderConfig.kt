package com.litesearch.app.data

import android.content.Context
import org.json.JSONArray

enum class SearchProvider(
    val id: String,
    val displayName: String,
    val shortName: String,
    val defaultUrl: String,
    val accentColorHex: Long,
    val badgeBgLightHex: Long,
    val badgeBgDarkHex: Long,
    val keylessSupported: Boolean,
    val keyHint: String,
    val keyPortalUrl: String
) {
    EXA(
        id = "exa",
        displayName = "Exa MCP",
        shortName = "Exa",
        defaultUrl = "https://mcp.exa.ai/mcp",
        accentColorHex = 0xFF2563EB,
        badgeBgLightHex = 0xFFEFF4FF,
        badgeBgDarkHex = 0xFF1E2A44,
        keylessSupported = true,
        keyHint = "可选 · 留空免费使用，填入 API Key 可提高频率上限",
        keyPortalUrl = "https://dashboard.exa.ai/api-keys"
    ),
    FIRECRAWL(
        id = "firecrawl",
        displayName = "Firecrawl",
        shortName = "Firecrawl",
        defaultUrl = "https://mcp.firecrawl.dev/v2/mcp",
        accentColorHex = 0xFFEA580C,
        badgeBgLightHex = 0xFFFFF2EB,
        badgeBgDarkHex = 0xFF3A2318,
        keylessSupported = false,
        keyHint = "推荐填入免费 API Key（匿名访问受 IP 限制）",
        keyPortalUrl = "https://firecrawl.dev/app/api-keys"
    ),
    ANYSEARCH(
        id = "anysearch",
        displayName = "AnySearch",
        shortName = "AnySearch",
        defaultUrl = "https://api.anysearch.com/mcp",
        accentColorHex = 0xFF18181B,
        badgeBgLightHex = 0xFFF1F2F4,
        badgeBgDarkHex = 0xFF2B2D33,
        keylessSupported = true,
        keyHint = "可选 · 留空免费使用，填入 API Key 可提高额度",
        keyPortalUrl = "https://anysearch.com"
    ),
    KEENABLE(
        id = "keenable",
        displayName = "Keenable",
        shortName = "Keenable",
        defaultUrl = "https://api.keenable.ai/mcp",
        accentColorHex = 0xFF3949AB,
        badgeBgLightHex = 0xFFEEF0FB,
        badgeBgDarkHex = 0xFF212545,
        keylessSupported = true,
        keyHint = "可选 · 留空免费使用，填入 API Key 可提高额度",
        keyPortalUrl = "https://keenable.ai"
    );

    fun buildAuthHeaders(apiKey: String): Map<String, String> {
        val trimmed = apiKey.trim()
        val headers = mutableMapOf<String, String>()
        when (this) {
            EXA -> if (trimmed.isNotEmpty()) headers["x-api-key"] = trimmed
            FIRECRAWL -> if (trimmed.isNotEmpty()) headers["Authorization"] = "Bearer $trimmed"
            ANYSEARCH -> {
                headers["X-Anysearch-Client"] = "mcp/1.0.0"
                if (trimmed.isNotEmpty()) headers["Authorization"] = "Bearer $trimmed"
            }
            KEENABLE -> if (trimmed.isNotEmpty()) headers["X-API-Key"] = trimmed
        }
        return headers
    }
}

data class ProviderConfig(
    val provider: SearchProvider,
    val enabled: Boolean = true,
    val endpointUrl: String = provider.defaultUrl,
    val apiKey: String = ""
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("litesearch_prefs", Context.MODE_PRIVATE)

    fun loadProviderConfigs(): Map<SearchProvider, ProviderConfig> {
        return SearchProvider.entries.associateWith { provider ->
            val enabled = prefs.getBoolean("enabled_${provider.id}", true)
            val url = prefs.getString("url_${provider.id}", null)
                ?.takeIf { it.isNotBlank() }
                ?: provider.defaultUrl
            val apiKey = prefs.getString("key_${provider.id}", "") ?: ""
            ProviderConfig(
                provider = provider,
                enabled = enabled,
                endpointUrl = url,
                apiKey = apiKey
            )
        }
    }

    fun saveProviderConfig(config: ProviderConfig) {
        prefs.edit()
            .putBoolean("enabled_${config.provider.id}", config.enabled)
            .putString("url_${config.provider.id}", config.endpointUrl.trim().ifEmpty { config.provider.defaultUrl })
            .putString("key_${config.provider.id}", config.apiKey.trim())
            .apply()
    }

    fun loadHistory(): List<String> {
        val raw = prefs.getString("search_history", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveHistory(items: List<String>) {
        val arr = JSONArray()
        items.take(8).forEach { arr.put(it) }
        prefs.edit().putString("search_history", arr.toString()).apply()
    }

    fun loadSelectedScope(): SearchScope {
        val name = prefs.getString("selected_scope", null) ?: return SearchScope.ALL
        return SearchScope.entries.firstOrNull { it.name == name } ?: SearchScope.ALL
    }

    fun saveSelectedScope(scope: SearchScope) {
        prefs.edit().putString("selected_scope", scope.name).apply()
    }
}
