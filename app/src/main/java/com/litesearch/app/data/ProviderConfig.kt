package com.litesearch.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class SearchProvider(
    val id: String,
    val displayName: String,
    val shortName: String,
    val defaultUrl: String,
    val accentColorHex: Long,
    val badgeBgLightHex: Long,
    val badgeBgDarkHex: Long,
    val keylessSupported: Boolean,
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
        keyPortalUrl = "https://anysearch.com"
    ),
    KEENABLE(
        id = "keenable",
        displayName = "Keenable",
        shortName = "Keenable",
        defaultUrl = "https://api.keenable.ai/mcp",
        accentColorHex = 0xFF0066FF,
        badgeBgLightHex = 0xFFEBF3FF,
        badgeBgDarkHex = 0xFF182A4D,
        keylessSupported = true,
        keyPortalUrl = "https://keenable.ai"
    );

    val sourceId: String get() = "mcp:$id"

    fun toSourceBadge(): SourceBadge = SourceBadge(
        id = sourceId,
        label = shortName,
        builtInProvider = this
    )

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

    fun loadCustomWebEngines(): List<CustomWebEngine> {
        val raw = prefs.getString("custom_web_engines", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val url = obj.optString("urlTemplate").trim()
                    if (id.isNotEmpty() && name.isNotEmpty() && url.isNotEmpty()) {
                        add(CustomWebEngine(id = id, name = name, urlTemplate = url))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomWebEngines(engines: List<CustomWebEngine>) {
        val arr = JSONArray()
        engines.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("name", e.name)
                put("urlTemplate", e.urlTemplate)
            })
        }
        prefs.edit().putString("custom_web_engines", arr.toString()).apply()
    }

    fun loadCustomMcpEngines(): List<CustomMcpEngine> {
        val raw = prefs.getString("custom_mcp_engines", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val endpoint = obj.optString("endpointUrl").trim()
                    if (id.isNotEmpty() && name.isNotEmpty() && endpoint.isNotEmpty()) {
                        add(
                            CustomMcpEngine(
                                id = id,
                                name = name,
                                endpointUrl = endpoint,
                                apiKey = obj.optString("apiKey", ""),
                                toolName = obj.optString("toolName", ""),
                                enabled = obj.optBoolean("enabled", true)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomMcpEngines(engines: List<CustomMcpEngine>) {
        val arr = JSONArray()
        engines.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("name", e.name)
                put("endpointUrl", e.endpointUrl)
                put("apiKey", e.apiKey)
                put("toolName", e.toolName)
                put("enabled", e.enabled)
            })
        }
        prefs.edit().putString("custom_mcp_engines", arr.toString()).apply()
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

    fun loadSelectedTarget(): SearchTarget {
        val key = prefs.getString("selected_target", null)
        return SearchTarget.fromKey(key)
    }

    fun saveSelectedTarget(target: SearchTarget) {
        prefs.edit().putString("selected_target", target.key).apply()
    }

    fun loadLanguage(): AppLanguage = AppLanguage.fromId(prefs.getString("app_language", null))

    fun saveLanguage(language: AppLanguage) {
        prefs.edit().putString("app_language", language.id).apply()
    }

    fun loadThemePreset(): AppThemePreset = AppThemePreset.fromId(prefs.getString("app_theme_preset", null))

    fun saveThemePreset(preset: AppThemePreset) {
        prefs.edit().putString("app_theme_preset", preset.id).apply()
    }

    fun loadUiStyle(): UiStylePreset = UiStylePreset.fromId(prefs.getString("app_ui_style", null))

    fun saveUiStyle(style: UiStylePreset) {
        prefs.edit().putString("app_ui_style", style.id).apply()
    }

    fun loadCustomTheme(): CustomThemeConfig {
        val raw = prefs.getString("custom_theme_config", null) ?: return CustomThemeConfig()
        return runCatching {
            val obj = JSONObject(raw)
            CustomThemeConfig(
                accentColor = obj.optLong("accentColor", 0xFF2563EB),
                useGradient = obj.optBoolean("useGradient", true),
                bgStartColor = obj.optLong("bgStartColor", 0xFFDCEBFF),
                bgEndColor = obj.optLong("bgEndColor", 0xFFF5E6FF),
                gradientAngle = obj.optDouble("gradientAngle", 135.0).toFloat()
            )
        }.getOrDefault(CustomThemeConfig())
    }

    fun saveCustomTheme(config: CustomThemeConfig) {
        val obj = JSONObject().apply {
            put("accentColor", config.accentColor)
            put("useGradient", config.useGradient)
            put("bgStartColor", config.bgStartColor)
            put("bgEndColor", config.bgEndColor)
            put("gradientAngle", config.gradientAngle.toDouble())
        }
        prefs.edit().putString("custom_theme_config", obj.toString()).apply()
    }
}
