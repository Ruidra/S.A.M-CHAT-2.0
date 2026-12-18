package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException

private const val TAG = "GeminiProvider"
private const val MAX_IMAGE_DIMENSION = 1280

private val HTTP_429_REGEX = Regex("\\b429\\b")
private val HTTP_401_403_REGEX = Regex("\\b(?:401|403)\\b")
private val HTTP_404_REGEX = Regex("\\b404\\b")
private val HTTP_400_REGEX = Regex("\\b400\\b")
private val HTTP_5XX_REGEX = Regex("\\b50[0234]\\b")

/**
 * Primary AI provider using Firebase AI Logic (`Firebase.ai`) with App Check authentication
 * (zero client-side API key in APK) and zero-billing free Gemini models only.
 */
class GeminiProvider(private val appContext: Context) : AiProvider {

    override val id: AiProviderId = AiProviderId.GEMINI
    override val displayName: String = AiProviderId.GEMINI.displayName

    private fun safeFreeModelName(requested: String): String {
        return FREE_GEMINI_MODELS.firstOrNull { it.id == requested.trim() }?.id
            ?: AiProviderId.GEMINI.defaultModel
    }

    private fun thinkingLevelFor(modelName: String): ThinkingLevel {
        return FREE_GEMINI_MODELS.firstOrNull { it.id == modelName }?.thinkingLevel
            ?: ThinkingLevel.LOW
    }

    private fun buildModel(modelName: String, systemPrompt: String): GenerativeModel {
        val safeName = safeFreeModelName(modelName)
        return Firebase.ai.generativeModel(
            modelName = safeName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = thinkingLevelFor(safeName)
                }
            },
            systemInstruction = content { text(systemPrompt) },
        )
    }

    override suspend fun generateChat(
        request: AiChatRequest,
        config: ProviderConfigItem,
        onStreamingChunk: (String) -> Unit,
    ): AiProviderOutput {
        val cleanText = request.userText.trim()
        if (cleanText.isEmpty() && request.imageUri.isNullOrBlank()) {
            throw AiProviderException(
                providerId = id,
                errorKind = AiErrorKind.INVALID_USER_INPUT,
                httpStatus = 400,
                message = "Please enter a message or attach an image.",
            )
        }
        if (cleanText.length > MAX_AI_USER_INPUT_CHARS) {
            throw AiProviderException(
                providerId = id,
                errorKind = AiErrorKind.INVALID_USER_INPUT,
                httpStatus = 400,
                message = "Message exceeds the $MAX_AI_USER_INPUT_CHARS character limit.",
            )
        }

        val modelName = safeFreeModelName(config.modelName)
        val bitmap = if (!request.imageUri.isNullOrBlank()) loadScaledBitmap(request.imageUri) else null
        val history = buildHistory(request.turns, request.userName)
        val outgoing = content("user") {
            if (bitmap != null) {
                image(bitmap)
            }
            text(
                cleanText.ifBlank {
                    "এই ছবিটি দেখো এবং সংক্ষেপে বর্ণনা বা সাহায্য করো।"
                }
            )
        }

        return try {
            withTimeout(request.timeoutMs) {
                val model = buildModel(modelName, request.systemPrompt)
                val chat = model.startChat(history = history)
                val accumulated = StringBuilder()
                chat.sendMessageStream(outgoing).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onStreamingChunk(accumulated.toString())
                    }
                }
                val result = accumulated.toString().trim()
                if (result.isEmpty()) {
                    throw AiProviderException(
                        providerId = id,
                        errorKind = AiErrorKind.SERVER_UNAVAILABLE,
                        httpStatus = 502,
                        message = "Gemini returned an empty response.",
                    )
                }
                AiProviderOutput(text = result, modelUsed = modelName)
            }
        } catch (e: AiProviderException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            throw AiProviderException(
                providerId = id,
                errorKind = AiErrorKind.NETWORK_OR_TIMEOUT,
                httpStatus = 504,
                message = "Gemini request timed out after ${request.timeoutMs}ms.",
                cause = e,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw classifyException(e, modelName)
        }
    }

    override suspend fun testConnection(config: ProviderConfigItem): ProviderHealthResult {
        val modelName = safeFreeModelName(config.modelName)
        return try {
            withTimeout(10_000L) {
                val model = buildModel(modelName, DEFAULT_SAM_SYSTEM_PROMPT)
                model.countTokens(content("user") { text("ping") })
                ProviderHealthResult(
                    ok = true,
                    state = ProviderConnectionState.CONNECTED,
                    message = "Connected via Firebase AI Logic ($modelName)",
                    availableModels = FREE_GEMINI_MODELS.map { it.id },
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val mapped = classifyException(e, modelName)
            val state = when (mapped.errorKind) {
                AiErrorKind.INVALID_API_KEY -> ProviderConnectionState.INVALID_KEY
                AiErrorKind.RATE_LIMITED -> ProviderConnectionState.RATE_LIMITED
                else -> ProviderConnectionState.UNAVAILABLE
            }
            ProviderHealthResult(
                ok = false,
                state = state,
                message = mapped.message,
                availableModels = FREE_GEMINI_MODELS.map { it.id },
            )
        }
    }

    private fun classifyException(e: Exception, modelName: String): AiProviderException {
        val msg = e.message.orEmpty()
        val lower = msg.lowercase()

        return when {
            e is QuotaExceededException || HTTP_429_REGEX.containsMatchIn(lower) ||
                "quota" in lower || "resource_exhausted" in lower || "rate limit" in lower -> {
                AiProviderException(
                    providerId = id,
                    errorKind = AiErrorKind.RATE_LIMITED,
                    httpStatus = 429,
                    message = "Gemini free-tier quota or rate limit reached (HTTP 429).",
                    cause = e,
                )
            }
            e is RequestTimeoutException || e is IOException -> {
                AiProviderException(
                    providerId = id,
                    errorKind = AiErrorKind.NETWORK_OR_TIMEOUT,
                    message = "Gemini network or timeout error.",
                    cause = e,
                )
            }
            HTTP_401_403_REGEX.containsMatchIn(lower) || "app check" in lower ||
                "api key" in lower || "unauthorized" in lower || "permission_denied" in lower -> {
                AiProviderException(
                    providerId = id,
                    errorKind = AiErrorKind.INVALID_API_KEY,
                    httpStatus = 401,
                    message = "Gemini authentication / App Check verification failed.",
                    cause = e,
                )
            }
            HTTP_404_REGEX.containsMatchIn(lower) || ("model" in lower && ("not found" in lower || "not supported" in lower)) -> {
                AiProviderException(
                    providerId = id,
                    errorKind = AiErrorKind.MODEL_UNAVAILABLE,
                    httpStatus = 404,
                    message = "Gemini model '$modelName' is currently unavailable.",
                    cause = e,
                )
            }
            HTTP_400_REGEX.containsMatchIn(lower) || "invalid argument" in lower -> {
                AiProviderException(
                    providerId = id,
                    errorKind = AiErrorKind.INVALID_USER_INPUT,
                    httpStatus = 400,
                    message = "Invalid prompt input rejected by Gemini.",
                    cause = e,
                )
            }
            e is ServerException || HTTP_5XX_REGEX.containsMatchIn(lower) || "unavailable" in lower || "overloaded" in lower -> {
                AiProviderException(
                    providerId = id,
                    errorKind = AiErrorKind.SERVER_UNAVAILABLE,
                    httpStatus = 503,
                    message = "Gemini service temporarily unavailable.",
                    cause = e,
                )
            }
            else -> {
                AiProviderException(
                    providerId = id,
                    errorKind = AiErrorKind.SERVER_UNAVAILABLE,
                    message = msg.ifBlank { "Gemini request failed." },
                    cause = e,
                )
            }
        }
    }

    private fun buildHistory(turns: List<AiTurn>, userName: String): List<Content> {
        val contents = mutableListOf<Content>()
        if (userName.isNotBlank()) {
            contents.add(content("user") { text("আমার নাম $userName।") })
            contents.add(content("model") { text("বুঝেছি $userName! আমি S.A.M AI, সাহায্য করতে প্রস্তুত।") })
        }
        for (turn in turns) {
            val role = if (turn.role == "user") "user" else "model"
            if (turn.text.isNotBlank()) {
                contents.add(content(role) { text(turn.text) })
            }
        }
        while (contents.isNotEmpty() && contents.last().role == "user") {
            contents.removeAt(contents.lastIndex)
        }
        return contents
    }

    private suspend fun loadScaledBitmap(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            while (
                bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION ||
                bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode image for Gemini", e)
            null
        }
    }
}
