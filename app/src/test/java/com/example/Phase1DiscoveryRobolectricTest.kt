package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ChatRepository
import com.example.data.remote.DiscoveredProfile
import com.example.ui.ContactSyncUiState
import com.example.ui.PhoneLookupUiState
import com.example.ui.screens.NewChatScreen
import com.example.ui.theme.SamChatTheme
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1DiscoveryRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var repo: ChatRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ChatRepository(db.chatDao(), context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `openOrCreateDirectChat prevents duplicate conversations for same peer`() = runTest {
        val first = repo.openOrCreateDirectChat(
            displayName = "Rahim",
            phoneE164 = "+8801712345678",
            remoteUserId = "user-uuid-123",
            isRegistered = true,
        )
        val second = repo.openOrCreateDirectChat(
            displayName = "Rahim",
            phoneE164 = "+8801712345678",
            remoteUserId = "user-uuid-123",
            isRegistered = true,
        )
        assertEquals(first.id, second.id)
    }

    @Test
    fun `new chat screen shows profile actions when registered user is found`() {
        val profile = DiscoveredProfile(
            userId = "u1",
            phoneE164 = "+8801712345678",
            displayName = "Karim Ahmed",
            username = "karim",
            avatarUrl = null,
            aboutText = "Available",
            isOnline = true,
            lastSeen = null,
        )
        composeTestRule.setContent {
            SamChatTheme {
                NewChatScreen(
                    contacts = emptyList(),
                    recentContacts = emptyList(),
                    phoneLookupState = PhoneLookupUiState.Found(profile),
                    contactSyncState = ContactSyncUiState.Idle,
                    isSupabaseConfigured = true,
                    onBack = {},
                    onSearchPhone = { _, _ -> },
                    onResetPhoneSearch = {},
                    onMessageProfile = {},
                    onMessageContact = {},
                    onSaveNewContact = { _, _, _ -> },
                    onCreateGroup = {},
                    onSyncDeviceContacts = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Karim Ahmed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("discovered_message_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("discovered_view_profile_button").assertIsDisplayed()
    }

    @Test
    fun `new chat screen shows invite prompt when phone number is not registered`() {
        composeTestRule.setContent {
            SamChatTheme {
                NewChatScreen(
                    contacts = emptyList(),
                    recentContacts = emptyList(),
                    phoneLookupState = PhoneLookupUiState.NotRegistered("+8801999999999"),
                    contactSyncState = ContactSyncUiState.Idle,
                    isSupabaseConfigured = true,
                    onBack = {},
                    onSearchPhone = { _, _ -> },
                    onResetPhoneSearch = {},
                    onMessageProfile = {},
                    onMessageContact = {},
                    onSaveNewContact = { _, _, _ -> },
                    onCreateGroup = {},
                    onSyncDeviceContacts = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("This number is not registered on S.A.M CHAT.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("unregistered_invite_button").assertIsDisplayed()
    }
}
