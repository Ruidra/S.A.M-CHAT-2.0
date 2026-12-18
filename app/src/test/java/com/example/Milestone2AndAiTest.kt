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
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiProviderId
import com.example.data.ai.ProviderConnectionState
import com.example.data.ai.ProviderRuntimeStatus
import com.example.data.local.AiConfig
import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import com.example.data.local.AiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.ChatEntity
import com.example.data.local.ChatRepository
import com.example.data.local.ChatType
import com.example.data.local.MessageSender
import com.example.data.local.MessageType
import com.example.data.local.UserProfile
import com.example.ui.ChatFilter
import com.example.ui.SamAiStreamUiState
import com.example.ui.screens.AiProviderSettingsScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.SamAiScreen
import com.example.ui.theme.SamChatTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class Milestone2AndAiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var chatRepo: ChatRepository
    private lateinit var aiRepo: AiRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        chatRepo = ChatRepository(db.chatDao(), context)
        aiRepo = AiRepository(db.aiDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `seedInitialChats creates assistant and personal notes self chat`() = runTest {
        chatRepo.seedInitialChatsIfEmpty()
        val chats = chatRepo.chatsFlow.first()
        assertTrue(chats.any { it.type == ChatType.AI })
        assertTrue(chats.any { it.type == ChatType.SELF })
    }

    @Test
    fun `message reply edit star reaction forward and delete work correctly`() = runTest {
        val chatA = chatRepo.createChat("Rahim", ChatType.DM)
        val chatB = chatRepo.createChat("Karim", ChatType.DM)

        val first = chatRepo.addMessage(
            chatId = chatA.id,
            sender = MessageSender.ME,
            type = MessageType.TEXT,
            text = "Hello Rahim",
        )
        val reply = chatRepo.addMessage(
            chatId = chatA.id,
            sender = MessageSender.THEM,
            type = MessageType.TEXT,
            text = "Hi there!",
            replyTo = first,
        )
        assertEquals(first.id, reply.replyToMessageId)
        assertEquals("Hello Rahim", reply.replyToText)

        chatRepo.editMessage(chatA.id, first.id, "Hello Rahim (Updated)")
        chatRepo.toggleStar(first.id, currentStarred = false)
        chatRepo.setReaction(first.id, "❤️")

        val updatedFirst = db.chatDao().getMessageById(first.id)!!
        assertEquals("Hello Rahim (Updated)", updatedFirst.text)
        assertTrue(updatedFirst.isEdited)
        assertTrue(updatedFirst.isStarred)
        assertEquals("❤️", updatedFirst.reactionEmoji)

        // Tapping same reaction clears it
        chatRepo.setReaction(first.id, "❤️")
        assertNull(db.chatDao().getMessageById(first.id)!!.reactionEmoji)

        // Forward to chatB
        chatRepo.forwardMessage(updatedFirst, chatB.id)
        val chatBMessages = chatRepo.getMessagesOnce(chatB.id)
        assertEquals(1, chatBMessages.size)
        assertEquals("Hello Rahim (Updated)", chatBMessages.first().text)

        // Delete for everyone vs Delete for me
        chatRepo.deleteMessageForEveryone(chatA.id, first.id)
        val deletedEveryone = db.chatDao().getMessageById(first.id)!!
        assertTrue(deletedEveryone.isDeletedForEveryone)

        chatRepo.deleteMessageForMe(chatA.id, reply.id)
        assertNull(db.chatDao().getMessageById(reply.id))
    }

    @Test
    fun `chat pin archive mute favorite flags persist`() = runTest {
        val chat = chatRepo.createChat("Study Group", ChatType.GROUP, membersCount = 12)
        chatRepo.setPinned(chat.id, true)
        chatRepo.setMuted(chat.id, true)
        chatRepo.setFavorite(chat.id, true)
        chatRepo.setArchived(chat.id, true)

        val stored = chatRepo.getChatById(chat.id)!!
        assertTrue(stored.isPinned)
        assertTrue(stored.isMuted)
        assertTrue(stored.isFavorite)
        assertTrue(stored.isArchived)

        chatRepo.setArchived(chat.id, false)
        assertFalse(chatRepo.getChatById(chat.id)!!.isArchived)
    }

    @Test
    fun `aiRepository manages isolated AI conversations and messages`() = runTest {
        val initial = aiRepo.ensureInitialConversation()
        assertEquals(AiRepository.DEFAULT_AI_CONVERSATION_ID, initial.id)

        val custom = aiRepo.createConversation(
            title = "Kotlin Help",
            providerType = AiProviderId.OLLAMA.id,
            modelId = "llama3.2",
        )
        aiRepo.renameConversation(custom.id, "Kotlin Coroutines")
        aiRepo.addMessage(
            conversationId = custom.id,
            role = "user",
            text = "What is StateFlow?",
            providerType = AiProviderId.OLLAMA.id,
        )
        val msgs = aiRepo.getMessagesOnce(custom.id)
        assertEquals(1, msgs.size)
        assertEquals("What is StateFlow?", msgs.first().text)

        aiRepo.deleteConversation(custom.id)
        assertEquals(1, aiRepo.conversationsFlow.first().size)
    }

    @Test
    fun `chat list screen displays favorites filter and archived toggle`() {
        var selectedFilter = ChatFilter.ALL
        composeTestRule.setContent {
            SamChatTheme {
                ChatListScreen(
                    profile = UserProfile(id = "u1", name = "Sam"),
                    chats = listOf(
                        ChatEntity(
                            id = "c1",
                            name = "Personal Notes (You)",
                            type = ChatType.SELF,
                            isPinned = true,
                            isFavorite = true,
                            lastMessagePreview = "Remember groceries",
                        )
                    ),
                    activeChatId = null,
                    filter = selectedFilter,
                    searchQuery = "",
                    showArchivedChats = false,
                    archivedCount = 2,
                    themeMode = ThemeMode.AUTO,
                    onSelectChat = {},
                    onFilterChange = { selectedFilter = it },
                    onSearchQueryChange = {},
                    onToggleArchivedView = {},
                    onTogglePinChat = {},
                    onToggleArchiveChat = {},
                    onToggleMuteChat = {},
                    onToggleFavoriteChat = {},
                    onCycleTheme = {},
                    onOpenNewChatScreen = {},
                    onOpenSettings = {},
                    onLogout = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("filter_tab_favorites").assertIsDisplayed().performClick()
        assertEquals(ChatFilter.FAVORITES, selectedFilter)
        composeTestRule.onNodeWithTag("archived_chats_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithText("Personal Notes (You)").assertIsDisplayed()
    }

    @Test
    fun `sam ai screen displays active provider and controls`() {
        val conv = AiConversationEntity(
            id = "ai_1",
            title = "S.A.M AI Assistant",
            providerType = AiProviderId.GEMINI.id,
            modelId = "gemini-4-hydrogen",
        )
        val msg = AiMessageEntity(
            id = "m_1",
            conversationId = "ai_1",
            role = "assistant",
            text = "Hello! Ask me anything.",
            modelUsed = "gemini-4-hydrogen",
            latencyMs = 120L,
        )
        composeTestRule.setContent {
            SamChatTheme {
                SamAiScreen(
                    conversations = listOf(conv),
                    activeConversation = conv,
                    messages = listOf(msg),
                    aiConfig = AiConfig(),
                    currentProviderId = AiProviderId.GEMINI,
                    lastUsedProviderId = null,
                    streamState = SamAiStreamUiState.Idle,
                    onSelectConversation = {},
                    onNewConversation = {},
                    onRenameConversation = { _, _ -> },
                    onDeleteConversation = {},
                    onSendPrompt = { _, _ -> },
                    onRegenerateLast = {},
                    onRetryError = {},
                    onDismissError = {},
                    onOpenAiSettings = {},
                    onShowToast = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("S.A.M AI Assistant").assertIsDisplayed()
        composeTestRule.onNodeWithText("Google Gemini • gemini-4-hydrogen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sam_ai_settings_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sam_ai_history_button").assertIsDisplayed()
    }

    @Test
    fun `ai provider settings screen allows reordering toggling and testing providers`() {
        var latestSavedConfig = AiConfig()
        var testedProvider: AiProviderId? = null
        val statuses = AiProviderId.DEFAULT_PRIORITY.associateWith { id ->
            ProviderRuntimeStatus(
                providerId = id,
                enabled = true,
                priorityIndex = id.ordinal,
                modelName = id.defaultModel,
                connectionState = if (id == AiProviderId.GEMINI) {
                    ProviderConnectionState.CONNECTED
                } else {
                    ProviderConnectionState.UNKNOWN
                },
            )
        }

        composeTestRule.setContent {
            SamChatTheme {
                AiProviderSettingsScreen(
                    aiConfig = latestSavedConfig,
                    providerStatuses = statuses,
                    currentProviderId = null,
                    lastUsedProviderId = AiProviderId.GEMINI,
                    testingProviderId = null,
                    lastHealthResults = emptyMap(),
                    onBack = {},
                    onSaveConfig = { latestSavedConfig = it },
                    onTestConnection = { id, _ -> testedProvider = id },
                    onRevokeConsent = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_provider_settings_list")
            .performScrollToNode(hasTestTag("provider_card_gemini"))
        composeTestRule.onNodeWithText("Google Gemini").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_connection_gemini").performScrollTo().performClick()
        assertEquals(AiProviderId.GEMINI, testedProvider)

        composeTestRule.onNodeWithTag("ai_provider_settings_list")
            .performScrollToNode(hasTestTag("provider_card_groq"))
        composeTestRule.onNodeWithText("Groq").assertIsDisplayed()
        composeTestRule.onNodeWithTag("move_up_groq").performScrollTo().performClick()
        assertEquals(AiProviderId.GROQ, latestSavedConfig.priorityOrder.first())

        composeTestRule.onNodeWithTag("ai_provider_settings_list")
            .performScrollToNode(hasTestTag("provider_card_groq"))
        composeTestRule.onNodeWithTag("provider_switch_groq").performScrollTo().performClick()
        assertFalse(latestSavedConfig.groqEnabled)
    }
}
