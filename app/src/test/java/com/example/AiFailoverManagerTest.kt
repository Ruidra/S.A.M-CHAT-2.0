package com.example

import com.example.data.ai.AIProviderManager
import com.example.data.ai.AiAllProvidersFailedException
import com.example.data.ai.AiChatRequest
import com.example.data.ai.AiErrorKind
import com.example.data.ai.AiProvider
import com.example.data.ai.AiProviderException
import com.example.data.ai.AiProviderId
import com.example.data.ai.AiProviderOutput
import com.example.data.ai.OpenRouterProvider
import com.example.data.ai.ProviderConfigItem
import com.example.data.ai.ProviderConnectionState
import com.example.data.ai.ProviderHealthResult
import com.example.data.local.AiConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiFailoverManagerTest {

    private class FakeAiProvider(
        override val id: AiProviderId,
        private val handler: suspend (attemptNumber: Int, config: ProviderConfigItem) -> AiProviderOutput,
    ) : AiProvider {
        override val displayName: String = id.displayName
        var callCount: Int = 0
            private set

        override suspend fun generateChat(
            request: AiChatRequest,
            config: ProviderConfigItem,
            onStreamingChunk: (String) -> Unit,
        ): AiProviderOutput {
            callCount++
            val output = handler(callCount, config)
            onStreamingChunk(output.text)
            return output
        }

        override suspend fun testConnection(config: ProviderConfigItem): ProviderHealthResult {
            return ProviderHealthResult(true, ProviderConnectionState.CONNECTED, "OK")
        }
    }

    private fun defaultConfigs(aiConfig: AiConfig = AiConfig()): List<ProviderConfigItem> {
        return aiConfig.toProviderConfigList()
    }

    private fun sampleRequest(text: String = "Explain Kotlin Flow cleanly"): AiChatRequest {
        return AiChatRequest(
            turns = emptyList(),
            userText = text,
            userName = "Sam",
        )
    }

    @Test
    fun `case 1 - Gemini succeeds and fallback providers are not called`() = runTest {
        val gemini = FakeAiProvider(AiProviderId.GEMINI) { _, cfg ->
            AiProviderOutput("Gemini response", cfg.modelName)
        }
        val groq = FakeAiProvider(AiProviderId.GROQ) { _, cfg ->
            AiProviderOutput("Groq response", cfg.modelName)
        }
        val openRouter = FakeAiProvider(AiProviderId.OPENROUTER) { _, cfg ->
            AiProviderOutput("OpenRouter response", cfg.modelName)
        }
        val ollama = FakeAiProvider(AiProviderId.OLLAMA) { _, cfg ->
            AiProviderOutput("Ollama response", cfg.modelName)
        }

        val manager = AIProviderManager(
            providers = mapOf(
                AiProviderId.GEMINI to gemini,
                AiProviderId.GROQ to groq,
                AiProviderId.OPENROUTER to openRouter,
                AiProviderId.OLLAMA to ollama,
            ),
            delayFn = {},
        )

        val response = manager.generateWithFailover(sampleRequest(), defaultConfigs()) {}
        assertEquals(AiProviderId.GEMINI, response.providerId)
        assertEquals("Google Gemini", response.providerDisplayName)
        assertEquals("Gemini response", response.text)
        assertEquals(1, gemini.callCount)
        assertEquals(0, groq.callCount)
        assertEquals(0, openRouter.callCount)
        assertEquals(0, ollama.callCount)
        assertEquals(
            ProviderConnectionState.CONNECTED,
            manager.providerStatuses.value[AiProviderId.GEMINI]?.connectionState,
        )
    }

    @Test
    fun `case 2 - Gemini 429 rate limit fails over to Groq and respects Retry-After`() = runTest {
        val recordedDelays = mutableListOf<Long>()
        val geminiShort429 = FakeAiProvider(AiProviderId.GEMINI) { _, _ ->
            throw AiProviderException(
                providerId = AiProviderId.GEMINI,
                errorKind = AiErrorKind.RATE_LIMITED,
                httpStatus = 429,
                retryAfterSeconds = 2L,
                message = "Quota exhausted",
            )
        }
        val groq = FakeAiProvider(AiProviderId.GROQ) { _, cfg ->
            AiProviderOutput("Groq fallback reply", cfg.modelName)
        }

        val manager = AIProviderManager(
            providers = mapOf(
                AiProviderId.GEMINI to geminiShort429,
                AiProviderId.GROQ to groq,
            ),
            maxTransientRetriesPerProvider = 1,
            maxWaitBeforeFailoverMs = 4_000L,
            delayFn = { recordedDelays.add(it) },
        )

        val response = manager.generateWithFailover(sampleRequest(), defaultConfigs()) {}
        assertEquals(AiProviderId.GROQ, response.providerId)
        assertEquals("Groq fallback reply", response.text)
        // Retried Gemini once respecting Retry-After: 2s -> 2000ms before failing over to Groq
        assertEquals(2, geminiShort429.callCount)
        assertEquals(listOf(2_000L), recordedDelays)
        assertEquals(1, groq.callCount)

        // Long Retry-After (e.g. 30s > maxWaitBeforeFailoverMs) fails over immediately without stalling
        val geminiLong429 = FakeAiProvider(AiProviderId.GEMINI) { _, _ ->
            throw AiProviderException(
                providerId = AiProviderId.GEMINI,
                errorKind = AiErrorKind.RATE_LIMITED,
                httpStatus = 429,
                retryAfterSeconds = 30L,
                message = "Long rate limit",
            )
        }
        val groq2 = FakeAiProvider(AiProviderId.GROQ) { _, cfg ->
            AiProviderOutput("Groq immediate failover", cfg.modelName)
        }
        val instantFailoverDelays = mutableListOf<Long>()
        val manager2 = AIProviderManager(
            providers = mapOf(AiProviderId.GEMINI to geminiLong429, AiProviderId.GROQ to groq2),
            maxTransientRetriesPerProvider = 1,
            maxWaitBeforeFailoverMs = 4_000L,
            delayFn = { instantFailoverDelays.add(it) },
        )
        val res2 = manager2.generateWithFailover(sampleRequest(), defaultConfigs()) {}
        assertEquals(AiProviderId.GROQ, res2.providerId)
        assertEquals(1, geminiLong429.callCount)
        assertTrue(instantFailoverDelays.isEmpty())
    }

    @Test
    fun `case 3 - Gemini and Groq server failures fail over to OpenRouter free`() = runTest {
        val gemini = FakeAiProvider(AiProviderId.GEMINI) { _, _ ->
            throw AiProviderException(AiProviderId.GEMINI, AiErrorKind.SERVER_UNAVAILABLE, 503, message = "Gemini 503")
        }
        val groq = FakeAiProvider(AiProviderId.GROQ) { _, _ ->
            throw AiProviderException(AiProviderId.GROQ, AiErrorKind.SERVER_UNAVAILABLE, 502, message = "Groq 502")
        }
        val openRouter = FakeAiProvider(AiProviderId.OPENROUTER) { _, cfg ->
            AiProviderOutput("OpenRouter free reply", cfg.modelName)
        }
        val ollama = FakeAiProvider(AiProviderId.OLLAMA) { _, cfg ->
            AiProviderOutput("Ollama reply", cfg.modelName)
        }

        val manager = AIProviderManager(
            providers = mapOf(
                AiProviderId.GEMINI to gemini,
                AiProviderId.GROQ to groq,
                AiProviderId.OPENROUTER to openRouter,
                AiProviderId.OLLAMA to ollama,
            ),
            delayFn = {},
        )

        val response = manager.generateWithFailover(sampleRequest(), defaultConfigs()) {}
        assertEquals(AiProviderId.OPENROUTER, response.providerId)
        assertEquals("OpenRouter (Free)", response.providerDisplayName)
        assertEquals("OpenRouter free reply", response.text)
        assertEquals(0, ollama.callCount)
    }

    @Test
    fun `case 4 - all cloud providers fail and local Ollama succeeds`() = runTest {
        val gemini = FakeAiProvider(AiProviderId.GEMINI) { _, _ ->
            throw AiProviderException(AiProviderId.GEMINI, AiErrorKind.RATE_LIMITED, 429, message = "429")
        }
        val groq = FakeAiProvider(AiProviderId.GROQ) { _, _ ->
            throw AiProviderException(AiProviderId.GROQ, AiErrorKind.SERVER_UNAVAILABLE, 504, message = "504")
        }
        val openRouter = FakeAiProvider(AiProviderId.OPENROUTER) { _, _ ->
            throw AiProviderException(AiProviderId.OPENROUTER, AiErrorKind.SERVER_UNAVAILABLE, 500, message = "500")
        }
        val ollama = FakeAiProvider(AiProviderId.OLLAMA) { _, cfg ->
            AiProviderOutput("Local PC Llama response", cfg.modelName)
        }

        val manager = AIProviderManager(
            providers = mapOf(
                AiProviderId.GEMINI to gemini,
                AiProviderId.GROQ to groq,
                AiProviderId.OPENROUTER to openRouter,
                AiProviderId.OLLAMA to ollama,
            ),
            delayFn = {},
        )

        val response = manager.generateWithFailover(sampleRequest(), defaultConfigs()) {}
        assertEquals(AiProviderId.OLLAMA, response.providerId)
        assertEquals("Ollama (Local PC)", response.providerDisplayName)
        assertEquals("Local PC Llama response", response.text)
    }

    @Test
    fun `case 5 - every provider fails surfaces clear retryable error`() = runTest {
        val providers = AiProviderId.DEFAULT_PRIORITY.associateWith { id ->
            FakeAiProvider(id) { _, _ ->
                throw AiProviderException(id, AiErrorKind.SERVER_UNAVAILABLE, 503, message = "${id.displayName} down")
            }
        }
        val manager = AIProviderManager(providers = providers, delayFn = {})

        try {
            manager.generateWithFailover(sampleRequest(), defaultConfigs()) {}
            fail("Expected AiAllProvidersFailedException")
        } catch (ex: AiAllProvidersFailedException) {
            assertTrue(ex.attempts.isNotEmpty())
            assertTrue(ex.message.contains("All configured AI providers failed"))
            assertTrue(ex.message.contains("retry", ignoreCase = true))
        }
    }

    @Test
    fun `case 6 - invalid API key does not retry same key and fails over to next provider`() = runTest {
        val gemini = FakeAiProvider(AiProviderId.GEMINI) { _, _ ->
            throw AiProviderException(
                providerId = AiProviderId.GEMINI,
                errorKind = AiErrorKind.INVALID_API_KEY,
                httpStatus = 401,
                message = "Invalid credentials",
            )
        }
        val groq = FakeAiProvider(AiProviderId.GROQ) { _, cfg ->
            AiProviderOutput("Recovered via Groq", cfg.modelName)
        }

        val manager = AIProviderManager(
            providers = mapOf(
                AiProviderId.GEMINI to gemini,
                AiProviderId.GROQ to groq,
            ),
            maxTransientRetriesPerProvider = 3, // Even with retries allowed, INVALID_API_KEY must never retry same key
            delayFn = {},
        )

        val response = manager.generateWithFailover(sampleRequest(), defaultConfigs()) {}
        assertEquals(1, gemini.callCount)
        assertEquals(AiProviderId.GROQ, response.providerId)
        assertEquals(
            ProviderConnectionState.INVALID_KEY,
            manager.providerStatuses.value[AiProviderId.GEMINI]?.connectionState,
        )
    }

    @Test
    fun `case 7 - provider timeout triggers bounded retry and failover`() = runTest {
        val delays = mutableListOf<Long>()
        val gemini = FakeAiProvider(AiProviderId.GEMINI) { _, _ ->
            throw AiProviderException(
                providerId = AiProviderId.GEMINI,
                errorKind = AiErrorKind.NETWORK_OR_TIMEOUT,
                httpStatus = 504,
                message = "Request timed out",
            )
        }
        val groq = FakeAiProvider(AiProviderId.GROQ) { _, cfg ->
            AiProviderOutput("Groq handled timeout", cfg.modelName)
        }

        val manager = AIProviderManager(
            providers = mapOf(
                AiProviderId.GEMINI to gemini,
                AiProviderId.GROQ to groq,
            ),
            maxTransientRetriesPerProvider = 1,
            baseBackoffMs = 300L,
            delayFn = { delays.add(it) },
        )

        val response = manager.generateWithFailover(sampleRequest(), defaultConfigs()) {}
        assertEquals(AiProviderId.GROQ, response.providerId)
        assertEquals(2, gemini.callCount)
        assertEquals(listOf(300L), delays)
    }

    @Test
    fun `case 8 - user disables a provider so it is skipped completely`() = runTest {
        val gemini = FakeAiProvider(AiProviderId.GEMINI) { _, cfg ->
            AiProviderOutput("Should not run", cfg.modelName)
        }
        val groq = FakeAiProvider(AiProviderId.GROQ) { _, cfg ->
            AiProviderOutput("Groq primary after Gemini disabled", cfg.modelName)
        }

        val config = AiConfig(geminiEnabled = false, groqEnabled = true)
        val manager = AIProviderManager(
            providers = mapOf(
                AiProviderId.GEMINI to gemini,
                AiProviderId.GROQ to groq,
            ),
            delayFn = {},
        )

        val response = manager.generateWithFailover(sampleRequest(), config.toProviderConfigList()) {}
        assertEquals(0, gemini.callCount)
        assertEquals(AiProviderId.GROQ, response.providerId)
        assertEquals(
            ProviderConnectionState.DISABLED,
            manager.providerStatuses.value[AiProviderId.GEMINI]?.connectionState,
        )
    }

    @Test
    fun `case 9 - unavailable free model fails over without retry and paid OpenRouter models are blocked`() = runTest {
        val realOpenRouter = OpenRouterProvider()
        val groq = FakeAiProvider(AiProviderId.GROQ) { _, _ ->
            throw AiProviderException(
                providerId = AiProviderId.GROQ,
                errorKind = AiErrorKind.MODEL_UNAVAILABLE,
                httpStatus = 404,
                message = "Free model removed",
            )
        }
        val ollama = FakeAiProvider(AiProviderId.OLLAMA) { _, cfg ->
            AiProviderOutput("Ollama fallback after unavailable models", cfg.modelName)
        }

        // OpenRouter configured with a non-:free paid model must reject locally and fail over to Ollama
        val paidConfig = AiConfig(
            priorityOrder = listOf(AiProviderId.GROQ, AiProviderId.OPENROUTER, AiProviderId.OLLAMA),
            geminiEnabled = false,
            openRouterModel = "openai/gpt-4o",
        )

        val manager = AIProviderManager(
            providers = mapOf(
                AiProviderId.GROQ to groq,
                AiProviderId.OPENROUTER to realOpenRouter,
                AiProviderId.OLLAMA to ollama,
            ),
            maxTransientRetriesPerProvider = 2,
            delayFn = {},
        )

        val response = manager.generateWithFailover(sampleRequest(), paidConfig.toProviderConfigList()) {}
        assertEquals(1, groq.callCount) // MODEL_UNAVAILABLE 404 does not retry
        assertEquals(AiProviderId.OLLAMA, response.providerId)
        val openRouterAttempt = response.attempts.firstOrNull { it.providerId == AiProviderId.OPENROUTER }
        assertNotNull(openRouterAttempt)
        assertEquals(AiErrorKind.MODEL_UNAVAILABLE, openRouterAttempt?.errorKind)
    }

    @Test
    fun `invalid user input aborts immediately without retrying or switching providers`() = runTest {
        val gemini = FakeAiProvider(AiProviderId.GEMINI) { _, cfg ->
            AiProviderOutput("Never called", cfg.modelName)
        }
        val groq = FakeAiProvider(AiProviderId.GROQ) { _, cfg ->
            AiProviderOutput("Never called", cfg.modelName)
        }
        val manager = AIProviderManager(
            providers = mapOf(AiProviderId.GEMINI to gemini, AiProviderId.GROQ to groq),
            delayFn = {},
        )

        try {
            manager.generateWithFailover(sampleRequest("   "), defaultConfigs()) {}
            fail("Expected INVALID_USER_INPUT exception")
        } catch (ex: AiProviderException) {
            assertEquals(AiErrorKind.INVALID_USER_INPUT, ex.errorKind)
            assertEquals(0, gemini.callCount)
            assertEquals(0, groq.callCount)
        }
    }
}
