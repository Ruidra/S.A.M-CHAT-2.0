package com.example.data.ai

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
import java.io.IOException
import java.util.concurrent.TimeUnit

private val OLLAMA_JSON = "application/json; charset=utf-8".toMediaType()

/**
 * Final local fallback provider connecting to the user's self-hosted PC Ollama instance over LAN.
 */
class OllamaProvider(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build(),
) : AiProvider {

    override val id: AiProviderId = AiProviderId.OLLAMA
    override val displayName: String = AiProviderId.OLLAMA.displayName

    override suspend fun generateChat(
        request: AiChatRequest,
        config: ProviderConfigItem,
        onStreamingChunk: (String) -> Unit,
    ): AiProviderOutput = withContext(Dispatchers.IO) {
        val cleanBase = config.ollamaBaseUrl.trim().trimEnd('/')
        if (!cleanBase.startsWith("http://") && !cleanBase.startsWith("https://")) {
            throw AiProviderException(
                providerId = id,
                errorKind = AiErrorKind.NOT_CONFIGURED,
                message = "Ollama PC URL must start with http:// or https://",
            )
        }
        val cleanText = request.userText.trim()
        if (cleanText.isEmpty()) {
            throw AiProviderException(
                providerId = id,
                errorKind = AiErrorKind.INVALID_USER_INPUT,
                httpStatus = 400,
                message = "Please enter a non-empty message.",
            )
        }
        val cleanModel = config.modelName.trim().ifBlank { AiProviderId.OLLAMA.defaultModel }

        val messagesJson = JSONArray().apply {
            put(
                JSONObject()
                    .put("role", "system")
                    .put("content", "${request.systemPrompt} User name: ${request.userName}.")
            )
            for (turn in request.turns) {
                if (turn.text.isNotBlank()) {
                    put(
                        JSONObject()
                            .put("role", if (turn.role == "user") "user" else "assistant")
                            .put("content", turn.text)
                    )
                }
            }
            put(JSONObject().put("role", "user").put("content", cleanText))
        }

        val payload = JSONObject()
            .put("model", cleanModel)
            .put("messages", messagesJson)
            .put("stream", true)
            .toString()

        val httpRequest = Request.Builder()
            .url("$cleanBase/api/chat")
            .post(payload.toRequestBody(OLLAMA_JSON))
            .build()

        val effectiveTimeout = maxOf(request.timeoutMs, 45_000L)
        try {
            withTimeout(effectiveTimeout) {
                httpClient.newCall(httpRequest).execute().use { response ->
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string().orEmpty().take(240)
                        val kind = when {
                            response.code == 404 || "not found" in errBody.lowercase() -> AiErrorKind.MODEL_UNAVAILABLE
                            response.code == 429 -> AiErrorKind.RATE_LIMITED
                            response.code == 401 || response.code == 403 -> AiErrorKind.INVALID_API_KEY
                            response.code == 400 -> AiErrorKind.INVALID_USER_INPUT
                            else -> AiErrorKind.SERVER_UNAVAILABLE
                        }
                        throw AiProviderException(
                            providerId = id,
                            errorKind = kind,
                            httpStatus = response.code,
                            message = errBody.ifBlank { "Ollama HTTP ${response.code}" },
                        )
                    }

                    val source = response.body?.source() ?: throw AiProviderException(
                        providerId = id,
                        errorKind = AiErrorKind.SERVER_UNAVAILABLE,
                        httpStatus = 502,
                        message = "Empty stream from Ollama.",
                    )

                    val accumulated = StringBuilder()
                    while (!source.exhausted()) {
                        currentCoroutineContext().ensureActive()
                        val line = source.readUtf8Line() ?: break
                        if (line.isBlank()) continue
                        val json = JSONObject(line)
                        val delta = json.optJSONObject("message")?.optString("content").orEmpty()
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            onStreamingChunk(accumulated.toString())
                        }
                        if (json.optBoolean("done", false)) break
                    }

                    val finalText = accumulated.toString().trim()
                    if (finalText.isEmpty()) {
                        throw AiProviderException(
                            providerId = id,
                            errorKind = AiErrorKind.MODEL_UNAVAILABLE,
                            message = "Ollama returned an empty response for model '$cleanModel'.",
                        )
                    }
                    AiProviderOutput(text = finalText, modelUsed = cleanModel)
                }
            }
        } catch (e: AiProviderException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            throw AiProviderException(
                providerId = id,
                errorKind = AiErrorKind.NETWORK_OR_TIMEOUT,
                httpStatus = 504,
                message = "Ollama at $cleanBase timed out.",
                cause = e,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw AiProviderException(
                providerId = id,
                errorKind = AiErrorKind.NETWORK_OR_TIMEOUT,
                message = "Ollama unreachable at $cleanBase. Ensure Ollama is running with OLLAMA_HOST=0.0.0.0:11434 on your Wi-Fi LAN.",
                cause = e,
            )
        }
    }

    override suspend fun testConnection(config: ProviderConfigItem): ProviderHealthResult = withContext(Dispatchers.IO) {
        val cleanBase = config.ollamaBaseUrl.trim().trimEnd('/')
        if (!cleanBase.startsWith("http://") && !cleanBase.startsWith("https://")) {
            return@withContext ProviderHealthResult(
                ok = false,
                state = ProviderConnectionState.NOT_CONFIGURED,
                message = "Enter a valid http:// LAN URL for Ollama.",
            )
        }
        val req = Request.Builder().url("$cleanBase/api/tags").get().build()
        try {
            withTimeout(8_000L) {
                httpClient.newCall(req).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withTimeout ProviderHealthResult(
                            ok = false,
                            state = ProviderConnectionState.UNAVAILABLE,
                            message = "Ollama HTTP ${response.code}: ${response.message}",
                        )
                    }
                    val arr = JSONObject(raw).optJSONArray("models") ?: JSONArray()
                    val names = buildList {
                        for (i in 0 until arr.length()) {
                            val name = arr.optJSONObject(i)?.optString("name").orEmpty()
                            if (name.isNotBlank()) add(name)
                        }
                    }
                    ProviderHealthResult(
                        ok = true,
                        state = ProviderConnectionState.CONNECTED,
                        message = if (names.isEmpty()) "Connected (no models pulled yet)" else "Connected: ${names.joinToString(", ")}",
                        availableModels = names,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ProviderHealthResult(
                ok = false,
                state = ProviderConnectionState.UNAVAILABLE,
                message = "Offline / unreachable at $cleanBase",
            )
        }
    }
}
