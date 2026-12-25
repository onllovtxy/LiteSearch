package com.litesearch.app.data

import androidx.compose.runtime.compositionLocalOf
import java.util.Locale

enum class AppLanguage(val id: String) {
    SYSTEM("system"),
    ZH("zh"),
    EN("en");

    companion object {
        fun fromId(raw: String?): AppLanguage =
            entries.firstOrNull { it.id == raw } ?: SYSTEM
    }
}

enum class AppThemePreset(val id: String) {
    MINIMAL("minimal");

    companion object {
        fun fromId(raw: String?): AppThemePreset =
            entries.firstOrNull { it.id == raw } ?: MINIMAL
    }
}

enum class UiStylePreset(val id: String) {
    NATIVE("native");

    companion object {
        fun fromId(raw: String?): UiStylePreset =
            entries.firstOrNull { it.id == raw } ?: NATIVE
    }
}

data class AppStrings(
    val searchPlaceholder: String,
    val aggregate: String,
    val noResults: String,
    val copied: String,
    val settings: String,
    val searchEngines: String,
    val language: String,
    val theme: String,
    val uiStyle: String,
    val about: String,
    val langSystem: String,
    val langZh: String,
    val langEn: String,
    val themeMinimal: String,
    val uiNative: String,
    val version: String,
    val repository: String,
    val webTab: String,
    val mcpTab: String,
    val nameLabel: String,
    val urlLabel: String,
    val endpointLabel: String,
    val apiKeyLabel: String,
    val toolLabel: String,
    val autoPlaceholder: String,
    val getKey: String,
    val reset: String,
    val test: String,
    val cancel: String,
    val save: String,
    val add: String,
    val delete: String,
    val baidu: String,
    val google: String,
    val bing: String
)

private val ZhStrings = AppStrings(
    searchPlaceholder = "搜索",
    aggregate = "聚合",
    noResults = "无结果",
    copied = "已复制",
    settings = "设置",
    searchEngines = "搜索引擎",
    language = "语言",
    theme = "主题",
    uiStyle = "UI 样式",
    about = "关于",
    langSystem = "跟随系统",
    langZh = "简体中文",
    langEn = "English",
    themeMinimal = "极简",
    uiNative = "原生",
    version = "版本",
    repository = "项目地址",
    webTab = "网页",
    mcpTab = "MCP",
    nameLabel = "名称",
    urlLabel = "URL",
    endpointLabel = "Endpoint",
    apiKeyLabel = "API Key",
    toolLabel = "Tool",
    autoPlaceholder = "自动",
    getKey = "获取 Key",
    reset = "重置",
    test = "测试",
    cancel = "取消",
    save = "保存",
    add = "添加",
    delete = "删除",
    baidu = "百度",
    google = "谷歌",
    bing = "必应"
)

private val EnStrings = AppStrings(
    searchPlaceholder = "Search",
    aggregate = "All",
    noResults = "No results",
    copied = "Copied",
    settings = "Settings",
    searchEngines = "Search Engines",
    language = "Language",
    theme = "Theme",
    uiStyle = "UI Style",
    about = "About",
    langSystem = "System",
    langZh = "简体中文",
    langEn = "English",
    themeMinimal = "Minimal",
    uiNative = "Native",
    version = "Version",
    repository = "Repository",
    webTab = "Web",
    mcpTab = "MCP",
    nameLabel = "Name",
    urlLabel = "URL",
    endpointLabel = "Endpoint",
    apiKeyLabel = "API Key",
    toolLabel = "Tool",
    autoPlaceholder = "Auto",
    getKey = "Get Key",
    reset = "Reset",
    test = "Test",
    cancel = "Cancel",
    save = "Save",
    add = "Add",
    delete = "Delete",
    baidu = "Baidu",
    google = "Google",
    bing = "Bing"
)

fun resolveAppStrings(language: AppLanguage): AppStrings {
    return when (language) {
        AppLanguage.ZH -> ZhStrings
        AppLanguage.EN -> EnStrings
        AppLanguage.SYSTEM -> {
            val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
            if (lang.startsWith("zh")) ZhStrings else EnStrings
        }
    }
}

val LocalAppStrings = compositionLocalOf { ZhStrings }
