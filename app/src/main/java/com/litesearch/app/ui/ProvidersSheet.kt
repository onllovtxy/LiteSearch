package com.litesearch.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litesearch.app.data.ProviderConfig
import com.litesearch.app.data.ProviderTestState
import com.litesearch.app.data.SearchProvider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvidersSheet(
    configs: Map<SearchProvider, ProviderConfig>,
    testStates: Map<SearchProvider, ProviderTestState>,
    editingProvider: SearchProvider?,
    onDismiss: () -> Unit,
    onSelectProvider: (SearchProvider) -> Unit,
    onCloseEdit: () -> Unit,
    onSaveConfig: (ProviderConfig) -> Unit,
    onTestProvider: (SearchProvider, ProviderConfig?) -> Unit,
    onTestAll: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Providers",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = onTestAll) {
                    Text(
                        text = "测试",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SearchProvider.entries.forEachIndexed { index, provider ->
                        val cfg = configs[provider] ?: ProviderConfig(provider)
                        val testState = testStates[provider] ?: ProviderTestState.NotTested

                        ProviderListRow(
                            provider = provider,
                            config = cfg,
                            testState = testState,
                            onClick = { onSelectProvider(provider) }
                        )

                        if (index < SearchProvider.entries.lastIndex) {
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

    if (editingProvider != null) {
        val currentConfig = configs[editingProvider] ?: ProviderConfig(editingProvider)
        val currentTest = testStates[editingProvider] ?: ProviderTestState.NotTested
        ProviderEditDialog(
            config = currentConfig,
            testState = currentTest,
            onDismiss = onCloseEdit,
            onSave = onSaveConfig,
            onTest = { draft -> onTestProvider(editingProvider, draft) },
            onOpenPortal = { onOpenUrl(editingProvider.keyPortalUrl) }
        )
    }
}

@Composable
private fun ProviderListRow(
    provider: SearchProvider,
    config: ProviderConfig,
    testState: ProviderTestState,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .alpha(if (config.enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProviderAvatar(provider = provider, size = 34.dp)
        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = provider.displayName,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )

        StatusPill(config = config, testState = testState)

        Spacer(modifier = Modifier.width(4.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun StatusPill(
    config: ProviderConfig,
    testState: ProviderTestState
) {
    val (label, textColor, bgColor) = when {
        !config.enabled -> Triple(
            "Off",
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant
        )
        testState is ProviderTestState.Testing -> Triple(
            "…",
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant
        )
        testState is ProviderTestState.Connected -> Triple(
            "${testState.latencyMs}ms",
            Color(0xFF15803D),
            Color(0xFFDCFCE7)
        )
        testState is ProviderTestState.NeedsKey -> Triple(
            "Key",
            Color(0xFFC2410C),
            Color(0xFFFFEDD5)
        )
        testState is ProviderTestState.Failed -> Triple(
            "Error",
            Color(0xFFB91C1C),
            Color(0xFFFEE2E2)
        )
        else -> Triple(
            "Not tested",
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant
        )
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (testState is ProviderTestState.Testing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(10.dp),
                    strokeWidth = 1.5.dp,
                    color = textColor
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProviderEditDialog(
    config: ProviderConfig,
    testState: ProviderTestState,
    onDismiss: () -> Unit,
    onSave: (ProviderConfig) -> Unit,
    onTest: (ProviderConfig) -> Unit,
    onOpenPortal: () -> Unit
) {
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
                    label = { Text("API Key") },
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
                    label = { Text("Endpoint") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onOpenPortal) {
                        Text("获取 Key", fontSize = 12.sp)
                    }
                    if (endpointUrl.trim() != config.provider.defaultUrl) {
                        TextButton(onClick = { endpointUrl = config.provider.defaultUrl }) {
                            Text("重置", fontSize = 12.sp)
                        }
                    }
                }

                when (testState) {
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
                            text = "Error",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    else -> Unit
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onTest(draft) }) {
                    Text("测试")
                }
                TextButton(onClick = onDismiss) {
                    Text("取消")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) {
                Text("保存", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
