package com.example.device

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LaunchableApp(
    val label: String,
    val packageName: String
)

data class ActionExecutionResult(
    val success: Boolean,
    val title: String,
    val message: String,
    val needsPermissionAction: (() -> Unit)? = null
)

sealed interface DeviceAction {
    data class Flashlight(val enabled: Boolean?) : DeviceAction
    data object LockScreen : DeviceAction
    data class OpenApp(val appName: String) : DeviceAction
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : DeviceAction
    data class SetTimer(val seconds: Int, val label: String) : DeviceAction
    data class SetVolume(val percent: Int, val stream: String = "media") : DeviceAction
    data class SetBrightness(val percent: Int) : DeviceAction
    data class SendSms(val recipient: String, val message: String) : DeviceAction
    data class SendWhatsApp(val phoneOrQuery: String, val message: String) : DeviceAction
    data class Dial(val number: String) : DeviceAction
    data class OpenSettings(val panel: String) : DeviceAction
    data class OpenUrl(val url: String) : DeviceAction
    data class CallWebApi(val apiName: String) : DeviceAction
}

class DeviceControlEngine(private val context: Context) {

    fun setFlashlight(enabled: Boolean): ActionExecutionResult {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return ActionExecutionResult(false, "Flashlight", "Camera service unavailable.")
        val camId = runCatching {
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
            ?: return ActionExecutionResult(false, "Flashlight", "No flash hardware detected on this device.")

        return runCatching {
            cm.setTorchMode(camId, enabled)
            val stateLabel = if (enabled) "ON" else "OFF"
            ActionExecutionResult(true, "Flashlight $stateLabel", "Torch turned $stateLabel.")
        }.getOrElse { e ->
            ActionExecutionResult(false, "Flashlight", e.localizedMessage ?: "Unable to toggle torch.")
        }
    }

    fun lockScreen(activity: Activity?): ActionExecutionResult {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return ActionExecutionResult(false, "Lock Screen", "Device policy service unavailable.")
        val adminComponent = ComponentName(context, JaniDeviceAdminReceiver::class.java)
        return if (dpm.isAdminActive(adminComponent)) {
            dpm.lockNow()
            ActionExecutionResult(true, "Screen Locked", "Device locked immediately.")
        } else {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Enable Device Admin so JANI AI can lock your phone screen."
                )
                if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            (activity ?: context).startActivity(intent)
            ActionExecutionResult(
                false,
                "Enable Screen Lock",
                "Please activate JANI AI Screen Lock in the system prompt, then tap Lock Screen again."
            )
        }
    }

    suspend fun getLaunchableApps(): List<LaunchableApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank()) return@mapNotNull null
                LaunchableApp(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun openAppByPackage(packageName: String, label: String = packageName): ActionExecutionResult {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return ActionExecutionResult(false, "Open App", "$label cannot be launched.")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            ActionExecutionResult(true, "Opened $label", "Launched $label.")
        }.getOrElse {
            ActionExecutionResult(false, "Open App", "Failed to launch $label.")
        }
    }

    suspend fun openAppByName(query: String): ActionExecutionResult {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return ActionExecutionResult(false, "Open App", "No app name specified.")

        val apps = getLaunchableApps()
        val exact = apps.firstOrNull { it.label.equals(clean, ignoreCase = true) }
        val starts = apps.firstOrNull { it.label.lowercase().startsWith(clean) }
        val contains = apps.firstOrNull {
            it.label.lowercase().contains(clean) || it.packageName.lowercase().contains(clean)
        }
        val matched = exact ?: starts ?: contains
        if (matched != null) {
            return openAppByPackage(matched.packageName, matched.label)
        }

        // Common system fallbacks if launcher query returned restricted list
        return when {
            "setting" in clean -> openSettingsPanel("main")
            "camera" in clean -> startSafeIntent(Intent("android.media.action.IMAGE_CAPTURE"), "Camera")
            "clock" in clean || "alarm" in clean -> startSafeIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS), "Clock")
            "browser" in clean || "chrome" in clean -> openUrl("https://www.google.com")
            else -> ActionExecutionResult(false, "App Not Found", "Could not find an installed app matching \"$query\".")
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String = "JANI AI Alarm"): ActionExecutionResult {
        val safeHour = hour.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, safeHour)
            putExtra(AlarmClock.EXTRA_MINUTES, safeMin)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JANI AI Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            val timeStr = String.format("%02d:%02d", safeHour, safeMin)
            ActionExecutionResult(true, "Alarm $timeStr", "Configured alarm for $timeStr ($label).")
        }.getOrElse {
            ActionExecutionResult(false, "Set Alarm", "No compatible Clock app found on device.")
        }
    }

    fun setTimer(seconds: Int, label: String = "JANI Timer"): ActionExecutionResult {
        val safeSec = seconds.coerceAtLeast(1)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, safeSec)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JANI Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ActionExecutionResult(true, "Timer ${safeSec}s", "Started timer for ${safeSec}s.")
        }.getOrElse {
            ActionExecutionResult(false, "Set Timer", "No compatible Clock app found.")
        }
    }

    fun setVolumePercent(streamName: String, percent: Int): ActionExecutionResult {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ActionExecutionResult(false, "Volume", "AudioManager unavailable.")
        val clamped = percent.coerceIn(0, 100)
        val stream = when (streamName.lowercase()) {
            "ring", "ringer", "call" -> AudioManager.STREAM_RING
            "alarm" -> AudioManager.STREAM_ALARM
            "notification", "notif" -> AudioManager.STREAM_NOTIFICATION
            else -> AudioManager.STREAM_MUSIC
        }
        return runCatching {
            val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
            val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
            audioManager.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
            val label = streamName.replaceFirstChar { it.uppercase() }
            ActionExecutionResult(true, "$label Volume $clamped%", "Adjusted $label volume to $clamped%.")
        }.getOrElse { e ->
            ActionExecutionResult(
                false,
                "Volume Control",
                e.localizedMessage ?: "Permission required to adjust this volume stream (e.g. Do Not Disturb)."
            )
        }
    }

    fun setBrightnessPercent(activity: Activity?, percent: Int): ActionExecutionResult {
        val clamped = percent.coerceIn(1, 100)
        // Always update current app window brightness immediately
        activity?.runOnUiThread {
            val lp = activity.window.attributes
            lp.screenBrightness = (clamped / 100f).coerceIn(0.02f, 1.0f)
            activity.window.attributes = lp
        }

        if (Settings.System.canWrite(context)) {
            return runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                val value255 = ((clamped / 100f) * 255f).toInt().coerceIn(1, 255)
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    value255
                )
                ActionExecutionResult(
                    true,
                    "Brightness $clamped%",
                    "System screen brightness set to $clamped%."
                )
            }.getOrElse { e ->
                ActionExecutionResult(false, "Brightness", e.localizedMessage ?: "Failed to update brightness.")
            }
        } else {
            return ActionExecutionResult(
                success = true,
                title = "Window Brightness $clamped%",
                message = "Adjusted HUD brightness to $clamped%. Grant Modify System Settings to control global device brightness.",
                needsPermissionAction = { openWriteSettingsPermission() }
            )
        }
    }

    fun openWriteSettingsPermission() {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun sendSms(recipient: String, message: String): ActionExecutionResult {
        val target = recipient.trim()
        val uri = if (target.isNotBlank() && target.all { it.isDigit() || it == '+' || it == ' ' || it == '-' }) {
            Uri.parse("smsto:${Uri.encode(target)}")
        } else {
            Uri.parse("smsto:")
        }
        val bodyText = if (target.isNotBlank() && uri.toString() == "smsto:") {
            "To $target: $message"
        } else {
            message
        }
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", bodyText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ActionExecutionResult(true, "SMS Composer Ready", "Opened messaging app for ${target.ifBlank { "contact" }}.")
        }.getOrElse {
            ActionExecutionResult(false, "Send SMS", "No SMS messaging app found.")
        }
    }

    fun sendWhatsAppOrShare(phoneOrEmpty: String, message: String): ActionExecutionResult {
        val digits = phoneOrEmpty.filter { it.isDigit() }
        if (digits.length >= 7) {
            val waUri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
            val waIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(waIntent) }.isSuccess) {
                return ActionExecutionResult(true, "WhatsApp Opened", "Prepared message to $phoneOrEmpty.")
            }
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Send Message via").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            ActionExecutionResult(true, "Share Sheet Ready", "Choose an app to send your message.")
        }.getOrElse {
            ActionExecutionResult(false, "Send Message", "Unable to open messaging apps.")
        }
    }

    fun dialNumber(number: String): ActionExecutionResult {
        val clean = number.trim()
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(clean)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeIntent(intent, "Dialer")
    }

    fun openUrl(url: String): ActionExecutionResult {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeIntent(intent, "Browser")
    }

    fun openSettingsPanel(panel: String): ActionExecutionResult {
        val action = when (panel.lowercase()) {
            "wifi", "wi-fi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_WIFI
            } else {
                Settings.ACTION_WIFI_SETTINGS
            }
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "volume" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_VOLUME
            } else {
                Settings.ACTION_SOUND_SETTINGS
            }
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeIntent(intent, "${panel.replaceFirstChar { it.uppercase() }} Settings")
    }

    private fun startSafeIntent(intent: Intent, title: String): ActionExecutionResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            ActionExecutionResult(true, title, "Opened $title.")
        }.getOrElse {
            ActionExecutionResult(false, title, "$title is not available on this device.")
        }
    }
}
