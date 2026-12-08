package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.ui.HudSection
import com.example.ui.JaniViewModel
import com.example.ui.components.HudAnimatedBackground
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AlarmsTasksScreen
import com.example.ui.screens.ApiVaultScreen
import com.example.ui.screens.DeviceControlScreen
import com.example.ui.screens.HudDashboardScreen
import com.example.ui.screens.HudTopHeader
import com.example.ui.theme.HudCyan
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudError
import com.example.ui.theme.HudPanelBgSolid
import com.example.ui.theme.HudSuccess
import com.example.ui.theme.HudTextMain
import com.example.ui.theme.HudTextSub
import com.example.ui.theme.JaniAiTheme
import kotlinx.coroutines.delay
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: JaniViewModel by viewModels()
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before rendering UI or creating ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                ttsReady = true
            }
        }

        setContent {
            JaniAiTheme {
                JaniRootApp(
                    activity = this,
                    viewModel = viewModel,
                    onSpeak = { text ->
                        if (ttsReady) {
                            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jani_tts")
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun JaniRootApp(
    activity: ComponentActivity,
    viewModel: JaniViewModel,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val currentSection by viewModel.currentSection.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val aiRunState by viewModel.aiRunState.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val lastBanner by viewModel.lastBanner.collectAsStateWithLifecycle()
    val webApiTestResult by viewModel.webApiTestOutput.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.speakEvents.collect { reply ->
            onSpeak(reply)
        }
    }

    LaunchedEffect(lastBanner) {
        if (lastBanner != null) {
            delay(4500L)
            viewModel.dismissBanner()
        }
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                viewModel.setListening(true)
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                viewModel.setListening(false)
            }

            override fun onError(error: Int) {
                viewModel.setListening(false)
            }

            override fun onResults(results: Bundle?) {
                viewModel.setListening(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    viewModel.sendCommandOrChat(spoken, activity)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    val startVoiceCapture: () -> Unit = {
        if (speechRecognizer == null) {
            viewModel.selectSection(HudSection.AI_CHAT)
        } else if (isListening) {
            speechRecognizer.stopListening()
            viewModel.setListening(false)
        } else {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            viewModel.setListening(true)
            speechRecognizer.startListening(intent)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            viewModel.selectSection(HudSection.AI_CHAT)
        }
    }

    val onMicTrigger: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startVoiceCapture()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (currentSection != HudSection.DASHBOARD) {
        BackHandler {
            viewModel.selectSection(HudSection.DASHBOARD)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HudAnimatedBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudTopHeader(
                vaultState = vaultState,
                currentSection = currentSection,
                onOpenVault = { viewModel.selectSection(HudSection.API_VAULT) },
                onBackToDashboard = { viewModel.selectSection(HudSection.DASHBOARD) }
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (currentSection) {
                    HudSection.DASHBOARD -> HudDashboardScreen(
                        telemetry = telemetry,
                        vaultState = vaultState,
                        activityLogs = activityLogs,
                        aiRunState = aiRunState,
                        isListening = isListening,
                        activity = activity,
                        onMicClick = onMicTrigger,
                        onSendCommand = { cmd -> viewModel.sendCommandOrChat(cmd, activity) },
                        onNavigate = { viewModel.selectSection(it) },
                        onExecuteAction = { action -> viewModel.executeAction(action, activity) },
                        onSyncRemote = { viewModel.pollRemoteCommandNow(activity) }
                    )

                    HudSection.AI_CHAT -> AiChatScreen(
                        messages = chatMessages,
                        aiRunState = aiRunState,
                        vaultState = vaultState,
                        isListening = isListening,
                        onBack = { viewModel.selectSection(HudSection.DASHBOARD) },
                        onSendPrompt = { cmd -> viewModel.sendCommandOrChat(cmd, activity) },
                        onMicClick = onMicTrigger
                    )

                    HudSection.DEVICE_CONTROL -> DeviceControlScreen(
                        telemetry = telemetry,
                        installedApps = installedApps,
                        onBack = { viewModel.selectSection(HudSection.DASHBOARD) },
                        onExecuteAction = { action -> viewModel.executeAction(action, activity) },
                        onOpenApp = { app -> viewModel.openAppPackage(app) },
                        onRefreshApps = { viewModel.refreshInstalledApps() },
                        onRequestBrightnessPerm = { viewModel.openSystemBrightnessSettings() }
                    )

                    HudSection.ALARMS_NOTES -> AlarmsTasksScreen(
                        notes = notes,
                        onBack = { viewModel.selectSection(HudSection.DASHBOARD) },
                        onExecuteAction = { action -> viewModel.executeAction(action, activity) },
                        onAddNote = { text -> viewModel.addNote(text) },
                        onDeleteNote = { id -> viewModel.deleteNote(id) }
                    )

                    HudSection.API_VAULT -> ApiVaultScreen(
                        vaultState = vaultState,
                        webApiTestResult = webApiTestResult,
                        onBack = { viewModel.selectSection(HudSection.DASHBOARD) },
                        onSelectProvider = { viewModel.setActiveProvider(it) },
                        onSaveProviderConfig = { p, cfg -> viewModel.saveProviderConfig(p, cfg) },
                        onSaveWebApi = { viewModel.saveWebApi(it) },
                        onDeleteWebApi = { viewModel.deleteWebApi(it) },
                        onTestWebApi = { viewModel.testWebApi(it) },
                        onSaveRemoteEndpoint = { u, k -> viewModel.saveRemoteEndpoint(u, k) },
                        onSyncRemoteNow = { viewModel.pollRemoteCommandNow(activity) },
                        onToggleVoiceReply = { viewModel.setVoiceReplyEnabled(it) }
                    )
                }
            }
        }

        // HUD Feedback Banner
        AnimatedVisibility(
            visible = lastBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
        ) {
            lastBanner?.let { banner ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(HudPanelBgSolid.copy(alpha = 0.96f))
                        .border(
                            1.5.dp,
                            if (banner.success) HudSuccess else HudError,
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = banner.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (banner.success) HudCyanBright else HudError
                        )
                        Text(
                            text = banner.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudTextSub
                        )
                    }
                    if (banner.needsPermissionAction != null) {
                        TextButton(onClick = { banner.needsPermissionAction.invoke() }) {
                            Text("GRANT", color = HudCyan)
                        }
                    } else {
                        TextButton(onClick = { viewModel.dismissBanner() }) {
                            Text("OK", color = HudTextMain)
                        }
                    }
                }
            }
        }
    }
}
