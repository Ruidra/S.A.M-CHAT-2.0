package com.example.data.ai

import com.google.firebase.ai.type.ThinkingLevel

enum class AiProviderId(
    val id: String,
    val displayName: String,
    val defaultModel: String,
    val isCloudExternal: Boolean,
) {
    GEMINI("gemini", "Google Gemini", "gemini-4-hydrogen", true),
    GROQ("groq", "Groq", "llama-3.3-70b-versatile", true),
    OPENROUTER("openrouter", "OpenRouter (Free)", "meta-llama/llama-3.3-70b-instruct:free", true),
    OLLAMA("ollama", "Ollama (Local PC)", "llama3.2", false),
    ;

    companion object {
        val DEFAULT_PRIORITY: List<AiProviderId> = listOf(GEMINI, GROQ, OPENROUTER, OLLAMA)

        fun fromId(raw: String): AiProviderId? = entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) }
    }
}

data class FreeGeminiModelOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val thinkingLevel: ThinkingLevel,
)

val FREE_GEMINI_MODELS = listOf(
    FreeGeminiModelOption(
        id = "gemini-4-hydrogen",
        label = "Gemini 4 Hydrogen",
        subtitle = "Primary free balanced model",
        thinkingLevel = ThinkingLevel.LOW,
    ),
    FreeGeminiModelOption(
        id = "gemini-3.5-flash-lite",
        label = "Gemini 3.5 Flash Lite",
        subtitle = "Fast high-quota free model",
        thinkingLevel = ThinkingLevel.MINIMAL,
    ),
    FreeGeminiModelOption(
        id = "gemini-3.8-flash",
        label = "Gemini 3.8 Flash",
        subtitle = "Reasoning & coding (free tier)",
        thinkingLevel = ThinkingLevel.LOW,
    ),
)

val FREE_GROQ_MODELS = listOf(
    "llama-3.3-70b-versatile",
    "llama-3.1-8b-instant",
    "gemma2-9b-it",
)

val FREE_OPENROUTER_MODELS = listOf(
    "meta-llama/llama-3.3-70b-instruct:free",
    "google/gemma-3-27b-it:free",
    "qwen/qwen-2.5-72b-instruct:free",
)

enum class AiErrorKind {
    RATE_LIMITED,
    SERVER_UNAVAILABLE,
    NETWORK_OR_TIMEOUT,
    INVALID_API_KEY,
    MODEL_UNAVAILABLE,
    INVALID_USER_INPUT,
    NOT_CONFIGURED,
}

enum class ProviderConnectionState(val label: String) {
    UNKNOWN("Ready"),
    CONNECTED("Connected"),
    RATE_LIMITED("Rate limited"),
    UNAVAILABLE("Unavailable"),
    INVALID_KEY("Auth / Key error"),
    DISABLED("Disabled"),
    NOT_CONFIGURED("Not configured"),
}

data class AiTurn(
    val role: String, // "user" or "assistant"
    val text: String,
)

data class AiChatRequest(
    val turns: List<AiTurn>,
    val userText: String,
    val imageUri: String? = null,
    val userName: String = "User",
    val systemPrompt: String = DEFAULT_SAM_SYSTEM_PROMPT,
    val timeoutMs: Long = 25_000L,
)

data class AiProviderOutput(
    val text: String,
    val modelUsed: String,
)

data class AiAttemptRecord(
    val providerId: AiProviderId,
    val modelUsed: String,
    val errorKind: AiErrorKind,
    val httpStatus: Int? = null,
    val message: String,
    val retryAfterSeconds: Long? = null,
)

data class AiChatResponse(
    val text: String,
    val providerId: AiProviderId,
    val providerDisplayName: String,
    val modelUsed: String,
    val latencyMs: Long,
    val attempts: List<AiAttemptRecord> = emptyList(),
)

class AiProviderException(
    val providerId: AiProviderId,
    val errorKind: AiErrorKind,
    val httpStatus: Int? = null,
    val retryAfterSeconds: Long? = null,
    override val message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

class AiAllProvidersFailedException(
    val attempts: List<AiAttemptRecord>,
    override val message: String,
) : Exception(message)

data class ProviderConfigItem(
    val providerId: AiProviderId,
    val enabled: Boolean = true,
    val priorityIndex: Int = providerId.ordinal,
    val modelName: String = providerId.defaultModel,
    val ollamaBaseUrl: String = "http://192.168.1.100:11434",
)

data class ProviderRuntimeStatus(
    val providerId: AiProviderId,
    val enabled: Boolean,
    val priorityIndex: Int,
    val modelName: String,
    val connectionState: ProviderConnectionState = if (enabled) ProviderConnectionState.UNKNOWN else ProviderConnectionState.DISABLED,
    val lastSuccessAtMs: Long? = null,
    val lastLatencyMs: Long? = null,
    val lastError: String? = null,
)

data class ProviderHealthResult(
    val ok: Boolean,
    val state: ProviderConnectionState,
    val message: String,
    val availableModels: List<String> = emptyList(),
)

interface AiProvider {
    val id: AiProviderId
    val displayName: String

    suspend fun generateChat(
        request: AiChatRequest,
        config: ProviderConfigItem,
        onStreamingChunk: (String) -> Unit,
    ): AiProviderOutput

    suspend fun testConnection(config: ProviderConfigItem): ProviderHealthResult
}

const val MAX_AI_USER_INPUT_CHARS = 16_000

const val DEFAULT_SAM_SYSTEM_PROMPT =
    "You are S.A.M AI, the friendly, intelligent personal AI assistant inside S.A.M-CHAT, " +
        "a privacy-first mobile messenger app. " +
        "Always reply in the same language the user writes in — if the user writes in Bengali (বাংলা), " +
        "reply in natural, warm, fluent Bengali; if in English or Banglish, reply naturally to match. " +
        "Format code blocks with triple backticks when sharing code. " +
        "Keep responses clear, accurate, and easy to read on mobile."
