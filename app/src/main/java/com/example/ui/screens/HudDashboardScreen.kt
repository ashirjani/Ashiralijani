package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ActivityLogEntry
import com.example.data.ApiVaultState
import com.example.device.DeviceAction
import com.example.device.DeviceTelemetry
import com.example.ui.AiRunState
import com.example.ui.HudSection
import com.example.ui.components.HudAvatarStage
import com.example.ui.components.HudChamferedCard
import com.example.ui.components.HudHazardStripes
import com.example.ui.components.HudHexHeroBanner
import com.example.ui.components.HudHolographicGlobe
import com.example.ui.components.HudQuickButton
import com.example.ui.components.HudSparklineGraph
import com.example.ui.components.HudStatBar
import com.example.ui.components.HudVoiceVisualizerModule
import com.example.ui.components.chamferedShape
import com.example.ui.theme.HudBgDeep
import com.example.ui.theme.HudBlueCore
import com.example.ui.theme.HudCyan
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudPanelBgSolid
import com.example.ui.theme.HudPanelSurface
import com.example.ui.theme.HudSuccess
import com.example.ui.theme.HudTextMain
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextSub
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HudTopHeader(
    vaultState: ApiVaultState,
    currentSection: HudSection,
    onOpenVault: () -> Unit,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(HudPanelBgSolid.copy(alpha = 0.85f))
            .border(1.dp, HudCyan.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onBackToDashboard)
        ) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "JANI AI",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 18.sp),
                    color = HudTextMain
                )
                Text(
                    text = stringResource(id = R.string.app_version),
                    style = MaterialTheme.typography.labelMedium,
                    color = HudCyan
                )
            }
            Text(
                text = if (currentSection == HudSection.DASHBOARD) {
                    stringResource(id = R.string.app_subtitle)
                } else {
                    "MODULE // ${currentSection.label.uppercase()}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = HudTextSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(chamferedShape(8f))
                    .background(HudBlueCore.copy(alpha = 0.25f))
                    .border(1.dp, HudCyan.copy(alpha = 0.7f), chamferedShape(8f))
                    .clickable(onClick = onOpenVault)
                    .testTag("header_api_vault_button")
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = "Open API Key Vault",
                    tint = HudCyanBright,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = vaultState.activeProvider.shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = HudTextMain
                )
            }
        }
    }
}

@Composable
fun HudDashboardScreen(
    telemetry: DeviceTelemetry,
    vaultState: ApiVaultState,
    activityLogs: List<ActivityLogEntry>,
    aiRunState: AiRunState,
    isListening: Boolean,
    activity: Activity?,
    onMicClick: () -> Unit,
    onSendCommand: (String) -> Unit,
    onNavigate: (HudSection) -> Unit,
    onExecuteAction: (DeviceAction) -> Unit,
    onSyncRemote: () -> Unit,
    modifier: Modifier = Modifier
) {
    var quickInput by remember { mutableStateOf("") }
    val isProcessing = aiRunState is AiRunState.Loading || aiRunState is AiRunState.Streaming

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLandscape = maxWidth >= 680.dp && maxWidth > maxHeight

        if (isWideLandscape) {
            // 4-Column Tactical HUD Grid matching the reference HTML landscape view
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Column 1: Vertical Navigation Sidebar
                Column(
                    modifier = Modifier
                        .weight(0.16f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudNavPanel(
                        currentSection = HudSection.DASHBOARD,
                        isVertical = true,
                        onSelect = onNavigate
                    )
                }

                // Column 2: System Status + Holographic Globe + AI Core
                Column(
                    modifier = Modifier
                        .weight(0.22f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SystemStatusCard(telemetry = telemetry)
                    HudChamferedCard(title = "Hologram & AI Core") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HudHolographicGlobe(modifier = Modifier.size(96.dp))
                            Text(
                                text = "${vaultState.activeProvider.displayName} active. Real-time hardware & web API routing ready.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HudTextSub
                            )
                        }
                    }
                }

                // Column 3: Central Avatar + Hex Banner + Voice Wave + Quick Input
                Column(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HudAvatarStage(
                        isActive = isListening || isProcessing,
                        sizeDp = 165.dp
                    )
                    HudHexHeroBanner(
                        activeProviderLabel = vaultState.activeProvider.shortLabel,
                        modifier = Modifier.fillMaxWidth(0.95f)
                    )
                    HudVoiceVisualizerModule(
                        isListening = isListening,
                        isProcessing = isProcessing,
                        onMicClick = onMicClick
                    )
                    QuickCommandInputBar(
                        value = quickInput,
                        onValueChange = { quickInput = it },
                        onSend = {
                            if (quickInput.isNotBlank()) {
                                onSendCommand(quickInput)
                                quickInput = ""
                            }
                        }
                    )
                }

                // Column 4: Clock + Recent Activity + Quick Actions + Command Ready
                Column(
                    modifier = Modifier
                        .weight(0.27f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClockTelemetryCard(telemetry = telemetry)
                    QuickActionsCard(
                        telemetry = telemetry,
                        onNavigate = onNavigate,
                        onExecuteAction = onExecuteAction,
                        onSyncRemote = onSyncRemote
                    )
                    RecentActivityCard(logs = activityLogs.take(4))
                    CommandReadyBar()
                }
            }
        } else {
            // Mobile-first Portrait Layout
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Avatar + Hex Banner
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HudAvatarStage(
                        isActive = isListening || isProcessing,
                        sizeDp = 195.dp
                    )
                    HudHexHeroBanner(
                        activeProviderLabel = vaultState.activeProvider.shortLabel,
                        modifier = Modifier
                            .fillMaxWidth(0.94f)
                            .padding(top = 4.dp)
                    )
                }

                // Voice Visualizer + Mic Button
                HudVoiceVisualizerModule(
                    isListening = isListening,
                    isProcessing = isProcessing,
                    onMicClick = onMicClick
                )

                // Direct AI / Device Command Input
                QuickCommandInputBar(
                    value = quickInput,
                    onValueChange = { quickInput = it },
                    onSend = {
                        if (quickInput.isNotBlank()) {
                            onSendCommand(quickInput)
                            quickInput = ""
                        }
                    }
                )

                // Live AI Streaming Feedback if active
                if (aiRunState is AiRunState.Streaming || aiRunState is AiRunState.Loading) {
                    HudChamferedCard(title = "Neural Output") {
                        Text(
                            text = (aiRunState as? AiRunState.Streaming)?.partialText
                                ?: "Processing neural command...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudCyanBright
                        )
                    }
                }

                // Navigation Grid
                HudNavPanel(
                    currentSection = HudSection.DASHBOARD,
                    isVertical = false,
                    onSelect = onNavigate
                )

                // Quick Actions (Flashlight, Lock, Alarm, Volume/Brightness, Apps, Messages, Remote Sync)
                QuickActionsCard(
                    telemetry = telemetry,
                    onNavigate = onNavigate,
                    onExecuteAction = onExecuteAction,
                    onSyncRemote = onSyncRemote
                )

                // Clock & Core Snapshot
                ClockTelemetryCard(telemetry = telemetry)

                // System Status Bars + Network Sparkline
                SystemStatusCard(telemetry = telemetry)

                // Holographic Globe + AI Core
                HudChamferedCard(title = "AI Core & Global Matrix") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HudHolographicGlobe(modifier = Modifier.size(96.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = vaultState.activeProvider.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = HudCyanBright
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Saved Web APIs: ${vaultState.webApis.size} | Voice Reply: ${if (vaultState.voiceReplyEnabled) "ON" else "OFF"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HudTextSub
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap API Vault to connect Gemini, OpenAI, Claude, Groq, OpenRouter, or any custom REST API key.",
                                style = MaterialTheme.typography.labelSmall,
                                color = HudTextMuted
                            )
                        }
                    }
                }

                // Recent Activity Log
                RecentActivityCard(logs = activityLogs.take(5))

                // Bottom Command Ready Bar
                CommandReadyBar()
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun QuickCommandInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    "Command JANI (e.g. flash on, brightness 60%, open WhatsApp)...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = HudCyan,
                unfocusedBorderColor = HudCyan.copy(alpha = 0.45f),
                focusedTextColor = HudTextMain,
                unfocusedTextColor = HudTextMain,
                focusedContainerColor = HudPanelBgSolid,
                unfocusedContainerColor = HudPanelBgSolid
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("dashboard_command_input")
        )
        IconButton(
            onClick = onSend,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(50.dp)
                .clip(chamferedShape(10f))
                .background(HudBlueCore.copy(alpha = 0.45f))
                .border(1.dp, HudCyan, chamferedShape(10f))
                .testTag("dashboard_send_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(id = R.string.cd_send_command),
                tint = HudCyanBright
            )
        }
    }
}

@Composable
fun HudNavPanel(
    currentSection: HudSection,
    isVertical: Boolean,
    onSelect: (HudSection) -> Unit
) {
    val items: List<Pair<HudSection, ImageVector>> = listOf(
        HudSection.DASHBOARD to Icons.Filled.Dashboard,
        HudSection.AI_CHAT to Icons.AutoMirrored.Filled.Chat,
        HudSection.DEVICE_CONTROL to Icons.Filled.PhoneAndroid,
        HudSection.ALARMS_NOTES to Icons.Filled.Alarm,
        HudSection.API_VAULT to Icons.Filled.Key
    )

    HudChamferedCard(title = "Navigation") {
        if (isVertical) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { (section, icon) ->
                    NavChipButton(
                        label = section.label,
                        icon = icon,
                        selected = currentSection == section,
                        onClick = { onSelect(section) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (section, icon) ->
                            NavChipButton(
                                label = section.label,
                                icon = icon,
                                selected = currentSection == section,
                                onClick = { onSelect(section) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavChipButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) {
                    Brush.horizontalGradient(listOf(HudCyan.copy(alpha = 0.36f), HudBlueCore.copy(alpha = 0.2f)))
                } else {
                    Brush.horizontalGradient(listOf(HudBgDeep.copy(alpha = 0.7f), HudPanelSurface.copy(alpha = 0.4f)))
                }
            )
            .border(
                width = 1.dp,
                color = if (selected) HudCyan else HudCyan.copy(alpha = 0.28f),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .testTag("nav_${label.lowercase().replace(" ", "_")}")
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) HudCyanBright else HudTextSub,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = if (selected) HudTextMain else HudTextSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SystemStatusCard(telemetry: DeviceTelemetry) {
    HudChamferedCard(title = "System Telemetry") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HudStatBar(
                label = if (telemetry.isCharging) "Battery (Charging)" else "Battery Power",
                valueText = "${telemetry.batteryPercent}%",
                progress = telemetry.batteryPercent / 100f
            )
            HudStatBar(
                label = "RAM (${telemetry.ramUsedText})",
                valueText = "${telemetry.ramUsedPercent}%",
                progress = telemetry.ramUsedPercent / 100f
            )
            HudStatBar(
                label = "Storage (${telemetry.storageText})",
                valueText = "${telemetry.storageUsedPercent}%",
                progress = telemetry.storageUsedPercent / 100f
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = telemetry.networkLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSub
                )
                Text(
                    text = String.format("%.1f KB/s", telemetry.networkSpeedKbps),
                    style = MaterialTheme.typography.labelMedium,
                    color = HudCyanBright
                )
            }
            HudSparklineGraph(values = telemetry.networkHistory)
        }
    }
}

@Composable
private fun ClockTelemetryCard(telemetry: DeviceTelemetry) {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val timeStr = remember(nowMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(nowMillis))
    }
    val dateStr = remember(nowMillis) {
        SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(Date(nowMillis))
    }

    HudChamferedCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = timeStr,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 26.sp),
                    color = HudTextMain
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSub
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .border(1.dp, HudCyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "VOL ${telemetry.mediaVolumePercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = HudCyanBright
                )
                Text(
                    text = "BRI ${telemetry.brightnessPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = HudTextSub
                )
            }
        }
    }
}

@Composable
private fun QuickActionsCard(
    telemetry: DeviceTelemetry,
    onNavigate: (HudSection) -> Unit,
    onExecuteAction: (DeviceAction) -> Unit,
    onSyncRemote: () -> Unit
) {
    HudChamferedCard(title = "Quick Controls") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudQuickButton(
                    label = if (telemetry.isFlashlightOn) "Flash: ON" else "Flash: OFF",
                    icon = Icons.Filled.FlashlightOn,
                    isActive = telemetry.isFlashlightOn,
                    onClick = { onExecuteAction(DeviceAction.Flashlight(!telemetry.isFlashlightOn)) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_flash_btn"
                )
                HudQuickButton(
                    label = "Lock Screen",
                    icon = Icons.Filled.Lock,
                    onClick = { onExecuteAction(DeviceAction.LockScreen) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_lock_btn"
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudQuickButton(
                    label = "Vol / Bright",
                    icon = Icons.Filled.BrightnessHigh,
                    onClick = { onNavigate(HudSection.DEVICE_CONTROL) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_vol_bright_btn"
                )
                HudQuickButton(
                    label = "Open Apps",
                    icon = Icons.Filled.Apps,
                    onClick = { onNavigate(HudSection.DEVICE_CONTROL) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_apps_btn"
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudQuickButton(
                    label = "Set Alarm",
                    icon = Icons.Filled.Alarm,
                    onClick = { onNavigate(HudSection.ALARMS_NOTES) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_alarm_btn"
                )
                HudQuickButton(
                    label = "Remote Sync",
                    icon = Icons.Filled.SettingsRemote,
                    onClick = onSyncRemote,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_remote_sync_btn"
                )
            }
        }
    }
}

@Composable
private fun RecentActivityCard(logs: List<ActivityLogEntry>) {
    HudChamferedCard(title = "Recent Activity") {
        if (logs.isEmpty()) {
            Text(
                text = "No commands executed yet. Tap mic or type a command to begin.",
                style = MaterialTheme.typography.bodyMedium,
                color = HudTextMuted
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                logs.forEach { item ->
                    val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                        .format(Date(item.timestamp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = if (item.isSuccess) HudCyanBright else HudTextMain,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = HudTextSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = timeFmt,
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandReadyBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(chamferedShape(12f))
            .background(HudPanelBgSolid.copy(alpha = 0.92f))
            .border(1.5.dp, HudCyan.copy(alpha = 0.85f), chamferedShape(12f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = Icons.Filled.Memory,
                contentDescription = null,
                tint = HudSuccess,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "COMMAND READY",
                style = MaterialTheme.typography.labelMedium,
                color = HudTextSub
            )
        }
        HudHazardStripes()
    }
}
