package com.litesearch.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litesearch.app.data.AppStrings
import com.litesearch.app.data.AppUpdater
import com.litesearch.app.data.CustomMcpEngine
import com.litesearch.app.data.CustomWebEngine
import com.litesearch.app.data.LocalAppStrings
import com.litesearch.app.data.MergedSearchResult
import com.litesearch.app.data.ProviderRunState
import com.litesearch.app.data.SearchProvider
import com.litesearch.app.data.SearchTarget
import com.litesearch.app.data.WebSearchEngine
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    appVersion: String
) {
    val state by viewModel.uiState.collectAsState()
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val openExternal: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    val openInApp: (String) -> Unit = { url ->
        focusManager.clearFocus()
        keyboard?.hide()
        viewModel.openInAppUrl(url)
    }

    val copyUrl: (String) -> Unit = { url ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("URL", url))
        scope.launch { snackbarHostState.showSnackbar(s.copied) }
    }

    val browserUrl = state.activeBrowserUrl
    if (browserUrl != null) {
        key(browserUrl) {
            InAppBrowserScreen(
                url = browserUrl,
                onClose = viewModel::closeInAppBrowser,
                onOpenExternal = openExternal
            )
        }
        return
    }

    val installApk: (java.io.File) -> Unit = { file ->
        runCatching {
            context.startActivity(AppUpdater.buildInstallIntent(context, file))
        }
    }

    if (state.settingsRoute != SettingsRoute.NONE) {
        SettingsScreen(
            route = state.settingsRoute,
            appVersion = appVersion,
            language = state.language,
            themePreset = state.themePreset,
            customTheme = state.customTheme,
            uiStyle = state.uiStyle,
            updateState = state.updateState,
            showUpdateDialog = state.showUpdateDialog,
            configs = state.providerConfigs,
            customMcpEngines = state.customMcpEngines,
            customWebEngines = state.customWebEngines,
            testStates = state.testStates,
            editorState = state.editorState,
            onNavigate = viewModel::openSettings,
            onBack = viewModel::navigateSettingsBack,
            onSelectLanguage = viewModel::setLanguage,
            onSelectThemePreset = viewModel::setThemePreset,
            onUpdateCustomTheme = viewModel::updateCustomTheme,
            onSelectUiStyle = viewModel::setUiStyle,
            onCheckUpdate = { viewModel.checkForUpdates(appVersion) },
            onStartDownloadUpdate = { release -> viewModel.startUpdateDownload(release, installApk) },
            onInstallApk = installApk,
            onDismissUpdateDialog = viewModel::dismissUpdateDialog,
            onOpenEditor = viewModel::openEditor,
            onCloseEditor = viewModel::closeEditor,
            onSaveBuiltIn = viewModel::saveBuiltInProviderConfig,
            onTestBuiltIn = viewModel::testBuiltInProvider,
            onSaveCustomWeb = viewModel::saveCustomWebEngine,
            onDeleteCustomWeb = viewModel::deleteCustomWebEngine,
            onSaveCustomMcp = viewModel::saveCustomMcpEngine,
            onDeleteCustomMcp = viewModel::deleteCustomMcpEngine,
            onTestCustomMcp = viewModel::testCustomMcp,
            onOpenUrl = viewModel::openInAppUrl
        )
        return
    }

    if (state.submittedQuery.isNotEmpty()) {
        BackHandler {
            focusManager.clearFocus()
            keyboard?.hide()
            viewModel.clearToHome()
        }
    }

    AppBackdropContainer(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            if (state.submittedQuery.isEmpty()) {
                HomeSearchLayout(
                    state = state,
                    onQueryChange = viewModel::updateQueryInput,
                    onSubmit = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        viewModel.submitSearch()
                    },
                    onSelectTarget = viewModel::selectTarget,
                    onHistoryClick = { q ->
                        focusManager.clearFocus()
                        keyboard?.hide()
                        viewModel.submitSearch(q)
                    },
                    onRemoveHistory = viewModel::removeHistoryItem,
                    onOpenSettings = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        viewModel.openSettings(SettingsRoute.MAIN)
                    }
                )
            } else {
                ResultsSearchLayout(
                    state = state,
                    onBackHome = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        viewModel.clearToHome()
                    },
                    onQueryChange = viewModel::updateQueryInput,
                    onSubmit = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        viewModel.submitSearch()
                    },
                    onSelectTarget = viewModel::selectTarget,
                    onHistoryClick = { q ->
                        focusManager.clearFocus()
                        keyboard?.hide()
                        viewModel.submitSearch(q)
                    },
                    onRemoveHistory = viewModel::removeHistoryItem,
                    onRetry = viewModel::retryCurrentTarget,
                    onConfigureTarget = { target ->
                        when (target) {
                            is SearchTarget.BuiltInMcp -> viewModel.openEditor(ProviderEditorState.BuiltInMcp(target.provider))
                            is SearchTarget.CustomMcp -> {
                                val engine = state.customMcpEngines.firstOrNull { it.id == target.id }
                                viewModel.openEditor(ProviderEditorState.CustomMcp(engine))
                            }
                            else -> viewModel.openSettings(SettingsRoute.ENGINES)
                        }
                    },
                    onOpenSettings = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        viewModel.openSettings(SettingsRoute.MAIN)
                    },
                    onOpenUrl = openInApp,
                    onCopyUrl = copyUrl
                )
            }
        }
    }
    }
}

@Composable
private fun HomeSearchLayout(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onSelectTarget: (SearchTarget) -> Unit,
    onHistoryClick: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    var isSearchFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    val filteredHistory = remember(state.history, state.queryInput) {
        val q = state.queryInput.trim()
        if (q.isEmpty()) state.history else state.history.filter { it.contains(q, ignoreCase = true) }
    }
    val showHistoryDropdown = isSearchFocused && filteredHistory.isNotEmpty()

    if (isSearchFocused) {
        BackHandler {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    // Move search bar up smoothly when focused with history so the single-row dropdown fits cleanly above keyboard
    val topWeight by animateFloatAsState(
        targetValue = if (showHistoryDropdown) 0.28f else if (isSearchFocused) 1.2f else 2.2f,
        label = "homeTopWeight"
    )
    val bottomWeight by animateFloatAsState(
        targetValue = if (showHistoryDropdown) 0.35f else 0.75f,
        label = "homeBottomWeight"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (isSearchFocused) {
                    focusManager.clearFocus()
                    keyboard?.hide()
                }
            }
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.End
        ) {
            LiquidCircleButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
                )
            }
        }

        Spacer(modifier = Modifier.weight(topWeight))

        AnimatedVisibility(
            visible = !showHistoryDropdown,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "LiteSearch",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(22.dp))
            }
        }

        val s = LocalAppStrings.current
        SearchInputBar(
            value = state.queryInput,
            selectedTarget = state.selectedTarget,
            placeholder = if (state.selectedTarget == SearchTarget.AllMcp) s.searchPlaceholder else localizedTargetLabel(state, state.selectedTarget, s),
            customMcpEngines = state.customMcpEngines,
            customWebEngines = state.customWebEngines,
            onValueChange = onQueryChange,
            onSubmit = onSubmit,
            onSelectTarget = onSelectTarget,
            onFocusChanged = { isSearchFocused = it },
            compact = false
        )

        AnimatedVisibility(
            visible = showHistoryDropdown,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            HistoryDropdownList(
                items = filteredHistory,
                onSelect = onHistoryClick,
                onRemove = onRemoveHistory,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(modifier = Modifier.weight(bottomWeight))
    }
}

@Composable
private fun ResultsSearchLayout(
    state: SearchUiState,
    onBackHome: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onSelectTarget: (SearchTarget) -> Unit,
    onHistoryClick: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onRetry: () -> Unit,
    onConfigureTarget: (SearchTarget) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit
) {
    var isSearchFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    val filteredHistory = remember(state.history, state.queryInput) {
        val q = state.queryInput.trim()
        if (q.isEmpty()) state.history else state.history.filter { it.contains(q, ignoreCase = true) }
    }
    val showHistoryDropdown = isSearchFocused && filteredHistory.isNotEmpty()

    if (isSearchFocused) {
        BackHandler {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackHome,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(2.dp))

            val s = LocalAppStrings.current
            SearchInputBar(
                modifier = Modifier.weight(1f),
                value = state.queryInput,
                selectedTarget = state.selectedTarget,
                placeholder = if (state.selectedTarget == SearchTarget.AllMcp) s.searchPlaceholder else localizedTargetLabel(state, state.selectedTarget, s),
                customMcpEngines = state.customMcpEngines,
                customWebEngines = state.customWebEngines,
                onValueChange = onQueryChange,
                onSubmit = onSubmit,
                onSelectTarget = onSelectTarget,
                onFocusChanged = { isSearchFocused = it },
                compact = true
            )

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = state.isSearching,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
        }

        val visibleResults = state.visibleResults
        val singleTargetState = if (state.selectedTarget != SearchTarget.AllMcp && !state.selectedTarget.isWebTarget) {
            state.sourceStates[state.selectedTarget.key]
        } else {
            null
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 6.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (singleTargetState is ProviderRunState.Error) {
                    item(key = "single_error_${state.selectedTarget.key}") {
                        TargetErrorCard(
                            target = state.selectedTarget,
                            label = state.targetLabel(state.selectedTarget),
                            message = singleTargetState.message,
                            needsKey = singleTargetState.needsKey,
                            onRetry = onRetry,
                            onConfigure = { onConfigureTarget(state.selectedTarget) }
                        )
                    }
                }

                items(
                    items = visibleResults,
                    key = { "${state.selectedTarget.key}_${it.canonicalUrl}" }
                ) { item ->
                    ResultCard(
                        item = item,
                        showSourceTags = state.selectedTarget == SearchTarget.AllMcp,
                        onClick = { onOpenUrl(item.url) },
                        onLongClick = { onCopyUrl(item.url) }
                    )
                }

                if (visibleResults.isEmpty()) {
                    if (state.isSearching) {
                        item(key = "loading_center") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 72.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else if (singleTargetState !is ProviderRunState.Error) {
                        item(key = "empty_center") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 72.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = LocalAppStrings.current.noResults,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.navigationBarsPadding()) }
            }

            if (showHistoryDropdown) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.82f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            focusManager.clearFocus()
                            keyboard?.hide()
                        }
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    HistoryDropdownList(
                        items = filteredHistory,
                        onSelect = onHistoryClick,
                        onRemove = onRemoveHistory
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryDropdownList(
    items: List<String>,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptiveSurface(
        shape = RoundedCornerShape(18.dp),
        blurRadius = 14.dp,
        refractionHeight = 10.dp,
        refractionAmount = 20.dp,
        nativeElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            items.forEachIndexed { index, query ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(query) }
                        .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = query,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onRemove(query) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                if (index < items.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 43.dp, end = 14.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchInputBar(
    value: String,
    selectedTarget: SearchTarget,
    placeholder: String,
    customMcpEngines: List<CustomMcpEngine>,
    customWebEngines: List<CustomWebEngine>,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onSelectTarget: (SearchTarget) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    var showEngineMenu by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    AdaptiveSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        blurRadius = 10.dp,
        refractionHeight = 12.dp,
        refractionAmount = 24.dp,
        chromaticAberration = true,
        nativeBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (compact) 8.dp else 10.dp,
                    end = 8.dp,
                    top = if (compact) 5.dp else 7.dp,
                    bottom = if (compact) 5.dp else 7.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = {
                                if (value.isNotBlank()) onSubmit()
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showEngineMenu = true
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    TargetAvatar(
                        target = selectedTarget,
                        size = 24.dp
                    )
                }

                EnginePickerMenu(
                    expanded = showEngineMenu,
                    selectedTarget = selectedTarget,
                    customMcpEngines = customMcpEngines,
                    customWebEngines = customWebEngines,
                    onDismiss = { showEngineMenu = false },
                    onSelect = { chosen ->
                        showEngineMenu = false
                        onSelectTarget(chosen)
                    }
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                )
            }

            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            if (!compact) {
                Spacer(modifier = Modifier.width(2.dp))
                LiquidCircleButton(
                    onClick = onSubmit,
                    tint = if (value.isNotBlank()) MaterialTheme.colorScheme.primary else Color.Unspecified,
                    nativeColor = if (value.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (value.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EnginePickerMenu(
    expanded: Boolean,
    selectedTarget: SearchTarget,
    customMcpEngines: List<CustomMcpEngine>,
    customWebEngines: List<CustomWebEngine>,
    onDismiss: () -> Unit,
    onSelect: (SearchTarget) -> Unit
) {
    val s = LocalAppStrings.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        EngineMenuRow(
            target = SearchTarget.AllMcp,
            label = s.aggregate,
            selected = selectedTarget == SearchTarget.AllMcp,
            onClick = { onSelect(SearchTarget.AllMcp) }
        )
        SearchProvider.entries.forEach { provider ->
            val t = SearchTarget.BuiltInMcp(provider)
            EngineMenuRow(
                target = t,
                label = provider.shortName,
                selected = selectedTarget == t,
                onClick = { onSelect(t) }
            )
        }
        customMcpEngines.forEach { engine ->
            val t = SearchTarget.CustomMcp(engine.id)
            EngineMenuRow(
                target = t,
                label = engine.name,
                selected = selectedTarget == t,
                onClick = { onSelect(t) }
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )

        WebSearchEngine.entries.forEach { engine ->
            val t = SearchTarget.BuiltInWeb(engine)
            val engineLabel = when (engine) {
                WebSearchEngine.BAIDU -> s.baidu
                WebSearchEngine.GOOGLE -> s.google
                WebSearchEngine.BING -> s.bing
            }
            EngineMenuRow(
                target = t,
                label = engineLabel,
                selected = selectedTarget == t,
                onClick = { onSelect(t) }
            )
        }
        customWebEngines.forEach { engine ->
            val t = SearchTarget.CustomWeb(engine.id)
            EngineMenuRow(
                target = t,
                label = engine.name,
                selected = selectedTarget == t,
                onClick = { onSelect(t) }
            )
        }
    }
}

private fun localizedTargetLabel(state: SearchUiState, target: SearchTarget, s: AppStrings): String = when (target) {
    SearchTarget.AllMcp -> s.aggregate
    is SearchTarget.BuiltInMcp -> target.provider.shortName
    is SearchTarget.CustomMcp -> state.customMcpEngines.firstOrNull { it.id == target.id }?.name ?: s.mcpTab
    is SearchTarget.BuiltInWeb -> when (target.engine) {
        WebSearchEngine.BAIDU -> s.baidu
        WebSearchEngine.GOOGLE -> s.google
        WebSearchEngine.BING -> s.bing
    }
    is SearchTarget.CustomWeb -> state.customWebEngines.firstOrNull { it.id == target.id }?.name ?: s.webTab
}

@Composable
private fun EngineMenuRow(
    target: SearchTarget,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        leadingIcon = {
            TargetAvatar(target = target, size = 22.dp)
        },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            null
        },
        onClick = onClick
    )
}

@Composable
private fun ResultCard(
    item: MergedSearchResult,
    showSourceTags: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    AdaptiveSurface(
        shape = RoundedCornerShape(16.dp),
        blurRadius = 10.dp,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 13.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.host,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (showSourceTags) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        item.sources.forEach { source ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(sourceBadgeBg(source))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = source.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = sourceBadgeAccent(source)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (item.snippet.isNotBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = item.snippet,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TargetErrorCard(
    target: SearchTarget,
    label: String,
    message: String,
    needsKey: Boolean,
    onRetry: () -> Unit,
    onConfigure: () -> Unit
) {
    AdaptiveSurface(
        shape = RoundedCornerShape(16.dp),
        blurRadius = 10.dp,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TargetAvatar(target = target, size = 30.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "$label · $message",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (needsKey) {
                TextButton(onClick = onConfigure) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Key")
                }
            } else {
                IconButton(onClick = onRetry) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
