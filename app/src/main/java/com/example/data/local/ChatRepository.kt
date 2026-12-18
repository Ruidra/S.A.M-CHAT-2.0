package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ChatRepository(
    private val chatDao: ChatDao,
    private val appContext: Context,
) {
    val chatsFlow: Flow<List<ChatEntity>> = chatDao.observeChats()
    val contactsFlow: Flow<List<ContactEntity>> = chatDao.observeContacts()
    val recentContactsFlow: Flow<List<ContactEntity>> = chatDao.observeRecentContacts()
    val starredMessagesFlow: Flow<List<MessageEntity>> = chatDao.observeStarredMessages()

    fun observeMessages(chatId: String): Flow<List<MessageEntity>> =
        chatDao.observeMessages(chatId)

    suspend fun getChatById(chatId: String): ChatEntity? = chatDao.getChatById(chatId)

    suspend fun getChatByName(name: String): ChatEntity? = chatDao.getChatByName(name)

    suspend fun getMessagesOnce(chatId: String): List<MessageEntity> =
        chatDao.getMessagesOnce(chatId)

    suspend fun purgeExpiredMessages() {
        chatDao.deleteExpiredMessages(System.currentTimeMillis())
    }

    suspend fun seedInitialChatsIfEmpty() {
        if (chatDao.countChats() > 0) return
        val now = System.currentTimeMillis()
        val assistantId = SAM_ASSISTANT_CHAT_ID
        val m1 = MessageEntity(
            id = newId(),
            chatId = assistantId,
            sender = MessageSender.THEM,
            type = MessageType.TEXT,
            text = "স্বাগতম S.A.M-CHAT এ! 👋",
            timestamp = now - 120_000L,
            status = MessageStatus.READ,
        )
        val m2Text = "আমি S.A.M Assistant (Free Gemini AI, Groq, OpenRouter ও Ollama সাপোর্ট সহ)। যেকোনো প্রশ্ন করুন অথবা নিচের S.A.M AI ট্যাবে পূর্ণাঙ্গ অ্যাসিস্ট্যান্ট ব্যবহার করুন।"
        val m2 = MessageEntity(
            id = newId(),
            chatId = assistantId,
            sender = MessageSender.THEM,
            type = MessageType.TEXT,
            text = m2Text,
            timestamp = now - 60_000L,
            status = MessageStatus.READ,
        )
        chatDao.insertChat(
            ChatEntity(
                id = assistantId,
                name = SAM_ASSISTANT_NAME,
                type = ChatType.AI,
                unreadCount = 1,
                lastTimestamp = m2.timestamp,
                lastMessagePreview = m2Text,
                lastMessageFromMe = false,
                lastMessageStatus = MessageStatus.READ,
                isFavorite = true,
            )
        )
        chatDao.insertMessage(m1)
        chatDao.insertMessage(m2)

        // Message Yourself / Personal Notes chat
        val selfNoteText = "এটি আপনার ব্যক্তিগত নোটস চ্যাট। জরুরি মেসেজ, ভয়েস নোট, পোল, ডকুমেন্ট বা ছবি এখানে সেভ রাখুন।"
        val selfChat = ChatEntity(
            id = SELF_NOTES_CHAT_ID,
            name = "Personal Notes (You)",
            type = ChatType.SELF,
            unreadCount = 0,
            lastTimestamp = now - 180_000L,
            lastMessagePreview = selfNoteText,
            lastMessageFromMe = true,
            lastMessageStatus = MessageStatus.READ,
            isFavorite = true,
        )
        chatDao.insertChat(selfChat)
        chatDao.insertMessage(
            MessageEntity(
                id = newId(),
                chatId = SELF_NOTES_CHAT_ID,
                sender = MessageSender.ME,
                type = MessageType.TEXT,
                text = selfNoteText,
                timestamp = now - 180_000L,
                status = MessageStatus.READ,
            )
        )
    }

    suspend fun createChat(
        name: String,
        type: String,
        membersCount: Int = 0,
        communityId: String? = null,
        isAnnouncementChannel: Boolean = false,
        participantPhonesCsv: String = "",
        disappearingDurationHours: Int = 0,
    ): ChatEntity {
        val now = System.currentTimeMillis()
        val count = when (type) {
            ChatType.GROUP, ChatType.BROADCAST -> maxOf(2, membersCount)
            else -> 0
        }
        val chat = ChatEntity(
            id = newId(),
            name = name,
            type = type,
            unreadCount = 0,
            lastTimestamp = now,
            membersCount = count,
            lastMessagePreview = "",
            lastMessageFromMe = false,
            lastMessageStatus = MessageStatus.READ,
            disappearingDurationHours = disappearingDurationHours,
            communityId = communityId,
            isAnnouncementChannel = isAnnouncementChannel,
            participantPhonesCsv = participantPhonesCsv,
        )
        chatDao.insertChat(chat)
        return chat
    }

    suspend fun deliverBroadcastCopies(
        broadcastChat: ChatEntity,
        type: String,
        text: String,
        imageUri: String? = null,
        mediaUri: String? = null,
        mediaMimeType: String? = null,
        mediaName: String? = null,
        mediaDurationSec: Int = 0,
        status: String = MessageStatus.SENT,
    ): Int {
        if (broadcastChat.type != ChatType.BROADCAST) return 0
        val phones = broadcastChat.participantPhonesCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        var deliveredCount = 0
        for (phone in phones) {
            val contact = chatDao.getContactByPhone(phone)
            val dmChat = openOrCreateDirectChat(
                displayName = contact?.displayName ?: phone,
                phoneE164 = phone,
                remoteUserId = contact?.remoteUserId,
                username = contact?.username,
                avatarUrl = contact?.avatarUrl,
                aboutText = contact?.aboutText,
                isOnline = contact?.isOnline ?: false,
                lastSeenText = contact?.lastSeenText,
                isRegistered = contact?.isRegistered ?: false,
            )
            addMessage(
                chatId = dmChat.id,
                sender = MessageSender.ME,
                type = type,
                text = text,
                imageUri = imageUri,
                mediaUri = mediaUri,
                mediaMimeType = mediaMimeType,
                mediaName = mediaName,
                mediaDurationSec = mediaDurationSec,
                status = status,
                senderLabel = "Broadcast",
            )
            deliveredCount++
        }
        return deliveredCount
    }

    suspend fun openOrCreateDirectChat(
        displayName: String,
        phoneE164: String,
        remoteUserId: String?,
        username: String? = null,
        avatarUrl: String? = null,
        aboutText: String? = null,
        isOnline: Boolean = false,
        lastSeenText: String? = null,
        isRegistered: Boolean = false,
        defaultDisappearingHours: Int = 0,
    ): ChatEntity {
        val now = System.currentTimeMillis()
        val existing = remoteUserId?.let { chatDao.getChatByPeerUserId(it) }
            ?: chatDao.getChatByPeerPhone(phoneE164)

        val contact = ContactEntity(
            phoneE164 = phoneE164,
            displayName = displayName,
            username = username,
            avatarUrl = avatarUrl,
            aboutText = aboutText,
            remoteUserId = remoteUserId,
            isRegistered = isRegistered,
            isOnline = isOnline,
            lastSeenText = lastSeenText,
            isFromPhoneBook = chatDao.getContactByPhone(phoneE164)?.isFromPhoneBook ?: false,
            lastContactedAt = now,
            updatedAt = now,
        )
        chatDao.upsertContact(contact)

        if (existing != null) {
            return existing
        }

        val chat = ChatEntity(
            id = newId(),
            name = displayName,
            type = ChatType.DM,
            unreadCount = 0,
            lastTimestamp = now,
            membersCount = 0,
            lastMessagePreview = "",
            lastMessageFromMe = false,
            lastMessageStatus = MessageStatus.READ,
            peerUserId = remoteUserId,
            peerPhoneE164 = phoneE164,
            disappearingDurationHours = defaultDisappearingHours,
        )
        chatDao.insertChat(chat)
        return chat
    }

    suspend fun saveContact(contact: ContactEntity) {
        val existing = chatDao.getContactByPhone(contact.phoneE164)
        chatDao.upsertContact(
            contact.copy(
                lastContactedAt = maxOf(contact.lastContactedAt, existing?.lastContactedAt ?: 0L),
                isFromPhoneBook = contact.isFromPhoneBook || (existing?.isFromPhoneBook ?: false),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun saveSyncedContacts(contacts: List<ContactEntity>) {
        if (contacts.isEmpty()) return
        val merged = contacts.map { incoming ->
            val existing = chatDao.getContactByPhone(incoming.phoneE164)
            incoming.copy(
                lastContactedAt = existing?.lastContactedAt ?: incoming.lastContactedAt,
                updatedAt = System.currentTimeMillis(),
            )
        }
        chatDao.upsertContacts(merged)
    }

    suspend fun markChatRead(chatId: String) = chatDao.markChatRead(chatId)
    suspend fun setPinned(chatId: String, pinned: Boolean) = chatDao.setPinned(chatId, pinned)
    suspend fun setArchived(chatId: String, archived: Boolean) = chatDao.setArchived(chatId, archived)
    suspend fun setMuted(chatId: String, muted: Boolean) = chatDao.setMuted(chatId, muted)
    suspend fun setFavorite(chatId: String, favorite: Boolean) = chatDao.setFavorite(chatId, favorite)

    suspend fun setDisappearingTimer(chatId: String, hours: Int) {
        chatDao.setDisappearingDuration(chatId, hours)
        val label = when (hours) {
            24 -> "24 hours"
            168 -> "7 days"
            2160 -> "90 days"
            else -> "Off"
        }
        addMessage(
            chatId = chatId,
            sender = MessageSender.SYSTEM,
            type = MessageType.SYSTEM,
            text = if (hours > 0) {
                "Disappearing messages turned on. New messages disappear after $label."
            } else {
                "Disappearing messages turned off."
            },
            status = MessageStatus.READ,
        )
    }

    suspend fun addMessage(
        chatId: String,
        sender: String,
        type: String,
        text: String,
        imageUri: String? = null,
        mediaUri: String? = null,
        mediaMimeType: String? = null,
        mediaName: String? = null,
        mediaDurationSec: Int = 0,
        status: String = MessageStatus.SENT,
        senderLabel: String? = null,
        replyTo: MessageEntity? = null,
        incrementUnread: Boolean = false,
    ): MessageEntity {
        val now = System.currentTimeMillis()
        val currentChat = chatDao.getChatById(chatId)
        val expiresAt = currentChat?.disappearingDurationHours
            ?.takeIf { it > 0 && type != MessageType.SYSTEM }
            ?.let { now + it * 3_600_000L }

        val msg = MessageEntity(
            id = newId(),
            chatId = chatId,
            sender = sender,
            senderLabel = senderLabel,
            type = type,
            text = text,
            imageUri = imageUri,
            mediaUri = mediaUri,
            mediaMimeType = mediaMimeType,
            mediaName = mediaName,
            mediaDurationSec = mediaDurationSec,
            timestamp = now,
            status = status,
            replyToMessageId = replyTo?.id,
            replyToText = replyTo?.let { buildPreview(it.type, it.text, it.mediaName) },
            replyToSender = replyTo?.let {
                if (it.sender == MessageSender.ME) "You" else it.senderLabel ?: "Contact"
            },
            expiresAt = expiresAt,
        )
        chatDao.insertMessage(msg)

        val preview = buildPreview(type, text, mediaName)
        val unread = if (incrementUnread) (currentChat?.unreadCount ?: 0) + 1 else 0
        chatDao.updateChatPreview(
            chatId = chatId,
            unreadCount = unread,
            lastTimestamp = now,
            preview = preview,
            fromMe = sender == MessageSender.ME,
            status = status,
        )
        currentChat?.peerPhoneE164?.let { phone ->
            chatDao.markContactRecent(phone, now)
        }
        return msg
    }

    suspend fun togglePollVote(messageId: String, optionId: String) {
        val msg = chatDao.getMessageById(messageId) ?: return
        if (msg.type != MessageType.POLL) return
        val updatedJson = MessagePayloadHelper.togglePollVote(msg.text, optionId)
        chatDao.updateMessageRawText(messageId, updatedJson)
    }

    suspend fun updateMessageStatus(chatId: String, messageId: String, status: String) {
        chatDao.updateMessageStatus(messageId, status)
        val chat = chatDao.getChatById(chatId)
        if (chat != null && chat.lastMessageFromMe) {
            chatDao.updateChatPreview(
                chatId = chatId,
                unreadCount = chat.unreadCount,
                lastTimestamp = chat.lastTimestamp,
                preview = chat.lastMessagePreview,
                fromMe = true,
                status = status,
            )
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newText: String) {
        val clean = newText.trim()
        if (clean.isEmpty()) return
        chatDao.editMessage(messageId, clean)
        val msgs = chatDao.getMessagesOnce(chatId)
        val last = msgs.lastOrNull()
        if (last?.id == messageId) {
            val chat = chatDao.getChatById(chatId) ?: return
            chatDao.updateChatPreview(
                chatId = chatId,
                unreadCount = chat.unreadCount,
                lastTimestamp = last.timestamp,
                preview = buildPreview(last.type, clean, last.mediaName),
                fromMe = last.sender == MessageSender.ME,
                status = last.status,
            )
        }
    }

    suspend fun toggleStar(messageId: String, currentStarred: Boolean) {
        chatDao.setMessageStarred(messageId, !currentStarred)
    }

    suspend fun setReaction(messageId: String, emoji: String?) {
        val current = chatDao.getMessageById(messageId)?.reactionEmoji
        val next = if (current == emoji) null else emoji
        chatDao.setMessageReaction(messageId, next)
    }

    suspend fun deleteMessageForMe(chatId: String, messageId: String) {
        chatDao.deleteMessageById(messageId)
        refreshChatPreviewFromLast(chatId)
    }

    suspend fun deleteMessageForEveryone(chatId: String, messageId: String) {
        chatDao.markDeletedForEveryone(messageId)
        refreshChatPreviewFromLast(chatId)
    }

    suspend fun forwardMessage(source: MessageEntity, targetChatId: String) {
        addMessage(
            chatId = targetChatId,
            sender = MessageSender.ME,
            type = source.type,
            text = source.text,
            imageUri = source.imageUri,
            mediaUri = source.mediaUri,
            mediaMimeType = source.mediaMimeType,
            mediaName = source.mediaName,
            mediaDurationSec = source.mediaDurationSec,
            status = MessageStatus.SENT,
        )
    }

    private suspend fun refreshChatPreviewFromLast(chatId: String) {
        val chat = chatDao.getChatById(chatId) ?: return
        val last = chatDao.getMessagesOnce(chatId).lastOrNull()
        chatDao.updateChatPreview(
            chatId = chatId,
            unreadCount = chat.unreadCount,
            lastTimestamp = last?.timestamp ?: chat.lastTimestamp,
            preview = last?.let { buildPreview(it.type, it.text, it.mediaName) } ?: "",
            fromMe = last?.sender == MessageSender.ME,
            status = last?.status ?: MessageStatus.READ,
        )
    }

    suspend fun clearChat(chatId: String) {
        chatDao.clearChatMessages(chatId)
        chatDao.updateChatPreview(
            chatId = chatId,
            unreadCount = 0,
            lastTimestamp = System.currentTimeMillis(),
            preview = "",
            fromMe = false,
            status = MessageStatus.READ,
        )
    }

    suspend fun deleteChat(chatId: String) = chatDao.deleteChat(chatId)

    suspend fun copyPickedImageToInternalStorage(sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val dir = File(appContext.filesDir, "chat_images").apply { mkdirs() }
        val dest = File(dir, "img_${UUID.randomUUID()}.jpg")
        appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            dest.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Could not read selected image")
        Uri.fromFile(dest).toString()
    }

    suspend fun copyDocumentToInternalStorage(sourceUri: Uri): Triple<String, String, String> =
        withContext(Dispatchers.IO) {
            val mime = appContext.contentResolver.getType(sourceUri) ?: "application/octet-stream"
            var displayName = "Document"
            appContext.contentResolver.query(sourceUri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    displayName = cursor.getString(idx).orEmpty().ifBlank { "Document" }
                }
            }
            val safeExt = displayName.substringAfterLast('.', "").take(6).ifBlank { "bin" }
            val dir = File(appContext.filesDir, "chat_docs").apply { mkdirs() }
            val dest = File(dir, "doc_${UUID.randomUUID()}.$safeExt")
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Could not read document")
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                dest,
            ).toString()
            Triple(contentUri, mime, displayName)
        }

    fun createCameraCaptureUri(): Uri {
        val dir = File(appContext.cacheDir, "camera_cache").apply { mkdirs() }
        val photo = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            photo,
        )
    }

    private fun buildPreview(type: String, text: String, mediaName: String? = null): String {
        return when (type) {
            MessageType.IMAGE -> if (text.isNotBlank()) "📷 $text" else "📷 Photo"
            MessageType.VOICE -> "🎤 Voice message"
            MessageType.DOCUMENT -> "📄 ${mediaName ?: "Document"}"
            MessageType.POLL -> {
                val q = MessagePayloadHelper.decodePoll(text)?.question.orEmpty()
                if (q.isNotBlank()) "📊 Poll: $q" else "📊 Poll"
            }
            MessageType.CONTACT -> {
                val c = MessagePayloadHelper.decodeContact(text)?.name.orEmpty()
                if (c.isNotBlank()) "👤 $c" else "👤 Contact"
            }
            MessageType.LOCATION -> {
                val l = MessagePayloadHelper.decodeLocation(text)?.title.orEmpty()
                if (l.isNotBlank()) "📍 $l" else "📍 Location"
            }
            else -> text
        }
    }

    companion object {
        const val SAM_ASSISTANT_CHAT_ID = "chat_sam_assistant"
        const val SAM_ASSISTANT_NAME = "S.A.M Assistant"
        const val SELF_NOTES_CHAT_ID = "chat_self_notes"

        fun newId(): String = "id_${System.currentTimeMillis().toString(36)}_${UUID.randomUUID().toString().take(6)}"
    }
}
