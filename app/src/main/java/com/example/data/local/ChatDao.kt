package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query(
        "SELECT * FROM chats " +
            "ORDER BY isPinned DESC, CASE WHEN type = 'ai' THEN 0 ELSE 1 END, lastTimestamp DESC"
    )
    fun observeChats(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats WHERE communityId = :communityId ORDER BY isAnnouncementChannel DESC, lastTimestamp DESC")
    fun observeCommunityChats(communityId: String): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats WHERE id = :chatId LIMIT 1")
    suspend fun getChatById(chatId: String): ChatEntity?

    @Query("SELECT * FROM chats WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getChatByName(name: String): ChatEntity?

    @Query("SELECT * FROM chats WHERE peerUserId = :peerUserId LIMIT 1")
    suspend fun getChatByPeerUserId(peerUserId: String): ChatEntity?

    @Query("SELECT * FROM chats WHERE peerPhoneE164 = :phoneE164 LIMIT 1")
    suspend fun getChatByPeerPhone(phoneE164: String): ChatEntity?

    @Query("SELECT COUNT(*) FROM chats")
    suspend fun countChats(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChat(chat: ChatEntity)

    @Query(
        "UPDATE chats SET unreadCount = :unreadCount, lastTimestamp = :lastTimestamp, " +
            "lastMessagePreview = :preview, lastMessageFromMe = :fromMe, lastMessageStatus = :status " +
            "WHERE id = :chatId"
    )
    suspend fun updateChatPreview(
        chatId: String,
        unreadCount: Int,
        lastTimestamp: Long,
        preview: String,
        fromMe: Boolean,
        status: String,
    )

    @Query("UPDATE chats SET isPinned = :pinned WHERE id = :chatId")
    suspend fun setPinned(chatId: String, pinned: Boolean)

    @Query("UPDATE chats SET isArchived = :archived WHERE id = :chatId")
    suspend fun setArchived(chatId: String, archived: Boolean)

    @Query("UPDATE chats SET isMuted = :muted WHERE id = :chatId")
    suspend fun setMuted(chatId: String, muted: Boolean)

    @Query("UPDATE chats SET isFavorite = :favorite WHERE id = :chatId")
    suspend fun setFavorite(chatId: String, favorite: Boolean)

    @Query("UPDATE chats SET disappearingDurationHours = :hours WHERE id = :chatId")
    suspend fun setDisappearingDuration(chatId: String, hours: Int)

    @Query("UPDATE chats SET communityId = :communityId WHERE id = :chatId")
    suspend fun attachChatToCommunity(chatId: String, communityId: String?)

    @Query("UPDATE chats SET unreadCount = 0 WHERE id = :chatId")
    suspend fun markChatRead(chatId: String)

    @Query("DELETE FROM chats WHERE id = :chatId")
    suspend fun deleteChat(chatId: String)

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    fun observeMessages(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE isStarred = 1 AND isDeletedForEveryone = 0 ORDER BY timestamp DESC")
    fun observeStarredMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    suspend fun getMessagesOnce(chatId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("UPDATE messages SET status = :status WHERE id = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: String)

    @Query("UPDATE messages SET text = :text, isEdited = 1 WHERE id = :messageId")
    suspend fun editMessage(messageId: String, text: String)

    @Query("UPDATE messages SET text = :text WHERE id = :messageId")
    suspend fun updateMessageRawText(messageId: String, text: String)

    @Query("UPDATE messages SET isStarred = :starred WHERE id = :messageId")
    suspend fun setMessageStarred(messageId: String, starred: Boolean)

    @Query("UPDATE messages SET reactionEmoji = :emoji WHERE id = :messageId")
    suspend fun setMessageReaction(messageId: String, emoji: String?)

    @Query(
        "UPDATE messages SET text = 'This message was deleted', imageUri = NULL, " +
            "mediaUri = NULL, mediaMimeType = NULL, mediaName = NULL, mediaDurationSec = 0, " +
            "type = 'text', isDeletedForEveryone = 1, reactionEmoji = NULL WHERE id = :messageId"
    )
    suspend fun markDeletedForEveryone(messageId: String)

    @Query("DELETE FROM messages WHERE expiresAt IS NOT NULL AND expiresAt <= :now")
    suspend fun deleteExpiredMessages(now: Long)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: String)

    @Query("DELETE FROM messages WHERE chatId = :chatId")
    suspend fun clearChatMessages(chatId: String)

    @Query("SELECT * FROM contacts ORDER BY isRegistered DESC, displayName ASC")
    fun observeContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE lastContactedAt > 0 ORDER BY lastContactedAt DESC LIMIT 10")
    fun observeRecentContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE phoneE164 = :phoneE164 LIMIT 1")
    suspend fun getContactByPhone(phoneE164: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(contact: ContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContacts(contacts: List<ContactEntity>)

    @Query("UPDATE contacts SET lastContactedAt = :ts WHERE phoneE164 = :phoneE164")
    suspend fun markContactRecent(phoneE164: String, ts: Long)
}

@Dao
interface UpdatesDao {
    @Query("SELECT * FROM statuses WHERE expiresAt > :now ORDER BY isMine DESC, createdAt DESC")
    fun observeActiveStatuses(now: Long): Flow<List<StatusEntity>>

    @Query("SELECT COUNT(*) FROM statuses")
    suspend fun countStatuses(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStatus(status: StatusEntity)

    @Query("UPDATE statuses SET isViewed = 1 WHERE id = :statusId")
    suspend fun markStatusViewed(statusId: String)

    @Query("DELETE FROM statuses WHERE id = :statusId")
    suspend fun deleteStatus(statusId: String)

    @Query("DELETE FROM statuses WHERE expiresAt <= :now")
    suspend fun purgeExpiredStatuses(now: Long)

    @Query("SELECT * FROM channels ORDER BY isFollowing DESC, followerCount DESC")
    fun observeChannels(): Flow<List<ChannelEntity>>

    @Query("SELECT COUNT(*) FROM channels")
    suspend fun countChannels(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannels(channels: List<ChannelEntity>)

    @Query("UPDATE channels SET isFollowing = :following, followerCount = :followers WHERE id = :channelId")
    suspend fun updateChannelFollow(channelId: String, following: Boolean, followers: Int)
}

@Dao
interface CommunityDao {
    @Query("SELECT * FROM communities ORDER BY createdAt DESC")
    fun observeCommunities(): Flow<List<CommunityEntity>>

    @Query("SELECT COUNT(*) FROM communities")
    suspend fun countCommunities(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommunity(community: CommunityEntity)

    @Query("DELETE FROM communities WHERE id = :communityId")
    suspend fun deleteCommunity(communityId: String)
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun observeCallLogs(): Flow<List<CallLogEntity>>

    @Query("SELECT COUNT(*) FROM call_logs")
    suspend fun countCallLogs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(callLog: CallLogEntity)

    @Query("DELETE FROM call_logs WHERE id = :callId")
    suspend fun deleteCallLog(callId: String)

    @Query("DELETE FROM call_logs")
    suspend fun clearAllCallLogs()
}

@Dao
interface AiDao {
    @Query("SELECT * FROM ai_conversations ORDER BY updatedAt DESC")
    fun observeAiConversations(): Flow<List<AiConversationEntity>>

    @Query("SELECT * FROM ai_conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): AiConversationEntity?

    @Query("SELECT COUNT(*) FROM ai_conversations")
    suspend fun countConversations(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: AiConversationEntity)

    @Query("UPDATE ai_conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameConversation(id: String, title: String, updatedAt: Long)

    @Query("UPDATE ai_conversations SET updatedAt = :updatedAt, providerType = :providerType, modelId = :modelId WHERE id = :id")
    suspend fun touchConversation(id: String, updatedAt: Long, providerType: String, modelId: String)

    @Query("DELETE FROM ai_conversations WHERE id = :id")
    suspend fun deleteConversation(id: String)

    @Query("SELECT * FROM ai_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun observeAiMessages(conversationId: String): Flow<List<AiMessageEntity>>

    @Query("SELECT * FROM ai_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    suspend fun getAiMessagesOnce(conversationId: String): List<AiMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiMessage(message: AiMessageEntity)

    @Query("DELETE FROM ai_messages WHERE id = :messageId")
    suspend fun deleteAiMessage(messageId: String)
}
