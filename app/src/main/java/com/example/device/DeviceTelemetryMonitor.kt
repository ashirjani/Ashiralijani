package com.example.device

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

data class DeviceTelemetry(
    val batteryPercent: Int = 85,
    val isCharging: Boolean = false,
    val ramUsedPercent: Int = 42,
    val ramUsedText: String = "0.0 / 0.0 GB",
    val storageUsedPercent: Int = 48,
    val storageText: String = "0 / 0 GB",
    val networkLabel: String = "Checking...",
    val networkSpeedKbps: Float = 0f,
    val networkHistory: List<Float> = List(20) { 0.15f },
    val isFlashlightOn: Boolean = false,
    val hasFlashlight: Boolean = false,
    val mediaVolumePercent: Int = 50,
    val ringVolumePercent: Int = 70,
    val alarmVolumePercent: Int = 80,
    val brightnessPercent: Int = 60,
    val canWriteSystemSettings: Boolean = false,
    val isDeviceAdminActive: Boolean = false
)

class DeviceTelemetryMonitor(private val context: Context) {

    fun observeTelemetry(): Flow<DeviceTelemetry> = flow {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        var torchState = false
        val flashCameraId = findFlashCameraId(cameraManager)

        val torchCallback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == flashCameraId) {
                    torchState = enabled
                }
            }
        }
        if (cameraManager != null && flashCameraId != null) {
            runCatching {
                cameraManager.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
            }
        }

        var prevRxTx = safeTotalBytes()
        var prevTimeMs = System.currentTimeMillis()
        val history = ArrayDeque<Float>(20).apply {
            repeat(20) { add(0.12f) }
        }

        try {
            while (true) {
                val nowMs = System.currentTimeMillis()
                val currentBytes = safeTotalBytes()
                val elapsedSec = ((nowMs - prevTimeMs).coerceAtLeast(500L)) / 1000f
                val deltaBytes = (currentBytes - prevRxTx).coerceAtLeast(0L)
                val kbps = (deltaBytes / 1024f) / elapsedSec
                prevRxTx = currentBytes
                prevTimeMs = nowMs

                val normalizedSpeed = ((kbps / 250f).coerceIn(0.08f, 1.0f))
                if (history.size >= 20) history.removeFirst()
                history.addLast(normalizedSpeed)

                emit(
                    readSnapshot(
                        isFlashOn = torchState,
                        hasFlash = flashCameraId != null,
                        networkSpeedKbps = kbps,
                        networkHistory = history.toList()
                    )
                )
                delay(1200L)
            }
        } finally {
            if (cameraManager != null) {
                runCatching { cameraManager.unregisterTorchCallback(torchCallback) }
            }
        }
    }

    fun readSnapshot(
        isFlashOn: Boolean = false,
        hasFlash: Boolean = true,
        networkSpeedKbps: Float = 0f,
        networkHistory: List<Float> = List(20) { 0.15f }
    ): DeviceTelemetry {
        val (batteryPct, charging) = readBattery()
        val (ramPct, ramText) = readMemory()
        val (storagePct, storageText) = readStorage()
        val netLabel = readNetworkLabel()

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val mediaPct = readVolumePercent(audioManager, AudioManager.STREAM_MUSIC)
        val ringPct = readVolumePercent(audioManager, AudioManager.STREAM_RING)
        val alarmPct = readVolumePercent(audioManager, AudioManager.STREAM_ALARM)

        val brightnessRaw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128)
        val brightnessPct = ((brightnessRaw / 255f) * 100).toInt().coerceIn(1, 100)

        val canWrite = Settings.System.canWrite(context)
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val adminComponent = ComponentName(context, JaniDeviceAdminReceiver::class.java)
        val adminActive = dpm?.isAdminActive(adminComponent) == true

        return DeviceTelemetry(
            batteryPercent = batteryPct,
            isCharging = charging,
            ramUsedPercent = ramPct,
            ramUsedText = ramText,
            storageUsedPercent = storagePct,
            storageText = storageText,
            networkLabel = netLabel,
            networkSpeedKbps = networkSpeedKbps,
            networkHistory = networkHistory,
            isFlashlightOn = isFlashOn,
            hasFlashlight = hasFlash,
            mediaVolumePercent = mediaPct,
            ringVolumePercent = ringPct,
            alarmVolumePercent = alarmPct,
            brightnessPercent = brightnessPct,
            canWriteSystemSettings = canWrite,
            isDeviceAdminActive = adminActive
        )
    }

    private fun findFlashCameraId(cameraManager: CameraManager?): String? {
        if (cameraManager == null) return null
        return runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    private fun safeTotalBytes(): Long {
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        if (rx == TrafficStats.UNSUPPORTED.toLong() || tx == TrafficStats.UNSUPPORTED.toLong()) {
            return 0L
        }
        return rx + tx
    }

    private fun readBattery(): Pair<Int, Boolean> {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 80
        }
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    private fun readMemory(): Pair<Int, String> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val total = memInfo.totalMem.coerceAtLeast(1L)
        val used = (total - memInfo.availMem).coerceAtLeast(0L)
        val pct = ((used.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(1, 100)
        val usedGb = used / (1024.0 * 1024.0 * 1024.0)
        val totalGb = total / (1024.0 * 1024.0 * 1024.0)
        val text = String.format("%.1f / %.1f GB", usedGb, totalGb)
        return pct to text
    }

    private fun readStorage(): Pair<Int, String> {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes.coerceAtLeast(1L)
        val avail = stat.availableBytes
        val used = (total - avail).coerceAtLeast(0L)
        val pct = ((used.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(1, 100)
        val usedGb = used / (1024.0 * 1024.0 * 1024.0)
        val totalGb = total / (1024.0 * 1024.0 * 1024.0)
        val text = String.format("%.0f / %.0f GB", usedGb, totalGb)
        return pct to text
    }

    private fun readNetworkLabel(): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "Offline"
        val network = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(network) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Online"
        }
    }

    private fun readVolumePercent(audioManager: AudioManager?, stream: Int): Int {
        if (audioManager == null) return 50
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(stream)
        return ((current.toFloat() / max.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }
}
