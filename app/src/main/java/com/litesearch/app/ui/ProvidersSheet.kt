package com.litesearch.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litesearch.app.data.CustomMcpEngine
import com.litesearch.app.data.CustomWebEngine
import com.litesearch.app.data.ProviderConfig
import com.litesearch.app.data.ProviderTestState
import com.litesearch.app.data.SearchProvider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvidersSheet(
    configs: Map<SearchProvider, ProviderConfig>,
    customMcpEngines: List<CustomMcpEngine>,
    customWebEngines: List<CustomWebEngine>,
    testStates: Map<String, ProviderTestState>,
    editorState: ProviderEditorState,
    onDismiss: () -> Unit,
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
                .verticalScroll(rememberScrollState())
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
                IconButton(
                    onClick = { onOpenEditor(ProviderEditorState.AddPicker) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Built-in 4 MCP Providers (ultra-clean: icon + name only)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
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
            }

            // Custom MCP & Web Engines (shown only if user has added any)
            if (customMcpEngines.isNotEmpty() || customWebEngines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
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
    }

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
private fun BuiltInProviderEditDialog(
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

                TestStateLine(testState)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onTest(draft) }) { Text("测试") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) {
                Text("保存", fontWeight = FontWeight.SemiBold)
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
    var mode by remember { mutableIntStateOf(0) } // 0 = Web, 1 = MCP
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
                    label = "网页",
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    modifier = Modifier.weight(1f)
                )
                ModeToggleChip(
                    label = "MCP",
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
                    label = { Text("名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode == 0) {
                    OutlinedTextField(
                        value = webUrl,
                        onValueChange = { webUrl = it },
                        label = { Text("URL") },
                        placeholder = { Text("https://...?q=%s") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = mcpEndpoint,
                        onValueChange = { mcpEndpoint = it },
                        label = { Text("Endpoint") },
                        placeholder = { Text("https://.../mcp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mcpKey,
                        onValueChange = { mcpKey = it },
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
                        value = mcpTool,
                        onValueChange = { mcpTool = it },
                        label = { Text("Tool") },
                        placeholder = { Text("自动") },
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
                    TextButton(onClick = { onTestMcp(mcpEndpoint, mcpKey) }) { Text("测试") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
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
                Text("添加", fontWeight = FontWeight.SemiBold)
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
                    text = engine?.name ?: "网页",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL") },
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
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && url.isNotBlank(),
                onClick = { onSave(name, url) }
            ) {
                Text("保存", fontWeight = FontWeight.SemiBold)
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
                        text = engine?.name ?: "MCP",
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
                    label = { Text("名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Endpoint") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                    value = toolName,
                    onValueChange = { toolName = it },
                    label = { Text("Tool") },
                    placeholder = { Text("自动") },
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
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                if (endpoint.isNotBlank()) {
                    TextButton(onClick = { onTest(endpoint, apiKey) }) { Text("测试") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && endpoint.isNotBlank(),
                onClick = { onSave(name, endpoint, apiKey, toolName, enabled) }
            ) {
                Text("保存", fontWeight = FontWeight.SemiBold)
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
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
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
