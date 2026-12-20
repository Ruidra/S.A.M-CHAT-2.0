package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainNavTab
import com.example.ui.SamChatViewModel
import com.example.ui.screens.ActiveCallOverlay
import com.example.ui.screens.AiProviderSettingsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.CommunitiesScreen
import com.example.ui.screens.EmptyChatPane
import com.example.ui.screens.NewChatScreen
import com.example.ui.screens.SamAiScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UpdatesScreen
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamChatTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StartupDiagnostics.recordOk(
            StartupStage.MAIN_ACTIVITY,
            "onCreate entered (savedState=${savedInstanceState != null})",
        )

        // If the previous launch crashed, show the plain Android View error report BEFORE
        // touching App Check, edge-to-edge, Compose, or ViewModels.
        val pendingCrashReport = StartupDiagnostics.getPendingCrashReport(this)
        if (pendingCrashReport != null) {
            showCrashDiagnosticView(pendingCrashReport)
            return
        }

        // STEP 1: Configure App Check with launch intent before any UI or ViewModels
        try {
            configureAppCheck(this, intent)
        } catch (t: Throwable) {
            StartupDiagnostics.recordWarn(
                StartupStage.FIREBASE,
                "App Check setup threw during startup; continuing without it",
                t,
            )
        }

        try {
            enableEdgeToEdge()
        } catch (t: Throwable) {
            StartupDiagnostics.recordWarn(
                StartupStage.MAIN_ACTIVITY,
                "enableEdgeToEdge failed on this ROM; continuing with default window insets",
                t,
            )
        }

        // STEP 2: Initialize Compose UI
        try {
            setContent {
                val viewModel: SamChatViewModel = viewModel()
                val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) {
                    StartupDiagnostics.recordOk(StartupStage.COMPOSE_UI, "Root composition loaded")
                }

                SamChatTheme(themeMode = userPrefs.themeMode) {
                    SamChatRoot(viewModel = viewModel)
                }
            }
        } catch (t: Throwable) {
            StartupDiagnostics.recordFailure(
                StartupStage.COMPOSE_UI,
                "Failed to load Compose UI",
                t,
            )
            val report = StartupDiagnostics.saveCrashReport(
                context = this,
                throwable = t,
                stageOverride = StartupStage.COMPOSE_UI.label,
            )
            showCrashDiagnosticView(report)
        }
    }

    private fun showCrashDiagnosticView(report: String) {
        val view = buildCrashDiagnosticView(
            context = this,
            report = report,
            onRetryLaunch = {
                StartupDiagnostics.clearPendingCrashReport(this)
                recreate()
            },
        )
        setContentView(view)
    }
}

private enum class MobilePaneState {
    HOME_TABS, NEW_CHAT, SETTINGS, AI_SETTINGS, CHAT_DETAIL
}

@Composable
private fun SamChatRoot(viewModel: SamChatViewModel) {
    val sam = LocalSamColors.current
    val showSplash by viewModel.showSplash.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsScreenOpen.collectAsStateWithLifecycle()
    val isAiSettingsOpen by viewModel.isAiSettingsOpen.collectAsStateWithLifecycle()
    val isNewChatOpen by viewModel.isNewChatScreenOpen.collectAsStateWithLifecycle()
    val allChats by viewModel.allChats.collectAsStateWithLifecycle()
    val chats by viewModel.filteredChats.collectAsStateWithLifecycle()
    val showArchivedChats by viewModel.showArchivedChats.collectAsStateWithLifecycle()
    val archivedChatsCount by viewModel.archivedChatsCount.collectAsStateWithLifecycle()
    val activeChat by viewModel.activeChat.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val replyingToMessage by viewModel.replyingToMessage.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val forwardingMessage by viewModel.forwardingMessage.collectAsStateWithLifecycle()
    val pendingAiConsent by viewModel.pendingAiConsentRequest.collectAsStateWithLifecycle()
    val inChatAiToolState by viewModel.inChatAiToolState.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val recentContacts by viewModel.recentContacts.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val inChatSearchQuery by viewModel.inChatSearchQuery.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val aiConversations by viewModel.aiConversations.collectAsStateWithLifecycle()
    val activeAiConversation by viewModel.activeAiConversation.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val samAiStreamState by viewModel.samAiStreamState.collectAsStateWithLifecycle()
    val aiProviderStatuses by viewModel.aiProviderStatuses.collectAsStateWithLifecycle()
    val currentAiProviderId by viewModel.currentAiProviderId.collectAsStateWithLifecycle()
    val lastUsedAiProviderId by viewModel.lastUsedAiProviderId.collectAsStateWithLifecycle()
    val testingProviderId by viewModel.testingProviderId.collectAsStateWithLifecycle()
    val providerHealthResults by viewModel.providerHealthResults.collectAsStateWithLifecycle()
    val phoneLookupState by viewModel.phoneLookupState.collectAsStateWithLifecycle()
    val contactSyncState by viewModel.contactSyncState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val communities by viewModel.communities.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val starredMessages by viewModel.starredMessages.collectAsStateWithLifecycle()
    val activeCallSession by viewModel.activeCallSession.collectAsStateWithLifecycle()
    val voiceRecordingState by viewModel.voiceRecordingState.collectAsStateWithLifecycle()
    val voicePlaybackState by viewModel.voicePlaybackState.collectAsStateWithLifecycle()

    val totalUnreadChats = allChats.filter { !it.isArchived }.sumOf { it.unreadCount }
    val unviewedUpdatesCount = statuses.count { !it.isMine && !it.isViewed }

    LaunchedEffect(Unit) {
        StartupDiagnostics.recordOk(StartupStage.NAVIGATION, "State-driven navigation ready")
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2200L)
            viewModel.consumeToast()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            showSplash -> SplashScreen()

            !userPrefs.profile.isLoggedIn -> {
                AuthScreen(onLogin = { name, handle, phoneE164 -> viewModel.login(name, handle, phoneE164) })
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideLayout = maxWidth >= 700.dp
                    val paneWidth = (maxWidth * 0.38f).coerceIn(300.dp, 420.dp)

                    if (isWideLayout) {
                        BackHandler(enabled = isNewChatOpen || isSettingsOpen || isAiSettingsOpen) {
                            when {
                                isAiSettingsOpen -> viewModel.closeAiSettingsScreen()
                                isSettingsOpen -> viewModel.closeSettingsScreen()
                                isNewChatOpen -> viewModel.closeNewChatScreen()
                            }
                        }

                        Row(modifier = Modifier.fillMaxSize()) {
                            NavigationRail(
                                containerColor = sam.panelSecondary,
                            ) {
                                MainNavTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab && !isSettingsOpen && !isAiSettingsOpen
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            viewModel.closeNewChatScreen()
                                            viewModel.closeAiSettingsScreen()
                                            viewModel.closeSettingsScreen()
                                            viewModel.selectMainTab(tab)
                                        },
                                        icon = {
                                            NavTabIcon(
                                                tab = tab,
                                                selected = selected,
                                                unreadChatsCount = totalUnreadChats,
                                                unviewedUpdatesCount = unviewedUpdatesCount,
                                            )
                                        },
                                        label = { Text(tabLabel(tab), fontSize = 11.sp, maxLines = 1) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = sam.chipActiveText,
                                            selectedTextColor = sam.chipActiveText,
                                            indicatorColor = sam.chipActiveBg,
                                            unselectedIconColor = sam.textMuted,
                                            unselectedTextColor = sam.textMuted,
                                        ),
                                    )
                                }
                            }

                            if (isAiSettingsOpen) {
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    AiProviderSettingsScreen(
                                        aiConfig = userPrefs.aiConfig,
                                        providerStatuses = aiProviderStatuses,
                                        currentProviderId = currentAiProviderId,
                                        lastUsedProviderId = lastUsedAiProviderId,
                                        testingProviderId = testingProviderId,
                                        lastHealthResults = providerHealthResults,
                                        onBack = { viewModel.closeAiSettingsScreen() },
                                        onSaveConfig = { viewModel.updateAiConfig(it) },
                                        onTestConnection = { id, cfg -> viewModel.testProviderConnection(id, cfg) },
                                        onRevokeConsent = { viewModel.revokePrivateMessageAiConsent() },
                                    )
                                }
                            } else if (selectedTab == MainNavTab.SAM_AI && !isSettingsOpen && !isNewChatOpen) {
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    SamAiScreen(
                                        conversations = aiConversations,
                                        activeConversation = activeAiConversation,
                                        messages = aiMessages,
                                        aiConfig = userPrefs.aiConfig,
                                        currentProviderId = currentAiProviderId,
                                        lastUsedProviderId = lastUsedAiProviderId,
                                        streamState = samAiStreamState,
                                        onSelectConversation = { viewModel.selectAiConversation(it) },
                                        onNewConversation = { viewModel.createNewAiConversation() },
                                        onRenameConversation = { id, t -> viewModel.renameAiConversation(id, t) },
                                        onDeleteConversation = { viewModel.deleteAiConversation(it) },
                                        onSendPrompt = { txt, uri -> viewModel.sendSamAiPrompt(txt, uri) },
                                        onRegenerateLast = { viewModel.regenerateLastSamAiReply() },
                                        onRetryError = { viewModel.retrySamAiError() },
                                        onDismissError = { viewModel.dismissSamAiError() },
                                        onOpenAiSettings = { viewModel.openAiSettingsScreen() },
                                        onShowToast = { viewModel.showToast(it) },
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .width(paneWidth)
                                        .fillMaxHeight(),
                                ) {
                                    when {
                                        isSettingsOpen -> SettingsScreen(
                                            profile = userPrefs.profile,
                                            themeMode = userPrefs.themeMode,
                                            aiConfig = userPrefs.aiConfig,
                                            isSupabaseConfigured = viewModel.isSupabaseConfigured,
                                            onBack = { viewModel.closeSettingsScreen() },
                                            onOpenSamAi = {
                                                viewModel.closeSettingsScreen()
                                                viewModel.selectMainTab(MainNavTab.SAM_AI)
                                            },
                                            onOpenAiSettings = { viewModel.openAiSettingsScreen() },
                                            onRevokeAiConsent = { viewModel.revokePrivateMessageAiConsent() },
                                            onUpdateProfile = { n, a, p, cc ->
                                                viewModel.updateProfile(n, a, p, cc)
                                            },
                                            onCycleTheme = { viewModel.cycleTheme() },
                                            onLogout = { viewModel.logout() },
                                            readReceiptsEnabled = userPrefs.readReceiptsEnabled,
                                            defaultDisappearingHours = userPrefs.defaultDisappearingHours,
                                            onToggleReadReceipts = { viewModel.setReadReceiptsEnabled(it) },
                                            onSetDefaultDisappearingHours = { viewModel.setDefaultDisappearingHours(it) },
                                            onImportScannedContact = { n, p, a -> viewModel.importScannedContact(n, p, a) },
                                            onShowToast = { viewModel.showToast(it) },
                                        )
                                        isNewChatOpen -> NewChatScreen(
                                            contacts = contacts,
                                            recentContacts = recentContacts,
                                            phoneLookupState = phoneLookupState,
                                            contactSyncState = contactSyncState,
                                            isSupabaseConfigured = viewModel.isSupabaseConfigured,
                                            onBack = { viewModel.closeNewChatScreen() },
                                            onSearchPhone = { raw, cc -> viewModel.searchPhoneNumber(raw, cc) },
                                            onResetPhoneSearch = { viewModel.resetPhoneLookup() },
                                            onMessageProfile = { viewModel.openConversationWithProfile(it) },
                                            onMessageContact = { viewModel.openConversationWithContact(it) },
                                            onSaveNewContact = { n, p, cc -> viewModel.saveNewContact(n, p, cc) },
                                            onCreateGroup = { g -> viewModel.createNewChat(g, isGroup = true) },
                                            onSyncDeviceContacts = { viewModel.syncDeviceContacts() },
                                            onCreateGroupWithMembers = { g, m -> viewModel.createGroupWithMembers(g, m) },
                                            onCreateBroadcast = { b, r -> viewModel.createBroadcastList(b, r) },
                                        )
                                        else -> when (selectedTab) {
                                            MainNavTab.CHATS -> ChatListScreen(
                                                profile = userPrefs.profile,
                                                chats = chats,
                                                activeChatId = activeChat?.id,
                                                filter = filter,
                                                searchQuery = searchQuery,
                                                showArchivedChats = showArchivedChats,
                                                archivedCount = archivedChatsCount,
                                                themeMode = userPrefs.themeMode,
                                                onSelectChat = { viewModel.selectChat(it) },
                                                onFilterChange = { viewModel.setFilter(it) },
                                                onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                                onToggleArchivedView = { viewModel.toggleArchivedView() },
                                                onTogglePinChat = { viewModel.togglePinChat(it) },
                                                onToggleArchiveChat = { viewModel.toggleArchiveChat(it) },
                                                onToggleMuteChat = { viewModel.toggleMuteChat(it) },
                                                onToggleFavoriteChat = { viewModel.toggleFavoriteChat(it) },
                                                onCycleTheme = { viewModel.cycleTheme() },
                                                onOpenNewChatScreen = { viewModel.openNewChatScreen() },
                                                onOpenSettings = { viewModel.openSettingsScreen() },
                                                onLogout = { viewModel.logout() },
                                                starredMessages = starredMessages,
                                                onOpenStarredChat = { viewModel.openChatAndCloseSubscreens(it) },
                                                onCreateCameraUri = { viewModel.createCameraCaptureUri() },
                                                onQuickPhotoStatus = { uri -> viewModel.postImageStatus(uri, "") },
                                                onShowToast = { viewModel.showToast(it) },
                                            )
                                            MainNavTab.UPDATES -> UpdatesScreen(
                                                profile = userPrefs.profile,
                                                statuses = statuses,
                                                channels = channels,
                                                onPostTextStatus = { txt, color -> viewModel.postTextStatus(txt, color) },
                                                onPostImageStatus = { uri, cap -> viewModel.postImageStatus(uri, cap) },
                                                onMarkStatusViewed = { viewModel.markStatusViewed(it) },
                                                onDeleteStatus = { viewModel.deleteStatus(it) },
                                                onToggleFollowChannel = { viewModel.toggleFollowChannel(it) },
                                            )
                                            MainNavTab.COMMUNITIES -> CommunitiesScreen(
                                                communities = communities,
                                                allChats = allChats,
                                                onOpenChat = { viewModel.openChatAndCloseSubscreens(it) },
                                                onCreateCommunity = { n, d -> viewModel.createCommunity(n, d) },
                                                onAddGroupToCommunity = { cid, g -> viewModel.addGroupToCommunity(cid, g) },
                                            )
                                            MainNavTab.CALLS -> CallsScreen(
                                                callLogs = callLogs,
                                                contacts = contacts,
                                                chats = allChats,
                                                onStartCall = { n, p, cid, vid -> viewModel.startCall(n, p, cid, vid) },
                                                onDeleteCallLog = { viewModel.deleteCallLog(it) },
                                                onClearCallLogs = { viewModel.clearCallLogs() },
                                                onShowToast = { viewModel.showToast(it) },
                                            )
                                            MainNavTab.SAM_AI -> Unit
                                        }
                                    }
                                }

                                VerticalDivider(color = sam.divider, thickness = 1.dp)

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                ) {
                                    val current = activeChat
                                    if (current == null) {
                                        EmptyChatPane()
                                    } else {
                                        ChatDetailScreen(
                                            chat = current,
                                            allChats = allChats,
                                            messages = activeMessages,
                                            inChatSearchQuery = inChatSearchQuery,
                                            aiState = aiState,
                                            aiConfig = userPrefs.aiConfig,
                                            replyingToMessage = replyingToMessage,
                                            editingMessage = editingMessage,
                                            forwardingMessage = forwardingMessage,
                                            pendingAiConsent = pendingAiConsent,
                                            inChatAiToolState = inChatAiToolState,
                                            showBackButton = false,
                                            onBack = { viewModel.selectChat(null) },
                                            onInChatSearchChange = { viewModel.setInChatSearchQuery(it) },
                                            onSendText = { viewModel.sendTextMessage(it) },
                                            onPickImage = { uri, caption -> viewModel.sendImageMessage(uri, caption) },
                                            onStartReply = { viewModel.startReply(it) },
                                            onCancelReply = { viewModel.cancelReply() },
                                            onStartEdit = { viewModel.startEdit(it) },
                                            onCancelEdit = { viewModel.cancelEdit() },
                                            onRequestForward = { viewModel.requestForward(it) },
                                            onDismissForward = { viewModel.dismissForward() },
                                            onForwardToChat = { viewModel.forwardToChat(it) },
                                            onToggleStar = { viewModel.toggleStarMessage(it) },
                                            onReactMessage = { id, emoji -> viewModel.reactToMessage(id, emoji) },
                                            onDeleteForMe = { id -> viewModel.deleteMessageForMe(current.id, id) },
                                            onDeleteForEveryone = { id -> viewModel.deleteMessageForEveryone(current.id, id) },
                                            onTriggerAiAction = { m, a -> viewModel.triggerInChatAiAction(m, a) },
                                            onGrantAiConsent = { viewModel.grantPrivateMessageAiConsent() },
                                            onDenyAiConsent = { viewModel.denyPrivateMessageAiConsent() },
                                            onDismissInChatAiResult = { viewModel.dismissInChatAiResult() },
                                            onClearChat = { viewModel.clearActiveChat() },
                                            onDeleteChat = { viewModel.deleteActiveChat() },
                                            onRetryAi = { viewModel.retryAssistantReply() },
                                            onDismissAiError = { viewModel.dismissAiError() },
                                            onShowToast = { viewModel.showToast(it) },
                                            contacts = contacts,
                                            starredMessages = starredMessages,
                                            voiceRecordingState = voiceRecordingState,
                                            voicePlaybackState = voicePlaybackState,
                                            onStartVoiceCall = {
                                                viewModel.startCall(current.name, current.peerPhoneE164, current.id, false)
                                            },
                                            onStartVideoCall = {
                                                viewModel.startCall(current.name, current.peerPhoneE164, current.id, true)
                                            },
                                            onToggleMuteChat = { viewModel.toggleMuteChat(current) },
                                            onSetDisappearingTimer = { h -> viewModel.setDisappearingTimer(current.id, h) },
                                            onOpenChatById = { viewModel.openChatAndCloseSubscreens(it) },
                                            onSendDocument = { viewModel.sendDocumentMessage(it) },
                                            onSendPoll = { q, opts -> viewModel.sendPollMessage(q, opts) },
                                            onVotePollOption = { mid, oid -> viewModel.votePollOption(mid, oid) },
                                            onSendSharedContact = { n, p -> viewModel.sendSharedContactMessage(n, p) },
                                            onOpenSharedContactChat = { n, p -> viewModel.openSharedContactChat(n, p) },
                                            onSendLocation = { t, lat, lng -> viewModel.sendLocationMessage(t, lat, lng) },
                                            onStartVoiceRecording = { viewModel.startVoiceRecording() },
                                            onSendVoiceRecording = { viewModel.sendVoiceRecording() },
                                            onCancelVoiceRecording = { viewModel.cancelVoiceRecording() },
                                            onToggleVoicePlayback = { mid, uri -> viewModel.toggleVoicePlayback(mid, uri) },
                                            onCreateCameraUri = { viewModel.createCameraCaptureUri() },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val paneState = when {
                            isAiSettingsOpen -> MobilePaneState.AI_SETTINGS
                            activeChat != null -> MobilePaneState.CHAT_DETAIL
                            isSettingsOpen -> MobilePaneState.SETTINGS
                            isNewChatOpen -> MobilePaneState.NEW_CHAT
                            else -> MobilePaneState.HOME_TABS
                        }

                        BackHandler(enabled = paneState != MobilePaneState.HOME_TABS) {
                            when (paneState) {
                                MobilePaneState.AI_SETTINGS -> viewModel.closeAiSettingsScreen()
                                MobilePaneState.CHAT_DETAIL -> viewModel.selectChat(null)
                                MobilePaneState.SETTINGS -> viewModel.closeSettingsScreen()
                                MobilePaneState.NEW_CHAT -> viewModel.closeNewChatScreen()
                                MobilePaneState.HOME_TABS -> Unit
                            }
                        }

                        AnimatedContent(
                            targetState = paneState,
                            transitionSpec = {
                                if (targetState.ordinal > initialState.ordinal) {
                                    (slideInHorizontally { it } + fadeIn()) togetherWith
                                        (slideOutHorizontally { -it / 3 } + fadeOut())
                                } else {
                                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                                        (slideOutHorizontally { it } + fadeOut())
                                }
                            },
                            label = "MobileNavTransition",
                        ) { target ->
                            when (target) {
                                MobilePaneState.AI_SETTINGS -> {
                                    AiProviderSettingsScreen(
                                        aiConfig = userPrefs.aiConfig,
                                        providerStatuses = aiProviderStatuses,
                                        currentProviderId = currentAiProviderId,
                                        lastUsedProviderId = lastUsedAiProviderId,
                                        testingProviderId = testingProviderId,
                                        lastHealthResults = providerHealthResults,
                                        onBack = { viewModel.closeAiSettingsScreen() },
                                        onSaveConfig = { viewModel.updateAiConfig(it) },
                                        onTestConnection = { id, cfg -> viewModel.testProviderConnection(id, cfg) },
                                        onRevokeConsent = { viewModel.revokePrivateMessageAiConsent() },
                                    )
                                }
                                MobilePaneState.CHAT_DETAIL -> {
                                    val current = activeChat
                                    if (current != null) {
                                        ChatDetailScreen(
                                            chat = current,
                                            allChats = allChats,
                                            messages = activeMessages,
                                            inChatSearchQuery = inChatSearchQuery,
                                            aiState = aiState,
                                            aiConfig = userPrefs.aiConfig,
                                            replyingToMessage = replyingToMessage,
                                            editingMessage = editingMessage,
                                            forwardingMessage = forwardingMessage,
                                            pendingAiConsent = pendingAiConsent,
                                            inChatAiToolState = inChatAiToolState,
                                            showBackButton = true,
                                            onBack = { viewModel.selectChat(null) },
                                            onInChatSearchChange = { viewModel.setInChatSearchQuery(it) },
                                            onSendText = { viewModel.sendTextMessage(it) },
                                            onPickImage = { uri, caption -> viewModel.sendImageMessage(uri, caption) },
                                            onStartReply = { viewModel.startReply(it) },
                                            onCancelReply = { viewModel.cancelReply() },
                                            onStartEdit = { viewModel.startEdit(it) },
                                            onCancelEdit = { viewModel.cancelEdit() },
                                            onRequestForward = { viewModel.requestForward(it) },
                                            onDismissForward = { viewModel.dismissForward() },
                                            onForwardToChat = { viewModel.forwardToChat(it) },
                                            onToggleStar = { viewModel.toggleStarMessage(it) },
                                            onReactMessage = { id, emoji -> viewModel.reactToMessage(id, emoji) },
                                            onDeleteForMe = { id -> viewModel.deleteMessageForMe(current.id, id) },
                                            onDeleteForEveryone = { id -> viewModel.deleteMessageForEveryone(current.id, id) },
                                            onTriggerAiAction = { m, a -> viewModel.triggerInChatAiAction(m, a) },
                                            onGrantAiConsent = { viewModel.grantPrivateMessageAiConsent() },
                                            onDenyAiConsent = { viewModel.denyPrivateMessageAiConsent() },
                                            onDismissInChatAiResult = { viewModel.dismissInChatAiResult() },
                                            onClearChat = { viewModel.clearActiveChat() },
                                            onDeleteChat = { viewModel.deleteActiveChat() },
                                            onRetryAi = { viewModel.retryAssistantReply() },
                                            onDismissAiError = { viewModel.dismissAiError() },
                                            onShowToast = { viewModel.showToast(it) },
                                            contacts = contacts,
                                            starredMessages = starredMessages,
                                            voiceRecordingState = voiceRecordingState,
                                            voicePlaybackState = voicePlaybackState,
                                            onStartVoiceCall = {
                                                viewModel.startCall(current.name, current.peerPhoneE164, current.id, false)
                                            },
                                            onStartVideoCall = {
                                                viewModel.startCall(current.name, current.peerPhoneE164, current.id, true)
                                            },
                                            onToggleMuteChat = { viewModel.toggleMuteChat(current) },
                                            onSetDisappearingTimer = { h -> viewModel.setDisappearingTimer(current.id, h) },
                                            onOpenChatById = { viewModel.openChatAndCloseSubscreens(it) },
                                            onSendDocument = { viewModel.sendDocumentMessage(it) },
                                            onSendPoll = { q, opts -> viewModel.sendPollMessage(q, opts) },
                                            onVotePollOption = { mid, oid -> viewModel.votePollOption(mid, oid) },
                                            onSendSharedContact = { n, p -> viewModel.sendSharedContactMessage(n, p) },
                                            onOpenSharedContactChat = { n, p -> viewModel.openSharedContactChat(n, p) },
                                            onSendLocation = { t, lat, lng -> viewModel.sendLocationMessage(t, lat, lng) },
                                            onStartVoiceRecording = { viewModel.startVoiceRecording() },
                                            onSendVoiceRecording = { viewModel.sendVoiceRecording() },
                                            onCancelVoiceRecording = { viewModel.cancelVoiceRecording() },
                                            onToggleVoicePlayback = { mid, uri -> viewModel.toggleVoicePlayback(mid, uri) },
                                            onCreateCameraUri = { viewModel.createCameraCaptureUri() },
                                        )
                                    }
                                }
                                MobilePaneState.SETTINGS -> {
                                    SettingsScreen(
                                        profile = userPrefs.profile,
                                        themeMode = userPrefs.themeMode,
                                        aiConfig = userPrefs.aiConfig,
                                        isSupabaseConfigured = viewModel.isSupabaseConfigured,
                                        onBack = { viewModel.closeSettingsScreen() },
                                        onOpenSamAi = {
                                            viewModel.closeSettingsScreen()
                                            viewModel.selectMainTab(MainNavTab.SAM_AI)
                                        },
                                        onOpenAiSettings = { viewModel.openAiSettingsScreen() },
                                        onRevokeAiConsent = { viewModel.revokePrivateMessageAiConsent() },
                                        onUpdateProfile = { n, a, p, cc ->
                                            viewModel.updateProfile(n, a, p, cc)
                                        },
                                        onCycleTheme = { viewModel.cycleTheme() },
                                        onLogout = { viewModel.logout() },
                                        readReceiptsEnabled = userPrefs.readReceiptsEnabled,
                                        defaultDisappearingHours = userPrefs.defaultDisappearingHours,
                                        onToggleReadReceipts = { viewModel.setReadReceiptsEnabled(it) },
                                        onSetDefaultDisappearingHours = { viewModel.setDefaultDisappearingHours(it) },
                                        onImportScannedContact = { n, p, a -> viewModel.importScannedContact(n, p, a) },
                                        onShowToast = { viewModel.showToast(it) },
                                    )
                                }
                                MobilePaneState.NEW_CHAT -> {
                                    NewChatScreen(
                                        contacts = contacts,
                                        recentContacts = recentContacts,
                                        phoneLookupState = phoneLookupState,
                                        contactSyncState = contactSyncState,
                                        isSupabaseConfigured = viewModel.isSupabaseConfigured,
                                        onBack = { viewModel.closeNewChatScreen() },
                                        onSearchPhone = { raw, cc -> viewModel.searchPhoneNumber(raw, cc) },
                                        onResetPhoneSearch = { viewModel.resetPhoneLookup() },
                                        onMessageProfile = { viewModel.openConversationWithProfile(it) },
                                        onMessageContact = { viewModel.openConversationWithContact(it) },
                                        onSaveNewContact = { n, p, cc -> viewModel.saveNewContact(n, p, cc) },
                                        onCreateGroup = { g -> viewModel.createNewChat(g, isGroup = true) },
                                        onSyncDeviceContacts = { viewModel.syncDeviceContacts() },
                                        onCreateGroupWithMembers = { g, m -> viewModel.createGroupWithMembers(g, m) },
                                        onCreateBroadcast = { b, r -> viewModel.createBroadcastList(b, r) },
                                    )
                                }
                                MobilePaneState.HOME_TABS -> {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth(),
                                        ) {
                                            when (selectedTab) {
                                                MainNavTab.CHATS -> ChatListScreen(
                                                    profile = userPrefs.profile,
                                                    chats = chats,
                                                    activeChatId = null,
                                                    filter = filter,
                                                    searchQuery = searchQuery,
                                                    showArchivedChats = showArchivedChats,
                                                    archivedCount = archivedChatsCount,
                                                    themeMode = userPrefs.themeMode,
                                                    onSelectChat = { viewModel.selectChat(it) },
                                                    onFilterChange = { viewModel.setFilter(it) },
                                                    onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                                    onToggleArchivedView = { viewModel.toggleArchivedView() },
                                                    onTogglePinChat = { viewModel.togglePinChat(it) },
                                                    onToggleArchiveChat = { viewModel.toggleArchiveChat(it) },
                                                    onToggleMuteChat = { viewModel.toggleMuteChat(it) },
                                                    onToggleFavoriteChat = { viewModel.toggleFavoriteChat(it) },
                                                    onCycleTheme = { viewModel.cycleTheme() },
                                                    onOpenNewChatScreen = { viewModel.openNewChatScreen() },
                                                    onOpenSettings = { viewModel.openSettingsScreen() },
                                                    onLogout = { viewModel.logout() },
                                                    starredMessages = starredMessages,
                                                    onOpenStarredChat = { viewModel.openChatAndCloseSubscreens(it) },
                                                    onCreateCameraUri = { viewModel.createCameraCaptureUri() },
                                                    onQuickPhotoStatus = { uri -> viewModel.postImageStatus(uri, "") },
                                                    onShowToast = { viewModel.showToast(it) },
                                                )
                                                MainNavTab.UPDATES -> UpdatesScreen(
                                                    profile = userPrefs.profile,
                                                    statuses = statuses,
                                                    channels = channels,
                                                    onPostTextStatus = { txt, color -> viewModel.postTextStatus(txt, color) },
                                                    onPostImageStatus = { uri, cap -> viewModel.postImageStatus(uri, cap) },
                                                    onMarkStatusViewed = { viewModel.markStatusViewed(it) },
                                                    onDeleteStatus = { viewModel.deleteStatus(it) },
                                                    onToggleFollowChannel = { viewModel.toggleFollowChannel(it) },
                                                )
                                                MainNavTab.COMMUNITIES -> CommunitiesScreen(
                                                    communities = communities,
                                                    allChats = allChats,
                                                    onOpenChat = { viewModel.openChatAndCloseSubscreens(it) },
                                                    onCreateCommunity = { n, d -> viewModel.createCommunity(n, d) },
                                                    onAddGroupToCommunity = { cid, g -> viewModel.addGroupToCommunity(cid, g) },
                                                )
                                                MainNavTab.CALLS -> CallsScreen(
                                                    callLogs = callLogs,
                                                    contacts = contacts,
                                                    chats = allChats,
                                                    onStartCall = { n, p, cid, vid -> viewModel.startCall(n, p, cid, vid) },
                                                    onDeleteCallLog = { viewModel.deleteCallLog(it) },
                                                    onClearCallLogs = { viewModel.clearCallLogs() },
                                                    onShowToast = { viewModel.showToast(it) },
                                                )
                                                MainNavTab.SAM_AI -> SamAiScreen(
                                                    conversations = aiConversations,
                                                    activeConversation = activeAiConversation,
                                                    messages = aiMessages,
                                                    aiConfig = userPrefs.aiConfig,
                                                    currentProviderId = currentAiProviderId,
                                                    lastUsedProviderId = lastUsedAiProviderId,
                                                    streamState = samAiStreamState,
                                                    onSelectConversation = { viewModel.selectAiConversation(it) },
                                                    onNewConversation = { viewModel.createNewAiConversation() },
                                                    onRenameConversation = { id, t -> viewModel.renameAiConversation(id, t) },
                                                    onDeleteConversation = { viewModel.deleteAiConversation(it) },
                                                    onSendPrompt = { txt, uri -> viewModel.sendSamAiPrompt(txt, uri) },
                                                    onRegenerateLast = { viewModel.regenerateLastSamAiReply() },
                                                    onRetryError = { viewModel.retrySamAiError() },
                                                    onDismissError = { viewModel.dismissSamAiError() },
                                                    onOpenAiSettings = { viewModel.openAiSettingsScreen() },
                                                    onShowToast = { viewModel.showToast(it) },
                                                )
                                            }
                                        }
                                        NavigationBar(
                                            containerColor = sam.panel,
                                            windowInsets = WindowInsets.navigationBars,
                                        ) {
                                            MainNavTab.entries.forEach { tab ->
                                                val selected = selectedTab == tab
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { viewModel.selectMainTab(tab) },
                                                    icon = {
                                                        NavTabIcon(
                                                            tab = tab,
                                                            selected = selected,
                                                            unreadChatsCount = totalUnreadChats,
                                                            unviewedUpdatesCount = unviewedUpdatesCount,
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            text = tabLabel(tab),
                                                            fontSize = 11.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                        )
                                                    },
                                                    colors = NavigationBarItemDefaults.colors(
                                                        selectedIconColor = sam.chipActiveText,
                                                        selectedTextColor = sam.textPrimary,
                                                        indicatorColor = sam.chipActiveBg,
                                                        unselectedIconColor = sam.textMuted,
                                                        unselectedTextColor = sam.textMuted,
                                                    ),
                                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val currentCall = activeCallSession
        if (currentCall != null) {
            BackHandler {
                viewModel.endActiveCall(0, currentCall.isVideo)
            }
            ActiveCallOverlay(
                session = currentCall,
                onEndCall = { durationSec, isVideo ->
                    viewModel.endActiveCall(durationSec, isVideo)
                },
            )
        }

        if (toastMessage != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 28.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF323232),
                    shadowElevation = 6.dp,
                    modifier = Modifier.widthIn(max = 420.dp),
                ) {
                    Text(
                        text = toastMessage.orEmpty(),
                        color = Color.White,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NavTabIcon(
    tab: MainNavTab,
    selected: Boolean,
    unreadChatsCount: Int = 0,
    unviewedUpdatesCount: Int = 0,
) {
    val sam = LocalSamColors.current
    val icon = when (tab) {
        MainNavTab.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
        MainNavTab.UPDATES -> if (selected) Icons.Filled.Update else Icons.Outlined.Update
        MainNavTab.COMMUNITIES -> if (selected) Icons.Filled.Groups else Icons.Outlined.Groups
        MainNavTab.CALLS -> if (selected) Icons.Filled.Call else Icons.Outlined.Call
        MainNavTab.SAM_AI -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    }
    when {
        tab == MainNavTab.CHATS && unreadChatsCount > 0 -> {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = sam.unreadBadge,
                        contentColor = Color.White,
                    ) {
                        Text(
                            text = if (unreadChatsCount > 99) "99+" else unreadChatsCount.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
            ) {
                Icon(imageVector = icon, contentDescription = tabLabel(tab))
            }
        }
        tab == MainNavTab.UPDATES && unviewedUpdatesCount > 0 -> {
            BadgedBox(
                badge = {
                    Badge(containerColor = sam.unreadBadge)
                },
            ) {
                Icon(imageVector = icon, contentDescription = tabLabel(tab))
            }
        }
        else -> Icon(imageVector = icon, contentDescription = tabLabel(tab))
    }
}

private fun tabLabel(tab: MainNavTab): String = when (tab) {
    MainNavTab.CHATS -> "Chats"
    MainNavTab.UPDATES -> "Updates"
    MainNavTab.COMMUNITIES -> "Communities"
    MainNavTab.CALLS -> "Calls"
    MainNavTab.SAM_AI -> "S.A.M AI"
}
