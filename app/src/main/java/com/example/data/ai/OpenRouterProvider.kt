package com.example.data.ai

/**
 * Second fallback provider: OpenRouter API routed securely through Supabase Edge Function `ai-proxy`,
 * strictly enforcing free models only (`:free` suffix / allowlist).
 */
class OpenRouterProvider internal constructor(
    private val proxyClient: SecureBackendAiProxyClient = SecureBackendAiProxyClient(),
) : AiProvider {

    constructor() : this(SecureBackendAiProxyClient())

    override val id: AiProviderId = AiProviderId.OPENROUTER
    override val displayName: String = AiProviderId.OPENROUTER.displayName

    private fun enforceFreeModel(requested: String): String {
        val trimmed = requested.trim()
        if (trimmed.isEmpty()) return AiProviderId.OPENROUTER.defaultModel
        if (!trimmed.endsWith(":free", ignoreCase = true)) {
            throw AiProviderException(
                providerId = id,
                errorKind = AiErrorKind.MODEL_UNAVAILABLE,
                httpStatus = 400,
                message = "Only free OpenRouter models (:free) are permitted. '$trimmed' was blocked to prevent billing.",
            )
        }
        return trimmed
    }

    override suspend fun generateChat(
        request: AiChatRequest,
        config: ProviderConfigItem,
        onStreamingChunk: (String) -> Unit,
    ): AiProviderOutput {
        val freeModel = enforceFreeModel(config.modelName)
        val output = proxyClient.chatViaProxy(
            providerId = id,
            modelName = freeModel,
            request = request,
        )
        onStreamingChunk(output.text)
        return output
    }

    override suspend fun testConnection(config: ProviderConfigItem): ProviderHealthResult {
        val freeModel = runCatching { enforceFreeModel(config.modelName) }
            .getOrElse { return ProviderHealthResult(false, ProviderConnectionState.UNAVAILABLE, it.message ?: "Only :free models allowed") }
        return proxyClient.testProxyHealth(id, freeModel)
    }
}
