package com.litesearch.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.litesearch.app.data.AppThemePreset
import com.litesearch.app.data.CustomThemeConfig
import com.litesearch.app.data.UiStylePreset
import com.litesearch.app.ui.theme.LocalAppVisualState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalLiquidBackdrop = compositionLocalOf<Backdrop?> { null }

@Composable
fun AppBackdropContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val visual = LocalAppVisualState.current
    val backdrop = rememberLayerBackdrop()

    Box(modifier = modifier.fillMaxSize()) {
        AppBackgroundCanvas(
            themePreset = visual.themePreset,
            customTheme = visual.customTheme,
            uiStyle = visual.uiStyle,
            isDarkCanvas = visual.isDarkCanvas,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (visual.uiStyle == UiStylePreset.LIQUID_GLASS) {
                        Modifier.layerBackdrop(backdrop)
                    } else {
                        Modifier
                    }
                )
        )

        CompositionLocalProvider(
            LocalLiquidBackdrop provides if (visual.uiStyle == UiStylePreset.LIQUID_GLASS) backdrop else null
        ) {
            content()
        }
    }
}

@Composable
fun AppBackgroundCanvas(
    themePreset: AppThemePreset,
    customTheme: CustomThemeConfig,
    uiStyle: UiStylePreset,
    isDarkCanvas: Boolean,
    modifier: Modifier = Modifier
) {
    val defaultBg = MaterialTheme.colorScheme.background

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (themePreset) {
            AppThemePreset.CUSTOM -> {
                if (customTheme.useGradient) {
                    val (start, end) = angleOffsets(customTheme.gradientAngle, w, h)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(customTheme.bgStartColor), Color(customTheme.bgEndColor)),
                            start = start,
                            end = end
                        )
                    )
                } else {
                    drawRect(color = Color(customTheme.bgStartColor))
                }

                if (uiStyle == UiStylePreset.LIQUID_GLASS) {
                    // Subtle optical light blooms for rich lens refraction
                    val accent = Color(customTheme.accentColor)
                    val endColor = Color(customTheme.bgEndColor)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = if (isDarkCanvas) 0.28f else 0.18f), Color.Transparent),
                            center = Offset(w * 0.2f, h * 0.22f),
                            radius = w * 0.72f
                        ),
                        center = Offset(w * 0.2f, h * 0.22f),
                        radius = w * 0.72f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(endColor.copy(alpha = if (isDarkCanvas) 0.30f else 0.28f), Color.Transparent),
                            center = Offset(w * 0.84f, h * 0.74f),
                            radius = w * 0.78f
                        ),
                        center = Offset(w * 0.84f, h * 0.74f),
                        radius = w * 0.78f
                    )
                }
            }
            AppThemePreset.MINIMAL -> {
                if (uiStyle == UiStylePreset.LIQUID_GLASS) {
                    if (isDarkCanvas) {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0A0D16), Color(0xFF121828), Color(0xFF0D111C)),
                                start = Offset(0f, 0f),
                                end = Offset(w, h)
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF2563EB).copy(alpha = 0.26f), Color.Transparent),
                                center = Offset(w * 0.18f, h * 0.20f),
                                radius = w * 0.75f
                            ),
                            center = Offset(w * 0.18f, h * 0.20f),
                            radius = w * 0.75f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF7C3AED).copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(w * 0.85f, h * 0.72f),
                                radius = w * 0.80f
                            ),
                            center = Offset(w * 0.85f, h * 0.72f),
                            radius = w * 0.80f
                        )
                    } else {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFFEEF3FA), Color(0xFFF6F4FB), Color(0xFFEDF5F8)),
                                start = Offset(0f, 0f),
                                end = Offset(w, h)
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF60A5FA).copy(alpha = 0.24f), Color.Transparent),
                                center = Offset(w * 0.18f, h * 0.22f),
                                radius = w * 0.72f
                            ),
                            center = Offset(w * 0.18f, h * 0.22f),
                            radius = w * 0.72f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFC084FC).copy(alpha = 0.20f), Color.Transparent),
                                center = Offset(w * 0.85f, h * 0.70f),
                                radius = w * 0.76f
                            ),
                            center = Offset(w * 0.85f, h * 0.70f),
                            radius = w * 0.76f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(w * 0.45f, h * 0.88f),
                                radius = w * 0.65f
                            ),
                            center = Offset(w * 0.45f, h * 0.88f),
                            radius = w * 0.65f
                        )
                    }
                } else {
                    drawRect(color = defaultBg)
                }
            }
        }
    }
}

private fun angleOffsets(angleDeg: Float, width: Float, height: Float): Pair<Offset, Offset> {
    val rad = angleDeg * (PI / 180.0)
    val dx = cos(rad).toFloat()
    val dy = sin(rad).toFloat()
    val cx = width / 2f
    val cy = height / 2f
    val r = kotlin.math.hypot(cx, cy)
    return Offset(cx - dx * r, cy - dy * r) to Offset(cx + dx * r, cy + dy * r)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AdaptiveSurface(
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = RoundedCornerShape(18.dp),
    blurRadius: Dp = 12.dp,
    refractionHeight: Dp = 10.dp,
    refractionAmount: Dp = 20.dp,
    chromaticAberration: Boolean = false,
    tint: Color = Color.Unspecified,
    nativeColor: Color = MaterialTheme.colorScheme.surface,
    nativeBorder: BorderStroke? = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    nativeElevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val visual = LocalAppVisualState.current
    val backdrop = LocalLiquidBackdrop.current

    if (visual.uiStyle == UiStylePreset.LIQUID_GLASS && backdrop != null) {
        val surfaceOverlay = if (visual.isDarkCanvas) {
            Color(0xFF181B24).copy(alpha = 0.42f)
        } else {
            Color(0xFFFFFFFF).copy(alpha = 0.46f)
        }

        val clickMod = when {
            onClick != null && onLongClick != null -> Modifier
                .clip(shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            onClick != null -> Modifier
                .clip(shape)
                .clickable(onClick = onClick)
            else -> Modifier
        }

        Box(
            modifier = modifier
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(blurRadius.toPx())
                        lens(
                            refractionHeight = refractionHeight.toPx(),
                            refractionAmount = refractionAmount.toPx(),
                            depthEffect = true,
                            chromaticAberration = chromaticAberration
                        )
                    },
                    highlight = { Highlight.Default },
                    onDrawSurface = {
                        if (tint.isSpecified) {
                            drawRect(tint, blendMode = BlendMode.Hue)
                            drawRect(tint.copy(alpha = 0.65f))
                        } else {
                            drawRect(surfaceOverlay)
                        }
                    }
                )
                .then(clickMod),
            content = content
        )
    } else {
        val clickMod = when {
            onClick != null && onLongClick != null -> Modifier
                .clip(shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            onClick != null -> Modifier
                .clip(shape)
                .clickable(onClick = onClick)
            else -> Modifier
        }
        Surface(
            modifier = modifier.then(clickMod),
            shape = shape,
            color = nativeColor,
            border = nativeBorder,
            shadowElevation = nativeElevation
        ) {
            Box(content = content)
        }
    }
}

@Composable
fun LiquidCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    nativeColor: Color = Color.Transparent,
    content: @Composable BoxScope.() -> Unit
) {
    val visual = LocalAppVisualState.current
    val backdrop = LocalLiquidBackdrop.current

    if (visual.uiStyle == UiStylePreset.LIQUID_GLASS && backdrop != null) {
        val overlay = if (visual.isDarkCanvas) {
            Color(0xFF1A1E2A).copy(alpha = 0.40f)
        } else {
            Color(0xFFFFFFFF).copy(alpha = 0.48f)
        }
        Box(
            modifier = modifier
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(4.dp.toPx())
                        lens(
                            refractionHeight = 8.dp.toPx(),
                            refractionAmount = 16.dp.toPx(),
                            chromaticAberration = true
                        )
                    },
                    highlight = { Highlight.Default },
                    onDrawSurface = {
                        if (tint.isSpecified) {
                            drawRect(tint, blendMode = BlendMode.Hue)
                            drawRect(tint.copy(alpha = 0.72f))
                        } else {
                            drawRect(overlay)
                        }
                    }
                )
                .clip(CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
            content = content
        )
    } else {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = nativeColor,
            modifier = modifier
        ) {
            Box(contentAlignment = Alignment.Center, content = content)
        }
    }
}
