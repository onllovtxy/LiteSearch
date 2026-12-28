package com.litesearch.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.litesearch.app.data.AppLanguage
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
        val searchUrlForQuery: (String) -> String = { query ->
            when (val target = state.selectedTarget) {
                is SearchTarget.BuiltInWeb -> target.engine.buildSearchUrl(query)
                is SearchTarget.CustomWeb -> state.customWebEngines
                    .firstOrNull { it.id == target.id }
                    ?.buildSearchUrl(query)
                    ?: defaultBrowserSearchEngine(state.language).buildSearchUrl(query)
                else -> defaultBrowserSearchEngine(state.language).buildSearchUrl(query)
            }
        }
        InAppBrowserScreen(
            url = browserUrl,
            searchUrlForQuery = searchUrlForQuery,
            onClose = viewModel::closeInAppBrowser,
            onOpenExternal = openExternal
        )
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

@OptIn(ExperimentalLayoutApi::class)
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
    var isEngineMenuOpen by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current

    val filteredHistory = remember(state.history, state.queryInput) {
        val q = state.queryInput.trim()
        if (q.isEmpty()) state.history else state.history.filter { it.contains(q, ignoreCase = true) }
    }
    val showHistoryDropdown = isSearchFocused && filteredHistory.isNotEmpty()

    // Retain last non-empty list briefly during fade-out so the card doesn't flash empty
    var renderedHistory by remember { mutableStateOf(filteredHistory) }
    if (filteredHistory.isNotEmpty()) {
        renderedHistory = filteredHistory
    }

    // Track target IME height (updates only once on IME open and once on IME close — no per-frame recomposition)
    val imeTargetBottomPx = WindowInsets.imeAnimationTarget.getBottom(density)
    var lastKnownImeHeightPx by remember { mutableIntStateOf(0) }
    if (imeTargetBottomPx > 0) {
        lastKnownImeHeightPx = imeTargetBottomPx
    }

    // Clear focus on frame 0 when the user dismisses the keyboard (Back gesture or IME hide key)
    // so keyboard and search bar return home together in one fluid motion.
    var imeSeenWhileFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isSearchFocused, imeTargetBottomPx, isEngineMenuOpen) {
        if (!isSearchFocused) {
            imeSeenWhileFocused = false
        } else if (imeTargetBottomPx > 0) {
            imeSeenWhileFocused = true
        } else if (imeSeenWhileFocused && !isEngineMenuOpen) {
            focusManager.clearFocus()
        }
    }

    if (isSearchFocused) {
        BackHandler {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    // Driven solely inside Layout placement so 0 recompositions / 0 re-measures occur per animation frame
    val focusProgressAnim = remember { Animatable(0f) }
    LaunchedEffect(isSearchFocused) {
        focusProgressAnim.animateTo(
            targetValue = if (isSearchFocused) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 380f
            )
        )
    }

    val historyAlphaAnim = remember { Animatable(0f) }
    var keepHistoryComposed by remember { mutableStateOf(false) }
    LaunchedEffect(showHistoryDropdown) {
        if (showHistoryDropdown) {
            keepHistoryComposed = true
            historyAlphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 190,
                    delayMillis = 45,
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            historyAlphaAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 110,
                    easing = FastOutLinearInEasing
                )
            )
            keepHistoryComposed = false
        }
    }

    val s = LocalAppStrings.current
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val effectiveImePx = if (imeTargetBottomPx > 0) imeTargetBottomPx else lastKnownImeHeightPx

    Box(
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
            .padding(horizontal = 20.dp)
    ) {
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                Text(
                    text = "LiteSearch",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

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
                    onEngineMenuExpandedChange = { isEngineMenuOpen = it },
                    compact = false
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    if (keepHistoryComposed && renderedHistory.isNotEmpty()) {
                        HistoryDropdownList(
                            items = renderedHistory,
                            enabled = showHistoryDropdown,
                            onSelect = onHistoryClick,
                            onRemove = onRemoveHistory
                        )
                    }
                }
            }
        ) { measurables, constraints ->
            val maxW = constraints.maxWidth
            val maxH = constraints.maxHeight
            val usableH = (maxH - navBottomPx).coerceAtLeast(1)

            val topBarBottomPx = 56.dp.roundToPx()
            val titleGapPx = 22.dp.roundToPx()
            val historyGapPx = 10.dp.roundToPx()
            val titleDriftPx = 14.dp.roundToPx()
            val historySlidePx = 12.dp.roundToPx()
            val bottomMarginPx = 14.dp.roundToPx()

            val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val widthConstraints = constraints.copy(minWidth = maxW, maxWidth = maxW, minHeight = 0)

            val titlePlaceable = measurables[0].measure(looseConstraints)
            val searchBarPlaceable = measurables[1].measure(widthConstraints)

            val focusedY = topBarBottomPx + (usableH * 0.055f).roundToInt()
                .coerceIn(14.dp.roundToPx(), 48.dp.roundToPx())
            val restY = ((usableH - searchBarPlaceable.height) * 0.72f).roundToInt()
                .coerceAtLeast(topBarBottomPx + titlePlaceable.height + titleGapPx + 32.dp.roundToPx())

            val keyboardTopPx = (maxH - maxOf(effectiveImePx, navBottomPx))
                .coerceAtLeast(focusedY + searchBarPlaceable.height + 120.dp.roundToPx())
            val maxHistoryHeightPx = (keyboardTopPx - (focusedY + searchBarPlaceable.height + historyGapPx + bottomMarginPx))
                .coerceIn(96.dp.roundToPx(), 280.dp.roundToPx())
                .coerceAtMost((maxH - topBarBottomPx).coerceAtLeast(1))

            val historyPlaceable = measurables[2].measure(
                widthConstraints.copy(maxHeight = maxHistoryHeightPx)
            )

            layout(maxW, maxH) {
                val p = focusProgressAnim.value
                val hp = historyAlphaAnim.value
                val searchBarY = (restY + (focusedY - restY) * p).roundToInt()

                val titleAlpha = (1f - p * 2.1f).coerceIn(0f, 1f)
                if (titleAlpha > 0.001f) {
                    val titleX = (maxW - titlePlaceable.width) / 2
                    val titleY = searchBarY - titleGapPx - titlePlaceable.height - (titleDriftPx * p).roundToInt()
                    titlePlaceable.placeRelativeWithLayer(titleX, titleY) {
                        alpha = titleAlpha
                        val scale = 1f - 0.04f * p
                        scaleX = scale
                        scaleY = scale
                    }
                }

                searchBarPlaceable.placeRelative(0, searchBarY)

                if (hp > 0.001f && historyPlaceable.height > 0) {
                    val historyY = searchBarY + searchBarPlaceable.height + historyGapPx
                    historyPlaceable.placeRelativeWithLayer(0, historyY) {
                        alpha = hp
                        translationY = (1f - hp) * historySlidePx
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp)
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    var isEngineMenuOpen by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current

    val filteredHistory = remember(state.history, state.queryInput) {
        val q = state.queryInput.trim()
        if (q.isEmpty()) state.history else state.history.filter { it.contains(q, ignoreCase = true) }
    }
    val showHistoryDropdown = isSearchFocused && filteredHistory.isNotEmpty()

    val imeTargetBottomPx = WindowInsets.imeAnimationTarget.getBottom(density)
    var imeSeenWhileFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isSearchFocused, imeTargetBottomPx, isEngineMenuOpen) {
        if (!isSearchFocused) {
            imeSeenWhileFocused = false
        } else if (imeTargetBottomPx > 0) {
            imeSeenWhileFocused = true
        } else if (imeSeenWhileFocused && !isEngineMenuOpen) {
            focusManager.clearFocus()
        }
    }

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
                onEngineMenuExpandedChange = { isEngineMenuOpen = it },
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

            androidx.compose.animation.AnimatedVisibility(
                visible = showHistoryDropdown,
                enter = fadeIn(tween(180, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(130, easing = FastOutLinearInEasing)),
                modifier = Modifier.fillMaxSize()
            ) {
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
                        enabled = showHistoryDropdown,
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
    enabled: Boolean = true,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptiveSurface(
        shape = RoundedCornerShape(18.dp),
        blurRadius = 12.dp,
        refractionHeight = 6.dp,
        refractionAmount = 12.dp,
        depthEffect = false,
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
                        .clickable(enabled = enabled) { onSelect(query) }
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
                        enabled = enabled,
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
    onEngineMenuExpandedChange: (Boolean) -> Unit = {},
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    var showEngineMenu by remember { mutableStateOf(false) }
    val setEngineMenu: (Boolean) -> Unit = { open ->
        showEngineMenu = open
        onEngineMenuExpandedChange(open)
    }
    val haptic = LocalHapticFeedback.current

    AdaptiveSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        blurRadius = 10.dp,
        refractionHeight = 12.dp,
        refractionAmount = 24.dp,
        depthEffect = true,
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
                                setEngineMenu(true)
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
                    onDismiss = { setEngineMenu(false) },
                    onSelect = { chosen ->
                        setEngineMenu(false)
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

private fun defaultBrowserSearchEngine(language: AppLanguage): WebSearchEngine {
    val isZh = when (language) {
        AppLanguage.ZH -> true
        AppLanguage.EN -> false
        AppLanguage.SYSTEM -> java.util.Locale.getDefault().language
            .lowercase(java.util.Locale.ROOT)
            .startsWith("zh")
    }
    return if (isZh) WebSearchEngine.BAIDU else WebSearchEngine.GOOGLE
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
        refractionHeight = 6.dp,
        refractionAmount = 12.dp,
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
        refractionHeight = 6.dp,
        refractionAmount = 12.dp,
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
