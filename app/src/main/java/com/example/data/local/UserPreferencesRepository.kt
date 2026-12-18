package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.ai.AiProviderId
import com.example.data.ai.ProviderConfigItem
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sam_chat_prefs")

data class AiConfig(
    val priorityOrder: List<AiProviderId> = AiProviderId.DEFAULT_PRIORITY,
    val geminiEnabled: Boolean = true,
    val groqEnabled: Boolean = true,
    val openRouterEnabled: Boolean = true,
    val ollamaEnabled: Boolean = true,
    val geminiModel: String = AiProviderId.GEMINI.defaultModel,
    val groqModel: String = AiProviderId.GROQ.defaultModel,
    val openRouterModel: String = AiProviderId.OPENROUTER.defaultModel,
    val ollamaBaseUrl: String = "http://192.168.1.100:11434",
    val ollamaModel: String = AiProviderId.OLLAMA.defaultModel,
    val voiceResponseEnabled: Boolean = false,
    val privateMessageAiConsentGranted: Boolean = false,
    val totalRequests: Int = 0,
    val totalCharsGenerated: Long = 0L,
    val lastLatencyMs: Long = 0L,
) {
    fun isEnabled(id: AiProviderId): Boolean = when (id) {
        AiProviderId.GEMINI -> geminiEnabled
        AiProviderId.GROQ -> groqEnabled
        AiProviderId.OPENROUTER -> openRouterEnabled
        AiProviderId.OLLAMA -> ollamaEnabled
    }

    fun modelFor(id: AiProviderId): String = when (id) {
        AiProviderId.GEMINI -> geminiModel
        AiProviderId.GROQ -> groqModel
        AiProviderId.OPENROUTER -> openRouterModel
        AiProviderId.OLLAMA -> ollamaModel
    }

    fun toProviderConfigList(): List<ProviderConfigItem> {
        val normalizedOrder = (priorityOrder + AiProviderId.DEFAULT_PRIORITY).distinct()
        return normalizedOrder.mapIndexed { index, id ->
            ProviderConfigItem(
                providerId = id,
                enabled = isEnabled(id),
                priorityIndex = index,
                modelName = modelFor(id),
                ollamaBaseUrl = ollamaBaseUrl,
            )
        }
    }
}

data class UserProfile(
    val id: String = "",
    val name: String = "",
    val phoneE164: String = "",
    val about: String = "Hey there! I am using S.A.M CHAT.",
) {
    val isLoggedIn: Boolean get() = name.isNotBlank()
}

data class UserPrefsState(
    val profile: UserProfile = UserProfile(),
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val aiConfig: AiConfig = AiConfig(),
    val readReceiptsEnabled: Boolean = true,
    val defaultDisappearingHours: Int = 0,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val USER_ID = stringPreferencesKey("user_id")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_PHONE_E164 = stringPreferencesKey("user_phone_e164")
        val USER_ABOUT = stringPreferencesKey("user_about")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val READ_RECEIPTS_ENABLED = booleanPreferencesKey("read_receipts_enabled")
        val DEFAULT_DISAPPEARING_HOURS = intPreferencesKey("default_disappearing_hours")

        val AI_PRIORITY_ORDER = stringPreferencesKey("ai_priority_order")
        val GEMINI_ENABLED = booleanPreferencesKey("gemini_enabled")
        val GROQ_ENABLED = booleanPreferencesKey("groq_enabled")
        val OPENROUTER_ENABLED = booleanPreferencesKey("openrouter_enabled")
        val OLLAMA_ENABLED = booleanPreferencesKey("ollama_enabled")

        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val GROQ_MODEL = stringPreferencesKey("groq_model")
        val OPENROUTER_MODEL = stringPreferencesKey("openrouter_model")
        val OLLAMA_URL = stringPreferencesKey("ollama_url")
        val OLLAMA_MODEL = stringPreferencesKey("ollama_model")

        val AI_VOICE_REPLY = booleanPreferencesKey("ai_voice_reply")
        val AI_PRIVATE_CONSENT = booleanPreferencesKey("ai_private_consent")
        val AI_TOTAL_REQUESTS = intPreferencesKey("ai_total_requests")
        val AI_TOTAL_CHARS = longPreferencesKey("ai_total_chars")
        val AI_LAST_LATENCY = longPreferencesKey("ai_last_latency")
    }

    val userPrefsFlow: Flow<UserPrefsState> = context.dataStore.data.map { prefs ->
        val name = prefs[Keys.USER_NAME].orEmpty()
        val id = prefs[Keys.USER_ID].orEmpty()
        val phone = prefs[Keys.USER_PHONE_E164].orEmpty()
        val about = prefs[Keys.USER_ABOUT].orEmpty().ifBlank { "Hey there! I am using S.A.M CHAT." }
        val theme = when (prefs[Keys.THEME_MODE]) {
            ThemeMode.DARK.name -> ThemeMode.DARK
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            else -> ThemeMode.AUTO
        }

        val parsedOrder = prefs[Keys.AI_PRIORITY_ORDER]
            ?.split(",")
            ?.mapNotNull { AiProviderId.fromId(it) }
            .orEmpty()
        val fullOrder = (parsedOrder + AiProviderId.DEFAULT_PRIORITY).distinct()

        UserPrefsState(
            profile = UserProfile(id = id, name = name, phoneE164 = phone, about = about),
            themeMode = theme,
            aiConfig = AiConfig(
                priorityOrder = fullOrder,
                geminiEnabled = prefs[Keys.GEMINI_ENABLED] ?: true,
                groqEnabled = prefs[Keys.GROQ_ENABLED] ?: true,
                openRouterEnabled = prefs[Keys.OPENROUTER_ENABLED] ?: true,
                ollamaEnabled = prefs[Keys.OLLAMA_ENABLED] ?: true,
                geminiModel = prefs[Keys.GEMINI_MODEL].orEmpty().ifBlank { AiProviderId.GEMINI.defaultModel },
                groqModel = prefs[Keys.GROQ_MODEL].orEmpty().ifBlank { AiProviderId.GROQ.defaultModel },
                openRouterModel = prefs[Keys.OPENROUTER_MODEL].orEmpty().ifBlank { AiProviderId.OPENROUTER.defaultModel },
                ollamaBaseUrl = prefs[Keys.OLLAMA_URL].orEmpty().ifBlank { "http://192.168.1.100:11434" },
                ollamaModel = prefs[Keys.OLLAMA_MODEL].orEmpty().ifBlank { AiProviderId.OLLAMA.defaultModel },
                voiceResponseEnabled = prefs[Keys.AI_VOICE_REPLY] ?: false,
                privateMessageAiConsentGranted = prefs[Keys.AI_PRIVATE_CONSENT] ?: false,
                totalRequests = prefs[Keys.AI_TOTAL_REQUESTS] ?: 0,
                totalCharsGenerated = prefs[Keys.AI_TOTAL_CHARS] ?: 0L,
                lastLatencyMs = prefs[Keys.AI_LAST_LATENCY] ?: 0L,
            ),
            readReceiptsEnabled = prefs[Keys.READ_RECEIPTS_ENABLED] ?: true,
            defaultDisappearingHours = prefs[Keys.DEFAULT_DISAPPEARING_HOURS] ?: 0,
        )
    }

    suspend fun saveLogin(name: String, handle: String, phoneE164: String = "") {
        val cleanName = name.trim()
        val cleanHandle = handle.trim().ifEmpty { "u_${cleanName.lowercase().replace(" ", "").take(8)}" }
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = cleanName
            prefs[Keys.USER_ID] = cleanHandle
            if (phoneE164.isNotBlank()) {
                prefs[Keys.USER_PHONE_E164] = phoneE164
            }
        }
    }

    suspend fun updateProfile(name: String, about: String, phoneE164: String) {
        context.dataStore.edit { prefs ->
            if (name.isNotBlank()) prefs[Keys.USER_NAME] = name.trim()
            prefs[Keys.USER_ABOUT] = about.trim()
            prefs[Keys.USER_PHONE_E164] = phoneE164.trim()
        }
    }

    suspend fun updateAiConfig(config: AiConfig) {
        val fullOrder = (config.priorityOrder + AiProviderId.DEFAULT_PRIORITY).distinct()
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_PRIORITY_ORDER] = fullOrder.joinToString(",") { it.id }
            prefs[Keys.GEMINI_ENABLED] = config.geminiEnabled
            prefs[Keys.GROQ_ENABLED] = config.groqEnabled
            prefs[Keys.OPENROUTER_ENABLED] = config.openRouterEnabled
            prefs[Keys.OLLAMA_ENABLED] = config.ollamaEnabled
            prefs[Keys.GEMINI_MODEL] = config.geminiModel.trim().ifBlank { AiProviderId.GEMINI.defaultModel }
            prefs[Keys.GROQ_MODEL] = config.groqModel.trim().ifBlank { AiProviderId.GROQ.defaultModel }
            val safeOrModel = config.openRouterModel.trim().let {
                if (it.endsWith(":free", ignoreCase = true)) it else AiProviderId.OPENROUTER.defaultModel
            }
            prefs[Keys.OPENROUTER_MODEL] = safeOrModel
            prefs[Keys.OLLAMA_URL] = config.ollamaBaseUrl.trim().trimEnd('/').ifBlank { "http://192.168.1.100:11434" }
            prefs[Keys.OLLAMA_MODEL] = config.ollamaModel.trim().ifBlank { AiProviderId.OLLAMA.defaultModel }
            prefs[Keys.AI_VOICE_REPLY] = config.voiceResponseEnabled
        }
    }

    suspend fun setPrivateMessageAiConsent(granted: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_PRIVATE_CONSENT] = granted
        }
    }

    suspend fun recordAiUsage(charsGenerated: Int, latencyMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_TOTAL_REQUESTS] = (prefs[Keys.AI_TOTAL_REQUESTS] ?: 0) + 1
            prefs[Keys.AI_TOTAL_CHARS] = (prefs[Keys.AI_TOTAL_CHARS] ?: 0L) + charsGenerated.toLong()
            prefs[Keys.AI_LAST_LATENCY] = latencyMs
        }
    }

    suspend fun logout() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.USER_NAME)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_PHONE_E164)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setReadReceiptsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.READ_RECEIPTS_ENABLED] = enabled
        }
    }

    suspend fun setDefaultDisappearingHours(hours: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_DISAPPEARING_HOURS] = hours
        }
    }
}
