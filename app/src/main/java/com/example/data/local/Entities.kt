package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object ChatType {
    const val AI = "ai"
    const val DM = "dm"
    const val GROUP = "group"
    const val BROADCAST = "broadcast"
    const val SELF = "self"
}

object MessageType {
    const val TEXT = "text"
    const val IMAGE = "image"
    const val VOICE = "voice"
    const val DOCUMENT = "document"
    const val POLL = "poll"
    const val CONTACT = "contact"
    const val LOCATION = "location"
    const val SYSTEM = "system"
}

object MessageSender {
    const val ME = "me"
    const val THEM = "them"
    const val SYSTEM = "system"
}

object MessageStatus {
    const val PENDING = "pending"
    const val SENT = "sent"
    const val DELIVERED = "delivered"
    const val READ = "read"
}

object CallDirection {
    const val OUTGOING = "outgoing"
    const val INCOMING = "incoming"
    const val MISSED = "missed"
}

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String = ChatType.DM,
    val unreadCount: Int = 0,
    val lastTimestamp: Long = System.currentTimeMillis(),
    val membersCount: Int = 0,
    val lastMessagePreview: String = "",
    val lastMessageFromMe: Boolean = false,
    val lastMessageStatus: String = MessageStatus.READ,
    val peerUserId: String? = null,
    val peerPhoneE164: String? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val isFavorite: Boolean = false,
    val disappearingDurationHours: Int = 0,
    val communityId: String? = null,
    val isAnnouncementChannel: Boolean = false,
    val participantPhonesCsv: String = "",
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatEntity::class,
            parentColumns = ["id"],
            childColumns = ["chatId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["chatId", "timestamp"])],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val sender: String,
    val senderLabel: String? = null,
    val type: String = MessageType.TEXT,
    val text: String = "",
    val imageUri: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = MessageStatus.SENT,
    val replyToMessageId: String? = null,
    val replyToText: String? = null,
    val replyToSender: String? = null,
    val isStarred: Boolean = false,
    val isEdited: Boolean = false,
    val isDeletedForEveryone: Boolean = false,
    val reactionEmoji: String? = null,
    val mediaUri: String? = null,
    val mediaMimeType: String? = null,
    val mediaName: String? = null,
    val mediaDurationSec: Int = 0,
    val expiresAt: Long? = null,
)

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val phoneE164: String,
    val displayName: String,
    val username: String? = null,
    val avatarUrl: String? = null,
    val aboutText: String? = null,
    val remoteUserId: String? = null,
    val isRegistered: Boolean = false,
    val isOnline: Boolean = false,
    val lastSeenText: String? = null,
    val isFromPhoneBook: Boolean = false,
    val lastContactedAt: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "statuses")
data class StatusEntity(
    @PrimaryKey val id: String,
    val authorName: String,
    val authorPhone: String? = null,
    val isMine: Boolean = false,
    val type: String = "text", // "text" or "image"
    val text: String = "",
    val imageUri: String? = null,
    val backgroundColorHex: Long = 0xFF008069L,
    val viewerNamesCsv: String = "",
    val viewCount: Int = 0,
    val isViewed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 86_400_000L,
)

@Entity(tableName = "channels")
data class ChannelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val followerCount: Int = 0,
    val isVerified: Boolean = true,
    val isFollowing: Boolean = false,
    val latestPostText: String = "",
    val latestPostAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "communities")
data class CommunityEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val announcementChatId: String,
    val memberCount: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey val id: String,
    val peerName: String,
    val peerPhone: String? = null,
    val chatId: String? = null,
    val isVideo: Boolean = false,
    val direction: String = CallDirection.OUTGOING,
    val durationSec: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
)

// Logically separated S.A.M AI tables (isolated from private messaging tables)
@Entity(tableName = "ai_conversations")
data class AiConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val providerType: String = "GEMINI_FREE",
    val modelId: String = "gemini-4-hydrogen",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "ai_messages",
    foreignKeys = [
        ForeignKey(
            entity = AiConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["conversationId", "timestamp"])],
)
data class AiMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String, // "user" or "assistant"
    val text: String,
    val imageUri: String? = null,
    val modelUsed: String? = null,
    val latencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
)
