package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.QuickNote
import com.example.device.DeviceAction
import com.example.device.DeviceTelemetry
import com.example.device.LaunchableApp
import com.example.ui.components.HudChamferedCard
import com.example.ui.components.HudQuickButton
import com.example.ui.theme.HudBgDeep
import com.example.ui.theme.HudBlueCore
import com.example.ui.theme.HudCyan
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudError
import com.example.ui.theme.HudPanelBgSolid
import com.example.ui.theme.HudSuccess
import com.example.ui.theme.HudTextMain
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextSub
import com.example.ui.theme.HudWarning

@Composable
fun DeviceControlScreen(
    telemetry: DeviceTelemetry,
    installedApps: List<LaunchableApp>,
    onBack: () -> Unit,
    onExecuteAction: (DeviceAction) -> Unit,
    onOpenApp: (LaunchableApp) -> Unit,
    onRefreshApps: () -> Unit,
    onRequestBrightnessPerm: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mediaVolSlider by remember(telemetry.mediaVolumePercent) {
        mutableFloatStateOf(telemetry.mediaVolumePercent.toFloat())
    }
    var ringVolSlider by remember(telemetry.ringVolumePercent) {
        mutableFloatStateOf(telemetry.ringVolumePercent.toFloat())
    }
    var brightnessSlider by remember(telemetry.brightnessPercent) {
        mutableFloatStateOf(telemetry.brightnessPercent.toFloat())
    }
    var recipientInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }
    var appQuery by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, appQuery) {
        if (appQuery.isBlank()) installedApps.take(24)
        else installedApps.filter {
            it.label.contains(appQuery, ignoreCase = true) ||
                it.packageName.contains(appQuery, ignoreCase = true)
        }.take(24)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenBackHeader(title = "Device Control Matrix", onBack = onBack)

        // Hardware Toggles: Flashlight + Screen Lock
        HudChamferedCard(title = "Hardware & Security") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HudQuickButton(
                    label = if (telemetry.isFlashlightOn) "Torch: ON" else "Torch: OFF",
                    icon = Icons.Filled.FlashlightOn,
                    isActive = telemetry.isFlashlightOn,
                    onClick = { onExecuteAction(DeviceAction.Flashlight(!telemetry.isFlashlightOn)) },
                    modifier = Modifier.weight(1f),
                    testTag = "dc_flashlight_btn"
                )
                HudQuickButton(
                    label = if (telemetry.isDeviceAdminActive) "Lock Now" else "Enable Lock",
                    icon = Icons.Filled.Lock,
                    isActive = telemetry.isDeviceAdminActive,
                    onClick = { onExecuteAction(DeviceAction.LockScreen) },
                    modifier = Modifier.weight(1f),
                    testTag = "dc_lock_btn"
                )
            }
        }

        // Brightness & Volume Controls
        HudChamferedCard(title = "Volume & Screen Brightness") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Screen Brightness: ${brightnessSlider.toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudTextMain
                    )
                    Text(
                        text = if (telemetry.canWriteSystemSettings) "SYSTEM ACTIVE" else "WINDOW ONLY",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (telemetry.canWriteSystemSettings) HudSuccess else HudWarning
                    )
                }
                Slider(
                    value = brightnessSlider,
                    onValueChange = { brightnessSlider = it },
                    onValueChangeFinished = {
                        onExecuteAction(DeviceAction.SetBrightness(brightnessSlider.toInt()))
                    },
                    valueRange = 5f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = HudCyanBright,
                        activeTrackColor = HudCyan,
                        inactiveTrackColor = HudBgDeep
                    ),
                    modifier = Modifier.testTag("dc_brightness_slider")
                )
                if (!telemetry.canWriteSystemSettings) {
                    OutlinedButton(
                        onClick = onRequestBrightnessPerm,
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.BrightnessHigh, contentDescription = null, tint = HudWarning)
                        Spacer(Modifier.size(8.dp))
                        Text("Grant System Brightness Permission", color = HudWarning)
                    }
                }

                Text(
                    text = "Media Volume: ${mediaVolSlider.toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextMain
                )
                Slider(
                    value = mediaVolSlider,
                    onValueChange = { mediaVolSlider = it },
                    onValueChangeFinished = {
                        onExecuteAction(DeviceAction.SetVolume(mediaVolSlider.toInt(), "media"))
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = HudCyanBright,
                        activeTrackColor = HudCyan,
                        inactiveTrackColor = HudBgDeep
                    ),
                    modifier = Modifier.testTag("dc_media_volume_slider")
                )

                Text(
                    text = "Ringtone Volume: ${ringVolSlider.toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextMain
                )
                Slider(
                    value = ringVolSlider,
                    onValueChange = { ringVolSlider = it },
                    onValueChangeFinished = {
                        onExecuteAction(DeviceAction.SetVolume(ringVolSlider.toInt(), "ring"))
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = HudCyanBright,
                        activeTrackColor = HudCyan,
                        inactiveTrackColor = HudBgDeep
                    ),
                    modifier = Modifier.testTag("dc_ring_volume_slider")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    HudQuickButton(
                        label = "Mute Media",
                        icon = Icons.Filled.VolumeOff,
                        onClick = { onExecuteAction(DeviceAction.SetVolume(0, "media")) },
                        modifier = Modifier.weight(1f)
                    )
                    HudQuickButton(
                        label = "Max Media",
                        icon = Icons.Filled.VolumeUp,
                        onClick = { onExecuteAction(DeviceAction.SetVolume(100, "media")) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Send Message / Call
        HudChamferedCard(title = "Send Message & Dial") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = recipientInput,
                    onValueChange = { recipientInput = it },
                    label = { Text("Phone Number or Contact Name") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("dc_msg_recipient")
                )
                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    label = { Text("Message Text") },
                    minLines = 2,
                    maxLines = 4,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("dc_msg_body")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onExecuteAction(DeviceAction.SendSms(recipientInput, messageInput))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HudBlueCore),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("dc_send_sms_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("SMS", color = HudTextMain)
                    }
                    Button(
                        onClick = {
                            onExecuteAction(DeviceAction.SendWhatsApp(recipientInput, messageInput))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HudCyan.copy(alpha = 0.25f)),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("dc_send_wa_btn")
                    ) {
                        Text("WhatsApp", color = HudCyanBright)
                    }
                    OutlinedButton(
                        onClick = {
                            if (recipientInput.isNotBlank()) {
                                onExecuteAction(DeviceAction.Dial(recipientInput))
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("dc_dial_btn")
                    ) {
                        Icon(Icons.Filled.Phone, contentDescription = "Dial number", tint = HudCyan)
                    }
                }
            }
        }

        // Quick System Panels
        HudChamferedCard(title = "System Panels") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudQuickButton(
                    label = "Wi-Fi",
                    icon = Icons.Filled.Wifi,
                    onClick = { onExecuteAction(DeviceAction.OpenSettings("wifi")) },
                    modifier = Modifier.weight(1f)
                )
                HudQuickButton(
                    label = "Bluetooth",
                    icon = Icons.Filled.Bluetooth,
                    onClick = { onExecuteAction(DeviceAction.OpenSettings("bluetooth")) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Installed App Launcher
        HudChamferedCard(title = "Launch Installed Apps (${installedApps.size})") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = appQuery,
                        onValueChange = { appQuery = it },
                        placeholder = { Text("Search installed apps...") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(1f).testTag("dc_app_search")
                    )
                    IconButton(
                        onClick = onRefreshApps,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh apps", tint = HudCyan)
                    }
                }

                if (filteredApps.isEmpty()) {
                    Text(
                        text = "No matching launchable apps found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudTextMuted
                    )
                } else {
                    filteredApps.chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { app ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(HudBgDeep.copy(alpha = 0.85f))
                                        .border(1.dp, HudCyan.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                        .clickable { onOpenApp(app) }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = HudTextMain,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun AlarmsTasksScreen(
    notes: List<QuickNote>,
    onBack: () -> Unit,
    onExecuteAction: (DeviceAction) -> Unit,
    onAddNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var hour by remember { mutableIntStateOf(7) }
    var minute by remember { mutableIntStateOf(30) }
    var alarmLabel by remember { mutableStateOf("JANI AI Wake Up") }
    var customTimerMin by remember { mutableStateOf("5") }
    var noteInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenBackHeader(title = "Alarms, Timers & Tasks", onBack = onBack)

        HudChamferedCard(title = "Set System Alarm") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("HOUR", style = MaterialTheme.typography.labelSmall, color = HudTextSub)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { hour = (hour + 23) % 24 }) { Text("-") }
                            Text(
                                text = String.format(" %02d ", hour),
                                style = MaterialTheme.typography.headlineMedium,
                                color = HudCyanBright
                            )
                            OutlinedButton(onClick = { hour = (hour + 1) % 24 }) { Text("+") }
                        }
                    }
                    Text(":", style = MaterialTheme.typography.headlineMedium, color = HudCyan)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("MIN", style = MaterialTheme.typography.labelSmall, color = HudTextSub)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { minute = (minute + 55) % 60 }) { Text("-") }
                            Text(
                                text = String.format(" %02d ", minute),
                                style = MaterialTheme.typography.headlineMedium,
                                color = HudCyanBright
                            )
                            OutlinedButton(onClick = { minute = (minute + 5) % 60 }) { Text("+") }
                        }
                    }
                }
                OutlinedTextField(
                    value = alarmLabel,
                    onValueChange = { alarmLabel = it },
                    label = { Text("Alarm Label") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onExecuteAction(DeviceAction.SetAlarm(hour, minute, alarmLabel))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudBlueCore),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("alarm_set_btn")
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(String.format("Set Alarm for %02d:%02d", hour, minute), color = HudTextMain)
                }
            }
        }

        HudChamferedCard(title = "Quick Timers") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudQuickButton(
                        label = "1 Min",
                        icon = Icons.Filled.Timer,
                        onClick = { onExecuteAction(DeviceAction.SetTimer(60, "1 Min Timer")) },
                        modifier = Modifier.weight(1f)
                    )
                    HudQuickButton(
                        label = "5 Min",
                        icon = Icons.Filled.Timer,
                        onClick = { onExecuteAction(DeviceAction.SetTimer(300, "5 Min Timer")) },
                        modifier = Modifier.weight(1f)
                    )
                    HudQuickButton(
                        label = "15 Min",
                        icon = Icons.Filled.Timer,
                        onClick = { onExecuteAction(DeviceAction.SetTimer(900, "15 Min Timer")) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customTimerMin,
                        onValueChange = { customTimerMin = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Custom Minutes") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val mins = customTimerMin.toIntOrNull()?.coerceAtLeast(1) ?: 1
                            onExecuteAction(DeviceAction.SetTimer(mins * 60, "$mins Min Timer"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HudBlueCore),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Start", color = HudTextMain)
                    }
                }
            }
        }

        HudChamferedCard(title = "Mission Notes & Tasks") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        placeholder = { Text("Add quick reminder or note...") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (noteInput.isNotBlank()) {
                                onAddNote(noteInput)
                                noteInput = ""
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(HudBlueCore, RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add note", tint = HudTextMain)
                    }
                }
                if (notes.isEmpty()) {
                    Text(
                        text = "No notes saved yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudTextMuted
                    )
                } else {
                    notes.forEach { note ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(HudBgDeep.copy(alpha = 0.8f))
                                .border(1.dp, HudCyan.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = HudCyan, modifier = Modifier.size(16.dp))
                                Text(note.text, style = MaterialTheme.typography.bodyMedium, color = HudTextMain)
                            }
                            IconButton(
                                onClick = { onDeleteNote(note.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete note", tint = HudError)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun ScreenBackHeader(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(HudPanelBgSolid.copy(alpha = 0.88f))
            .border(1.dp, HudCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("screen_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Dashboard",
                tint = HudCyanBright
            )
        }
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleMedium,
            color = HudTextMain
        )
    }
}

@Composable
fun hudTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = HudCyan,
    unfocusedBorderColor = HudCyan.copy(alpha = 0.45f),
    focusedTextColor = HudTextMain,
    unfocusedTextColor = HudTextMain,
    focusedLabelColor = HudCyanBright,
    unfocusedLabelColor = HudTextSub,
    focusedContainerColor = HudBgDeep.copy(alpha = 0.85f),
    unfocusedContainerColor = HudBgDeep.copy(alpha = 0.85f)
)
