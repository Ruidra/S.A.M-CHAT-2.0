package com.example

import android.content.Context
import android.os.Build
import android.os.Looper
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.remote.FirebasePhoneAuthHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27], application = SamChatApplication::class)
class Api27StartupTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `application and main activity launch past splash and record startup diagnostics on api 27`() {
        assertEquals(Build.VERSION_CODES.O_MR1, Build.VERSION.SDK_INT)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getInstance(context)
        assertNotNull(db)

        // Advance Robolectric main looper past the 650ms splash delay so AuthScreen composes.
        composeTestRule.waitUntil(timeoutMillis = 5000L) {
            shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS)
            composeTestRule.onAllNodesWithTag("login_submit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Verify Room database opens and is queryable on API 27 SQLite.
        runBlocking {
            val count = db.chatDao().countChats()
            assertTrue("Expected non-negative chat count", count >= 0)
        }

        // Verify all required startup diagnostic stages were recorded.
        val stages = StartupDiagnostics.snapshot().map { it.stage }.toSet()
        assertTrue("Missing APP_PROCESS stage", stages.contains(StartupStage.APP_PROCESS))
        assertTrue("Missing FIREBASE stage", stages.contains(StartupStage.FIREBASE))
        assertTrue("Missing SUPABASE stage", stages.contains(StartupStage.SUPABASE))
        assertTrue("Missing DATABASE stage", stages.contains(StartupStage.DATABASE))
        assertTrue("Missing MAIN_ACTIVITY stage", stages.contains(StartupStage.MAIN_ACTIVITY))
        assertTrue("Missing COMPOSE_UI stage", stages.contains(StartupStage.COMPOSE_UI))
        assertTrue("Missing NAVIGATION stage", stages.contains(StartupStage.NAVIGATION))

        // Verify safe FirebasePhoneAuthHelper instantiation does not crash on API 27.
        val phoneAuthHelper = FirebasePhoneAuthHelper()
        assertNotNull(phoneAuthHelper)

        // Verify interactive Auth -> OTP -> Home transition on API 27.
        composeTestRule.onNodeWithTag("login_name_input").performTextInput("Sam Tester")
        composeTestRule.onNodeWithTag("login_phone_input").performTextInput("+16505551234")
        composeTestRule.onNodeWithTag("test_otp_fallback_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 3000L) {
            shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS)
            composeTestRule.onAllNodesWithTag("otp_code_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("otp_code_input").performTextInput("123456")
        composeTestRule.onNodeWithTag("verify_otp_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000L) {
            shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS)
            composeTestRule.onAllNodesWithTag("nav_tab_chats").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `startup diagnostics persists redacts reads and clears crash report on api 27`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        StartupDiagnostics.clearPendingCrashReport(context)
        org.junit.Assert.assertNull(StartupDiagnostics.getPendingCrashReport(context))

        val error = IllegalStateException("Synthetic failure token=supersecret123 AIzaSyFakeKeyValue1234567890")
        val saved = StartupDiagnostics.saveCrashReport(
            context = context,
            throwable = error,
            stageOverride = StartupStage.COMPOSE_UI.label,
        )

        assertTrue(saved.contains("IllegalStateException"))
        assertTrue(saved.contains(StartupStage.COMPOSE_UI.label))
        assertTrue(saved.contains("[REDACTED]"))
        assertTrue(!saved.contains("supersecret123"))
        assertTrue(!saved.contains("AIzaSyFakeKeyValue1234567890"))

        val loaded = StartupDiagnostics.getPendingCrashReport(context)
        assertEquals(saved, loaded)

        val fallbackView = buildCrashDiagnosticView(
            context = context,
            report = saved,
            onRetryLaunch = {},
        )
        assertNotNull(fallbackView)

        StartupDiagnostics.clearPendingCrashReport(context)
        org.junit.Assert.assertNull(StartupDiagnostics.getPendingCrashReport(context))
    }
}
