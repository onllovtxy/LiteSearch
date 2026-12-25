package com.litesearch.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.litesearch.app.R
import com.litesearch.app.data.SearchProvider
import com.litesearch.app.data.SearchTarget
import com.litesearch.app.data.SourceBadge
import com.litesearch.app.data.WebSearchEngine

@Composable
fun providerAccentColor(provider: SearchProvider): Color {
    val dark = isSystemInDarkTheme()
    return when {
        provider == SearchProvider.ANYSEARCH && dark -> Color(0xFFE5E7EB)
        provider == SearchProvider.KEENABLE && dark -> Color(0xFF60A5FA)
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
fun sourceBadgeAccent(source: SourceBadge): Color {
    val p = source.builtInProvider
    if (p != null) return providerAccentColor(p)
    return if (isSystemInDarkTheme()) Color(0xFFA78BFA) else Color(0xFF6D28D9)
}

@Composable
fun sourceBadgeBg(source: SourceBadge): Color {
    val p = source.builtInProvider
    if (p != null) return providerBadgeBg(p)
    return if (isSystemInDarkTheme()) Color(0xFF282042) else Color(0xFFF3EEFF)
}

@Composable
fun TargetAvatar(
    target: SearchTarget,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    when (target) {
        SearchTarget.AllMcp -> AllMcpAvatar(size = size, modifier = modifier)
        is SearchTarget.BuiltInMcp -> ProviderAvatar(provider = target.provider, size = size, modifier = modifier)
        is SearchTarget.CustomMcp -> CustomMcpAvatar(size = size, modifier = modifier)
        is SearchTarget.BuiltInWeb -> WebEngineAvatar(engine = target.engine, size = size, modifier = modifier)
        is SearchTarget.CustomWeb -> CustomWebAvatar(size = size, modifier = modifier)
    }
}

@Composable
fun AllMcpAvatar(
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val dot3 = if (dark) Color(0xFFE5E7EB) else Color(0xFF18181B)
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.68f)) {
            val r = this.size.minDimension * 0.21f
            val c1 = this.size.minDimension * 0.26f
            val c2 = this.size.minDimension * 0.74f
            drawCircle(color = Color(0xFF2563EB), radius = r, center = Offset(c1, c1))
            drawCircle(color = Color(0xFFEA580C), radius = r, center = Offset(c2, c1))
            drawCircle(color = dot3, radius = r, center = Offset(c1, c2))
            drawCircle(color = Color(0xFF0066FF), radius = r, center = Offset(c2, c2))
        }
    }
}

@Composable
fun CustomMcpAvatar(
    size: Dp = 34.dp,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val bg = if (dark) Color(0xFF282042) else Color(0xFFF3EEFF)
    val fg = if (dark) Color(0xFFA78BFA) else Color(0xFF6D28D9)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Hub,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun CustomWebAvatar(
    size: Dp = 34.dp,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val bg = if (dark) Color(0xFF1B2D36) else Color(0xFFECF6FA)
    val fg = if (dark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Public,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun WebEngineAvatar(
    engine: WebSearchEngine,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val resId = when (engine) {
        WebSearchEngine.BAIDU -> R.drawable.ic_engine_baidu
        WebSearchEngine.GOOGLE -> R.drawable.ic_engine_google
        WebSearchEngine.BING -> R.drawable.ic_engine_bing
    }
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = engine.displayName,
            modifier = Modifier.size(size * 0.88f)
        )
    }
}

@Composable
fun ProviderAvatar(
    provider: SearchProvider,
    size: Dp = 34.dp,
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
                Canvas(modifier = Modifier.size(size * 0.48f)) {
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
                    modifier = Modifier.size(size * 0.58f)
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
                Image(
                    painter = painterResource(id = R.drawable.ic_engine_keenable),
                    contentDescription = provider.displayName,
                    modifier = Modifier.size(size * 0.68f)
                )
            }
        }
    }
}
