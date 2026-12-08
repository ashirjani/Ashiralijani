package com.example.ai

import android.util.Log
import com.example.data.AiProvider
import com.example.data.ApiVaultState
import com.example.data.ChatMessage
import com.example.data.ProviderConfig
import com.example.data.WebApiEntry
import com.example.device.DeviceAction
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "UniversalAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiResponsePayload(
    val displayText: String,
    val action: DeviceAction? = null
)

data class WebApiTestResult(
    val success: Boolean,
    val statusCode: Int,
    val responseBody: String
)

class UniversalAiEngine {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val janiSystemPrompt = """
        You are JANI AI v1.0, an advanced, crisp, futuristic Android Personal Assistant.
        Understand English, Hindi, and Urdu naturally (including Roman Urdu/Hindi).
        Be concise, helpful, and confident.
        If the user asks to control their phone or perform a device action, respond naturally in 1-2 short sentences AND append ONE action tag at the very end in this exact format:
        [[ACTION:{"type":"..."}]]
        
        Supported action JSON payloads:
        - {"type":"FLASHLIGHT","enabled":true} (or false)
        - {"type":"LOCK_SCREEN"}
        - {"type":"OPEN_APP","appName":"WhatsApp"}
        - {"type":"SET_ALARM","hour":7,"minute":30,"label":"Wake up"} (24-hour format)
        - {"type":"SET_TIMER","seconds":300,"label":"Tea"}
        - {"type":"SET_VOLUME","percent":80,"stream":"media"} (stream: media|ring|alarm)
        - {"type":"SET_BRIGHTNESS","percent":65}
        - {"type":"SEND_SMS","to":"Ali","message":"Hello"}
        - {"type":"SEND_WHATSAPP","to":"03001234567","message":"Hello"}
        - {"type":"DIAL","number":"12345"}
        - {"type":"OPEN_SETTINGS","panel":"wifi"} (panel: wifi|bluetooth|display|sound|battery)
        - {"type":"OPEN_URL","url":"https://google.com"}
        - {"type":"CALL_WEB_API","apiName":"Weather"}
        Only include [[ACTION:...]] when the user clearly requests one of these actions.
    """.trimIndent()

    private fun buildFirebaseModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(janiSystemPrompt) }
        )

    private val primaryFirebaseModel by lazy {
        buildFirebaseModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackFirebaseModel by lazy {
        buildFirebaseModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runFirebaseWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryFirebaseModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Firebase model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Firebase model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackFirebaseModel) }
    }

    suspend fun generateReply(
        prompt: String,
        history: List<ChatMessage>,
        vaultState: ApiVaultState,
        onStreamPartial: (String) -> Unit = {}
    ): AiResponsePayload {
        val provider = vaultState.activeProvider
        val config = vaultState.providerConfigs[provider] ?: ProviderConfig()

        if (provider.requiresApiKey && config.apiKey.isBlank()) {
            throw IllegalStateException(
                "${provider.displayName} is selected, but no API key is saved. Open API Vault to enter your key or switch to Built-in Gemini."
            )
        }

        val rawText = when (provider) {
            AiProvider.BUILT_IN_GEMINI -> generateViaFirebase(prompt, history, onStreamPartial)
            AiProvider.GEMINI_API -> generateViaGeminiRest(prompt, history, config)
            AiProvider.ANTHROPIC -> generateViaAnthropic(prompt, history, config)
            AiProvider.OPENAI,
            AiProvider.GROQ,
            AiProvider.OPENROUTER,
            AiProvider.DEEPSEEK -> generateViaOpenAiCompatible(prompt, history, provider, config)
            AiProvider.CUSTOM_LLM -> generateViaCustomApi(prompt, history, config)
        }

        return parseAiResponseWithAction(rawText)
    }

    private suspend fun generateViaFirebase(
        prompt: String,
        history: List<ChatMessage>,
        onStreamPartial: (String) -> Unit
    ): String {
        val firebaseHistory = history
            .filter { it.role == "user" || it.role == "assistant" }
            .takeLast(8)
            .map { msg ->
                val role = if (msg.role == "user") "user" else "model"
                content(role) { text(msg.content) }
            }

        return runFirebaseWithFallback { model ->
            val chat = model.startChat(history = firebaseHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamPartial(stripActionTagForDisplay(buffer.toString()))
                }
            }
            buffer.toString()
        }
    }

    private suspend fun generateViaGeminiRest(
        prompt: String,
        history: List<ChatMessage>,
        config: ProviderConfig
    ): String = withContext(Dispatchers.IO) {
        val baseUrl = config.baseUrl.ifBlank { AiProvider.GEMINI_API.defaultBaseUrl }.trimEnd('/')
        val model = config.modelName.ifBlank { AiProvider.GEMINI_API.defaultModel }
        val url = "$baseUrl/models/$model:generateContent"

        val contentsArray = JSONArray()
        history.filter { it.role == "user" || it.role == "assistant" }.takeLast(6).forEach { msg ->
            contentsArray.put(
                JSONObject().apply {
                    put("role", if (msg.role == "user") "user" else "model")
                    put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                }
            )
        }
        contentsArray.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            }
        )

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", janiSystemPrompt)))
            )
            put("contents", contentsArray)
        }

        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("x-goog-api-key", config.apiKey.trim())
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gemini API HTTP ${resp.code}: ${extractApiError(body)}")
            }
            val json = JSONObject(body)
            val candidates = json.optJSONArray("candidates")
            val text = candidates?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
            text.ifBlank { throw IllegalStateException("Gemini API returned empty text.") }
        }
    }

    private suspend fun generateViaOpenAiCompatible(
        prompt: String,
        history: List<ChatMessage>,
        provider: AiProvider,
        config: ProviderConfig
    ): String = withContext(Dispatchers.IO) {
        val url = config.baseUrl.ifBlank { provider.defaultBaseUrl }
        val model = config.modelName.ifBlank { provider.defaultModel }

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", janiSystemPrompt))
            history.filter { it.role == "user" || it.role == "assistant" }.takeLast(8).forEach { msg ->
                put(JSONObject().put("role", msg.role).put("content", msg.content))
            }
            put(JSONObject().put("role", "user").put("content", prompt))
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.7)
        }

        val headerName = config.headerName.ifBlank { "Authorization" }
        val headerVal = "${config.headerPrefix}${config.apiKey.trim()}"

        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader(headerName, headerVal)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("${provider.shortLabel} HTTP ${resp.code}: ${extractApiError(body)}")
            }
            extractOpenAiOrGenericText(body)
        }
    }

    private suspend fun generateViaAnthropic(
        prompt: String,
        history: List<ChatMessage>,
        config: ProviderConfig
    ): String = withContext(Dispatchers.IO) {
        val url = config.baseUrl.ifBlank { AiProvider.ANTHROPIC.defaultBaseUrl }
        val model = config.modelName.ifBlank { AiProvider.ANTHROPIC.defaultModel }

        val messages = JSONArray().apply {
            history.filter { it.role == "user" || it.role == "assistant" }.takeLast(8).forEach { msg ->
                put(JSONObject().put("role", msg.role).put("content", msg.content))
            }
            put(JSONObject().put("role", "user").put("content", prompt))
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("max_tokens", 1024)
            put("system", janiSystemPrompt)
            put("messages", messages)
        }

        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("x-api-key", config.apiKey.trim())
            .addHeader("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Claude HTTP ${resp.code}: ${extractApiError(body)}")
            }
            val json = JSONObject(body)
            val contentArr = json.optJSONArray("content")
            val text = contentArr?.optJSONObject(0)?.optString("text").orEmpty()
            text.ifBlank { throw IllegalStateException("Claude returned empty response.") }
        }
    }

    private suspend fun generateViaCustomApi(
        prompt: String,
        history: List<ChatMessage>,
        config: ProviderConfig
    ): String = withContext(Dispatchers.IO) {
        val url = config.baseUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw IllegalArgumentException("Custom API URL must start with https:// or http://")
        }
        val model = config.modelName.ifBlank { "default" }
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", janiSystemPrompt))
            history.filter { it.role == "user" || it.role == "assistant" }.takeLast(6).forEach { msg ->
                put(JSONObject().put("role", msg.role).put("content", msg.content))
            }
            put(JSONObject().put("role", "user").put("content", prompt))
        }
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("prompt", prompt)
            put("input", prompt)
        }

        val builder = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))

        val headerName = config.headerName.trim()
        if (headerName.isNotEmpty() && config.apiKey.isNotBlank()) {
            builder.addHeader(headerName, "${config.headerPrefix}${config.apiKey.trim()}")
        }

        httpClient.newCall(builder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Custom API HTTP ${resp.code}: ${extractApiError(body)}")
            }
            extractOpenAiOrGenericText(body)
        }
    }

    suspend fun testWebApi(entry: WebApiEntry, overridePrompt: String? = null): WebApiTestResult =
        withContext(Dispatchers.IO) {
            runCatching {
                var targetUrl = entry.url.trim()
                if (entry.queryParamKey.isNotBlank() && entry.apiKey.isNotBlank()) {
                    val sep = if ("?" in targetUrl) "&" else "?"
                    targetUrl = "$targetUrl$sep${entry.queryParamKey.trim()}=${entry.apiKey.trim()}"
                }

                val builder = Request.Builder().url(targetUrl)
                if (entry.authHeaderName.isNotBlank() && entry.apiKey.isNotBlank()) {
                    builder.addHeader(
                        entry.authHeaderName.trim(),
                        "${entry.authPrefix}${entry.apiKey.trim()}"
                    )
                }

                if (entry.method.equals("POST", ignoreCase = true)) {
                    val rawBody = when {
                        overridePrompt != null && entry.bodyTemplate.contains("{{prompt}}") ->
                            entry.bodyTemplate.replace("{{prompt}}", overridePrompt)
                        entry.bodyTemplate.isNotBlank() -> entry.bodyTemplate
                        else -> JSONObject().put("query", overridePrompt ?: "ping").toString()
                    }
                    builder.addHeader("Content-Type", "application/json")
                    builder.post(rawBody.toRequestBody(jsonMediaType))
                } else {
                    builder.get()
                }

                httpClient.newCall(builder.build()).execute().use { resp ->
                    val text = resp.body?.string().orEmpty().take(1500)
                    WebApiTestResult(
                        success = resp.isSuccessful,
                        statusCode = resp.code,
                        responseBody = text.ifBlank { "(Empty body)" }
                    )
                }
            }.getOrElse { e ->
                WebApiTestResult(
                    success = false,
                    statusCode = 0,
                    responseBody = e.localizedMessage ?: "Network request failed."
                )
            }
        }

    suspend fun fetchRemoteCommand(url: String, apiKey: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder().url(url.trim()).get()
                if (apiKey.isNotBlank()) {
                    builder.addHeader("Authorization", "Bearer ${apiKey.trim()}")
                }
                httpClient.newCall(builder.build()).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("Remote endpoint HTTP ${resp.code}")
                    }
                    extractOpenAiOrGenericText(body, fallbackRaw = body)
                }
            }
        }

    private fun extractOpenAiOrGenericText(body: String, fallbackRaw: String? = null): String {
        val trimmed = body.trim()
        if (!trimmed.startsWith("{")) return trimmed.ifBlank { fallbackRaw.orEmpty() }
        val json = runCatching { JSONObject(trimmed) }.getOrNull() ?: return trimmed

        // Standard OpenAI / Groq / OpenRouter / DeepSeek
        val choices = json.optJSONArray("choices")
        val openAiText = choices?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?.takeIf { it.isNotBlank() }
        if (openAiText != null) return openAiText

        // Common generic keys
        for (key in listOf("command", "text", "response", "reply", "output", "answer", "message", "result")) {
            val v = json.optString(key)
            if (v.isNotBlank()) return v
        }
        return fallbackRaw ?: trimmed
    }

    private fun extractApiError(body: String): String {
        return runCatching {
            val json = JSONObject(body)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: body.take(220)
        }.getOrDefault(body.take(220))
    }

    private fun stripActionTagForDisplay(raw: String): String {
        val idx = raw.indexOf("[[ACTION:")
        return if (idx >= 0) raw.substring(0, idx).trim() else raw.trim()
    }

    fun parseAiResponseWithAction(raw: String): AiResponsePayload {
        val regex = Regex("\\[\\[ACTION:(\\{.*?\\})\\]\\]", RegexOption.DOT_MATCHES_ALL)
        val match = regex.find(raw)
        val cleanText = raw.replace(regex, "").trim().ifBlank { "Command processed." }
        if (match == null) return AiResponsePayload(cleanText, null)

        val jsonStr = match.groupValues[1]
        val action = runCatching {
            val obj = JSONObject(jsonStr)
            when (obj.optString("type").uppercase()) {
                "FLASHLIGHT" -> DeviceAction.Flashlight(
                    if (obj.has("enabled")) obj.optBoolean("enabled") else null
                )
                "LOCK_SCREEN" -> DeviceAction.LockScreen
                "OPEN_APP" -> DeviceAction.OpenApp(obj.optString("appName"))
                "SET_ALARM" -> DeviceAction.SetAlarm(
                    hour = obj.optInt("hour", 7),
                    minute = obj.optInt("minute", 0),
                    label = obj.optString("label", "JANI AI Alarm")
                )
                "SET_TIMER" -> DeviceAction.SetTimer(
                    seconds = obj.optInt("seconds", 60),
                    label = obj.optString("label", "JANI Timer")
                )
                "SET_VOLUME" -> DeviceAction.SetVolume(
                    percent = obj.optInt("percent", 50),
                    stream = obj.optString("stream", "media")
                )
                "SET_BRIGHTNESS" -> DeviceAction.SetBrightness(obj.optInt("percent", 70))
                "SEND_SMS" -> DeviceAction.SendSms(
                    recipient = obj.optString("to"),
                    message = obj.optString("message")
                )
                "SEND_WHATSAPP" -> DeviceAction.SendWhatsApp(
                    phoneOrQuery = obj.optString("to"),
                    message = obj.optString("message")
                )
                "DIAL" -> DeviceAction.Dial(obj.optString("number"))
                "OPEN_SETTINGS" -> DeviceAction.OpenSettings(obj.optString("panel", "main"))
                "OPEN_URL" -> DeviceAction.OpenUrl(obj.optString("url"))
                "CALL_WEB_API" -> DeviceAction.CallWebApi(obj.optString("apiName"))
                else -> null
            }
        }.getOrNull()

        return AiResponsePayload(displayText = cleanText, action = action)
    }

    /**
     * Instant local intent parser for immediate offline/fast execution if user triggers quick commands
     * without waiting, or if offline.
     */
    fun tryLocalQuickCommand(input: String): DeviceAction? {
        val text = input.trim().lowercase()
        return when {
            text == "flash on" || text == "flashlight on" || text == "torch on" || text == "flash on karo" ->
                DeviceAction.Flashlight(true)
            text == "flash off" || text == "flashlight off" || text == "torch off" || text == "flash off karo" ->
                DeviceAction.Flashlight(false)
            text == "lock" || text == "lock phone" || text == "lock screen" || text == "mobile lock karo" ->
                DeviceAction.LockScreen
            text.startsWith("open ") && !text.contains("http") -> {
                val app = input.trim().substringAfter(" ").trim()
                if (app in listOf("wifi", "wi-fi", "bluetooth", "display", "sound", "battery", "settings")) {
                    DeviceAction.OpenSettings(app)
                } else {
                    DeviceAction.OpenApp(app)
                }
            }
            text.startsWith("brightness ") -> {
                val pct = Regex("(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()
                if (pct != null) DeviceAction.SetBrightness(pct) else null
            }
            text.startsWith("volume ") -> {
                val pct = Regex("(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()
                if (pct != null) DeviceAction.SetVolume(pct) else null
            }
            else -> null
        }
    }
}
