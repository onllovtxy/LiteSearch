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
    MINIMAL("minimal"),
    CUSTOM("custom");

    companion object {
        fun fromId(raw: String?): AppThemePreset =
            entries.firstOrNull { it.id == raw } ?: MINIMAL
    }
}

enum class UiStylePreset(val id: String) {
    NATIVE("native"),
    LIQUID_GLASS("liquid_glass");

    companion object {
        fun fromId(raw: String?): UiStylePreset =
            entries.firstOrNull { it.id == raw } ?: NATIVE
    }
}

data class CustomThemeConfig(
    val accentColor: Long = 0xFF2563EB,
    val useGradient: Boolean = true,
    val bgStartColor: Long = 0xFFDCEBFF,
    val bgEndColor: Long = 0xFFF5E6FF,
    val gradientAngle: Float = 135f
) {
    companion object {
        val Presets: List<Pair<String, CustomThemeConfig>> = listOf(
            "晨雾" to CustomThemeConfig(
                accentColor = 0xFF2563EB,
                useGradient = true,
                bgStartColor = 0xFFD6E8FF,
                bgEndColor = 0xFFF3E4FF,
                gradientAngle = 135f
            ),
            "极光" to CustomThemeConfig(
                accentColor = 0xFF0D9488,
                useGradient = true,
                bgStartColor = 0xFFCFFAFE,
                bgEndColor = 0xFFD9F99D,
                gradientAngle = 145f
            ),
            "暮樱" to CustomThemeConfig(
                accentColor = 0xFFDB2777,
                useGradient = true,
                bgStartColor = 0xFFFFE4EC,
                bgEndColor = 0xFFFFEDD5,
                gradientAngle = 125f
            ),
            "深海" to CustomThemeConfig(
                accentColor = 0xFF38BDF8,
                useGradient = true,
                bgStartColor = 0xFF0B132B,
                bgEndColor = 0xFF1D3557,
                gradientAngle = 145f
            ),
            "曜紫" to CustomThemeConfig(
                accentColor = 0xFFA78BFA,
                useGradient = true,
                bgStartColor = 0xFF16112B,
                bgEndColor = 0xFF3B1D5A,
                gradientAngle = 135f
            ),
            "暖砂" to CustomThemeConfig(
                accentColor = 0xFFB45309,
                useGradient = false,
                bgStartColor = 0xFFF6F1E7,
                bgEndColor = 0xFFF6F1E7,
                gradientAngle = 135f
            )
        )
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
    val themeCustom: String,
    val uiNative: String,
    val uiLiquidGlass: String,
    val solidColor: String,
    val gradientColor: String,
    val accentColor: String,
    val backgroundColor: String,
    val startColor: String,
    val endColor: String,
    val angle: String,
    val version: String,
    val repository: String,
    val checkUpdate: String,
    val checkingUpdate: String,
    val upToDate: String,
    val newVersionFound: String,
    val testingMirrors: String,
    val downloadAndUpdate: String,
    val downloading: String,
    val installNow: String,
    val updateFailed: String,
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
    val bing: String,
    val downloads: String,
    val addressPlaceholder: String,
    val share: String,
    val copyLink: String,
    val openExternalBrowser: String,
    val desktopSite: String,
    val noDownloads: String,
    val downloadStarted: String,
    val paused: String,
    val completed: String,
    val downloadFailed: String,
    val retry: String,
    val open: String,
    val pauseDownload: String,
    val resumeDownload: String,
    val deleteDownloadMessage: String,
    val pageLoadFailed: String,
    val installPermissionHint: String,
    val savedToDownload: String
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
    themeCustom = "自定义",
    uiNative = "原生",
    uiLiquidGlass = "液态玻璃",
    solidColor = "纯色",
    gradientColor = "渐变",
    accentColor = "强调色",
    backgroundColor = "背景色",
    startColor = "起始色",
    endColor = "结束色",
    angle = "角度",
    version = "版本",
    repository = "项目地址",
    checkUpdate = "检查更新",
    checkingUpdate = "检查中…",
    upToDate = "已是最新",
    newVersionFound = "发现新版本",
    testingMirrors = "节点测速中…",
    downloadAndUpdate = "下载更新",
    downloading = "下载中",
    installNow = "安装",
    updateFailed = "更新失败",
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
    bing = "必应",
    downloads = "下载",
    addressPlaceholder = "输入网址或搜索",
    share = "分享",
    copyLink = "复制链接",
    openExternalBrowser = "在外部浏览器打开",
    desktopSite = "桌面版网站",
    noDownloads = "暂无下载",
    downloadStarted = "已开始下载",
    paused = "已暂停",
    completed = "已完成",
    downloadFailed = "下载失败",
    retry = "重试",
    open = "打开",
    pauseDownload = "暂停",
    resumeDownload = "继续",
    deleteDownloadMessage = "将从设备中删除该文件及其下载记录。",
    pageLoadFailed = "页面加载失败",
    installPermissionHint = "请允许安装未知应用后重试",
    savedToDownload = "已保存到下载"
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
    themeCustom = "Custom",
    uiNative = "Native",
    uiLiquidGlass = "Liquid Glass",
    solidColor = "Solid",
    gradientColor = "Gradient",
    accentColor = "Accent",
    backgroundColor = "Background",
    startColor = "Start",
    endColor = "End",
    angle = "Angle",
    version = "Version",
    repository = "Repository",
    checkUpdate = "Check for Updates",
    checkingUpdate = "Checking…",
    upToDate = "Up to date",
    newVersionFound = "Update Available",
    testingMirrors = "Testing mirrors…",
    downloadAndUpdate = "Download",
    downloading = "Downloading",
    installNow = "Install",
    updateFailed = "Update failed",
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
    bing = "Bing",
    downloads = "Downloads",
    addressPlaceholder = "Search or type URL",
    share = "Share",
    copyLink = "Copy link",
    openExternalBrowser = "Open in external browser",
    desktopSite = "Desktop site",
    noDownloads = "No downloads yet",
    downloadStarted = "Download started",
    paused = "Paused",
    completed = "Completed",
    downloadFailed = "Download failed",
    retry = "Retry",
    open = "Open",
    pauseDownload = "Pause",
    resumeDownload = "Resume",
    deleteDownloadMessage = "This deletes the file from your device and removes its download record.",
    pageLoadFailed = "Page failed to load",
    installPermissionHint = "Allow installing unknown apps, then try again",
    savedToDownload = "Saved to Downloads"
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
