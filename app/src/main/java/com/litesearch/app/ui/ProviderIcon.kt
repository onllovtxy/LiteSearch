package com.litesearch.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litesearch.app.data.SearchProvider
import com.litesearch.app.data.SearchScope
import com.litesearch.app.data.WebSearchEngine

@Composable
fun providerAccentColor(provider: SearchProvider): Color {
    val dark = isSystemInDarkTheme()
    return when {
        provider == SearchProvider.ANYSEARCH && dark -> Color(0xFFE5E7EB)
        provider == SearchProvider.KEENABLE && dark -> Color(0xFF818CF8)
        provider == SearchProvider.EXA && dark -> Color(0xFF60A5FA)
        provider == SearchProvider.FIRECRAWL && dark -> Color(0xFFFB923C)
        else -> Color(provider.accentColorHex)
    }
}

@Composable
fun providerBadgeBg(provider: SearchProvider): Color {
    val dark = isSystemInDarkTheme()
    return Color(if (dark) provider.badgeBgDarkHex else provider.badgeBgLightHex)
}

@Composable
fun webEngineAccentColor(engine: WebSearchEngine): Color {
    val dark = isSystemInDarkTheme()
    return when {
        engine == WebSearchEngine.BAIDU && dark -> Color(0xFF6E7BF2)
        engine == WebSearchEngine.GOOGLE && dark -> Color(0xFF60A5FA)
        engine == WebSearchEngine.BING && dark -> Color(0xFF2DD4BF)
        else -> Color(engine.accentColorHex)
    }
}

@Composable
fun webEngineBadgeBg(engine: WebSearchEngine): Color {
    val dark = isSystemInDarkTheme()
    return Color(if (dark) engine.badgeBgDarkHex else engine.badgeBgLightHex)
}

@Composable
fun ScopeAvatar(
    scope: SearchScope,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val mcpProvider = scope.toProviderOrNull()
    val webEngine = scope.toWebEngineOrNull()
    when {
        mcpProvider != null -> ProviderAvatar(provider = mcpProvider, size = size, modifier = modifier)
        webEngine != null -> WebEngineAvatar(engine = webEngine, size = size, modifier = modifier)
        else -> {
            Box(
                modifier = modifier.size(size),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(size * 0.84f)
                )
            }
        }
    }
}

@Composable
fun WebEngineAvatar(
    engine: WebSearchEngine,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val accent = webEngineAccentColor(engine)
    val bg = webEngineBadgeBg(engine)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = engine.shortBadge,
            color = accent,
            fontSize = (size.value * 0.46f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ProviderAvatar(
    provider: SearchProvider,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val accent = providerAccentColor(provider)
    val bg = providerBadgeBg(provider)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        when (provider) {
            SearchProvider.EXA -> {
                Canvas(modifier = Modifier.size(size * 0.46f)) {
                    val w = this.size.width
                    val h = this.size.height
                    val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val path = Path().apply {
                        moveTo(w * 0.14f, h * 0.12f)
                        lineTo(w * 0.86f, h * 0.12f)
                        lineTo(w * 0.14f, h * 0.88f)
                        lineTo(w * 0.86f, h * 0.88f)
                        moveTo(w * 0.14f, h * 0.12f)
                        lineTo(w * 0.14f, h * 0.88f)
                        moveTo(w * 0.14f, h * 0.12f)
                        lineTo(w * 0.86f, h * 0.88f)
                    }
                    drawPath(path, color = accent, style = stroke)
                }
            }
            SearchProvider.FIRECRAWL -> {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = provider.displayName,
                    tint = accent,
                    modifier = Modifier.size(size * 0.56f)
                )
            }
            SearchProvider.ANYSEARCH -> {
                Canvas(modifier = Modifier.size(size * 0.46f)) {
                    val w = this.size.width
                    val h = this.size.height
                    val t = w * 0.24f
                    drawRect(color = accent, topLeft = Offset(0f, 0f), size = Size(w * 0.82f, t))
                    drawRect(color = accent, topLeft = Offset(0f, 0f), size = Size(t, h * 0.82f))
                    drawRect(color = accent, topLeft = Offset(0f, h * 0.72f), size = Size(w * 0.55f, t))
                    drawRect(color = accent, topLeft = Offset(w * 0.68f, h * 0.68f), size = Size(t, t))
                }
            }
            SearchProvider.KEENABLE -> {
                Text(
                    text = "K",
                    color = accent,
                    fontSize = (size.value * 0.42f).sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
