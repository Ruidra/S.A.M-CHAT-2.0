package com.example.data.local

import kotlinx.coroutines.flow.Flow
import java.util.UUID

class WhatsAppTabsRepository(
    private val updatesDao: UpdatesDao,
    private val communityDao: CommunityDao,
    private val callLogDao: CallLogDao,
    private val chatRepo: ChatRepository,
    private val chatDao: ChatDao,
) {
    fun observeActiveStatuses(): Flow<List<StatusEntity>> =
        updatesDao.observeActiveStatuses(System.currentTimeMillis())

    val channelsFlow: Flow<List<ChannelEntity>> = updatesDao.observeChannels()
    val communitiesFlow: Flow<List<CommunityEntity>> = communityDao.observeCommunities()
    val callLogsFlow: Flow<List<CallLogEntity>> = callLogDao.observeCallLogs()

    suspend fun seedInitialWhatsAppTabsIfEmpty() {
        val now = System.currentTimeMillis()
        updatesDao.purgeExpiredStatuses(now)

        if (updatesDao.countChannels() == 0) {
            updatesDao.upsertChannels(
                listOf(
                    ChannelEntity(
                        id = "ch_sam_official",
                        name = "S.A.M CHAT Updates",
                        description = "Official free privacy, AI failover & release notes.",
                        followerCount = 14820,
                        isVerified = true,
                        isFollowing = true,
                        latestPostText = "Multi-provider AI failover (Gemini → Groq → OpenRouter Free → Ollama) is now live!",
                        latestPostAt = now - 3_600_000L,
                    ),
                    ChannelEntity(
                        id = "ch_android_kotlin",
                        name = "Android & Kotlin Tips",
                        description = "Daily Jetpack Compose & free developer tools.",
                        followerCount = 9240,
                        isVerified = true,
                        isFollowing = false,
                        latestPostText = "Tip: Use Android Photo Picker for zero-permission image attachments.",
                        latestPostAt = now - 7_200_000L,
                    ),
                    ChannelEntity(
                        id = "ch_bangla_tech",
                        name = "বাংলা টেক কমিউনিটি",
                        description = "নতুন ফ্রি AI টুলস, প্রোগ্রামিং ও মোবাইল টিপস।",
                        followerCount = 6510,
                        isVerified = true,
                        isFollowing = false,
                        latestPostText = "এখন বাংলায় S.A.M AI ব্যবহার করে ভয়েস ও টেক্সট সাহায্য পান সম্পূর্ণ ফ্রিতে!",
                        latestPostAt = now - 10_800_000L,
                    ),
                )
            )
        }

        if (communityDao.countCommunities() == 0) {
            val commId = "comm_sam_hub"
            val announceChat = chatRepo.createChat(
                name = "Announcements • S.A.M Tech Hub",
                type = ChatType.GROUP,
                membersCount = 28,
                communityId = commId,
                isAnnouncementChannel = true,
            )
            chatRepo.addMessage(
                chatId = announceChat.id,
                sender = MessageSender.THEM,
                senderLabel = "Admin",
                type = MessageType.TEXT,
                text = "Welcome to S.A.M Tech Hub Community! Check linked topic groups below for Q&A and updates.",
                status = MessageStatus.READ,
            )
            val generalGroup = chatRepo.createChat(
                name = "General & Help Desk",
                type = ChatType.GROUP,
                membersCount = 19,
                communityId = commId,
            )
            chatRepo.addMessage(
                chatId = generalGroup.id,
                sender = MessageSender.THEM,
                senderLabel = "Community Mod",
                type = MessageType.TEXT,
                text = "Feel free to share polls, voice notes, documents, or ask S.A.M AI for help!",
                status = MessageStatus.READ,
            )
            communityDao.upsertCommunity(
                CommunityEntity(
                    id = commId,
                    name = "S.A.M Tech Hub",
                    description = "Privacy-first messaging, Android & free AI community.",
                    announcementChatId = announceChat.id,
                    memberCount = 28,
                    createdAt = now - 86_400_000L,
                )
            )
        }
    }

    suspend fun postTextStatus(authorName: String, authorPhone: String?, text: String, bgColorHex: Long): StatusEntity {
        val now = System.currentTimeMillis()
        val status = StatusEntity(
            id = "st_${UUID.randomUUID().toString().take(8)}",
            authorName = authorName.ifBlank { "You" },
            authorPhone = authorPhone,
            isMine = true,
            type = "text",
            text = text.trim(),
            backgroundColorHex = bgColorHex,
            viewerNamesCsv = "",
            viewCount = 0,
            isViewed = true,
            createdAt = now,
            expiresAt = now + 86_400_000L,
        )
        updatesDao.upsertStatus(status)
        return status
    }

    suspend fun postImageStatus(authorName: String, authorPhone: String?, imageUri: String, caption: String): StatusEntity {
        val now = System.currentTimeMillis()
        val status = StatusEntity(
            id = "st_${UUID.randomUUID().toString().take(8)}",
            authorName = authorName.ifBlank { "You" },
            authorPhone = authorPhone,
            isMine = true,
            type = "image",
            text = caption.trim(),
            imageUri = imageUri,
            backgroundColorHex = 0xFF111B21L,
            viewerNamesCsv = "",
            viewCount = 0,
            isViewed = true,
            createdAt = now,
            expiresAt = now + 86_400_000L,
        )
        updatesDao.upsertStatus(status)
        return status
    }

    suspend fun markStatusViewed(statusId: String) {
        updatesDao.markStatusViewed(statusId)
    }

    suspend fun deleteStatus(statusId: String) {
        updatesDao.deleteStatus(statusId)
    }

    suspend fun toggleChannelFollow(channel: ChannelEntity) {
        val nextFollow = !channel.isFollowing
        val nextCount = if (nextFollow) channel.followerCount + 1 else (channel.followerCount - 1).coerceAtLeast(0)
        updatesDao.updateChannelFollow(channel.id, nextFollow, nextCount)
    }

    suspend fun createCommunity(name: String, description: String): CommunityEntity {
        val commId = "comm_${UUID.randomUUID().toString().take(8)}"
        val announceChat = chatRepo.createChat(
            name = "Announcements • ${name.trim()}",
            type = ChatType.GROUP,
            membersCount = 2,
            communityId = commId,
            isAnnouncementChannel = true,
        )
        chatRepo.addMessage(
            chatId = announceChat.id,
            sender = MessageSender.SYSTEM,
            type = MessageType.SYSTEM,
            text = "Community \"${name.trim()}\" created. Only admins send announcements here.",
            status = MessageStatus.READ,
        )
        val comm = CommunityEntity(
            id = commId,
            name = name.trim(),
            description = description.trim().ifBlank { "WhatsApp-style Community in S.A.M CHAT" },
            announcementChatId = announceChat.id,
            memberCount = 1,
            createdAt = System.currentTimeMillis(),
        )
        communityDao.upsertCommunity(comm)
        return comm
    }

    suspend fun createGroupInCommunity(communityId: String, groupName: String): ChatEntity {
        val group = chatRepo.createChat(
            name = groupName.trim(),
            type = ChatType.GROUP,
            membersCount = 2,
            communityId = communityId,
            isAnnouncementChannel = false,
        )
        chatRepo.addMessage(
            chatId = group.id,
            sender = MessageSender.SYSTEM,
            type = MessageType.SYSTEM,
            text = "Added group \"${groupName.trim()}\" to community.",
            status = MessageStatus.READ,
        )
        return group
    }

    suspend fun attachExistingGroupToCommunity(chatId: String, communityId: String) {
        chatDao.attachChatToCommunity(chatId, communityId)
    }

    suspend fun deleteCommunity(communityId: String) {
        communityDao.deleteCommunity(communityId)
    }

    suspend fun logCall(
        peerName: String,
        peerPhone: String?,
        chatId: String?,
        isVideo: Boolean,
        direction: String,
        durationSec: Int,
    ): CallLogEntity {
        val entry = CallLogEntity(
            id = "call_${UUID.randomUUID().toString().take(8)}",
            peerName = peerName,
            peerPhone = peerPhone,
            chatId = chatId,
            isVideo = isVideo,
            direction = direction,
            durationSec = durationSec,
            timestamp = System.currentTimeMillis(),
        )
        callLogDao.insertCallLog(entry)
        return entry
    }

    suspend fun deleteCallLog(callId: String) = callLogDao.deleteCallLog(callId)
    suspend fun clearAllCallLogs() = callLogDao.clearAllCallLogs()
}
