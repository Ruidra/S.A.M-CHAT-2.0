package com.example.data.ai

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.min

private const val TAG = "AIProviderManager"

/**
 * Orchestrates multi-provider AI execution with priority ordering, bounded exponential backoff,
 * Retry-After awareness, invalid-key / invalid-input short-circuiting, and automatic failover:
 *
 * Default order: 1. Gemini -> 2. Groq -> 3. OpenRouter (free) -> 4. Ollama (local PC)
 */
class AIProviderManager(
    private val providers: Map<AiProviderId, AiProvider>,
    private val maxTransientRetriesPerProvider: Int = 1,
    private val baseBackoffMs: Long = 500L,
    private val maxWaitBeforeFailoverMs: Long = 4_000L,
    private val delayFn: suspend (Long) -> Unit = { ms -> delay(ms) },
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    constructor(appContext: Context) : this(
        providers = mapOf(
            AiProviderId.GEMINI to GeminiProvider(appContext),
            AiProviderId.GROQ to GroqProvider(),
            AiProviderId.OPENROUTER to OpenRouterProvider(),
            AiProviderId.OLLAMA to OllamaProvider(),
        )
    )

    private val _providerStatuses = MutableStateFlow(
        AiProviderId.DEFAULT_PRIORITY.associateWith { id ->
            ProviderRuntimeStatus(
                providerId = id,
                enabled = true,
                priorityIndex = id.ordinal,
                modelName = id.defaultModel,
            )
        }
    )
    val providerStatuses: StateFlow<Map<AiProviderId, ProviderRuntimeStatus>> = _providerStatuses.asStateFlow()

    private val _currentProviderId = MutableStateFlow<AiProviderId?>(null)
    val currentProviderId: StateFlow<AiProviderId?> = _currentProviderId.asStateFlow()

    private val _lastUsedProviderId = MutableStateFlow<AiProviderId?>(null)
    val lastUsedProviderId: StateFlow<AiProviderId?> = _lastUsedProviderId.asStateFlow()

    fun syncConfigs(configs: List<ProviderConfigItem>) {
        val byId = configs.associateBy { it.providerId }
        _providerStatuses.update { existing ->
            AiProviderId.DEFAULT_PRIORITY.associateWith { id ->
                val cfg = byId[id] ?: ProviderConfigItem(id)
                val prev = existing[id]
                val nextState = when {
                    !cfg.enabled -> ProviderConnectionState.DISABLED
                    prev?.connectionState == ProviderConnectionState.DISABLED -> ProviderConnectionState.UNKNOWN
                    else -> prev?.connectionState ?: ProviderConnectionState.UNKNOWN
                }
                ProviderRuntimeStatus(
                    providerId = id,
                    enabled = cfg.enabled,
                    priorityIndex = cfg.priorityIndex,
                    modelName = cfg.modelName,
                    connectionState = nextState,
                    lastSuccessAtMs = prev?.lastSuccessAtMs,
                    lastLatencyMs = prev?.lastLatencyMs,
                    lastError = if (!cfg.enabled) null else prev?.lastError,
                )
            }
        }
    }

    suspend fun generateWithFailover(
        request: AiChatRequest,
        configs: List<ProviderConfigItem>,
        onStreamingChunk: (String) -> Unit,
    ): AiChatResponse {
        syncConfigs(configs)

        val cleanUserText = request.userText.trim()
        if (cleanUserText.isEmpty() && request.imageUri.isNullOrBlank()) {
            throw AiProviderException(
                providerId = AiProviderId.GEMINI,
                errorKind = AiErrorKind.INVALID_USER_INPUT,
                httpStatus = 400,
                message = "Please enter a message or attach an image.",
            )
        }
        if (cleanUserText.length > MAX_AI_USER_INPUT_CHARS) {
            throw AiProviderException(
                providerId = AiProviderId.GEMINI,
                errorKind = AiErrorKind.INVALID_USER_INPUT,
                httpStatus = 400,
                message = "Message exceeds the $MAX_AI_USER_INPUT_CHARS character limit.",
            )
        }

        val orderedEnabled = configs
            .filter { it.enabled }
            .sortedBy { it.priorityIndex }

        if (orderedEnabled.isEmpty()) {
            throw AiAllProvidersFailedException(
                attempts = emptyList(),
                message = "All AI providers are disabled. Enable at least one provider in AI Settings.",
            )
        }

        val attempts = mutableListOf<AiAttemptRecord>()

        try {
            for (cfg in orderedEnabled) {
                val provider = providers[cfg.providerId] ?: continue
                _currentProviderId.value = cfg.providerId

                var retryCount = 0
                while (true) {
                    val callStart = clockMs()
                    try {
                        val output = provider.generateChat(
                            request = request,
                            config = cfg,
                            onStreamingChunk = onStreamingChunk,
                        )
                        val latency = (clockMs() - callStart).coerceAtLeast(0L)
                        markProviderSuccess(cfg, output.modelUsed, latency)
                        _lastUsedProviderId.value = cfg.providerId
                        return AiChatResponse(
                            text = output.text,
                            providerId = cfg.providerId,
                            providerDisplayName = provider.displayName,
                            modelUsed = output.modelUsed,
                            latencyMs = latency,
                            attempts = attempts.toList(),
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val mapped = if (e is AiProviderException) {
                            e
                        } else {
                            AiProviderException(
                                providerId = cfg.providerId,
                                errorKind = AiErrorKind.SERVER_UNAVAILABLE,
                                message = e.message ?: "${provider.displayName} failed.",
                                cause = e,
                            )
                        }

                        // Invalid user input MUST NOT retry or switch providers
                        if (mapped.errorKind == AiErrorKind.INVALID_USER_INPUT) {
                            throw mapped
                        }

                        attempts.add(
                            AiAttemptRecord(
                                providerId = cfg.providerId,
                                modelUsed = cfg.modelName,
                                errorKind = mapped.errorKind,
                                httpStatus = mapped.httpStatus,
                                message = mapped.message,
                                retryAfterSeconds = mapped.retryAfterSeconds,
                            )
                        )
                        markProviderFailure(cfg, mapped)
                        // Never log API keys or private message text — only provider ID & error classification
                        Log.w(TAG, "Provider ${cfg.providerId.id} failed (${mapped.errorKind}, HTTP ${mapped.httpStatus})")

                        val canRetryTransient = when (mapped.errorKind) {
                            AiErrorKind.RATE_LIMITED,
                            AiErrorKind.SERVER_UNAVAILABLE,
                            AiErrorKind.NETWORK_OR_TIMEOUT,
                            -> retryCount < maxTransientRetriesPerProvider
                            AiErrorKind.INVALID_API_KEY,
                            AiErrorKind.MODEL_UNAVAILABLE,
                            AiErrorKind.NOT_CONFIGURED,
                            AiErrorKind.INVALID_USER_INPUT,
                            -> false
                        }

                        if (!canRetryTransient) {
                            break // Fail over to next configured provider
                        }

                        val waitMs = computeRetryWaitMs(mapped, retryCount)
                        if (waitMs > maxWaitBeforeFailoverMs) {
                            // Respect Retry-After without stalling UX: fail over immediately to next provider
                            break
                        }

                        retryCount++
                        if (waitMs > 0L) {
                            delayFn(waitMs)
                        }
                    }
                }
            }
        } finally {
            _currentProviderId.value = null
        }

        throw AiAllProvidersFailedException(
            attempts = attempts.toList(),
            message = buildAllFailedSummary(attempts),
        )
    }

    suspend fun testProviderConnection(config: ProviderConfigItem): ProviderHealthResult {
        val provider = providers[config.providerId]
            ?: return ProviderHealthResult(false, ProviderConnectionState.UNAVAILABLE, "Provider missing")
        if (!config.enabled) {
            updateStatus(config.providerId) {
                it.copy(enabled = false, connectionState = ProviderConnectionState.DISABLED, lastError = null)
            }
            return ProviderHealthResult(false, ProviderConnectionState.DISABLED, "${provider.displayName} is disabled.")
        }
        val result = provider.testConnection(config)
        updateStatus(config.providerId) {
            it.copy(
                enabled = true,
                modelName = config.modelName,
                connectionState = result.state,
                lastError = if (result.ok) null else result.message,
                lastSuccessAtMs = if (result.ok) clockMs() else it.lastSuccessAtMs,
            )
        }
        return result
    }

    private fun computeRetryWaitMs(err: AiProviderException, retryIndex: Int): Long {
        val retryAfterSec = err.retryAfterSeconds
        if (retryAfterSec != null && retryAfterSec >= 0L) {
            return retryAfterSec * 1000L
        }
        val factor = 1L shl retryIndex.coerceIn(0, 4)
        return min(baseBackoffMs * factor, maxWaitBeforeFailoverMs)
    }

    private fun markProviderSuccess(cfg: ProviderConfigItem, modelUsed: String, latencyMs: Long) {
        updateStatus(cfg.providerId) {
            it.copy(
                enabled = cfg.enabled,
                priorityIndex = cfg.priorityIndex,
                modelName = modelUsed,
                connectionState = ProviderConnectionState.CONNECTED,
                lastSuccessAtMs = clockMs(),
                lastLatencyMs = latencyMs,
                lastError = null,
            )
        }
    }

    private fun markProviderFailure(cfg: ProviderConfigItem, err: AiProviderException) {
        val nextState = when (err.errorKind) {
            AiErrorKind.RATE_LIMITED -> ProviderConnectionState.RATE_LIMITED
            AiErrorKind.INVALID_API_KEY -> ProviderConnectionState.INVALID_KEY
            AiErrorKind.NOT_CONFIGURED -> ProviderConnectionState.NOT_CONFIGURED
            else -> ProviderConnectionState.UNAVAILABLE
        }
        updateStatus(cfg.providerId) {
            it.copy(
                enabled = cfg.enabled,
                priorityIndex = cfg.priorityIndex,
                modelName = cfg.modelName,
                connectionState = nextState,
                lastError = err.message,
            )
        }
    }

    private fun updateStatus(
        id: AiProviderId,
        transform: (ProviderRuntimeStatus) -> ProviderRuntimeStatus,
    ) {
        _providerStatuses.update { map ->
            val current = map[id] ?: ProviderRuntimeStatus(
                providerId = id,
                enabled = true,
                priorityIndex = id.ordinal,
                modelName = id.defaultModel,
            )
            map + (id to transform(current))
        }
    }

    private fun buildAllFailedSummary(attempts: List<AiAttemptRecord>): String {
        if (attempts.isEmpty()) {
            return "No AI providers are available right now. Please try again later."
        }
        val distinctErrors = attempts
            .distinctBy { it.providerId }
            .joinToString("; ") { "${it.providerId.displayName}: ${it.message}" }
        return "All configured AI providers failed ($distinctErrors). You can retry or adjust provider priority in AI Settings."
    }
}
