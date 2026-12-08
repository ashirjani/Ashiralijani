package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.janiDataStore: DataStore<Preferences> by preferencesDataStore(name = "jani_hud_vault")

class ApiVaultRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val PROVIDER_CONFIGS_JSON = stringPreferencesKey("provider_configs_json")
        val WEB_APIS_JSON = stringPreferencesKey("web_apis_json")
        val REMOTE_CMD_URL = stringPreferencesKey("remote_cmd_url")
        val REMOTE_CMD_KEY = stringPreferencesKey("remote_cmd_key")
        val VOICE_REPLY = booleanPreferencesKey("voice_reply_enabled")
        val LANG_HINT = stringPreferencesKey("lang_hint")
        val NOTES_JSON = stringPreferencesKey("quick_notes_json")
        val LOGS_JSON = stringPreferencesKey("activity_logs_json")
    }

    val vaultState: Flow<ApiVaultState> = context.janiDataStore.data.map { prefs ->
        val providerName = prefs[Keys.ACTIVE_PROVIDER] ?: AiProvider.BUILT_IN_GEMINI.name
        val activeProvider = runCatching { AiProvider.valueOf(providerName) }
            .getOrDefault(AiProvider.BUILT_IN_GEMINI)

        val configs = parseProviderConfigs(prefs[Keys.PROVIDER_CONFIGS_JSON])
        val webApis = parseWebApis(prefs[Keys.WEB_APIS_JSON])

        ApiVaultState(
            activeProvider = activeProvider,
            providerConfigs = configs,
            webApis = webApis,
            remoteCommandEndpoint = prefs[Keys.REMOTE_CMD_URL].orEmpty(),
            remoteCommandApiKey = prefs[Keys.REMOTE_CMD_KEY].orEmpty(),
            voiceReplyEnabled = prefs[Keys.VOICE_REPLY] ?: true,
            assistantLanguageHint = prefs[Keys.LANG_HINT] ?: "Auto (English / Hindi / Urdu)"
        )
    }

    val notesFlow: Flow<List<QuickNote>> = context.janiDataStore.data.map { prefs ->
        parseNotes(prefs[Keys.NOTES_JSON])
    }

    val logsFlow: Flow<List<ActivityLogEntry>> = context.janiDataStore.data.map { prefs ->
        parseLogs(prefs[Keys.LOGS_JSON])
    }

    suspend fun setActiveProvider(provider: AiProvider) {
        context.janiDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROVIDER] = provider.name
        }
    }

    suspend fun saveProviderConfig(provider: AiProvider, config: ProviderConfig) {
        context.janiDataStore.edit { prefs ->
            val current = parseProviderConfigs(prefs[Keys.PROVIDER_CONFIGS_JSON]).toMutableMap()
            current[provider] = config
            prefs[Keys.PROVIDER_CONFIGS_JSON] = serializeProviderConfigs(current)
        }
    }

    suspend fun saveWebApi(entry: WebApiEntry) {
        context.janiDataStore.edit { prefs ->
            val list = parseWebApis(prefs[Keys.WEB_APIS_JSON]).toMutableList()
            val index = list.indexOfFirst { it.id == entry.id }
            if (index >= 0) {
                list[index] = entry
            } else {
                list.add(0, entry)
            }
            prefs[Keys.WEB_APIS_JSON] = serializeWebApis(list)
        }
    }

    suspend fun deleteWebApi(id: String) {
        context.janiDataStore.edit { prefs ->
            val list = parseWebApis(prefs[Keys.WEB_APIS_JSON]).filterNot { it.id == id }
            prefs[Keys.WEB_APIS_JSON] = serializeWebApis(list)
        }
    }

    suspend fun saveRemoteEndpoint(url: String, apiKey: String) {
        context.janiDataStore.edit { prefs ->
            prefs[Keys.REMOTE_CMD_URL] = url.trim()
            prefs[Keys.REMOTE_CMD_KEY] = apiKey.trim()
        }
    }

    suspend fun setVoiceReplyEnabled(enabled: Boolean) {
        context.janiDataStore.edit { prefs ->
            prefs[Keys.VOICE_REPLY] = enabled
        }
    }

    suspend fun addNote(text: String) {
        if (text.isBlank()) return
        context.janiDataStore.edit { prefs ->
            val list = parseNotes(prefs[Keys.NOTES_JSON]).toMutableList()
            list.add(0, QuickNote(id = System.currentTimeMillis().toString(), text = text.trim()))
            prefs[Keys.NOTES_JSON] = serializeNotes(list.take(50))
        }
    }

    suspend fun deleteNote(id: String) {
        context.janiDataStore.edit { prefs ->
            val list = parseNotes(prefs[Keys.NOTES_JSON]).filterNot { it.id == id }
            prefs[Keys.NOTES_JSON] = serializeNotes(list)
        }
    }

    suspend fun appendActivityLog(entry: ActivityLogEntry) {
        context.janiDataStore.edit { prefs ->
            val list = parseLogs(prefs[Keys.LOGS_JSON]).toMutableList()
            list.add(0, entry)
            prefs[Keys.LOGS_JSON] = serializeLogs(list.take(30))
        }
    }

    private fun defaultConfigs(): Map<AiProvider, ProviderConfig> =
        AiProvider.entries.associateWith { provider ->
            ProviderConfig(
                apiKey = "",
                modelName = provider.defaultModel,
                baseUrl = provider.defaultBaseUrl,
                headerName = provider.defaultHeaderName,
                headerPrefix = provider.defaultHeaderPrefix
            )
        }

    private fun parseProviderConfigs(json: String?): Map<AiProvider, ProviderConfig> {
        val result = defaultConfigs().toMutableMap()
        if (json.isNullOrBlank()) return result
        runCatching {
            val root = JSONObject(json)
            AiProvider.entries.forEach { provider ->
                if (root.has(provider.name)) {
                    val obj = root.getJSONObject(provider.name)
                    result[provider] = ProviderConfig(
                        apiKey = obj.optString("apiKey", ""),
                        modelName = obj.optString("modelName", provider.defaultModel)
                            .ifBlank { provider.defaultModel },
                        baseUrl = obj.optString("baseUrl", provider.defaultBaseUrl)
                            .ifBlank { provider.defaultBaseUrl },
                        headerName = obj.optString("headerName", provider.defaultHeaderName),
                        headerPrefix = obj.optString("headerPrefix", provider.defaultHeaderPrefix)
                    )
                }
            }
        }
        return result
    }

    private fun serializeProviderConfigs(configs: Map<AiProvider, ProviderConfig>): String {
        val root = JSONObject()
        configs.forEach { (provider, config) ->
            val obj = JSONObject()
            obj.put("apiKey", config.apiKey)
            obj.put("modelName", config.modelName)
            obj.put("baseUrl", config.baseUrl)
            obj.put("headerName", config.headerName)
            obj.put("headerPrefix", config.headerPrefix)
            root.put(provider.name, obj)
        }
        return root.toString()
    }

    private fun parseWebApis(json: String?): List<WebApiEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                WebApiEntry(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    url = obj.getString("url"),
                    method = obj.optString("method", "GET"),
                    apiKey = obj.optString("apiKey", ""),
                    authHeaderName = obj.optString("authHeaderName", "Authorization"),
                    authPrefix = obj.optString("authPrefix", "Bearer "),
                    queryParamKey = obj.optString("queryParamKey", ""),
                    bodyTemplate = obj.optString("bodyTemplate", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeWebApis(entries: List<WebApiEntry>): String {
        val arr = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject()
            obj.put("id", entry.id)
            obj.put("name", entry.name)
            obj.put("url", entry.url)
            obj.put("method", entry.method)
            obj.put("apiKey", entry.apiKey)
            obj.put("authHeaderName", entry.authHeaderName)
            obj.put("authPrefix", entry.authPrefix)
            obj.put("queryParamKey", entry.queryParamKey)
            obj.put("bodyTemplate", entry.bodyTemplate)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseNotes(json: String?): List<QuickNote> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                QuickNote(
                    id = obj.getString("id"),
                    text = obj.getString("text"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeNotes(notes: List<QuickNote>): String {
        val arr = JSONArray()
        notes.forEach { note ->
            val obj = JSONObject()
            obj.put("id", note.id)
            obj.put("text", note.text)
            obj.put("createdAt", note.createdAt)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseLogs(json: String?): List<ActivityLogEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                ActivityLogEntry(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    detail = obj.getString("detail"),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    isSuccess = obj.optBoolean("isSuccess", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeLogs(logs: List<ActivityLogEntry>): String {
        val arr = JSONArray()
        logs.forEach { log ->
            val obj = JSONObject()
            obj.put("id", log.id)
            obj.put("title", log.title)
            obj.put("detail", log.detail)
            obj.put("timestamp", log.timestamp)
            obj.put("isSuccess", log.isSuccess)
            arr.put(obj)
        }
        return arr.toString()
    }
}
