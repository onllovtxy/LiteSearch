package com.litesearch.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litesearch.app.data.AppThemePreset
import com.litesearch.app.data.CustomThemeConfig
import com.litesearch.app.data.LocalAppStrings
import com.litesearch.app.ui.theme.LocalAppVisualState
import com.litesearch.app.ui.theme.isDarkCustomBackground
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

private val QUICK_SWATCHES = listOf(
    0xFF2563EB, 0xFF0EA5E9, 0xFF0D9488, 0xFF16A34A,
    0xFF7C3AED, 0xFFDB2777, 0xFFEA580C, 0xFFCA8A04,
    0xFFDCEBFF, 0xFFF5E6FF, 0xFFFFE4EC, 0xFF0F172A
)

@Composable
fun CustomThemeContent(
    config: CustomThemeConfig,
    onUpdate: (CustomThemeConfig) -> Unit
) {
    val s = LocalAppStrings.current
    val visual = LocalAppVisualState.current
    // 0 = Accent, 1 = BgStart (or Solid), 2 = BgEnd
    var selectedSlot by remember(config.useGradient) {
        mutableIntStateOf(if (!config.useGradient && selectedSlotIsEnd(0)) 1 else 0)
    }
    if (!config.useGradient && selectedSlot == 2) selectedSlot = 1

    val activeColorLong = when (selectedSlot) {
        0 -> config.accentColor
        1 -> config.bgStartColor
        else -> config.bgEndColor
    }
    val hsv = remember(activeColorLong) {
        val out = FloatArray(3)
        AndroidColor.colorToHSV(Color(activeColorLong).toArgb(), out)
        out
    }

    val applyColor: (Long) -> Unit = { newHex ->
        val updated = when (selectedSlot) {
            0 -> config.copy(accentColor = newHex)
            1 -> config.copy(bgStartColor = newHex)
            else -> config.copy(bgEndColor = newHex)
        }
        onUpdate(updated)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live mini preview card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            val previewDark = isDarkCustomBackground(config)
            AppBackgroundCanvas(
                themePreset = AppThemePreset.CUSTOM,
                customTheme = config,
                uiStyle = visual.uiStyle,
                isDarkCanvas = previewDark,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = "LiteSearch",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = if (previewDark) Color(0xFFF5F7FA) else Color(0xFF14161B)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (previewDark) Color(0x55181C26) else Color(0x99FFFFFF),
                    border = BorderStroke(0.8.dp, if (previewDark) Color(0x44FFFFFF) else Color(0x66FFFFFF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AllMcpAvatar(size = 18.dp)
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(config.accentColor)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        // Curated presets strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CustomThemeConfig.Presets.forEach { (presetName, preset) ->
                AdaptiveSurface(
                    shape = RoundedCornerShape(50),
                    blurRadius = 8.dp,
                    refractionHeight = 6.dp,
                    refractionAmount = 12.dp,
                    onClick = { onUpdate(preset) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    if (preset.useGradient) {
                                        Brush.linearGradient(
                                            listOf(Color(preset.bgStartColor), Color(preset.bgEndColor))
                                        )
                                    } else {
                                        Brush.linearGradient(
                                            listOf(Color(preset.bgStartColor), Color(preset.bgStartColor))
                                        )
                                    }
                                )
                                .border(0.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        Text(
                            text = presetName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Solid / Gradient switch + Color slots + Sliders
        AdaptiveSurface(
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mode toggle: Solid | Gradient
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegmentButton(
                        label = s.solidColor,
                        selected = !config.useGradient,
                        onClick = { onUpdate(config.copy(useGradient = false)) },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentButton(
                        label = s.gradientColor,
                        selected = config.useGradient,
                        onClick = { onUpdate(config.copy(useGradient = true)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Target color slots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ColorSlotChip(
                        label = s.accentColor,
                        color = Color(config.accentColor),
                        selected = selectedSlot == 0,
                        onClick = { selectedSlot = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    ColorSlotChip(
                        label = if (config.useGradient) s.startColor else s.backgroundColor,
                        color = Color(config.bgStartColor),
                        selected = selectedSlot == 1,
                        onClick = { selectedSlot = 1 },
                        modifier = Modifier.weight(1f)
                    )
                    if (config.useGradient) {
                        ColorSlotChip(
                            label = s.endColor,
                            color = Color(config.bgEndColor),
                            selected = selectedSlot == 2,
                            onClick = { selectedSlot = 2 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Quick swatches row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QUICK_SWATCHES.forEach { swatch ->
                        val isSelected = swatch == activeColorLong
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .border(
                                    width = if (isSelected) 2.dp else 0.7.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { applyColor(swatch) }
                        )
                    }
                }

                // Hue rainbow bar + slider
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Red, Color.Yellow, Color.Green,
                                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                    )
                                )
                            )
                    )
                    Slider(
                        value = hsv[0],
                        onValueChange = { newHue ->
                            val argb = AndroidColor.HSVToColor(floatArrayOf(newHue, hsv[1].coerceAtLeast(0.15f), hsv[2].coerceAtLeast(0.15f)))
                            applyColor(argb.toLong() and 0xFFFFFFFFL)
                        },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(activeColorLong),
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent
                        ),
                        modifier = Modifier.height(28.dp)
                    )
                }

                // Saturation slider
                Slider(
                    value = hsv[1],
                    onValueChange = { newSat ->
                        val argb = AndroidColor.HSVToColor(floatArrayOf(hsv[0], newSat, hsv[2]))
                        applyColor(argb.toLong() and 0xFFFFFFFFL)
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(activeColorLong),
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.height(26.dp)
                )

                // Brightness slider
                Slider(
                    value = hsv[2],
                    onValueChange = { newVal ->
                        val argb = AndroidColor.HSVToColor(floatArrayOf(hsv[0], hsv[1], newVal))
                        applyColor(argb.toLong() and 0xFFFFFFFFL)
                    },
                    valueRange = 0.06f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(activeColorLong),
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.height(26.dp)
                )

                // Gradient Angle slider (when Gradient is enabled)
                if (config.useGradient) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.angle} ${config.gradientAngle.roundToInt()}°",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(68.dp)
                        )
                        Slider(
                            value = config.gradientAngle,
                            onValueChange = { onUpdate(config.copy(gradientAngle = it)) },
                            valueRange = 0f..360f,
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun selectedSlotIsEnd(slot: Int): Boolean = slot == 2

@Composable
private fun SegmentButton(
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
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ColorSlotChip(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.5.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(0.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
