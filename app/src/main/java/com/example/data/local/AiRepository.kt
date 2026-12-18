package com.example.data.local

import com.example.data.ai.AiProviderId
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class AiRepository(private val aiDao: AiDao) {

    val conversationsFlow: Flow<List<AiConversationEntity>> = aiDao.observeAiConversations()

    fun observeMessages(conversationId: String): Flow<List<AiMessageEntity>> =
        aiDao.observeAiMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: String): List<AiMessageEntity> =
        aiDao.getAiMessagesOnce(conversationId)

    suspend fun ensureInitialConversation(): AiConversationEntity {
        val count = aiDao.countConversations()
        if (count == 0) {
            val now = System.currentTimeMillis()
            val conv = AiConversationEntity(
                id = DEFAULT_AI_CONVERSATION_ID,
                title = "S.A.M AI Assistant",
                providerType = AiProviderId.GEMINI.id,
                modelId = AiProviderId.GEMINI.defaultModel,
                createdAt = now,
                updatedAt = now,
            )
            aiDao.upsertConversation(conv)
            aiDao.insertAiMessage(
                AiMessageEntity(
                    id = newAiId(),
                    conversationId = conv.id,
                    role = "assistant",
                    text = "হ্যালো! আমি **S.A.M AI** — আপনার ফ্রি-ফার্স্ট মাল্টি-প্রোভাইডার পার্সোনাল অ্যাসিস্ট্যান্ট।\n\n" +
                        "আমি আপনার লেখা, অনুবাদ, কোডিং, সারাংশ তৈরি এবং ছবি বিশ্লেষণে সাহায্য করতে পারি। " +
                        "প্রাথমিকভাবে **Google Gemini** ব্যবহার হয় এবং প্রয়োজন হলে স্বয়ংক্রিয়ভাবে **Groq**, **OpenRouter (Free)** বা আপনার লোকাল **Ollama** পিসিতে ফেইলওভার হয়।",
                    modelUsed = "${AiProviderId.GEMINI.displayName} • ${AiProviderId.GEMINI.defaultModel}",
                    timestamp = now,
                )
            )
            return conv
        }
        return aiDao.getConversationById(DEFAULT_AI_CONVERSATION_ID)
            ?: AiConversationEntity(
                id = DEFAULT_AI_CONVERSATION_ID,
                title = "S.A.M AI Assistant",
            )
    }

    suspend fun createConversation(
        title: String,
        providerType: String,
        modelId: String,
    ): AiConversationEntity {
        val now = System.currentTimeMillis()
        val conv = AiConversationEntity(
            id = newAiId(),
            title = title.trim().ifBlank { "New AI Chat" },
            providerType = providerType,
            modelId = modelId,
            createdAt = now,
            updatedAt = now,
        )
        aiDao.upsertConversation(conv)
        return conv
    }

    suspend fun renameConversation(id: String, title: String) {
        val clean = title.trim()
        if (clean.isNotEmpty()) {
            aiDao.renameConversation(id, clean, System.currentTimeMillis())
        }
    }

    suspend fun deleteConversation(id: String) {
        aiDao.deleteConversation(id)
    }

    suspend fun addMessage(
        conversationId: String,
        role: String,
        text: String,
        imageUri: String? = null,
        modelUsed: String? = null,
        latencyMs: Long = 0L,
        providerType: String = AiProviderId.GEMINI.id,
    ): AiMessageEntity {
        val now = System.currentTimeMillis()
        val msg = AiMessageEntity(
            id = newAiId(),
            conversationId = conversationId,
            role = role,
            text = text,
            imageUri = imageUri,
            modelUsed = modelUsed,
            latencyMs = latencyMs,
            timestamp = now,
        )
        aiDao.insertAiMessage(msg)
        aiDao.touchConversation(
            id = conversationId,
            updatedAt = now,
            providerType = providerType,
            modelId = modelUsed ?: "gemini-4-hydrogen",
        )
        return msg
    }

    suspend fun deleteMessage(messageId: String) {
        aiDao.deleteAiMessage(messageId)
    }

    companion object {
        const val DEFAULT_AI_CONVERSATION_ID = "ai_conv_default"
        fun newAiId(): String = "ai_${System.currentTimeMillis().toString(36)}_${UUID.randomUUID().toString().take(6)}"
    }
}
