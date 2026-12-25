package com.litesearch.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litesearch.app.data.AppLanguage
import com.litesearch.app.data.AppThemePreset
import com.litesearch.app.data.CustomMcpEngine
import com.litesearch.app.data.CustomThemeConfig
import com.litesearch.app.data.CustomWebEngine
import com.litesearch.app.data.LocalAppStrings
import com.litesearch.app.data.ProviderConfig
import com.litesearch.app.data.ProviderTestState
import com.litesearch.app.data.ReleaseInfo
import com.litesearch.app.data.SearchProvider
import com.litesearch.app.data.UiStylePreset
import java.io.File

private const val PROJECT_REPO_URL = "https://github.com/onllovtxy/LiteSearch"
private const val PROJECT_REPO_DISPLAY = "github.com/onllovtxy/LiteSearch"

enum class SettingsRoute {
    NONE,
    MAIN,
    ENGINES,
    CUSTOM_THEME,
    ABOUT
}

@Composable
fun SettingsScreen(
    route: SettingsRoute,
    appVersion: String,
    language: AppLanguage,
    themePreset: AppThemePreset,
    customTheme: CustomThemeConfig,
    uiStyle: UiStylePreset,
    updateState: UpdateUiState,
    showUpdateDialog: Boolean,
    configs: Map<SearchProvider, ProviderConfig>,
    customMcpEngines: List<CustomMcpEngine>,
    customWebEngines: List<CustomWebEngine>,
    testStates: Map<String, ProviderTestState>,
    editorState: ProviderEditorState,
    onNavigate: (SettingsRoute) -> Unit,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemePreset: (AppThemePreset) -> Unit,
    onUpdateCustomTheme: (CustomThemeConfig) -> Unit,
    onSelectUiStyle: (UiStylePreset) -> Unit,
    onCheckUpdate: () -> Unit,
    onStartDownloadUpdate: (ReleaseInfo) -> Unit,
    onInstallApk: (File) -> Unit,
    onDismissUpdateDialog: () -> Unit,
    onOpenEditor: (ProviderEditorState) -> Unit,
    onCloseEditor: () -> Unit,
    onSaveBuiltIn: (ProviderConfig) -> Unit,
    onTestBuiltIn: (SearchProvider, ProviderConfig) -> Unit,
    onSaveCustomWeb: (String?, String, String) -> Unit,
    onDeleteCustomWeb: (String) -> Unit,
    onSaveCustomMcp: (String?, String, String, String, String, Boolean) -> Unit,
    onDeleteCustomMcp: (String) -> Unit,
    onTestCustomMcp: (String, String, String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showUiStyleDialog by remember { mutableStateOf(false) }

    val s = LocalAppStrings.current

    AppBackdropContainer(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top App Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = when (route) {
                        SettingsRoute.MAIN -> s.settings
                        SettingsRoute.ENGINES -> s.searchEngines
                        SettingsRoute.CUSTOM_THEME -> s.themeCustom
                        SettingsRoute.ABOUT -> s.about
                        SettingsRoute.NONE -> ""
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                if (route == SettingsRoute.ENGINES) {
                    IconButton(onClick = { onOpenEditor(ProviderEditorState.AddPicker) }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            when (route) {
                SettingsRoute.MAIN -> {
                    SettingsMainContent(
                        appVersion = appVersion,
                        language = language,
                        themePreset = themePreset,
                        uiStyle = uiStyle,
                        onOpenEngines = { onNavigate(SettingsRoute.ENGINES) },
                        onOpenTheme = { showThemeDialog = true },
                        onOpenUiStyle = { showUiStyleDialog = true },
                        onOpenLanguage = { showLanguageDialog = true },
                        onOpenAbout = { onNavigate(SettingsRoute.ABOUT) }
                    )
                }
                SettingsRoute.ENGINES -> {
                    SearchEnginesContent(
                        configs = configs,
                        customMcpEngines = customMcpEngines,
                        customWebEngines = customWebEngines,
                        onOpenEditor = onOpenEditor
                    )
                }
                SettingsRoute.CUSTOM_THEME -> {
                    CustomThemeContent(
                        config = customTheme,
                        onUpdate = onUpdateCustomTheme
                    )
                }
                SettingsRoute.ABOUT -> {
                    AboutContent(
                        appVersion = appVersion,
                        updateState = updateState,
                        onCheckUpdate = onCheckUpdate,
                        onOpenRepo = { onOpenUrl(PROJECT_REPO_URL) }
                    )
                }
                SettingsRoute.NONE -> Unit
            }
        }
    }

    if (showLanguageDialog) {
        SingleChoiceDialog(
            title = s.language,
            options = listOf(
                AppLanguage.SYSTEM to s.langSystem,
                AppLanguage.ZH to s.langZh,
                AppLanguage.EN to s.langEn
            ),
            selected = language,
            onSelect = {
                onSelectLanguage(it)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showThemeDialog) {
        SingleChoiceDialog(
            title = s.theme,
            options = listOf(
                AppThemePreset.MINIMAL to s.themeMinimal,
                AppThemePreset.CUSTOM to s.themeCustom
            ),
            selected = themePreset,
            onSelect = { chosen ->
                onSelectThemePreset(chosen)
                showThemeDialog = false
                if (chosen == AppThemePreset.CUSTOM) {
                    onNavigate(SettingsRoute.CUSTOM_THEME)
                }
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showUiStyleDialog) {
        SingleChoiceDialog(
            title = s.uiStyle,
            options = listOf(
                UiStylePreset.NATIVE to s.uiNative,
                UiStylePreset.LIQUID_GLASS to s.uiLiquidGlass
            ),
            selected = uiStyle,
            onSelect = {
                onSelectUiStyle(it)
                showUiStyleDialog = false
            },
            onDismiss = { showUiStyleDialog = false }
        )
    }

    if (showUpdateDialog) {
        UpdateDialog(
            updateState = updateState,
            onDownload = onStartDownloadUpdate,
            onInstall = onInstallApk,
            onRetryCheck = onCheckUpdate,
            onDismiss = onDismissUpdateDialog
        )
    }

    // Provider edit / add dialogs
    when (editorState) {
        ProviderEditorState.None -> Unit
        is ProviderEditorState.BuiltInMcp -> {
            val currentConfig = configs[editorState.provider] ?: ProviderConfig(editorState.provider)
            val currentTest = testStates[editorState.provider.sourceId] ?: ProviderTestState.NotTested
            BuiltInProviderEditDialog(
                config = currentConfig,
                testState = currentTest,
                onDismiss = onCloseEditor,
                onSave = onSaveBuiltIn,
                onTest = { draft -> onTestBuiltIn(editorState.provider, draft) },
                onOpenPortal = { onOpenUrl(editorState.provider.keyPortalUrl) }
            )
        }
        ProviderEditorState.AddPicker -> {
            AddCustomEngineDialog(
                testState = testStates["cmcp:new"] ?: ProviderTestState.NotTested,
                onDismiss = onCloseEditor,
                onSaveWeb = { name, url -> onSaveCustomWeb(null, name, url) },
                onSaveMcp = { name, endpoint, key, tool -> onSaveCustomMcp(null, name, endpoint, key, tool, true) },
                onTestMcp = { endpoint, key -> onTestCustomMcp("cmcp:new", endpoint, key) }
            )
        }
        is ProviderEditorState.CustomWeb -> {
            val engine = editorState.engine
            CustomWebEditDialog(
                engine = engine,
                onDismiss = onCloseEditor,
                onSave = { name, url -> onSaveCustomWeb(engine?.id, name, url) },
                onDelete = engine?.let { e -> { onDeleteCustomWeb(e.id) } }
            )
        }
        is ProviderEditorState.CustomMcp -> {
            val engine = editorState.engine
            val testKey = if (engine != null) "cmcp:${engine.id}" else "cmcp:new"
            CustomMcpEditDialog(
                engine = engine,
                testState = testStates[testKey] ?: ProviderTestState.NotTested,
                onDismiss = onCloseEditor,
                onSave = { name, endpoint, key, tool, enabled ->
                    onSaveCustomMcp(engine?.id, name, endpoint, key, tool, enabled)
                },
                onDelete = engine?.let { e -> { onDeleteCustomMcp(e.id) } },
                onTest = { endpoint, key -> onTestCustomMcp(testKey, endpoint, key) }
            )
        }
    }
}

@Composable
private fun SettingsMainContent(
    appVersion: String,
    language: AppLanguage,
    themePreset: AppThemePreset,
    uiStyle: UiStylePreset,
    onOpenEngines: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenUiStyle: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val s = LocalAppStrings.current
    val languageLabel = when (language) {
        AppLanguage.SYSTEM -> s.langSystem
        AppLanguage.ZH -> s.langZh
        AppLanguage.EN -> s.langEn
    }
    val themeLabel = when (themePreset) {
        AppThemePreset.MINIMAL -> s.themeMinimal
        AppThemePreset.CUSTOM -> s.themeCustom
    }
    val uiLabel = when (uiStyle) {
        UiStylePreset.NATIVE -> s.uiNative
        UiStylePreset.LIQUID_GLASS -> s.uiLiquidGlass
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Group 1: Search Engines
        SettingsGroupCard {
            SettingsItemRow(
                icon = Icons.Rounded.Search,
                title = s.searchEngines,
                value = null,
                onClick = onOpenEngines
            )
        }

        // Group 2: Appearance & Language
        SettingsGroupCard {
            SettingsItemRow(
                icon = Icons.Rounded.Palette,
                title = s.theme,
                value = themeLabel,
                onClick = onOpenTheme
            )
            SettingsRowDivider()
            SettingsItemRow(
                icon = Icons.Rounded.Widgets,
                title = s.uiStyle,
                value = uiLabel,
                onClick = onOpenUiStyle
            )
            SettingsRowDivider()
            SettingsItemRow(
                icon = Icons.Rounded.Language,
                title = s.language,
                value = languageLabel,
                onClick = onOpenLanguage
            )
        }

        // Group 3: About
        SettingsGroupCard {
            SettingsItemRow(
                icon = Icons.Rounded.Info,
                title = s.about,
                value = "v$appVersion",
                onClick = onOpenAbout
            )
        }
    }
}

@Composable
private fun SearchEnginesContent(
    configs: Map<SearchProvider, ProviderConfig>,
    customMcpEngines: List<CustomMcpEngine>,
    customWebEngines: List<CustomWebEngine>,
    onOpenEditor: (ProviderEditorState) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsGroupCard {
            SearchProvider.entries.forEachIndexed { index, provider ->
                val cfg = configs[provider] ?: ProviderConfig(provider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenEditor(ProviderEditorState.BuiltInMcp(provider)) }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .alpha(if (cfg.enabled) 1f else 0.42f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProviderAvatar(provider = provider, size = 34.dp)
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = provider.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (index < SearchProvider.entries.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }

        if (customMcpEngines.isNotEmpty() || customWebEngines.isNotEmpty()) {
            SettingsGroupCard {
                val totalCustom = customMcpEngines.size + customWebEngines.size
                var rowIdx = 0

                customMcpEngines.forEach { engine ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEditor(ProviderEditorState.CustomMcp(engine)) }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .alpha(if (engine.enabled) 1f else 0.42f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CustomMcpAvatar(size = 34.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = engine.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    rowIdx++
                    if (rowIdx < totalCustom) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }

                customWebEngines.forEach { engine ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEditor(ProviderEditorState.CustomWeb(engine)) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CustomWebAvatar(size = 34.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = engine.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    rowIdx++
                    if (rowIdx < totalCustom) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutContent(
    appVersion: String,
    updateState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onOpenRepo: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))

        AllMcpAvatar(size = 44.dp)

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "LiteSearch",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(28.dp))

        SettingsGroupCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = s.version,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "v$appVersion",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCheckUpdate)
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.checkUpdate,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                when (updateState) {
                    UpdateUiState.Checking -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    UpdateUiState.UpToDate -> {
                        Text(
                            text = s.upToDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is UpdateUiState.Available -> {
                        Text(
                            text = "v${updateState.release.versionName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is UpdateUiState.TestingMirrors -> {
                        Text(
                            text = s.testingMirrors,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is UpdateUiState.Downloading -> {
                        val pct = if (updateState.totalBytes > 0L) {
                            ((updateState.downloadedBytes * 100L) / updateState.totalBytes).coerceIn(0L, 100L)
                        } else null
                        Text(
                            text = if (pct != null) "$pct%" else s.downloading,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is UpdateUiState.ReadyToInstall -> {
                        Text(
                            text = s.installNow,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is UpdateUiState.Error -> {
                        Text(
                            text = s.updateFailed,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    UpdateUiState.Idle -> {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenRepo)
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.repository,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = PROJECT_REPO_DISPLAY,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun UpdateDialog(
    updateState: UpdateUiState,
    onDownload: (ReleaseInfo) -> Unit,
    onInstall: (File) -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val title = when (updateState) {
        is UpdateUiState.Available -> "${s.newVersionFound} v${updateState.release.versionName}"
        is UpdateUiState.TestingMirrors -> "v${updateState.release.versionName}"
        is UpdateUiState.Downloading -> "v${updateState.release.versionName}"
        is UpdateUiState.ReadyToInstall -> "v${updateState.release.versionName}"
        is UpdateUiState.Error -> s.updateFailed
        else -> s.checkUpdate
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (updateState) {
                    is UpdateUiState.Available -> {
                        if (updateState.release.releaseNotes.isNotBlank()) {
                            Text(
                                text = updateState.release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        }
                    }
                    is UpdateUiState.TestingMirrors -> {
                        Text(
                            text = s.testingMirrors,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateUiState.Downloading -> {
                        val hasTotal = updateState.totalBytes > 0L
                        val fraction = if (hasTotal) {
                            (updateState.downloadedBytes.toFloat() / updateState.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else null
                        val statusText = buildString {
                            append(updateState.sourceName)
                            if (updateState.latencyMs != null) append(" · ${updateState.latencyMs}ms")
                            if (fraction != null) append(" · ${(fraction * 100).toInt()}%")
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (fraction != null) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                    is UpdateUiState.ReadyToInstall -> {
                        Text(
                            text = updateState.sourceName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is UpdateUiState.Error -> {
                        Text(
                            text = updateState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    else -> Unit
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
        confirmButton = {
            when (updateState) {
                is UpdateUiState.Available -> {
                    TextButton(onClick = { onDownload(updateState.release) }) {
                        Text(s.downloadAndUpdate, fontWeight = FontWeight.SemiBold)
                    }
                }
                is UpdateUiState.ReadyToInstall -> {
                    TextButton(onClick = { onInstall(updateState.apkFile) }) {
                        Text(s.installNow, fontWeight = FontWeight.SemiBold)
                    }
                }
                is UpdateUiState.Error -> {
                    TextButton(onClick = onRetryCheck) {
                        Text(s.checkUpdate, fontWeight = FontWeight.SemiBold)
                    }
                }
                else -> Unit
            }
        }
    )
}

@Composable
private fun SettingsGroupCard(
    content: @Composable () -> Unit
) {
    AdaptiveSurface(
        shape = RoundedCornerShape(18.dp),
        blurRadius = 12.dp,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsItemRow(
    icon: ImageVector,
    title: String,
    value: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 50.dp, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { idx, (value, label) ->
                    val isSelected = value == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (idx < options.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun BuiltInProviderEditDialog(
    config: ProviderConfig,
    testState: ProviderTestState,
    onDismiss: () -> Unit,
    onSave: (ProviderConfig) -> Unit,
    onTest: (ProviderConfig) -> Unit,
    onOpenPortal: () -> Unit
) {
    val s = LocalAppStrings.current
    var enabled by remember(config) { mutableStateOf(config.enabled) }
    var apiKey by remember(config) { mutableStateOf(config.apiKey) }
    var endpointUrl by remember(config) { mutableStateOf(config.endpointUrl) }
    var showKey by remember { mutableStateOf(false) }

    val draft = ProviderConfig(
        provider = config.provider,
        enabled = enabled,
        endpointUrl = endpointUrl,
        apiKey = apiKey
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProviderAvatar(provider = config.provider, size = 28.dp)
                    Text(
                        text = config.provider.displayName,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(s.apiKeyLabel) },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it },
                    label = { Text(s.endpointLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onOpenPortal) {
                        Text(s.getKey, fontSize = 12.sp)
                    }
                    if (endpointUrl.trim() != config.provider.defaultUrl) {
                        TextButton(onClick = { endpointUrl = config.provider.defaultUrl }) {
                            Text(s.reset, fontSize = 12.sp)
                        }
                    }
                }

                TestStateLine(testState)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onTest(draft) }) { Text(s.test) }
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) {
                Text(s.save, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun AddCustomEngineDialog(
    testState: ProviderTestState,
    onDismiss: () -> Unit,
    onSaveWeb: (String, String) -> Unit,
    onSaveMcp: (String, String, String, String) -> Unit,
    onTestMcp: (String, String) -> Unit
) {
    val s = LocalAppStrings.current
    var mode by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var webUrl by remember { mutableStateOf("") }
    var mcpEndpoint by remember { mutableStateOf("") }
    var mcpKey by remember { mutableStateOf("") }
    var mcpTool by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    val canSave = if (mode == 0) {
        name.isNotBlank() && webUrl.isNotBlank()
    } else {
        name.isNotBlank() && mcpEndpoint.isNotBlank()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModeToggleChip(
                    label = s.webTab,
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    modifier = Modifier.weight(1f)
                )
                ModeToggleChip(
                    label = s.mcpTab,
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    modifier = Modifier.weight(1f)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.nameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode == 0) {
                    OutlinedTextField(
                        value = webUrl,
                        onValueChange = { webUrl = it },
                        label = { Text(s.urlLabel) },
                        placeholder = { Text("https://...?q=%s") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = mcpEndpoint,
                        onValueChange = { mcpEndpoint = it },
                        label = { Text(s.endpointLabel) },
                        placeholder = { Text("https://.../mcp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mcpKey,
                        onValueChange = { mcpKey = it },
                        label = { Text(s.apiKeyLabel) },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mcpTool,
                        onValueChange = { mcpTool = it },
                        label = { Text(s.toolLabel) },
                        placeholder = { Text(s.autoPlaceholder) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TestStateLine(testState)
                }
            }
        },
        dismissButton = {
            Row {
                if (mode == 1 && mcpEndpoint.isNotBlank()) {
                    TextButton(onClick = { onTestMcp(mcpEndpoint, mcpKey) }) { Text(s.test) }
                }
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    if (mode == 0) {
                        onSaveWeb(name, webUrl)
                    } else {
                        onSaveMcp(name, mcpEndpoint, mcpKey, mcpTool)
                    }
                }
            ) {
                Text(s.add, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun CustomWebEditDialog(
    engine: CustomWebEngine?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (() -> Unit)?
) {
    val s = LocalAppStrings.current
    var name by remember(engine) { mutableStateOf(engine?.name.orEmpty()) }
    var url by remember(engine) { mutableStateOf(engine?.urlTemplate.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CustomWebAvatar(size = 28.dp)
                Text(
                    text = engine?.name ?: s.webTab,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.nameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(s.urlLabel) },
                    placeholder = { Text("https://...?q=%s") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(s.delete, color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && url.isNotBlank(),
                onClick = { onSave(name, url) }
            ) {
                Text(s.save, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun CustomMcpEditDialog(
    engine: CustomMcpEngine?,
    testState: ProviderTestState,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Boolean) -> Unit,
    onDelete: (() -> Unit)?,
    onTest: (String, String) -> Unit
) {
    val s = LocalAppStrings.current
    var enabled by remember(engine) { mutableStateOf(engine?.enabled ?: true) }
    var name by remember(engine) { mutableStateOf(engine?.name.orEmpty()) }
    var endpoint by remember(engine) { mutableStateOf(engine?.endpointUrl.orEmpty()) }
    var apiKey by remember(engine) { mutableStateOf(engine?.apiKey.orEmpty()) }
    var toolName by remember(engine) { mutableStateOf(engine?.toolName.orEmpty()) }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CustomMcpAvatar(size = 28.dp)
                    Text(
                        text = engine?.name ?: s.mcpTab,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.nameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text(s.endpointLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(s.apiKeyLabel) },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = toolName,
                    onValueChange = { toolName = it },
                    label = { Text(s.toolLabel) },
                    placeholder = { Text(s.autoPlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TestStateLine(testState)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(s.delete, color = MaterialTheme.colorScheme.error)
                    }
                }
                if (endpoint.isNotBlank()) {
                    TextButton(onClick = { onTest(endpoint, apiKey) }) { Text(s.test) }
                }
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && endpoint.isNotBlank(),
                onClick = { onSave(name, endpoint, apiKey, toolName, enabled) }
            ) {
                Text(s.save, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun ModeToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TestStateLine(testState: ProviderTestState) {
    when (testState) {
        is ProviderTestState.Testing -> {
            Text(
                text = "…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        is ProviderTestState.Connected -> {
            Text(
                text = "OK · ${testState.latencyMs}ms",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF15803D)
            )
        }
        is ProviderTestState.NeedsKey -> {
            Text(
                text = "Key",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFC2410C)
            )
        }
        is ProviderTestState.Failed -> {
            Text(
                text = testState.message,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        ProviderTestState.NotTested -> Unit
    }
}
