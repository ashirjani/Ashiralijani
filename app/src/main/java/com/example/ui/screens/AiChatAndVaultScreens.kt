package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.WebApiTestResult
import com.example.data.AiProvider
import com.example.data.ApiVaultState
import com.example.data.ChatMessage
import com.example.data.ProviderConfig
import com.example.data.WebApiEntry
import com.example.ui.AiRunState
import com.example.ui.components.HudChamferedCard
import com.example.ui.components.chamferedShape
import com.example.ui.theme.HudBgDeep
import com.example.ui.theme.HudBlueCore
import com.example.ui.theme.HudCyan
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudError
import com.example.ui.theme.HudPanelBgSolid
import com.example.ui.theme.HudPanelSurface
import com.example.ui.theme.HudSuccess
import com.example.ui.theme.HudTextMain
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextSub

@Composable
fun AiChatScreen(
    messages: List<ChatMessage>,
    aiRunState: AiRunState,
    vaultState: ApiVaultState,
    isListening: Boolean,
    onBack: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickChips = listOf(
        "Turn on flashlight",
        "Set brightness 65%",
        "Set volume 50%",
        "Set alarm for 7:00 AM",
        "Open Wi-Fi settings",
        "Lock my screen"
    )

    LaunchedEffect(messages.size, aiRunState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScreenBackHeader(
            title = "Neural Terminal (${vaultState.activeProvider.shortLabel})",
            onBack = onBack
        )

        // Quick command suggestion chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickChips.forEach { chip ->
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(HudPanelSurface)
                        .border(1.dp, HudCyan.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .clickable { onSendPrompt(chip) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = chip,
                        style = MaterialTheme.typography.labelMedium,
                        color = HudCyanBright
                    )
                }
            }
        }

        // Chat stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                val isSystemError = msg.role == "system"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isUser -> HudBlueCore.copy(alpha = 0.42f)
                                    isSystemError -> HudError.copy(alpha = 0.22f)
                                    else -> HudPanelBgSolid.copy(alpha = 0.94f)
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = when {
                                    isUser -> HudCyanBright.copy(alpha = 0.7f)
                                    isSystemError -> HudError
                                    else -> HudCyan.copy(alpha = 0.45f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Text(
                            text = msg.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudTextMain
                        )
                        if (!msg.actionSummary.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "ACTION: ${msg.actionSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = HudSuccess
                            )
                        }
                    }
                }
            }

            if (aiRunState is AiRunState.Loading || aiRunState is AiRunState.Streaming) {
                item(key = "streaming_bubble") {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 340.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(HudPanelBgSolid)
                                .border(1.dp, HudCyan, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = (aiRunState as? AiRunState.Streaming)?.partialText
                                    ?: "Thinking...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HudCyanBright
                            )
                        }
                    }
                }
            }
        }

        // Input Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onMicClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(chamferedShape(10f))
                    .background(if (isListening) HudCyan.copy(alpha = 0.35f) else HudPanelSurface)
                    .border(1.dp, HudCyan, chamferedShape(10f))
                    .testTag("chat_mic_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = "Voice input",
                    tint = HudCyanBright
                )
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask JANI or issue device command...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (inputText.isNotBlank()) {
                        onSendPrompt(inputText)
                        inputText = ""
                    }
                }),
                colors = hudTextFieldColors(),
                modifier = Modifier.weight(1f).testTag("chat_input_field")
            )
            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        onSendPrompt(inputText)
                        inputText = ""
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(chamferedShape(10f))
                    .background(HudBlueCore.copy(alpha = 0.5f))
                    .border(1.dp, HudCyan, chamferedShape(10f))
                    .testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = HudCyanBright
                )
            }
        }
    }
}

@Composable
fun ApiVaultScreen(
    vaultState: ApiVaultState,
    webApiTestResult: WebApiTestResult?,
    onBack: () -> Unit,
    onSelectProvider: (AiProvider) -> Unit,
    onSaveProviderConfig: (AiProvider, ProviderConfig) -> Unit,
    onSaveWebApi: (WebApiEntry) -> Unit,
    onDeleteWebApi: (String) -> Unit,
    onTestWebApi: (WebApiEntry) -> Unit,
    onSaveRemoteEndpoint: (String, String) -> Unit,
    onSyncRemoteNow: () -> Unit,
    onToggleVoiceReply: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingProvider by remember(vaultState.activeProvider) {
        mutableStateOf(vaultState.activeProvider)
    }
    val initialCfg = vaultState.providerConfigs[editingProvider] ?: ProviderConfig(
        modelName = editingProvider.defaultModel,
        baseUrl = editingProvider.defaultBaseUrl,
        headerName = editingProvider.defaultHeaderName,
        headerPrefix = editingProvider.defaultHeaderPrefix
    )

    var apiKeyInput by remember(editingProvider, vaultState) { mutableStateOf(initialCfg.apiKey) }
    var modelInput by remember(editingProvider, vaultState) {
        mutableStateOf(initialCfg.modelName.ifBlank { editingProvider.defaultModel })
    }
    var baseUrlInput by remember(editingProvider, vaultState) {
        mutableStateOf(initialCfg.baseUrl.ifBlank { editingProvider.defaultBaseUrl })
    }
    var headerNameInput by remember(editingProvider, vaultState) {
        mutableStateOf(initialCfg.headerName)
    }
    var headerPrefixInput by remember(editingProvider, vaultState) {
        mutableStateOf(initialCfg.headerPrefix)
    }
    var showKey by remember { mutableStateOf(false) }

    // New Custom Web API form
    var webName by remember { mutableStateOf("") }
    var webUrl by remember { mutableStateOf("") }
    var webMethod by remember { mutableStateOf("GET") }
    var webKey by remember { mutableStateOf("") }
    var webHeader by remember { mutableStateOf("Authorization") }
    var webPrefix by remember { mutableStateOf("Bearer ") }
    var webQueryParam by remember { mutableStateOf("") }
    var webBody by remember { mutableStateOf("") }

    // Remote Command URL
    var remoteUrl by remember(vaultState.remoteCommandEndpoint) {
        mutableStateOf(vaultState.remoteCommandEndpoint)
    }
    var remoteKey by remember(vaultState.remoteCommandApiKey) {
        mutableStateOf(vaultState.remoteCommandApiKey)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenBackHeader(title = "Universal API Key Vault", onBack = onBack)

        // Voice Reply Toggle
        HudChamferedCard(title = "Assistant Preferences") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Spoken Voice Replies (TTS)", style = MaterialTheme.typography.bodyLarge, color = HudTextMain)
                    Text(
                        "Speak JANI AI responses aloud automatically.",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudTextSub
                    )
                }
                Switch(
                    checked = vaultState.voiceReplyEnabled,
                    onCheckedChange = onToggleVoiceReply,
                    colors = SwitchDefaults.colors(checkedThumbColor = HudCyanBright, checkedTrackColor = HudBlueCore)
                )
            }
        }

        // AI Model Provider Selector
        HudChamferedCard(title = "Select AI Model Engine (Any Key)") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Use Built-in Gemini (no key needed) or plug in ANY API key for Gemini, OpenAI, Claude, Groq, OpenRouter, DeepSeek, or a Custom REST Model.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSub
                )

                AiProvider.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { provider ->
                            val isSelected = editingProvider == provider
                            val isActive = vaultState.activeProvider == provider
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) HudBlueCore.copy(alpha = 0.45f) else HudBgDeep)
                                    .border(
                                        1.dp,
                                        if (isSelected) HudCyanBright else HudCyan.copy(alpha = 0.35f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { editingProvider = provider }
                                    .testTag("provider_chip_${provider.name.lowercase()}")
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = provider.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) HudTextMain else HudTextSub
                                )
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Active provider",
                                        tint = HudSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (!editingProvider.requiresApiKey) {
                    Text(
                        text = "${editingProvider.displayName} runs directly via Firebase AI Logic with zero API key needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudSuccess
                    )
                    Button(
                        onClick = { onSelectProvider(editingProvider) },
                        colors = ButtonDefaults.buttonColors(containerColor = HudBlueCore),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Text("Activate Built-in Gemini", color = HudTextMain)
                    }
                } else {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("${editingProvider.shortLabel} API Key") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle key visibility",
                                    tint = HudCyan
                                )
                            }
                        },
                        colors = hudTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("vault_api_key_input")
                    )

                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        label = { Text("Model ID") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("vault_model_input")
                    )

                    if (editingProvider.suggestedModels.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            editingProvider.suggestedModels.forEach { m ->
                                Text(
                                    text = m,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HudCyanBright,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(HudPanelSurface)
                                        .border(1.dp, HudCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                        .clickable { modelInput = m }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = baseUrlInput,
                        onValueChange = { baseUrlInput = it },
                        label = { Text("API Endpoint URL") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("vault_base_url_input")
                    )

                    if (editingProvider == AiProvider.CUSTOM_LLM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = headerNameInput,
                                onValueChange = { headerNameInput = it },
                                label = { Text("Auth Header") },
                                singleLine = true,
                                colors = hudTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = headerPrefixInput,
                                onValueChange = { headerPrefixInput = it },
                                label = { Text("Prefix (e.g. Bearer )") },
                                singleLine = true,
                                colors = hudTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onSaveProviderConfig(
                                editingProvider,
                                ProviderConfig(
                                    apiKey = apiKeyInput.trim(),
                                    modelName = modelInput.trim(),
                                    baseUrl = baseUrlInput.trim(),
                                    headerName = headerNameInput.trim(),
                                    headerPrefix = headerPrefixInput
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HudBlueCore),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("vault_save_provider_btn")
                    ) {
                        Text("Save & Activate ${editingProvider.shortLabel}", color = HudTextMain)
                    }
                }
            }
        }

        // Custom Web API Key Manager (Any Web API!)
        HudChamferedCard(title = "Web API Keys & Endpoints") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Store & test ANY Web API key (Weather, News, Crypto, Smart Home Webhook, etc.).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSub
                )
                OutlinedTextField(
                    value = webName,
                    onValueChange = { webName = it },
                    label = { Text("API Name (e.g. Weather API)") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("web_api_name_input")
                )
                OutlinedTextField(
                    value = webUrl,
                    onValueChange = { webUrl = it },
                    label = { Text("Web URL (https://...)") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("web_api_url_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = webMethod,
                        onValueChange = { webMethod = it.uppercase().take(4) },
                        label = { Text("Method (GET/POST)") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(0.4f)
                    )
                    OutlinedTextField(
                        value = webKey,
                        onValueChange = { webKey = it },
                        label = { Text("API Key / Token") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(0.6f).testTag("web_api_key_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = webHeader,
                        onValueChange = { webHeader = it },
                        label = { Text("Header (or blank)") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = webQueryParam,
                        onValueChange = { webQueryParam = it },
                        label = { Text("Query Param (e.g. apikey)") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (webMethod == "POST") {
                    OutlinedTextField(
                        value = webBody,
                        onValueChange = { webBody = it },
                        label = { Text("JSON Body Template (optional)") },
                        colors = hudTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(
                    onClick = {
                        if (webName.isNotBlank() && webUrl.isNotBlank()) {
                            onSaveWebApi(
                                WebApiEntry(
                                    id = System.currentTimeMillis().toString(),
                                    name = webName.trim(),
                                    url = webUrl.trim(),
                                    method = webMethod.ifBlank { "GET" },
                                    apiKey = webKey.trim(),
                                    authHeaderName = webHeader.trim(),
                                    authPrefix = webPrefix,
                                    queryParamKey = webQueryParam.trim(),
                                    bodyTemplate = webBody
                                )
                            )
                            webName = ""
                            webUrl = ""
                            webKey = ""
                            webBody = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudBlueCore),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("web_api_add_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text("Save Web API Key", color = HudTextMain)
                }

                if (vaultState.webApis.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    vaultState.webApis.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(HudBgDeep)
                                .border(1.dp, HudCyan.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${entry.name} [${entry.method}]", style = MaterialTheme.typography.labelLarge, color = HudCyanBright)
                                Text(entry.url, style = MaterialTheme.typography.labelSmall, color = HudTextSub, maxLines = 1)
                            }
                            IconButton(
                                onClick = { onTestWebApi(entry) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Test API", tint = HudSuccess)
                            }
                            IconButton(
                                onClick = { onDeleteWebApi(entry.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete API", tint = HudError)
                            }
                        }
                    }
                }

                if (webApiTestResult != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(HudBgDeep)
                            .border(
                                1.dp,
                                if (webApiTestResult.success) HudSuccess else HudError,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "LIVE RESPONSE (HTTP ${webApiTestResult.statusCode})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (webApiTestResult.success) HudSuccess else HudError
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = webApiTestResult.responseBody,
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextMain
                        )
                    }
                }
            }
        }

        // Remote Device Control Webhook
        HudChamferedCard(title = "Remote Device Control Endpoint") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Point to a remote JSON/text URL returning commands (e.g. {\"command\":\"set brightness 40\"}) to control volume, brightness, or lock remotely.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSub
                )
                OutlinedTextField(
                    value = remoteUrl,
                    onValueChange = { remoteUrl = it },
                    label = { Text("Remote Command URL") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remoteKey,
                    onValueChange = { remoteKey = it },
                    label = { Text("Bearer Token (Optional)") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSaveRemoteEndpoint(remoteUrl, remoteKey) },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                    ) {
                        Text("Save URL", color = HudCyanBright)
                    }
                    Button(
                        onClick = onSyncRemoteNow,
                        colors = ButtonDefaults.buttonColors(containerColor = HudBlueCore),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.SettingsRemote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Pull Now", color = HudTextMain)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
