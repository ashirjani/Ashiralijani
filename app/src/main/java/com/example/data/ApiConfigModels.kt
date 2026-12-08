package com.example.data

enum class AiProvider(
    val displayName: String,
    val shortLabel: String,
    val requiresApiKey: Boolean,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val defaultHeaderName: String,
    val defaultHeaderPrefix: String,
    val suggestedModels: List<String>
) {
    BUILT_IN_GEMINI(
        displayName = "Built-in Gemini (Firebase AI)",
        shortLabel = "Built-in AI",
        requiresApiKey = false,
        defaultBaseUrl = "firebase-ai-logic",
        defaultModel = "gemini-4-hydrogen",
        defaultHeaderName = "",
        defaultHeaderPrefix = "",
        suggestedModels = listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash")
    ),
    GEMINI_API(
        displayName = "Google Gemini API Key",
        shortLabel = "Gemini Key",
        requiresApiKey = true,
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        defaultHeaderName = "x-goog-api-key",
        defaultHeaderPrefix = "",
        suggestedModels = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")
    ),
    OPENAI(
        displayName = "OpenAI / ChatGPT",
        shortLabel = "OpenAI",
        requiresApiKey = true,
        defaultBaseUrl = "https://api.openai.com/v1/chat/completions",
        defaultModel = "gpt-4o-mini",
        defaultHeaderName = "Authorization",
        defaultHeaderPrefix = "Bearer ",
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "o3-mini")
    ),
    ANTHROPIC(
        displayName = "Anthropic Claude",
        shortLabel = "Claude",
        requiresApiKey = true,
        defaultBaseUrl = "https://api.anthropic.com/v1/messages",
        defaultModel = "claude-3-5-sonnet-20241022",
        defaultHeaderName = "x-api-key",
        defaultHeaderPrefix = "",
        suggestedModels = listOf("claude-3-5-sonnet-20241022", "claude-3-5-haiku-20241022")
    ),
    GROQ(
        displayName = "Groq Cloud",
        shortLabel = "Groq",
        requiresApiKey = true,
        defaultBaseUrl = "https://api.groq.com/openai/v1/chat/completions",
        defaultModel = "llama-3.3-70b-versatile",
        defaultHeaderName = "Authorization",
        defaultHeaderPrefix = "Bearer ",
        suggestedModels = listOf("llama-3.3-70b-versatile", "mixtral-8x7b-32768")
    ),
    OPENROUTER(
        displayName = "OpenRouter (Any Model)",
        shortLabel = "OpenRouter",
        requiresApiKey = true,
        defaultBaseUrl = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "openai/gpt-4o-mini",
        defaultHeaderName = "Authorization",
        defaultHeaderPrefix = "Bearer ",
        suggestedModels = listOf("openai/gpt-4o-mini", "anthropic/claude-3.5-sonnet", "google/gemini-2.5-flash")
    ),
    DEEPSEEK(
        displayName = "DeepSeek AI",
        shortLabel = "DeepSeek",
        requiresApiKey = true,
        defaultBaseUrl = "https://api.deepseek.com/v1/chat/completions",
        defaultModel = "deepseek-chat",
        defaultHeaderName = "Authorization",
        defaultHeaderPrefix = "Bearer ",
        suggestedModels = listOf("deepseek-chat", "deepseek-reasoner")
    ),
    CUSTOM_LLM(
        displayName = "Custom Model / Web REST API",
        shortLabel = "Custom API",
        requiresApiKey = true,
        defaultBaseUrl = "https://api.example.com/v1/chat/completions",
        defaultModel = "custom-model",
        defaultHeaderName = "Authorization",
        defaultHeaderPrefix = "Bearer ",
        suggestedModels = listOf("custom-model")
    )
}

data class ProviderConfig(
    val apiKey: String = "",
    val modelName: String = "",
    val baseUrl: String = "",
    val headerName: String = "Authorization",
    val headerPrefix: String = "Bearer "
)

data class WebApiEntry(
    val id: String,
    val name: String,
    val url: String,
    val method: String = "GET",
    val apiKey: String = "",
    val authHeaderName: String = "Authorization",
    val authPrefix: String = "Bearer ",
    val queryParamKey: String = "",
    val bodyTemplate: String = ""
)

data class ActivityLogEntry(
    val id: String,
    val title: String,
    val detail: String,
    val timestamp: Long,
    val isSuccess: Boolean = true
)

data class ChatMessage(
    val id: String,
    val role: String, // "user", "assistant", "system"
    val content: String,
    val actionSummary: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class QuickNote(
    val id: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class ApiVaultState(
    val activeProvider: AiProvider = AiProvider.BUILT_IN_GEMINI,
    val providerConfigs: Map<AiProvider, ProviderConfig> = AiProvider.entries.associateWith { provider ->
        ProviderConfig(
            apiKey = "",
            modelName = provider.defaultModel,
            baseUrl = provider.defaultBaseUrl,
            headerName = provider.defaultHeaderName,
            headerPrefix = provider.defaultHeaderPrefix
        )
    },
    val webApis: List<WebApiEntry> = emptyList(),
    val remoteCommandEndpoint: String = "",
    val remoteCommandApiKey: String = "",
    val voiceReplyEnabled: Boolean = true,
    val assistantLanguageHint: String = "Auto (English / Hindi / Urdu)"
)
