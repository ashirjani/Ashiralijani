package com.example.ui

import android.app.Activity
import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.UniversalAiEngine
import com.example.ai.WebApiTestResult
import com.example.data.ActivityLogEntry
import com.example.data.AiProvider
import com.example.data.ApiVaultRepository
import com.example.data.ApiVaultState
import com.example.data.ChatMessage
import com.example.data.ProviderConfig
import com.example.data.QuickNote
import com.example.data.WebApiEntry
import com.example.device.ActionExecutionResult
import com.example.device.DeviceAction
import com.example.device.DeviceControlEngine
import com.example.device.DeviceTelemetry
import com.example.device.DeviceTelemetryMonitor
import com.example.device.LaunchableApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "JaniViewModel"

enum class HudSection(val label: String) {
    DASHBOARD("Dashboard"),
    AI_CHAT("AI Chat"),
    DEVICE_CONTROL("Device Control"),
    ALARMS_NOTES("Alarms & Tasks"),
    API_VAULT("API Vault")
}

sealed interface AiRunState {
    data object Idle : AiRunState
    data object Loading : AiRunState
    data class Streaming(val partialText: String) : AiRunState
    data class Error(val message: String) : AiRunState
}

class JaniViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ApiVaultRepository(application)
    private val telemetryMonitor = DeviceTelemetryMonitor(application)
    private val controlEngine = DeviceControlEngine(application)
    private val aiEngine = UniversalAiEngine()

    val telemetry: StateFlow<DeviceTelemetry> = telemetryMonitor.observeTelemetry()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DeviceTelemetry())

    val vaultState: StateFlow<ApiVaultState> = repository.vaultState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ApiVaultState())

    val notes: StateFlow<List<QuickNote>> = repository.notesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activityLogs: StateFlow<List<ActivityLogEntry>> = repository.logsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _currentSection = MutableStateFlow(HudSection.DASHBOARD)
    val currentSection: StateFlow<HudSection> = _currentSection.asStateFlow()

    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                role = "assistant",
                content = "JANI AI v1.0 online. Ask me anything or say a device command like \"turn on flashlight\", \"set brightness 70%\", \"open WhatsApp\", or \"set alarm for 7:00 AM\"."
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _aiRunState = MutableStateFlow<AiRunState>(AiRunState.Idle)
    val aiRunState: StateFlow<AiRunState> = _aiRunState.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _installedApps = MutableStateFlow<List<LaunchableApp>>(emptyList())
    val installedApps: StateFlow<List<LaunchableApp>> = _installedApps.asStateFlow()

    private val _lastBanner = MutableStateFlow<ActionExecutionResult?>(null)
    val lastBanner: StateFlow<ActionExecutionResult?> = _lastBanner.asStateFlow()

    private val _webApiTestOutput = MutableStateFlow<WebApiTestResult?>(null)
    val webApiTestOutput: StateFlow<WebApiTestResult?> = _webApiTestOutput.asStateFlow()

    private val _speakEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val speakEvents: SharedFlow<String> = _speakEvents.asSharedFlow()

    init {
        refreshInstalledApps()
    }

    fun selectSection(section: HudSection) {
        _currentSection.value = section
    }

    fun setListening(listening: Boolean) {
        _isListening.value = listening
    }

    fun dismissBanner() {
        _lastBanner.value = null
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = controlEngine.getLaunchableApps()
        }
    }

    fun sendCommandOrChat(rawInput: String, activity: Activity?) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            role = "user",
            content = text
        )
        _chatMessages.value = _chatMessages.value + userMsg
        _aiRunState.value = AiRunState.Loading

        viewModelScope.launch {
            try {
                val payload = aiEngine.generateReply(
                    prompt = text,
                    history = _chatMessages.value,
                    vaultState = vaultState.value,
                    onStreamPartial = { partial ->
                        if (partial.isNotBlank()) {
                            _aiRunState.value = AiRunState.Streaming(partial)
                        }
                    }
                )

                var actionNote: String? = null
                if (payload.action != null) {
                    val result = runDeviceActionInternal(payload.action, activity)
                    actionNote = "${result.title}: ${result.message}"
                }

                val assistantMsg = ChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    role = "assistant",
                    content = payload.displayText,
                    actionSummary = actionNote
                )
                _chatMessages.value = _chatMessages.value + assistantMsg
                _aiRunState.value = AiRunState.Idle

                if (vaultState.value.voiceReplyEnabled) {
                    _speakEvents.tryEmit(payload.displayText)
                }

                repository.appendActivityLog(
                    ActivityLogEntry(
                        id = "log_${System.currentTimeMillis()}",
                        title = "AI Command",
                        detail = text.take(48),
                        timestamp = System.currentTimeMillis(),
                        isSuccess = true
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI execution failed", e)
                // Check if this is a fast local device command so hardware control still works offline
                val localAction = aiEngine.tryLocalQuickCommand(text)
                if (localAction != null) {
                    val result = runDeviceActionInternal(localAction, activity)
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        id = "a_${System.currentTimeMillis()}",
                        role = "assistant",
                        content = result.message,
                        actionSummary = result.title
                    )
                    _aiRunState.value = AiRunState.Idle
                } else {
                    val errText = e.localizedMessage ?: "AI request failed."
                    _aiRunState.value = AiRunState.Error(errText)
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        id = "e_${System.currentTimeMillis()}",
                        role = "system",
                        content = errText
                    )
                }
            }
        }
    }

    fun executeAction(action: DeviceAction, activity: Activity?) {
        viewModelScope.launch {
            runDeviceActionInternal(action, activity)
        }
    }

    private suspend fun runDeviceActionInternal(
        action: DeviceAction,
        activity: Activity?
    ): ActionExecutionResult {
        val result = when (action) {
            is DeviceAction.Flashlight -> {
                val target = action.enabled ?: !telemetry.value.isFlashlightOn
                controlEngine.setFlashlight(target)
            }
            DeviceAction.LockScreen -> controlEngine.lockScreen(activity)
            is DeviceAction.OpenApp -> controlEngine.openAppByName(action.appName)
            is DeviceAction.SetAlarm -> controlEngine.setAlarm(action.hour, action.minute, action.label)
            is DeviceAction.SetTimer -> controlEngine.setTimer(action.seconds, action.label)
            is DeviceAction.SetVolume -> controlEngine.setVolumePercent(action.stream, action.percent)
            is DeviceAction.SetBrightness -> controlEngine.setBrightnessPercent(activity, action.percent)
            is DeviceAction.SendSms -> controlEngine.sendSms(action.recipient, action.message)
            is DeviceAction.SendWhatsApp -> controlEngine.sendWhatsAppOrShare(action.phoneOrQuery, action.message)
            is DeviceAction.Dial -> controlEngine.dialNumber(action.number)
            is DeviceAction.OpenSettings -> controlEngine.openSettingsPanel(action.panel)
            is DeviceAction.OpenUrl -> controlEngine.openUrl(action.url)
            is DeviceAction.CallWebApi -> {
                val matched = vaultState.value.webApis.firstOrNull {
                    it.name.contains(action.apiName, ignoreCase = true)
                }
                if (matched == null) {
                    ActionExecutionResult(false, "Web API", "No saved Web API named \"${action.apiName}\" found.")
                } else {
                    val res = aiEngine.testWebApi(matched)
                    _webApiTestOutput.value = res
                    ActionExecutionResult(
                        res.success,
                        "${matched.name} (${res.statusCode})",
                        res.responseBody.take(140)
                    )
                }
            }
        }
        _lastBanner.value = result
        repository.appendActivityLog(
            ActivityLogEntry(
                id = "act_${System.currentTimeMillis()}",
                title = result.title,
                detail = result.message.take(56),
                timestamp = System.currentTimeMillis(),
                isSuccess = result.success
            )
        )
        return result
    }

    fun openAppPackage(app: LaunchableApp) {
        viewModelScope.launch {
            val res = controlEngine.openAppByPackage(app.packageName, app.label)
            _lastBanner.value = res
            repository.appendActivityLog(
                ActivityLogEntry(
                    id = "app_${System.currentTimeMillis()}",
                    title = res.title,
                    detail = app.packageName,
                    timestamp = System.currentTimeMillis(),
                    isSuccess = res.success
                )
            )
        }
    }

    fun setActiveProvider(provider: AiProvider) {
        viewModelScope.launch {
            repository.setActiveProvider(provider)
            _lastBanner.value = ActionExecutionResult(
                true,
                "Active AI Updated",
                "Switched model provider to ${provider.displayName}."
            )
        }
    }

    fun saveProviderConfig(provider: AiProvider, config: ProviderConfig) {
        viewModelScope.launch {
            repository.saveProviderConfig(provider, config)
            repository.setActiveProvider(provider)
            _lastBanner.value = ActionExecutionResult(
                true,
                "${provider.shortLabel} Saved",
                "Configuration and API key saved and activated."
            )
        }
    }

    fun saveWebApi(entry: WebApiEntry) {
        viewModelScope.launch {
            repository.saveWebApi(entry)
            _lastBanner.value = ActionExecutionResult(
                true,
                "Web API Saved",
                "${entry.name} added to your API Vault."
            )
        }
    }

    fun deleteWebApi(id: String) {
        viewModelScope.launch {
            repository.deleteWebApi(id)
        }
    }

    fun testWebApi(entry: WebApiEntry, overridePrompt: String? = null) {
        viewModelScope.launch {
            val res = aiEngine.testWebApi(entry, overridePrompt)
            _webApiTestOutput.value = res
            _lastBanner.value = ActionExecutionResult(
                res.success,
                "${entry.name} HTTP ${res.statusCode}",
                res.responseBody.take(120)
            )
        }
    }

    fun saveRemoteEndpoint(url: String, apiKey: String) {
        viewModelScope.launch {
            repository.saveRemoteEndpoint(url, apiKey)
            _lastBanner.value = ActionExecutionResult(
                true,
                "Remote Endpoint Saved",
                "Remote command sync URL updated."
            )
        }
    }

    fun pollRemoteCommandNow(activity: Activity?) {
        val url = vaultState.value.remoteCommandEndpoint
        if (url.isBlank()) {
            _lastBanner.value = ActionExecutionResult(
                false,
                "No Remote URL",
                "Enter a Remote Command Webhook URL in API Vault first."
            )
            return
        }
        viewModelScope.launch {
            val result = aiEngine.fetchRemoteCommand(url, vaultState.value.remoteCommandApiKey)
            result.onSuccess { cmd ->
                if (cmd.isNotBlank()) {
                    sendCommandOrChat(cmd, activity)
                } else {
                    _lastBanner.value = ActionExecutionResult(true, "Remote Sync", "No pending remote command.")
                }
            }.onFailure { err ->
                _lastBanner.value = ActionExecutionResult(
                    false,
                    "Remote Sync Error",
                    err.localizedMessage ?: "Unable to fetch remote command."
                )
            }
        }
    }

    fun setVoiceReplyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setVoiceReplyEnabled(enabled)
        }
    }

    fun addNote(text: String) {
        viewModelScope.launch {
            repository.addNote(text)
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            repository.deleteNote(id)
        }
    }

    fun openSystemBrightnessSettings() {
        controlEngine.openWriteSettingsPermission()
    }
}
