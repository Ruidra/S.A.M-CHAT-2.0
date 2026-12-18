package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.ChatEntity
import com.example.data.local.ChatRepository
import com.example.data.local.ChatType
import com.example.data.local.CommunityEntity
import com.example.data.local.ContactEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MessagePayloadHelper
import com.example.data.local.MessageSender
import com.example.data.local.MessageType
import com.example.data.local.StatusEntity
import com.example.data.local.UserProfile
import com.example.data.local.WhatsAppTabsRepository
import com.example.ui.ContactSyncUiState
import com.example.ui.PhoneLookupUiState
import com.example.ui.screens.ActiveCallOverlay
import com.example.ui.screens.ActiveCallSession
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.CommunitiesScreen
import com.example.ui.screens.NewChatScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdatesScreen
import com.example.ui.theme.SamChatTheme
import com.example.ui.theme.ThemeMode
import com.example.data.local.AiConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WhatsAppFeaturesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var chatRepo: ChatRepository
    private lateinit var tabsRepo: WhatsAppTabsRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        chatRepo = ChatRepository(db.chatDao(), context)
        tabsRepo = WhatsAppTabsRepository(
            updatesDao = db.updatesDao(),
            communityDao = db.communityDao(),
            callLogDao = db.callLogDao(),
            chatRepo = chatRepo,
            chatDao = db.chatDao(),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `status posting and 24h expiration purge work`() = runTest {
        val posted = tabsRepo.postTextStatus(
            authorName = "Sam",
            authorPhone = "+8801711111111",
            text = "Hello S.A.M Status!",
            bgColorHex = 0xFF008069L,
        )
        assertTrue(posted.expiresAt > posted.createdAt)

        // Insert an already expired status
        db.updatesDao().upsertStatus(
            StatusEntity(
                id = "st_expired",
                authorName = "Old Friend",
                isMine = false,
                text = "Expired",
                createdAt = System.currentTimeMillis() - 100_000_000L,
                expiresAt = System.currentTimeMillis() - 1_000L,
            )
        )
        db.updatesDao().purgeExpiredStatuses(System.currentTimeMillis())
        val active = tabsRepo.observeActiveStatuses().first()
        assertEquals(1, active.size)
        assertEquals("Hello S.A.M Status!", active.first().text)

        tabsRepo.deleteStatus(posted.id)
        assertTrue(tabsRepo.observeActiveStatuses().first().isEmpty())
    }

    @Test
    fun `seedInitialWhatsAppTabs seeds channels and community with linked groups`() = runTest {
        tabsRepo.seedInitialWhatsAppTabsIfEmpty()
        val channels = tabsRepo.channelsFlow.first()
        assertEquals(3, channels.size)

        val firstChannel = channels.first()
        val initialFollow = firstChannel.isFollowing
        tabsRepo.toggleChannelFollow(firstChannel)
        val updatedChannel = tabsRepo.channelsFlow.first().first { it.id == firstChannel.id }
        assertEquals(!initialFollow, updatedChannel.isFollowing)

        val communities = tabsRepo.communitiesFlow.first()
        assertEquals(1, communities.size)
        val hub = communities.first()
        val hubChats = db.chatDao().observeCommunityChats(hub.id).first()
        assertTrue(hubChats.any { it.isAnnouncementChannel })
        assertTrue(hubChats.any { !it.isAnnouncementChannel })
    }

    @Test
    fun `createCommunity and addGroupToCommunity link topic groups cleanly`() = runTest {
        val comm = tabsRepo.createCommunity("Dev Club", "Kotlin & Compose")
        val topic = tabsRepo.createGroupInCommunity(comm.id, "UI Design")
        val linked = db.chatDao().observeCommunityChats(comm.id).first()
        assertEquals(2, linked.size)
        assertTrue(linked.any { it.id == topic.id && !it.isAnnouncementChannel })
    }

    @Test
    fun `call logs insert delete and clear work`() = runTest {
        val log = tabsRepo.logCall(
            peerName = "Karim",
            peerPhone = "+8801812345678",
            chatId = null,
            isVideo = true,
            direction = CallDirection.OUTGOING,
            durationSec = 42,
        )
        assertEquals(1, tabsRepo.callLogsFlow.first().size)
        tabsRepo.deleteCallLog(log.id)
        assertTrue(tabsRepo.callLogsFlow.first().isEmpty())

        tabsRepo.logCall("Rahim", null, null, false, CallDirection.INCOMING, 15)
        tabsRepo.clearAllCallLogs()
        assertTrue(tabsRepo.callLogsFlow.first().isEmpty())
    }

    @Test
    fun `poll encoding and togglePollVote persist in Room`() = runTest {
        val chat = chatRepo.createChat("Poll Group", ChatType.GROUP)
        val payload = MessagePayloadHelper.encodePoll("Tea or Coffee?", listOf("Tea", "Coffee"))
        val msg = chatRepo.addMessage(
            chatId = chat.id,
            sender = MessageSender.ME,
            type = MessageType.POLL,
            text = payload,
        )
        chatRepo.togglePollVote(msg.id, "opt_0")
        val afterVote = MessagePayloadHelper.decodePoll(db.chatDao().getMessageById(msg.id)!!.text)!!
        assertEquals(1, afterVote.options[0].votes)
        assertTrue(afterVote.options[0].votedByMe)

        chatRepo.togglePollVote(msg.id, "opt_0")
        val afterUnvote = MessagePayloadHelper.decodePoll(db.chatDao().getMessageById(msg.id)!!.text)!!
        assertEquals(0, afterUnvote.options[0].votes)
        assertFalse(afterUnvote.options[0].votedByMe)
    }

    @Test
    fun `disappearing timer sets expiry and purgeExpiredMessages cleans old messages`() = runTest {
        val chat = chatRepo.createChat("Secret DM", ChatType.DM)
        chatRepo.setDisappearingTimer(chat.id, 24)
        val updatedChat = chatRepo.getChatById(chat.id)!!
        assertEquals(24, updatedChat.disappearingDurationHours)

        val liveMsg = chatRepo.addMessage(
            chatId = chat.id,
            sender = MessageSender.ME,
            type = MessageType.TEXT,
            text = "Expires in 24h",
        )
        assertNotNull(liveMsg.expiresAt)

        // Insert expired message directly
        db.chatDao().insertMessage(
            MessageEntity(
                id = "expired_1",
                chatId = chat.id,
                sender = MessageSender.ME,
                type = MessageType.TEXT,
                text = "Already expired",
                timestamp = System.currentTimeMillis() - 90_000_000L,
                expiresAt = System.currentTimeMillis() - 1_000L,
            )
        )
        chatRepo.purgeExpiredMessages()
        assertNull(db.chatDao().getMessageById("expired_1"))
        assertNotNull(db.chatDao().getMessageById(liveMsg.id))
    }

    @Test
    fun `updates screen creates text status and toggles channel follow`() {
        var postedText = ""
        var toggledChannelId = ""
        val channel = ChannelEntity(
            id = "ch_1",
            name = "S.A.M News",
            description = "Official updates",
            followerCount = 500,
            isVerified = true,
            isFollowing = false,
            latestPostText = "v2.0 released",
        )
        composeTestRule.setContent {
            SamChatTheme {
                UpdatesScreen(
                    profile = UserProfile(id = "u1", name = "Sam"),
                    statuses = emptyList(),
                    channels = listOf(channel),
                    onPostTextStatus = { txt, _ -> postedText = txt },
                    onPostImageStatus = { _, _ -> },
                    onMarkStatusViewed = {},
                    onDeleteStatus = {},
                    onToggleFollowChannel = { toggledChannelId = it.id },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("channel_follow_ch_1").performClick()
        assertEquals("ch_1", toggledChannelId)

        composeTestRule.onNodeWithTag("fab_text_status").performClick()
        composeTestRule.onNodeWithTag("text_status_input").performTextInput("Sunny day!")
        composeTestRule.onNodeWithTag("post_status_button").performClick()
        assertEquals("Sunny day!", postedText)
    }

    @Test
    fun `communities screen creates community and opens linked group`() {
        var createdName = ""
        var openedChatId = ""
        val comm = CommunityEntity(
            id = "comm_1",
            name = "Android Devs",
            description = "Compose & Kotlin",
            announcementChatId = "chat_ann",
            memberCount = 12,
        )
        val chats = listOf(
            ChatEntity(
                id = "chat_ann",
                name = "Announcements • Android Devs",
                type = ChatType.GROUP,
                communityId = "comm_1",
                isAnnouncementChannel = true,
                lastMessagePreview = "Welcome!",
            )
        )
        composeTestRule.setContent {
            SamChatTheme {
                CommunitiesScreen(
                    communities = listOf(comm),
                    allChats = chats,
                    onOpenChat = { openedChatId = it },
                    onCreateCommunity = { name, _ -> createdName = name },
                    onAddGroupToCommunity = { _, _ -> },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Announcements").performClick()
        assertEquals("chat_ann", openedChatId)

        composeTestRule.onNodeWithTag("fab_new_community").performClick()
        composeTestRule.onNodeWithTag("community_name_input").performTextInput("Book Club")
        composeTestRule.onNodeWithTag("confirm_create_community_button").performClick()
        assertEquals("Book Club", createdName)
    }

    @Test
    fun `calls screen opens call link`() {
        val log = CallLogEntity(
            id = "call_1",
            peerName = "Nadia",
            peerPhone = "+8801700000000",
            isVideo = true,
            direction = CallDirection.OUTGOING,
            durationSec = 30,
        )
        composeTestRule.setContent {
            SamChatTheme {
                CallsScreen(
                    callLogs = listOf(log),
                    contacts = emptyList(),
                    chats = emptyList(),
                    onStartCall = { _, _, _, _ -> },
                    onDeleteCallLog = {},
                    onClearCallLogs = {},
                    onShowToast = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Nadia").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_call_link_row").performClick()
        composeTestRule.onNodeWithText("Free Call Link Ready").assertIsDisplayed()
    }

    @Test
    fun `active call overlay ends cleanly`() {
        var endedCalled = false
        composeTestRule.setContent {
            SamChatTheme {
                ActiveCallOverlay(
                    session = ActiveCallSession(peerName = "Nadia", isVideo = true),
                    onEndCall = { _, _ -> endedCalled = true },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_call_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("end_call_button").performClick()
        assertTrue(endedCalled)
    }

    @Test
    fun `broadcast list delivers copies to each recipient DM chat`() = runTest {
        val c1 = ContactEntity(phoneE164 = "+8801711111111", displayName = "Tariq")
        val c2 = ContactEntity(phoneE164 = "+8801822222222", displayName = "Sadia")
        chatRepo.saveContact(c1)
        chatRepo.saveContact(c2)

        val broadcast = chatRepo.createChat(
            name = "Eid Greetings",
            type = ChatType.BROADCAST,
            membersCount = 2,
            participantPhonesCsv = "${c1.phoneE164},${c2.phoneE164}",
        )
        val count = chatRepo.deliverBroadcastCopies(
            broadcastChat = broadcast,
            type = MessageType.TEXT,
            text = "Eid Mubarak!",
        )
        assertEquals(2, count)

        val dm1 = db.chatDao().getChatByPeerPhone(c1.phoneE164)
        val dm2 = db.chatDao().getChatByPeerPhone(c2.phoneE164)
        assertNotNull(dm1)
        assertNotNull(dm2)
        assertEquals("Eid Mubarak!", chatRepo.getMessagesOnce(dm1!!.id).first().text)
        assertEquals("Eid Mubarak!", chatRepo.getMessagesOnce(dm2!!.id).first().text)
    }

    @Test
    fun `new chat screen opens broadcast dialog and selects contacts`() {
        var createdBroadcastName = ""
        var recipientCount = 0
        val contacts = listOf(
            ContactEntity(phoneE164 = "+8801711111111", displayName = "Tariq"),
            ContactEntity(phoneE164 = "+8801822222222", displayName = "Sadia"),
        )
        composeTestRule.setContent {
            SamChatTheme {
                NewChatScreen(
                    contacts = contacts,
                    recentContacts = emptyList(),
                    phoneLookupState = PhoneLookupUiState.Idle,
                    contactSyncState = ContactSyncUiState.Idle,
                    isSupabaseConfigured = false,
                    onBack = {},
                    onSearchPhone = { _, _ -> },
                    onResetPhoneSearch = {},
                    onMessageProfile = {},
                    onMessageContact = {},
                    onSaveNewContact = { _, _, _ -> },
                    onCreateGroup = {},
                    onSyncDeviceContacts = {},
                    onCreateBroadcast = { name, recipients ->
                        createdBroadcastName = name
                        recipientCount = recipients.size
                    },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("new_chat_lazy_list")
            .performScrollToNode(hasTestTag("action_new_broadcast"))
        composeTestRule.onNodeWithTag("action_new_broadcast").performClick()
        composeTestRule.onNodeWithTag("broadcast_name_input").performTextInput("Friends")
        composeTestRule.onNodeWithTag("broadcast_contact_+8801711111111").performClick()
        composeTestRule.onNodeWithTag("broadcast_contact_+8801822222222").performClick()
        composeTestRule.onNodeWithTag("confirm_create_broadcast_button").performClick()
        assertEquals("Friends", createdBroadcastName)
        assertEquals(2, recipientCount)
    }

    @Test
    fun `settings screen toggles read receipts and opens default message timer`() {
        var receiptsState = true
        var selectedTimer = 0
        composeTestRule.setContent {
            SamChatTheme {
                SettingsScreen(
                    profile = UserProfile(id = "u1", name = "Sam"),
                    themeMode = ThemeMode.AUTO,
                    aiConfig = AiConfig(),
                    isSupabaseConfigured = false,
                    onBack = {},
                    onOpenSamAi = {},
                    onOpenAiSettings = {},
                    onRevokeAiConsent = {},
                    onUpdateProfile = { _, _, _, _ -> },
                    onCycleTheme = {},
                    onLogout = {},
                    readReceiptsEnabled = receiptsState,
                    defaultDisappearingHours = selectedTimer,
                    onToggleReadReceipts = { receiptsState = it },
                    onSetDefaultDisappearingHours = { selectedTimer = it },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("read_receipts_switch").performScrollTo().performClick()
        assertFalse(receiptsState)

        composeTestRule.onNodeWithTag("default_timer_row").performScrollTo().performClick()
        composeTestRule.onNodeWithText("24 hours").performClick()
        composeTestRule.onNodeWithText("Apply").performClick()
        assertEquals(24, selectedTimer)
    }
}
