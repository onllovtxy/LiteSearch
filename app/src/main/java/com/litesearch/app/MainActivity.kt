package com.litesearch.app

import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.litesearch.app.data.LocalAppStrings
import com.litesearch.app.data.resolveAppStrings
import com.litesearch.app.ui.SearchScreen
import com.litesearch.app.ui.SearchViewModel
import com.litesearch.app.ui.theme.LiteSearchTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SearchViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val appVersion = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "1.0.4" }

        setContent {
            val state by viewModel.uiState.collectAsState()
            val strings = resolveAppStrings(state.language)

            LiteSearchTheme(
                themePreset = state.themePreset,
                uiStyle = state.uiStyle
            ) {
                CompositionLocalProvider(LocalAppStrings provides strings) {
                    SearchScreen(
                        viewModel = viewModel,
                        appVersion = appVersion
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val incomingQuery = when (intent.action) {
            Intent.ACTION_WEB_SEARCH -> intent.getStringExtra(SearchManager.QUERY)
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            else -> null
        }?.trim()

        if (!incomingQuery.isNullOrEmpty()) {
            viewModel.submitSearch(incomingQuery)
        }
    }
}
