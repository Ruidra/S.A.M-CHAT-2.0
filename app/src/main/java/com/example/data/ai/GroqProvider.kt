package com.example.data.ai

import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

/**
 * Shared secure backend proxy helper for cloud providers whose API keys MUST stay
 * strictly on the backend (Supabase Edge Function `ai-proxy` environment secrets).
 * Never stores or logs provider API keys or private message contents on Android.
 */
internal class SecureBackendAiProxyClient(
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL.trim().trimEnd('/'),
    private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY.trim(),
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build(),
) {
    fun isConfigured(): Boolean {
        return supabaseUrl.startsWith("https://") &&
            supabaseAnonKey.isNotBlank() &&
            !supabaseAnonKey.contains("YOUR_", ignoreCase = true)
    }

    suspend fun chatViaProxy(
        providerId: AiProviderId,
        modelName: String,
        request: AiChatRequest,
        userAccessToken: String? = null,
    ): AiProviderOutput = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            throw AiProviderException(
                providerId = providerId,
                errorKind = AiErrorKind.NOT_CONFIGURED,
                message = "${providerId.displayName} requires backend ai-proxy configuration (SUPABASE_URL & SUPABASE_ANON_KEY).",
            )
        }

        val cleanUserText = request.userText.trim()
        if (cleanUserText.isEmpty()) {
            throw AiProviderException(
                providerId = providerId,
                errorKind = AiErrorKind.INVALID_USER_INPUT,
                httpStatus = 400,
                message = "Please enter a non-empty message.",
            )
        }
        if (cleanUserText.length > MAX_AI_USER_INPUT_CHARS) {
            throw AiProviderException(
                providerId = providerId,
                errorKind = AiErrorKind.INVALID_USER_INPUT,
                httpStatus = 400,
                message = "Message exceeds $MAX_AI_USER_INPUT_CHARS characters.",
            )
        }

        val messagesArray = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", "${request.systemPrompt} User name: ${request.userName}."))
            for (turn in request.turns) {
                if (turn.text.isNotBlank()) {
                    val role = if (turn.role == "user") "user" else "assistant"
                    put(JSONObject().put("role", role).put("content", turn.text))
                }
            }
            put(JSONObject().put("role", "user").put("content", cleanUserText))
        }

        val payload = JSONObject().apply {
            put("action", "chat")
            put("provider", providerId.id)
            put("model", modelName)
            put("messages", messagesArray)
        }.toString()

        val authToken = userAccessToken?.takeIf { it.isNotBlank() } ?: supabaseAnonKey
        val httpRequest = Request.Builder()
            .url("$supabaseUrl/functions/v1/ai-proxy")
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", "Bearer $authToken")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()

        try {
            withTimeout(request.timeoutMs) {
                httpClient.newCall(httpRequest).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    val retryAfter = response.header("Retry-After")?.trim()?.toLongOrNull()

                    if (!response.isSuccessful) {
                        throw mapHttpError(providerId, modelName, response.code, rawBody, retryAfter)
                    }

                    val json = JSONObject(rawBody.ifBlank { "{}" })
                    val text = json.optString("text").trim()
                    val actualModel = json.optString("model").ifBlank { modelName }
                    if (text.isEmpty()) {
                        throw AiProviderException(
                            providerId = providerId,
                            errorKind = AiErrorKind.SERVER_UNAVAILABLE,
                            httpStatus = 502,
                            message = "${providerId.displayName} returned an empty response.",
                        )
                    }
                    AiProviderOutput(text = text, modelUsed = actualModel)
                }
            }
        } catch (e: AiProviderException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            throw AiProviderException(
                providerId = providerId,
                errorKind = AiErrorKind.NETWORK_OR_TIMEOUT,
                httpStatus = 504,
                message = "${providerId.displayName} timed out after ${request.timeoutMs}ms.",
                cause = e,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw AiProviderException(
                providerId = providerId,
                errorKind = AiErrorKind.NETWORK_OR_TIMEOUT,
                message = "${providerId.displayName} network error: ${e.message ?: "connection failed"}",
                cause = e,
            )
        }
    }

    suspend fun testProxyHealth(
        providerId: AiProviderId,
        modelName: String,
        userAccessToken: String? = null,
    ): ProviderHealthResult = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext ProviderHealthResult(
                ok = false,
                state = ProviderConnectionState.NOT_CONFIGURED,
                message = "Supabase backend URL/key not configured. Deploy supabase/functions/ai-proxy and set SUPABASE_URL & SUPABASE_ANON_KEY.",
            )
        }
        val payload = JSONObject().apply {
            put("action", "health")
            put("provider", providerId.id)
            put("model", modelName)
        }.toString()

        val authToken = userAccessToken?.takeIf { it.isNotBlank() } ?: supabaseAnonKey
        val httpRequest = Request.Builder()
            .url("$supabaseUrl/functions/v1/ai-proxy")
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", "Bearer $authToken")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()

        try {
            withTimeout(10_000L) {
                httpClient.newCall(httpRequest).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val err = mapHttpError(providerId, modelName, response.code, rawBody, null)
                        val state = when (err.errorKind) {
                            AiErrorKind.INVALID_API_KEY -> ProviderConnectionState.INVALID_KEY
                            AiErrorKind.RATE_LIMITED -> ProviderConnectionState.RATE_LIMITED
                            AiErrorKind.NOT_CONFIGURED -> ProviderConnectionState.NOT_CONFIGURED
                            else -> ProviderConnectionState.UNAVAILABLE
                        }
                        return@withTimeout ProviderHealthResult(ok = false, state = state, message = err.message)
                    }
                    val json = JSONObject(rawBody.ifBlank { "{}" })
                    val configured = json.optBoolean("configured", false)
                    if (configured) {
                        ProviderHealthResult(
                            ok = true,
                            state = ProviderConnectionState.CONNECTED,
                            message = "${providerId.displayName} backend secret active ($modelName)",
                        )
                    } else {
                        ProviderHealthResult(
                            ok = false,
                            state = ProviderConnectionState.NOT_CONFIGURED,
                            message = json.optString("message").ifBlank {
                                "${providerId.displayName} API key secret is not set in Supabase Edge Function secrets."
                            },
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ProviderHealthResult(
                ok = false,
                state = ProviderConnectionState.UNAVAILABLE,
                message = e.message ?: "Unable to reach backend ai-proxy.",
            )
        }
    }

    private fun mapHttpError(
        providerId: AiProviderId,
        modelName: String,
        code: Int,
        rawBody: String,
        retryAfter: Long?,
    ): AiProviderException {
        val parsedMsg = runCatching { JSONObject(rawBody).optString("error") }.getOrNull().orEmpty()
        val lower = "$parsedMsg $rawBody".lowercase()

        val kind = when (code) {
            429 -> AiErrorKind.RATE_LIMITED
            401, 403 -> AiErrorKind.INVALID_API_KEY
            404, 410 -> AiErrorKind.MODEL_UNAVAILABLE
            400, 422 -> if ("model" in lower && ("not found" in lower || "unavailable" in lower || "paid" in lower)) {
                AiErrorKind.MODEL_UNAVAILABLE
            } else {
                AiErrorKind.INVALID_USER_INPUT
            }
            500, 502, 503, 504 -> AiErrorKind.SERVER_UNAVAILABLE
            else -> AiErrorKind.SERVER_UNAVAILABLE
        }
        val cleanMsg = parsedMsg.ifBlank {
            when (kind) {
                AiErrorKind.RATE_LIMITED -> "${providerId.displayName} rate limit / quota reached (HTTP 429)."
                AiErrorKind.INVALID_API_KEY -> "${providerId.displayName} API key is invalid or unauthorized (HTTP $code)."
                AiErrorKind.MODEL_UNAVAILABLE -> "${providerId.displayName} free model '$modelName' is unavailable (HTTP $code)."
                AiErrorKind.INVALID_USER_INPUT -> "Invalid request rejected by ${providerId.displayName} (HTTP $code)."
                else -> "${providerId.displayName} unavailable (HTTP $code)."
            }
        }
        return AiProviderException(
            providerId = providerId,
            errorKind = kind,
            httpStatus = code,
            retryAfterSeconds = retryAfter,
            message = cleanMsg,
        )
    }
}

/**
 * First fallback provider: Groq API routed securely through Supabase Edge Function `ai-proxy`.
 */
class GroqProvider internal constructor(
    private val proxyClient: SecureBackendAiProxyClient = SecureBackendAiProxyClient(),
) : AiProvider {

    constructor() : this(SecureBackendAiProxyClient())

    override val id: AiProviderId = AiProviderId.GROQ
    override val displayName: String = AiProviderId.GROQ.displayName

    override suspend fun generateChat(
        request: AiChatRequest,
        config: ProviderConfigItem,
        onStreamingChunk: (String) -> Unit,
    ): AiProviderOutput {
        val model = config.modelName.trim().ifBlank { AiProviderId.GROQ.defaultModel }
        val output = proxyClient.chatViaProxy(
            providerId = id,
            modelName = model,
            request = request,
        )
        onStreamingChunk(output.text)
        return output
    }

    override suspend fun testConnection(config: ProviderConfigItem): ProviderHealthResult {
        val model = config.modelName.trim().ifBlank { AiProviderId.GROQ.defaultModel }
        return proxyClient.testProxyHealth(id, model)
    }
}
