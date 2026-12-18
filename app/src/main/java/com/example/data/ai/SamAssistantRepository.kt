package com.example.data.ai

import android.content.Context
import com.example.data.local.AiConfig
import com.example.data.local.AiMessageEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MessageSender
import com.example.data.local.MessageType
import kotlinx.coroutines.flow.StateFlow

private const val MAX_HISTORY_MESSAGES = 24
private const val AI_RATE_LIMIT_WINDOW_MS = 60_000L
private const val AI_RATE_LIMIT_MAX_CALLS = 15

enum class AiMessageAction(
    val label: String,
    val instruction: String,
    val canInsertReply: Boolean,
) {
    ASK(
        label = "Ask AI about this",
        instruction = "Answer or explain the key question/topic in this message clearly and concisely in the user's language.",
        canInsertReply = true,
    ),
    SUMMARIZE(
        label = "Summarize",
        instruction = "Summarize the following message into concise bullet points in the same language:",
        canInsertReply = false,
    ),
    TRANSLATE_BN(
        label = "Translate to Bengali",
        instruction = "Translate the following message into natural, fluent Bengali (বাংলা):",
        canInsertReply = true,
    ),
    TRANSLATE_EN(
        label = "Translate to English",
        instruction = "Translate the following message into clear, natural English:",
        canInsertReply = true,
    ),
    REWRITE_POLITE(
        label = "Rewrite politely",
        instruction = "Rewrite this message to sound polite, warm, and professional in its original language:",
        canInsertReply = true,
    ),
    FIX_GRAMMAR(
        label = "Fix grammar",
        instruction = "Fix spelling and grammar in this message while keeping the original meaning and language:",
        canInsertReply = true,
    ),
    GENERATE_REPLY(
        label = "Generate reply draft",
        instruction = "Draft a short, helpful, natural reply to this message in the same language. Output only the reply text:",
        canInsertReply = true,
    ),
    MAKE_SHORTER(
        label = "Make shorter",
        instruction = "Condense this message so it is short and crisp while preserving key info:",
        canInsertReply = true,
    ),
}

data class AiGenerationResult(
    val text: String,
    val providerId: AiProviderId,
    val providerDisplayName: String,
    val modelUsed: String,
    val latencyMs: Long,
)

/**
 * Facade over [AIProviderManager] enforcing client-side rate limiting and translating
 * Room entities / in-chat tools into provider-independent [AiChatRequest] objects.
 */
class SamAssistantRepository(
    appContext: Context,
    private val providerManager: AIProviderManager = AIProviderManager(appContext),
) {
    private val requestTimestamps = ArrayDeque<Long>()

    val providerStatuses: StateFlow<Map<AiProviderId, ProviderRuntimeStatus>> =
        providerManager.providerStatuses

    val currentProviderId: StateFlow<AiProviderId?> =
        providerManager.currentProviderId

    val lastUsedProviderId: StateFlow<AiProviderId?> =
        providerManager.lastUsedProviderId

    fun syncConfigs(config: AiConfig) {
        providerManager.syncConfigs(config.toProviderConfigList())
    }

    private fun checkClientRateLimit() {
        val now = System.currentTimeMillis()
        synchronized(requestTimestamps) {
            while (requestTimestamps.isNotEmpty() && now - requestTimestamps.first() > AI_RATE_LIMIT_WINDOW_MS) {
                requestTimestamps.removeFirst()
            }
            if (requestTimestamps.size >= AI_RATE_LIMIT_MAX_CALLS) {
                val waitSec = ((AI_RATE_LIMIT_WINDOW_MS - (now - requestTimestamps.first())) / 1000L).coerceAtLeast(1L)
                throw AiProviderException(
                    providerId = AiProviderId.GEMINI,
                    errorKind = AiErrorKind.RATE_LIMITED,
                    httpStatus = 429,
                    retryAfterSeconds = waitSec,
                    message = "Local rate limit reached. Please wait ${waitSec}s before sending another prompt.",
                )
            }
            requestTimestamps.addLast(now)
        }
    }

    suspend fun streamReply(
        historyMessages: List<MessageEntity>,
        userText: String,
        imageUri: String? = null,
        userName: String = "User",
        config: AiConfig = AiConfig(),
        onStreamingChunk: (String) -> Unit,
    ): AiGenerationResult {
        val turns = historyMessages
            .filter { it.text.isNotBlank() && !it.isDeletedForEveryone }
            .takeLast(MAX_HISTORY_MESSAGES)
            .map { msg ->
                val role = if (msg.sender == MessageSender.ME) "user" else "assistant"
                val text = if (msg.type == MessageType.IMAGE && msg.text.isBlank()) "[Shared an image]" else msg.text
                AiTurn(role = role, text = text)
            }
        return executeFailover(
            turns = turns,
            userText = userText,
            imageUri = imageUri,
            userName = userName,
            config = config,
            onStreamingChunk = onStreamingChunk,
        )
    }

    suspend fun streamAiConversation(
        historyMessages: List<AiMessageEntity>,
        userText: String,
        imageUri: String? = null,
        userName: String = "User",
        config: AiConfig,
        onStreamingChunk: (String) -> Unit,
    ): AiGenerationResult {
        val turns = historyMessages
            .filter { it.text.isNotBlank() }
            .takeLast(MAX_HISTORY_MESSAGES)
            .map { msg ->
                val role = if (msg.role == "user") "user" else "assistant"
                AiTurn(role = role, text = msg.text)
            }
        return executeFailover(
            turns = turns,
            userText = userText,
            imageUri = imageUri,
            userName = userName,
            config = config,
            onStreamingChunk = onStreamingChunk,
        )
    }

    suspend fun transformMessageText(
        action: AiMessageAction,
        messageText: String,
        config: AiConfig,
        userName: String = "User",
    ): AiGenerationResult {
        val prompt = "${action.instruction}\n\n\"\"\"\n${messageText.trim()}\n\"\"\""
        return executeFailover(
            turns = emptyList(),
            userText = prompt,
            imageUri = null,
            userName = userName,
            config = config,
            onStreamingChunk = {},
        )
    }

    suspend fun testProviderConnection(
        providerId: AiProviderId,
        config: AiConfig,
    ): ProviderHealthResult {
        val item = config.toProviderConfigList().firstOrNull { it.providerId == providerId }
            ?: ProviderConfigItem(providerId)
        return providerManager.testProviderConnection(item)
    }

    private suspend fun executeFailover(
        turns: List<AiTurn>,
        userText: String,
        imageUri: String?,
        userName: String,
        config: AiConfig,
        onStreamingChunk: (String) -> Unit,
    ): AiGenerationResult {
        checkClientRateLimit()
        val res = providerManager.generateWithFailover(
            request = AiChatRequest(
                turns = turns,
                userText = userText,
                imageUri = imageUri,
                userName = userName,
            ),
            configs = config.toProviderConfigList(),
            onStreamingChunk = onStreamingChunk,
        )
        return AiGenerationResult(
            text = res.text,
            providerId = res.providerId,
            providerDisplayName = res.providerDisplayName,
            modelUsed = res.modelUsed,
            latencyMs = res.latencyMs,
        )
    }
}
