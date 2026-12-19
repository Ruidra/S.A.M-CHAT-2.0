package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiAllProvidersFailedException
import com.example.data.ai.AiErrorKind
import com.example.data.ai.AiMessageAction
import com.example.data.ai.AiProviderException
import com.example.data.ai.AiProviderId
import com.example.data.ai.ProviderHealthResult
import com.example.data.ai.ProviderRuntimeStatus
import com.example.data.ai.SamAssistantRepository
import com.example.data.contacts.DeviceContactsReader
import com.example.data.contacts.DiscoveryRateLimiter
import com.example.data.contacts.RateLimitDecision
import com.example.data.local.AiConfig
import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import com.example.data.local.AiRepository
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
import com.example.data.local.MessageStatus
import com.example.data.local.MessageType
import com.example.data.local.StatusEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefsState
import com.example.data.local.WhatsAppTabsRepository
import com.example.data.media.VoiceNoteManager
import com.example.data.media.VoicePlaybackState
import com.example.data.media.VoiceRecordingState
import com.example.data.remote.ContactSyncResult
import com.example.data.remote.DiscoveredProfile
import com.example.data.remote.DiscoveryLookupResult
import com.example.data.remote.SupabaseDiscoveryClient
import com.example.domain.phone.PhoneNormalizationResult
import com.example.domain.phone.PhoneNumberUtils
import com.example.ui.screens.ActiveCallSession
import com.example.ui.theme.ThemeMode
import com.example.StartupDiagnostics
import com.example.StartupStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "SamChatViewModel"

enum class ChatFilter {
    ALL, UNREAD, GROUPS, FAVORITES
}

enum class MainNavTab {
    CHATS, UPDATES, COMMUNITIES, CALLS, SAM_AI
}

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data class Loading(val chatId: String) : AiChatUiState
    data class Streaming(val chatId: String, val partialText: String) : AiChatUiState
    data class Error(
        val chatId: String,
        val message: String,
        val retryPrompt: String,
        val retryImageUri: String?,
    ) : AiChatUiState
}

sealed interface SamAiStreamUiState {
    data object Idle : SamAiStreamUiState
    data class Loading(val conversationId: String) : SamAiStreamUiState
    data class Streaming(val conversationId: String, val partialText: String) : SamAiStreamUiState
    data class Error(
        val conversationId: String,
        val message: String,
        val retryPrompt: String,
        val retryImageUri: String?,
    ) : SamAiStreamUiState
}

sealed interface InChatAiToolUiState {
    data object Idle : InChatAiToolUiState
    data class Loading(val action: AiMessageAction) : InChatAiToolUiState
    data class Result(
        val action: AiMessageAction,
        val sourceMessage: MessageEntity,
        val outputText: String,
        val providerDisplayName: String,
        val modelUsed: String,
    ) : InChatAiToolUiState
    data class Error(val action: AiMessageAction, val message: String) : InChatAiToolUiState
}

data class PendingAiConsentRequest(
    val message: MessageEntity,
    val action: AiMessageAction,
)

sealed interface PhoneLookupUiState {
    data object Idle : PhoneLookupUiState
    data class InvalidFormat(val message: String) : PhoneLookupUiState
    data class Searching(val phoneE164: String) : PhoneLookupUiState
    data class Found(val profile: DiscoveredProfile) : PhoneLookupUiState
    data class NotRegistered(val phoneE164: String) : PhoneLookupUiState
    data class NotConfigured(val phoneE164: String, val message: String) : PhoneLookupUiState
    data class RateLimited(val message: String) : PhoneLookupUiState
    data class Error(val message: String) : PhoneLookupUiState
}

sealed interface ContactSyncUiState {
    data object Idle : ContactSyncUiState
    data object Syncing : ContactSyncUiState
    data class Synced(val totalContacts: Int, val registeredCount: Int) : ContactSyncUiState
    data class NotConfigured(val localCount: Int, val message: String) : ContactSyncUiState
    data class Error(val message: String) : ContactSyncUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class SamChatViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val chatRepo = ChatRepository(database.chatDao(), application.applicationContext)
    private val tabsRepo = WhatsAppTabsRepository(
        updatesDao = database.updatesDao(),
        communityDao = database.communityDao(),
        callLogDao = database.callLogDao(),
        chatRepo = chatRepo,
        chatDao = database.chatDao(),
    )
    private val aiConversationsRepo = AiRepository(database.aiDao())
    private val prefsRepo = UserPreferencesRepository(application.applicationContext)
    private val aiRepo = SamAssistantRepository(application.applicationContext)
    private val discoveryClient = SupabaseDiscoveryClient()
    private val contactsReader = DeviceContactsReader(application.applicationContext)
    private val rateLimiter = DiscoveryRateLimiter()
    private val voiceNoteManager = VoiceNoteManager(application.applicationContext, viewModelScope)

    val isSupabaseConfigured: Boolean = discoveryClient.isConfigured()

    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    val userPrefs: StateFlow<UserPrefsState> = prefsRepo.userPrefsFlow
        .catch { t ->
            StartupDiagnostics.recordFailure(
                StartupStage.DATABASE,
                "Failed to read DataStore preferences; using defaults",
                t,
            )
            emit(UserPrefsState())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPrefsState())

    val aiProviderStatuses: StateFlow<Map<AiProviderId, ProviderRuntimeStatus>> = aiRepo.providerStatuses
    val currentAiProviderId: StateFlow<AiProviderId?> = aiRepo.currentProviderId
    val lastUsedAiProviderId: StateFlow<AiProviderId?> = aiRepo.lastUsedProviderId

    private val _testingProviderId = MutableStateFlow<AiProviderId?>(null)
    val testingProviderId: StateFlow<AiProviderId?> = _testingProviderId.asStateFlow()

    private val _providerHealthResults = MutableStateFlow<Map<AiProviderId, ProviderHealthResult>>(emptyMap())
    val providerHealthResults: StateFlow<Map<AiProviderId, ProviderHealthResult>> = _providerHealthResults.asStateFlow()

    private val _selectedTab = MutableStateFlow(MainNavTab.CHATS)
    val selectedTab: StateFlow<MainNavTab> = _selectedTab.asStateFlow()

    private val _isSettingsScreenOpen = MutableStateFlow(false)
    val isSettingsScreenOpen: StateFlow<Boolean> = _isSettingsScreenOpen.asStateFlow()

    private val _isAiSettingsOpen = MutableStateFlow(false)
    val isAiSettingsOpen: StateFlow<Boolean> = _isAiSettingsOpen.asStateFlow()

    private val _isNewChatScreenOpen = MutableStateFlow(false)
    val isNewChatScreenOpen: StateFlow<Boolean> = _isNewChatScreenOpen.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _filter = MutableStateFlow(ChatFilter.ALL)
    val filter: StateFlow<ChatFilter> = _filter.asStateFlow()

    private val _showArchivedChats = MutableStateFlow(false)
    val showArchivedChats: StateFlow<Boolean> = _showArchivedChats.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _inChatSearchQuery = MutableStateFlow("")
    val inChatSearchQuery: StateFlow<String> = _inChatSearchQuery.asStateFlow()

    private val _replyingToMessage = MutableStateFlow<MessageEntity?>(null)
    val replyingToMessage: StateFlow<MessageEntity?> = _replyingToMessage.asStateFlow()

    private val _editingMessage = MutableStateFlow<MessageEntity?>(null)
    val editingMessage: StateFlow<MessageEntity?> = _editingMessage.asStateFlow()

    private val _forwardingMessage = MutableStateFlow<MessageEntity?>(null)
    val forwardingMessage: StateFlow<MessageEntity?> = _forwardingMessage.asStateFlow()

    private val _aiState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val aiState: StateFlow<AiChatUiState> = _aiState.asStateFlow()

    private val _activeAiConversationId = MutableStateFlow<String?>(AiRepository.DEFAULT_AI_CONVERSATION_ID)
    val activeAiConversationId: StateFlow<String?> = _activeAiConversationId.asStateFlow()

    private val _samAiStreamState = MutableStateFlow<SamAiStreamUiState>(SamAiStreamUiState.Idle)
    val samAiStreamState: StateFlow<SamAiStreamUiState> = _samAiStreamState.asStateFlow()

    private val _pendingAiConsentRequest = MutableStateFlow<PendingAiConsentRequest?>(null)
    val pendingAiConsentRequest: StateFlow<PendingAiConsentRequest?> = _pendingAiConsentRequest.asStateFlow()

    private val _inChatAiToolState = MutableStateFlow<InChatAiToolUiState>(InChatAiToolUiState.Idle)
    val inChatAiToolState: StateFlow<InChatAiToolUiState> = _inChatAiToolState.asStateFlow()

    private val _phoneLookupState = MutableStateFlow<PhoneLookupUiState>(PhoneLookupUiState.Idle)
    val phoneLookupState: StateFlow<PhoneLookupUiState> = _phoneLookupState.asStateFlow()

    private val _contactSyncState = MutableStateFlow<ContactSyncUiState>(ContactSyncUiState.Idle)
    val contactSyncState: StateFlow<ContactSyncUiState> = _contactSyncState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _activeCallSession = MutableStateFlow<ActiveCallSession?>(null)
    val activeCallSession: StateFlow<ActiveCallSession?> = _activeCallSession.asStateFlow()

    val voiceRecordingState: StateFlow<VoiceRecordingState> = voiceNoteManager.recordingState
    val voicePlaybackState: StateFlow<VoicePlaybackState> = voiceNoteManager.playbackState

    val statuses: StateFlow<List<StatusEntity>> = tabsRepo.observeActiveStatuses()
        .catch { t -> Log.e(TAG, "Error observing statuses", t); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val channels: StateFlow<List<ChannelEntity>> = tabsRepo.channelsFlow
        .catch { t -> Log.e(TAG, "Error observing channels", t); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val communities: StateFlow<List<CommunityEntity>> = tabsRepo.communitiesFlow
        .catch { t -> Log.e(TAG, "Error observing communities", t); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogs: StateFlow<List<CallLogEntity>> = tabsRepo.callLogsFlow
        .catch { t -> Log.e(TAG, "Error observing call logs", t); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val starredMessages: StateFlow<List<MessageEntity>> = chatRepo.starredMessagesFlow
        .catch { t -> Log.e(TAG, "Error observing starred messages", t); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allChats: StateFlow<List<ChatEntity>> = chatRepo.chatsFlow
        .catch { t -> Log.e(TAG, "Error observing chats", t); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archivedChatsCount: StateFlow<Int> = combine(allChats) { arr ->
        arr[0].count { it.isArchived }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val contacts: StateFlow<List<ContactEntity>> = chatRepo.contactsFlow
        .catch { t -> Log.e(TAG, "Error observing contacts", t); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentContacts: StateFlow<List<ContactEntity>> = chatRepo.recentContactsFlow
        .catch { t -> Log.e(TAG, "Error observing recent contacts", t); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredChats: StateFlow<List<ChatEntity>> = combine(
        allChats,
        _filter,
        _searchQuery,
        _showArchivedChats,
    ) { chats, currentFilter, query, showArchived ->
        val q = query.trim().lowercase()
        chats.filter { chat ->
            val matchesArchive = if (q.isNotEmpty()) true else (chat.isArchived == showArchived)
            val matchesFilter = when (currentFilter) {
                ChatFilter.ALL -> true
                ChatFilter.UNREAD -> chat.unreadCount > 0
                ChatFilter.GROUPS -> chat.type == ChatType.GROUP
                ChatFilter.FAVORITES -> chat.isFavorite || chat.type == ChatType.SELF || chat.type == ChatType.AI
            }
            val matchesQuery = q.isEmpty() ||
                chat.name.lowercase().contains(q) ||
                chat.lastMessagePreview.lowercase().contains(q) ||
                chat.peerPhoneE164.orEmpty().contains(q)
            matchesArchive && matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeChat: StateFlow<ChatEntity?> = combine(allChats, _activeChatId) { chats, id ->
        chats.find { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeMessages: StateFlow<List<MessageEntity>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId == null) flowOf(emptyList())
            else chatRepo.observeMessages(chatId)
                .catch { t -> Log.e(TAG, "Error observing messages", t); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiConversations: StateFlow<List<AiConversationEntity>> = aiConversationsRepo.conversationsFlow
        .catch { t -> Log.e(TAG, "Error observing AI conversations", t); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeAiConversation: StateFlow<AiConversationEntity?> = combine(
        aiConversations,
        _activeAiConversationId,
    ) { list, activeId ->
        list.find { it.id == activeId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val aiMessages: StateFlow<List<AiMessageEntity>> = activeAiConversation
        .flatMapLatest { conv ->
            if (conv == null) flowOf(emptyList())
            else aiConversationsRepo.observeMessages(conv.id)
                .catch { t -> Log.e(TAG, "Error observing AI messages", t); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            try {
                val initialAi = withContext(Dispatchers.IO) {
                    chatRepo.purgeExpiredMessages()
                    chatRepo.seedInitialChatsIfEmpty()
                    tabsRepo.seedInitialWhatsAppTabsIfEmpty()
                    aiConversationsRepo.ensureInitialConversation()
                }
                _activeAiConversationId.value = initialAi.id
                StartupDiagnostics.recordOk(
                    StartupStage.DATABASE,
                    "Local tables verified & initial seed complete",
                )
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                StartupDiagnostics.recordFailure(
                    StartupStage.DATABASE,
                    "Failed while seeding or verifying local database",
                    t,
                )
                showToast("Storage initialization issue: ${t.localizedMessage ?: "retry app restart"}")
            }
        }
        viewModelScope.launch {
            try {
                prefsRepo.userPrefsFlow
                    .catch { t ->
                        Log.e(TAG, "DataStore sync error", t)
                    }
                    .collect { prefs ->
                        aiRepo.syncConfigs(prefs.aiConfig)
                    }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                Log.e(TAG, "Failed to sync AI provider configs", t)
            }
        }
        viewModelScope.launch {
            delay(650L)
            _showSplash.value = false
        }
    }

    override fun onCleared() {
        voiceNoteManager.release()
        super.onCleared()
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun selectMainTab(tab: MainNavTab) {
        _selectedTab.value = tab
    }

    fun openSettingsScreen() {
        _isSettingsScreenOpen.value = true
    }

    fun closeSettingsScreen() {
        _isSettingsScreenOpen.value = false
    }

    fun openAiSettingsScreen() {
        _isAiSettingsOpen.value = true
    }

    fun closeAiSettingsScreen() {
        _isAiSettingsOpen.value = false
    }

    fun openNewChatScreen() {
        _phoneLookupState.value = PhoneLookupUiState.Idle
        _isNewChatScreenOpen.value = true
    }

    fun closeNewChatScreen() {
        _isNewChatScreenOpen.value = false
    }

    fun toggleArchivedView() {
        _showArchivedChats.value = !_showArchivedChats.value
    }

    fun login(name: String, handle: String, phoneE164: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            showToast("নাম লিখুন")
            return
        }
        val cleanPhone = phoneE164.trim()
        viewModelScope.launch {
            prefsRepo.saveLogin(cleanName, handle, cleanPhone)
            showToast("স্বাগতম, $cleanName — অ্যাকাউন্ট সফলভাবে তৈরি হয়েছে!")
        }
    }

    fun updateProfile(name: String, about: String, rawPhone: String, countryCode: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            showToast("নাম লিখুন")
            return
        }
        val cleanPhone = if (rawPhone.isBlank()) {
            ""
        } else {
            when (val res = PhoneNumberUtils.normalizeToE164(rawPhone, countryCode)) {
                is PhoneNormalizationResult.Valid -> res.e164
                is PhoneNormalizationResult.Invalid -> {
                    showToast(res.reason)
                    return
                }
            }
        }
        viewModelScope.launch {
            prefsRepo.updateProfile(cleanName, about, cleanPhone)
            showToast("Profile updated")
        }
    }

    fun logout() {
        viewModelScope.launch {
            _activeChatId.value = null
            _isNewChatScreenOpen.value = false
            _isSettingsScreenOpen.value = false
            _isAiSettingsOpen.value = false
            _inChatSearchQuery.value = ""
            _replyingToMessage.value = null
            _editingMessage.value = null
            prefsRepo.logout()
        }
    }

    fun cycleTheme() {
        val current = userPrefs.value.themeMode
        val next = when (current) {
            ThemeMode.AUTO -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.AUTO
        }
        viewModelScope.launch {
            prefsRepo.setThemeMode(next)
            val label = when (next) {
                ThemeMode.AUTO -> "Theme: Auto"
                ThemeMode.DARK -> "Theme: Dark"
                ThemeMode.LIGHT -> "Theme: Light"
            }
            showToast(label)
        }
    }

    fun setReadReceiptsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setReadReceiptsEnabled(enabled)
            showToast(if (enabled) "Read receipts enabled" else "Read receipts turned off")
        }
    }

    fun setDefaultDisappearingHours(hours: Int) {
        viewModelScope.launch {
            prefsRepo.setDefaultDisappearingHours(hours)
            val label = when (hours) {
                24 -> "24 hours"
                168 -> "7 days"
                2160 -> "90 days"
                else -> "Off"
            }
            showToast("Default message timer: $label")
        }
    }

    fun setFilter(filter: ChatFilter) {
        _filter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setInChatSearchQuery(query: String) {
        _inChatSearchQuery.value = query
    }

    fun selectChat(chatId: String?) {
        _activeChatId.value = chatId
        _inChatSearchQuery.value = ""
        _replyingToMessage.value = null
        _editingMessage.value = null
        if (chatId != null) {
            _isNewChatScreenOpen.value = false
            viewModelScope.launch {
                chatRepo.markChatRead(chatId)
            }
        }
    }

    fun togglePinChat(chat: ChatEntity) {
        viewModelScope.launch {
            chatRepo.setPinned(chat.id, !chat.isPinned)
            showToast(if (!chat.isPinned) "Chat pinned" else "Chat unpinned")
        }
    }

    fun toggleArchiveChat(chat: ChatEntity) {
        viewModelScope.launch {
            chatRepo.setArchived(chat.id, !chat.isArchived)
            if (_activeChatId.value == chat.id && !chat.isArchived) {
                _activeChatId.value = null
            }
            showToast(if (!chat.isArchived) "Chat archived" else "Chat unarchived")
        }
    }

    fun toggleMuteChat(chat: ChatEntity) {
        viewModelScope.launch {
            chatRepo.setMuted(chat.id, !chat.isMuted)
            showToast(if (!chat.isMuted) "Notifications muted" else "Notifications unmuted")
        }
    }

    fun toggleFavoriteChat(chat: ChatEntity) {
        viewModelScope.launch {
            chatRepo.setFavorite(chat.id, !chat.isFavorite)
            showToast(if (!chat.isFavorite) "Added to Favorites" else "Removed from Favorites")
        }
    }

    fun startReply(message: MessageEntity) {
        _editingMessage.value = null
        _replyingToMessage.value = message
    }

    fun cancelReply() {
        _replyingToMessage.value = null
    }

    fun startEdit(message: MessageEntity) {
        if (message.sender != MessageSender.ME || message.isDeletedForEveryone) return
        _replyingToMessage.value = null
        _editingMessage.value = message
    }

    fun cancelEdit() {
        _editingMessage.value = null
    }

    fun requestForward(message: MessageEntity) {
        _forwardingMessage.value = message
    }

    fun dismissForward() {
        _forwardingMessage.value = null
    }

    fun forwardToChat(targetChatId: String) {
        val msg = _forwardingMessage.value ?: return
        _forwardingMessage.value = null
        viewModelScope.launch {
            chatRepo.forwardMessage(msg, targetChatId)
            showToast("Message forwarded")
        }
    }

    fun toggleStarMessage(message: MessageEntity) {
        viewModelScope.launch {
            chatRepo.toggleStar(message.id, message.isStarred)
            showToast(if (!message.isStarred) "Message starred" else "Star removed")
        }
    }

    fun reactToMessage(messageId: String, emoji: String) {
        viewModelScope.launch {
            chatRepo.setReaction(messageId, emoji)
        }
    }

    fun deleteMessageForMe(chatId: String, messageId: String) {
        viewModelScope.launch {
            chatRepo.deleteMessageForMe(chatId, messageId)
            showToast("Deleted for you")
        }
    }

    fun deleteMessageForEveryone(chatId: String, messageId: String) {
        viewModelScope.launch {
            chatRepo.deleteMessageForEveryone(chatId, messageId)
            showToast("Deleted for everyone")
        }
    }

    fun triggerInChatAiAction(message: MessageEntity, action: AiMessageAction) {
        if (message.text.isBlank() || message.isDeletedForEveryone) {
            showToast("এই মেসেজে বিশ্লেষণ করার মতো টেক্সট নেই")
            return
        }
        val consentGranted = userPrefs.value.aiConfig.privateMessageAiConsentGranted
        if (!consentGranted) {
            _pendingAiConsentRequest.value = PendingAiConsentRequest(message, action)
            return
        }
        executeInChatAiTool(message, action)
    }

    fun grantPrivateMessageAiConsent() {
        val pending = _pendingAiConsentRequest.value
        _pendingAiConsentRequest.value = null
        viewModelScope.launch {
            prefsRepo.setPrivateMessageAiConsent(true)
            if (pending != null) {
                executeInChatAiTool(pending.message, pending.action)
            }
        }
    }

    fun denyPrivateMessageAiConsent() {
        _pendingAiConsentRequest.value = null
    }

    fun revokePrivateMessageAiConsent() {
        viewModelScope.launch {
            prefsRepo.setPrivateMessageAiConsent(false)
            showToast("In-chat AI consent revoked")
        }
    }

    fun dismissInChatAiResult() {
        _inChatAiToolState.value = InChatAiToolUiState.Idle
    }

    private fun executeInChatAiTool(message: MessageEntity, action: AiMessageAction) {
        viewModelScope.launch {
            _inChatAiToolState.value = InChatAiToolUiState.Loading(action)
            try {
                val cfg = userPrefs.value.aiConfig
                val userName = userPrefs.value.profile.name.ifBlank { "Friend" }
                val res = aiRepo.transformMessageText(
                    action = action,
                    messageText = message.text,
                    config = cfg,
                    userName = userName,
                )
                prefsRepo.recordAiUsage(res.text.length, res.latencyMs)
                _inChatAiToolState.value = InChatAiToolUiState.Result(
                    action = action,
                    sourceMessage = message,
                    outputText = res.text,
                    providerDisplayName = res.providerDisplayName,
                    modelUsed = res.modelUsed,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "In-chat AI action failed: ${e.message}")
                _inChatAiToolState.value = InChatAiToolUiState.Error(
                    action = action,
                    message = formatAiErrorMessage(e),
                )
            }
        }
    }

    fun selectAiConversation(conversationId: String) {
        _activeAiConversationId.value = conversationId
        _samAiStreamState.value = SamAiStreamUiState.Idle
    }

    fun createNewAiConversation(title: String = "New AI Chat") {
        viewModelScope.launch {
            val cfg = userPrefs.value.aiConfig
            val primary = cfg.priorityOrder.firstOrNull { cfg.isEnabled(it) } ?: AiProviderId.GEMINI
            val conv = aiConversationsRepo.createConversation(
                title = title,
                providerType = primary.id,
                modelId = cfg.modelFor(primary),
            )
            _activeAiConversationId.value = conv.id
            _samAiStreamState.value = SamAiStreamUiState.Idle
        }
    }

    fun renameAiConversation(id: String, newTitle: String) {
        viewModelScope.launch {
            aiConversationsRepo.renameConversation(id, newTitle)
        }
    }

    fun deleteAiConversation(id: String) {
        viewModelScope.launch {
            aiConversationsRepo.deleteConversation(id)
            val remaining = aiConversationsRepo.ensureInitialConversation()
            if (_activeAiConversationId.value == id) {
                _activeAiConversationId.value = remaining.id
            }
        }
    }

    fun sendSamAiPrompt(rawText: String, imageUri: Uri? = null) {
        val conv = activeAiConversation.value ?: return
        val text = rawText.trim()
        if (text.isEmpty() && imageUri == null) return

        viewModelScope.launch {
            val savedImageUri = if (imageUri != null) {
                try {
                    chatRepo.copyPickedImageToInternalStorage(imageUri)
                } catch (_: Exception) {
                    showToast("ছবি লোড করা যায়নি")
                    null
                }
            } else null

            val historyBefore = aiConversationsRepo.getMessagesOnce(conv.id)
            val cfg = userPrefs.value.aiConfig
            val primary = cfg.priorityOrder.firstOrNull { cfg.isEnabled(it) } ?: AiProviderId.GEMINI
            if (historyBefore.count { it.role == "user" } == 0 && text.isNotBlank()) {
                aiConversationsRepo.renameConversation(conv.id, text.take(32))
            }

            aiConversationsRepo.addMessage(
                conversationId = conv.id,
                role = "user",
                text = text.ifBlank { "Analyze this image" },
                imageUri = savedImageUri,
                providerType = primary.id,
            )

            runSamAiGeneration(
                conversationId = conv.id,
                historyBefore = historyBefore,
                userText = text,
                imageUri = savedImageUri,
            )
        }
    }

    fun regenerateLastSamAiReply() {
        val conv = activeAiConversation.value ?: return
        viewModelScope.launch {
            val msgs = aiConversationsRepo.getMessagesOnce(conv.id)
            val lastUserIdx = msgs.indexOfLast { it.role == "user" }
            if (lastUserIdx == -1) {
                showToast("Nothing to regenerate yet")
                return@launch
            }
            val lastUser = msgs[lastUserIdx]
            msgs.drop(lastUserIdx + 1).forEach { assistantMsg ->
                aiConversationsRepo.deleteMessage(assistantMsg.id)
            }
            val historyBefore = msgs.take(lastUserIdx)
            runSamAiGeneration(
                conversationId = conv.id,
                historyBefore = historyBefore,
                userText = lastUser.text,
                imageUri = lastUser.imageUri,
            )
        }
    }

    fun retrySamAiError() {
        val err = _samAiStreamState.value as? SamAiStreamUiState.Error ?: return
        viewModelScope.launch {
            val all = aiConversationsRepo.getMessagesOnce(err.conversationId)
            val historyBefore = all.dropLast(1)
            runSamAiGeneration(
                conversationId = err.conversationId,
                historyBefore = historyBefore,
                userText = err.retryPrompt,
                imageUri = err.retryImageUri,
            )
        }
    }

    fun dismissSamAiError() {
        _samAiStreamState.value = SamAiStreamUiState.Idle
    }

    private suspend fun runSamAiGeneration(
        conversationId: String,
        historyBefore: List<AiMessageEntity>,
        userText: String,
        imageUri: String?,
    ) {
        _samAiStreamState.value = SamAiStreamUiState.Loading(conversationId)
        try {
            val cfg = userPrefs.value.aiConfig
            val userName = userPrefs.value.profile.name.ifBlank { "Friend" }
            val result = aiRepo.streamAiConversation(
                historyMessages = historyBefore,
                userText = userText,
                imageUri = imageUri,
                userName = userName,
                config = cfg,
                onStreamingChunk = { accumulated ->
                    _samAiStreamState.value = SamAiStreamUiState.Streaming(conversationId, accumulated)
                },
            )
            _samAiStreamState.value = SamAiStreamUiState.Idle
            prefsRepo.recordAiUsage(result.text.length, result.latencyMs)
            aiConversationsRepo.addMessage(
                conversationId = conversationId,
                role = "assistant",
                text = result.text,
                modelUsed = "${result.providerDisplayName} • ${result.modelUsed}",
                latencyMs = result.latencyMs,
                providerType = result.providerId.id,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "S.A.M AI generation error: ${e.message}")
            _samAiStreamState.value = SamAiStreamUiState.Error(
                conversationId = conversationId,
                message = formatAiErrorMessage(e),
                retryPrompt = userText,
                retryImageUri = imageUri,
            )
        }
    }

    fun updateAiConfig(config: AiConfig) {
        viewModelScope.launch {
            prefsRepo.updateAiConfig(config)
            aiRepo.syncConfigs(config)
            showToast("AI provider settings saved")
        }
    }

    fun testProviderConnection(providerId: AiProviderId, config: AiConfig) {
        viewModelScope.launch {
            _testingProviderId.value = providerId
            try {
                val res = aiRepo.testProviderConnection(providerId, config)
                _providerHealthResults.update { it + (providerId to res) }
            } finally {
                _testingProviderId.value = null
            }
        }
    }

    private fun formatAiErrorMessage(e: Exception): String {
        return when (e) {
            is AiAllProvidersFailedException -> e.message
            is AiProviderException -> when (e.errorKind) {
                AiErrorKind.INVALID_USER_INPUT -> e.message
                AiErrorKind.INVALID_API_KEY -> e.message
                else -> e.message
            }
            else -> e.localizedMessage ?: "AI request failed. Please try again later."
        }
    }

    fun resetPhoneLookup() {
        _phoneLookupState.value = PhoneLookupUiState.Idle
    }

    fun searchPhoneNumber(rawInput: String, countryCode: String) {
        val normalized = PhoneNumberUtils.normalizeToE164(rawInput, countryCode)
        if (normalized is PhoneNormalizationResult.Invalid) {
            _phoneLookupState.value = PhoneLookupUiState.InvalidFormat(normalized.reason)
            return
        }
        val phoneE164 = (normalized as PhoneNormalizationResult.Valid).e164

        when (val decision = rateLimiter.checkAndRecord()) {
            is RateLimitDecision.Blocked -> {
                _phoneLookupState.value = PhoneLookupUiState.RateLimited(
                    "Too many searches. Please wait ${decision.waitSeconds}s before trying again."
                )
                return
            }
            RateLimitDecision.Allowed -> Unit
        }

        viewModelScope.launch {
            _phoneLookupState.value = PhoneLookupUiState.Searching(phoneE164)
            when (val result = discoveryClient.findUserByPhone(phoneE164)) {
                is DiscoveryLookupResult.Found -> {
                    val p = result.profile
                    chatRepo.saveContact(
                        ContactEntity(
                            phoneE164 = p.phoneE164,
                            displayName = p.displayName,
                            username = p.username,
                            avatarUrl = p.avatarUrl,
                            aboutText = p.aboutText,
                            remoteUserId = p.userId,
                            isRegistered = true,
                            isOnline = p.isOnline,
                            lastSeenText = p.lastSeen,
                        )
                    )
                    _phoneLookupState.value = PhoneLookupUiState.Found(p)
                }
                is DiscoveryLookupResult.NotRegistered -> {
                    _phoneLookupState.value = PhoneLookupUiState.NotRegistered(result.phoneE164)
                }
                is DiscoveryLookupResult.NotConfigured -> {
                    _phoneLookupState.value = PhoneLookupUiState.NotConfigured(
                        phoneE164 = phoneE164,
                        message = result.message,
                    )
                }
                is DiscoveryLookupResult.RateLimited -> {
                    _phoneLookupState.value = PhoneLookupUiState.RateLimited(result.message)
                }
                is DiscoveryLookupResult.Error -> {
                    _phoneLookupState.value = PhoneLookupUiState.Error(result.message)
                }
            }
        }
    }

    fun openConversationWithProfile(profile: DiscoveredProfile) {
        viewModelScope.launch {
            val chat = chatRepo.openOrCreateDirectChat(
                displayName = profile.displayName,
                phoneE164 = profile.phoneE164,
                remoteUserId = profile.userId,
                username = profile.username,
                avatarUrl = profile.avatarUrl,
                aboutText = profile.aboutText,
                isOnline = profile.isOnline,
                lastSeenText = profile.lastSeen,
                isRegistered = true,
                defaultDisappearingHours = userPrefs.value.defaultDisappearingHours,
            )
            selectChat(chat.id)
        }
    }

    fun openConversationWithContact(contact: ContactEntity) {
        viewModelScope.launch {
            val chat = chatRepo.openOrCreateDirectChat(
                displayName = contact.displayName,
                phoneE164 = contact.phoneE164,
                remoteUserId = contact.remoteUserId,
                username = contact.username,
                avatarUrl = contact.avatarUrl,
                aboutText = contact.aboutText,
                isOnline = contact.isOnline,
                lastSeenText = contact.lastSeenText,
                isRegistered = contact.isRegistered,
                defaultDisappearingHours = userPrefs.value.defaultDisappearingHours,
            )
            selectChat(chat.id)
        }
    }

    fun saveNewContact(name: String, rawPhone: String, countryCode: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            showToast("নাম লিখুন")
            return
        }
        val normalized = PhoneNumberUtils.normalizeToE164(rawPhone, countryCode)
        if (normalized is PhoneNormalizationResult.Invalid) {
            showToast(normalized.reason)
            return
        }
        val phoneE164 = (normalized as PhoneNormalizationResult.Valid).e164

        viewModelScope.launch {
            chatRepo.saveContact(
                ContactEntity(
                    phoneE164 = phoneE164,
                    displayName = cleanName,
                    isRegistered = false,
                )
            )
            showToast("Contact saved ($phoneE164)")
            if (discoveryClient.isConfigured()) {
                searchPhoneNumber(phoneE164, countryCode)
            }
        }
    }

    fun syncDeviceContacts() {
        viewModelScope.launch {
            _contactSyncState.value = ContactSyncUiState.Syncing
            try {
                val entries = contactsReader.readNormalizedContacts("+880")
                if (entries.isEmpty()) {
                    _contactSyncState.value = ContactSyncUiState.Synced(0, 0)
                    showToast("No valid phone contacts found on device")
                    return@launch
                }

                when (val result = discoveryClient.matchContacts(entries)) {
                    is ContactSyncResult.Success -> {
                        val matchedByPhone = result.matched.associateBy { it.phoneE164 }
                        val toPersist = entries.map { entry ->
                            val remote = matchedByPhone[entry.phoneE164]
                            ContactEntity(
                                phoneE164 = entry.phoneE164,
                                displayName = remote?.displayName ?: entry.displayName,
                                username = remote?.username,
                                avatarUrl = remote?.avatarUrl,
                                aboutText = remote?.aboutText,
                                remoteUserId = remote?.userId,
                                isRegistered = remote != null,
                                isFromPhoneBook = true,
                            )
                        }
                        chatRepo.saveSyncedContacts(toPersist)
                        _contactSyncState.value = ContactSyncUiState.Synced(
                            totalContacts = entries.size,
                            registeredCount = result.matched.size,
                        )
                    }
                    is ContactSyncResult.NotConfigured -> {
                        val localOnly = entries.map { entry ->
                            ContactEntity(
                                phoneE164 = entry.phoneE164,
                                displayName = entry.displayName,
                                isRegistered = false,
                                isFromPhoneBook = true,
                            )
                        }
                        chatRepo.saveSyncedContacts(localOnly)
                        _contactSyncState.value = ContactSyncUiState.NotConfigured(
                            localCount = entries.size,
                            message = result.message,
                        )
                    }
                    is ContactSyncResult.Error -> {
                        _contactSyncState.value = ContactSyncUiState.Error(result.message)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to sync contacts", e)
                _contactSyncState.value = ContactSyncUiState.Error(
                    e.localizedMessage ?: "Failed to read device contacts."
                )
            }
        }
    }

    fun createNewChat(name: String, isGroup: Boolean, membersCount: Int = 4) {
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        if (cleanName.isEmpty()) {
            showToast("নাম লিখুন")
            return
        }
        viewModelScope.launch {
            val existing = chatRepo.getChatByName(cleanName)
            if (existing != null) {
                selectChat(existing.id)
                showToast("চ্যাটটি আগে থেকেই আছে")
                return@launch
            }
            val type = if (isGroup) ChatType.GROUP else ChatType.DM
            val created = chatRepo.createChat(
                name = cleanName,
                type = type,
                membersCount = membersCount,
                disappearingDurationHours = userPrefs.value.defaultDisappearingHours,
            )
            selectChat(created.id)
            showToast("নতুন চ্যাট তৈরি হয়েছে")
        }
    }

    fun createGroupWithMembers(name: String, members: List<ContactEntity>) {
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        if (cleanName.isEmpty()) {
            showToast("গ্রুপের নাম লিখুন")
            return
        }
        viewModelScope.launch {
            val phonesCsv = members.map { it.phoneE164 }.distinct().joinToString(",")
            val count = if (members.isNotEmpty()) members.size + 1 else 4
            val created = chatRepo.createChat(
                name = cleanName,
                type = ChatType.GROUP,
                membersCount = count,
                participantPhonesCsv = phonesCsv,
                disappearingDurationHours = userPrefs.value.defaultDisappearingHours,
            )
            if (members.isNotEmpty()) {
                val names = members.take(3).joinToString(", ") { it.displayName }
                val suffix = if (members.size > 3) " +${members.size - 3} more" else ""
                chatRepo.addMessage(
                    chatId = created.id,
                    sender = MessageSender.SYSTEM,
                    type = MessageType.SYSTEM,
                    text = "You created group \"$cleanName\" with $names$suffix",
                    status = MessageStatus.READ,
                )
            }
            selectChat(created.id)
            showToast("Group \"$cleanName\" created")
        }
    }

    fun createBroadcastList(rawName: String, recipients: List<ContactEntity>) {
        if (recipients.size < 2) {
            showToast("Broadcast লিস্টের জন্য কমপক্ষে ২ জন কনট্যাক্ট সিলেক্ট করুন")
            return
        }
        val cleanName = rawName.trim().replace(Regex("\\s+"), " ")
            .ifEmpty { "Broadcast (${recipients.size})" }
        viewModelScope.launch {
            val phonesCsv = recipients.map { it.phoneE164 }.distinct().joinToString(",")
            val created = chatRepo.createChat(
                name = cleanName,
                type = ChatType.BROADCAST,
                membersCount = recipients.size,
                participantPhonesCsv = phonesCsv,
            )
            chatRepo.addMessage(
                chatId = created.id,
                sender = MessageSender.SYSTEM,
                type = MessageType.SYSTEM,
                text = "You created a broadcast list with ${recipients.size} recipients",
                status = MessageStatus.READ,
            )
            selectChat(created.id)
            showToast("Broadcast list created")
        }
    }

    fun clearActiveChat() {
        val chatId = _activeChatId.value ?: return
        viewModelScope.launch {
            chatRepo.clearChat(chatId)
            if ((_aiState.value as? AiChatUiState.Error)?.chatId == chatId) {
                _aiState.value = AiChatUiState.Idle
            }
        }
    }

    fun deleteActiveChat() {
        val chatId = _activeChatId.value ?: return
        viewModelScope.launch {
            _activeChatId.value = null
            chatRepo.deleteChat(chatId)
            if ((_aiState.value as? AiChatUiState.Error)?.chatId == chatId) {
                _aiState.value = AiChatUiState.Idle
            }
        }
    }

    fun sendTextMessage(rawText: String) {
        val chat = activeChat.value ?: return
        val text = rawText.trim()
        if (text.isEmpty()) return

        val editTarget = _editingMessage.value
        if (editTarget != null && editTarget.chatId == chat.id) {
            _editingMessage.value = null
            viewModelScope.launch {
                chatRepo.editMessage(chat.id, editTarget.id, text)
                showToast("Message edited")
            }
            return
        }

        val replyTarget = _replyingToMessage.value?.takeIf { it.chatId == chat.id }
        _replyingToMessage.value = null

        viewModelScope.launch {
            val historyBefore = if (chat.type == ChatType.AI) {
                chatRepo.getMessagesOnce(chat.id)
            } else {
                emptyList()
            }

            val sentMsg = chatRepo.addMessage(
                chatId = chat.id,
                sender = MessageSender.ME,
                type = MessageType.TEXT,
                text = text,
                status = MessageStatus.SENT,
                replyTo = replyTarget,
            )

            if (chat.type == ChatType.BROADCAST) {
                chatRepo.deliverBroadcastCopies(
                    broadcastChat = chat,
                    type = MessageType.TEXT,
                    text = text,
                    status = MessageStatus.SENT,
                )
            }

            launch {
                delay(400L)
                chatRepo.updateMessageStatus(chat.id, sentMsg.id, MessageStatus.DELIVERED)
                if (userPrefs.value.readReceiptsEnabled) {
                    delay(650L)
                    chatRepo.updateMessageStatus(chat.id, sentMsg.id, MessageStatus.READ)
                }
            }

            if (chat.type == ChatType.AI) {
                requestAssistantReply(
                    chatId = chat.id,
                    historyBefore = historyBefore,
                    userText = text,
                    imageUri = null,
                )
            }
        }
    }

    fun sendImageMessage(sourceUri: Uri, caption: String = "") {
        val chat = activeChat.value ?: return
        val replyTarget = _replyingToMessage.value?.takeIf { it.chatId == chat.id }
        _replyingToMessage.value = null

        viewModelScope.launch {
            try {
                val savedUri = chatRepo.copyPickedImageToInternalStorage(sourceUri)
                val historyBefore = if (chat.type == ChatType.AI) {
                    chatRepo.getMessagesOnce(chat.id)
                } else {
                    emptyList()
                }
                val cleanCaption = caption.trim()
                val sentMsg = chatRepo.addMessage(
                    chatId = chat.id,
                    sender = MessageSender.ME,
                    type = MessageType.IMAGE,
                    text = cleanCaption,
                    imageUri = savedUri,
                    status = MessageStatus.SENT,
                    replyTo = replyTarget,
                )

                if (chat.type == ChatType.BROADCAST) {
                    chatRepo.deliverBroadcastCopies(
                        broadcastChat = chat,
                        type = MessageType.IMAGE,
                        text = cleanCaption,
                        imageUri = savedUri,
                        status = MessageStatus.SENT,
                    )
                }

                launch {
                    delay(450L)
                    chatRepo.updateMessageStatus(chat.id, sentMsg.id, MessageStatus.DELIVERED)
                    if (userPrefs.value.readReceiptsEnabled) {
                        delay(650L)
                        chatRepo.updateMessageStatus(chat.id, sentMsg.id, MessageStatus.READ)
                    }
                }

                if (chat.type == ChatType.AI) {
                    requestAssistantReply(
                        chatId = chat.id,
                        historyBefore = historyBefore,
                        userText = cleanCaption,
                        imageUri = savedUri,
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach image", e)
                showToast("ছবি লোড করা যায়নি")
            }
        }
    }

    fun retryAssistantReply() {
        val err = _aiState.value as? AiChatUiState.Error ?: return
        viewModelScope.launch {
            val allMsgs = chatRepo.getMessagesOnce(err.chatId)
            val historyBefore = allMsgs.dropLast(1)
            requestAssistantReply(
                chatId = err.chatId,
                historyBefore = historyBefore,
                userText = err.retryPrompt,
                imageUri = err.retryImageUri,
            )
        }
    }

    fun dismissAiError() {
        _aiState.value = AiChatUiState.Idle
    }

    private suspend fun requestAssistantReply(
        chatId: String,
        historyBefore: List<MessageEntity>,
        userText: String,
        imageUri: String?,
    ) {
        _aiState.value = AiChatUiState.Loading(chatId)
        try {
            val userName = userPrefs.value.profile.name.ifBlank { "Friend" }
            val cfg = userPrefs.value.aiConfig
            val res = aiRepo.streamReply(
                historyMessages = historyBefore,
                userText = userText,
                imageUri = imageUri,
                userName = userName,
                config = cfg,
                onStreamingChunk = { accumulated ->
                    _aiState.value = AiChatUiState.Streaming(chatId, accumulated)
                },
            )
            prefsRepo.recordAiUsage(res.text.length, res.latencyMs)
            _aiState.value = AiChatUiState.Idle
            val isViewing = _activeChatId.value == chatId
            chatRepo.addMessage(
                chatId = chatId,
                sender = MessageSender.THEM,
                type = MessageType.TEXT,
                text = res.text,
                status = MessageStatus.READ,
                senderLabel = "${res.providerDisplayName} • ${res.modelUsed}",
                incrementUnread = !isViewing,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "S.A.M Assistant generation failed: ${e.message}")
            _aiState.value = AiChatUiState.Error(
                chatId = chatId,
                message = formatAiErrorMessage(e),
                retryPrompt = userText,
                retryImageUri = imageUri,
            )
        }
    }

    // ── Updates Tab (24h Status & Channels) ────────────────────────────────

    fun postTextStatus(text: String, bgColorHex: Long) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val profile = userPrefs.value.profile
        viewModelScope.launch {
            tabsRepo.postTextStatus(
                authorName = profile.name,
                authorPhone = profile.phoneE164.ifBlank { null },
                text = clean,
                bgColorHex = bgColorHex,
            )
            showToast("Status posted (24h)")
        }
    }

    fun postImageStatus(sourceUri: Uri, caption: String) {
        val profile = userPrefs.value.profile
        viewModelScope.launch {
            try {
                val savedUri = chatRepo.copyPickedImageToInternalStorage(sourceUri)
                tabsRepo.postImageStatus(
                    authorName = profile.name,
                    authorPhone = profile.phoneE164.ifBlank { null },
                    imageUri = savedUri,
                    caption = caption,
                )
                showToast("Photo status posted (24h)")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to post photo status", e)
                showToast("ছবি স্ট্যাটাসে লোড করা যায়নি")
            }
        }
    }

    fun markStatusViewed(statusId: String) {
        viewModelScope.launch { tabsRepo.markStatusViewed(statusId) }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            tabsRepo.deleteStatus(statusId)
            showToast("Status deleted")
        }
    }

    fun toggleFollowChannel(channel: ChannelEntity) {
        viewModelScope.launch {
            tabsRepo.toggleChannelFollow(channel)
        }
    }

    // ── Communities Tab ────────────────────────────────────────────────────

    fun createCommunity(name: String, description: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            tabsRepo.createCommunity(clean, description)
            showToast("Community \"$clean\" created")
        }
    }

    fun addGroupToCommunity(communityId: String, groupName: String) {
        val clean = groupName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            tabsRepo.createGroupInCommunity(communityId, clean)
            showToast("Group \"$clean\" added")
        }
    }

    fun openChatAndCloseSubscreens(chatId: String) {
        _isNewChatScreenOpen.value = false
        _isSettingsScreenOpen.value = false
        _isAiSettingsOpen.value = false
        selectChat(chatId)
    }

    // ── Calls Tab & Overlay ────────────────────────────────────────────────

    fun startCall(peerName: String, peerPhone: String?, chatId: String?, isVideo: Boolean) {
        voiceNoteManager.stopPlayback()
        _activeCallSession.value = ActiveCallSession(
            peerName = peerName,
            peerPhone = peerPhone,
            chatId = chatId,
            isVideo = isVideo,
        )
    }

    fun endActiveCall(durationSec: Int, isVideo: Boolean) {
        val session = _activeCallSession.value ?: return
        _activeCallSession.value = null
        viewModelScope.launch {
            tabsRepo.logCall(
                peerName = session.peerName,
                peerPhone = session.peerPhone,
                chatId = session.chatId,
                isVideo = isVideo,
                direction = CallDirection.OUTGOING,
                durationSec = durationSec,
            )
            showToast("Call ended")
        }
    }

    fun deleteCallLog(callId: String) {
        viewModelScope.launch { tabsRepo.deleteCallLog(callId) }
    }

    fun clearCallLogs() {
        viewModelScope.launch {
            tabsRepo.clearAllCallLogs()
            showToast("Call history cleared")
        }
    }

    // ── Rich WhatsApp Chat Features (Timers, Voice, Docs, Polls, Contact, Location) ──

    fun setDisappearingTimer(chatId: String, hours: Int) {
        viewModelScope.launch {
            chatRepo.setDisappearingTimer(chatId, hours)
            showToast(if (hours > 0) "Disappearing timer updated" else "Disappearing messages off")
        }
    }

    fun createCameraCaptureUri(): Uri = chatRepo.createCameraCaptureUri()

    fun sendDocumentMessage(sourceUri: Uri) {
        val chat = activeChat.value ?: return
        val replyTarget = _replyingToMessage.value?.takeIf { it.chatId == chat.id }
        _replyingToMessage.value = null

        viewModelScope.launch {
            try {
                val (uriStr, mime, name) = chatRepo.copyDocumentToInternalStorage(sourceUri)
                val msg = chatRepo.addMessage(
                    chatId = chat.id,
                    sender = MessageSender.ME,
                    type = MessageType.DOCUMENT,
                    text = name,
                    mediaUri = uriStr,
                    mediaMimeType = mime,
                    mediaName = name,
                    status = MessageStatus.SENT,
                    replyTo = replyTarget,
                )
                launch {
                    delay(400L)
                    chatRepo.updateMessageStatus(chat.id, msg.id, MessageStatus.DELIVERED)
                    if (userPrefs.value.readReceiptsEnabled) {
                        delay(600L)
                        chatRepo.updateMessageStatus(chat.id, msg.id, MessageStatus.READ)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach document", e)
                showToast("ডকুমেন্ট পাঠানো যায়নি")
            }
        }
    }

    fun sendPollMessage(question: String, options: List<String>) {
        val chat = activeChat.value ?: return
        if (question.trim().isEmpty() || options.size < 2) return
        val replyTarget = _replyingToMessage.value?.takeIf { it.chatId == chat.id }
        _replyingToMessage.value = null

        viewModelScope.launch {
            val payload = MessagePayloadHelper.encodePoll(question, options)
            val msg = chatRepo.addMessage(
                chatId = chat.id,
                sender = MessageSender.ME,
                type = MessageType.POLL,
                text = payload,
                status = MessageStatus.SENT,
                replyTo = replyTarget,
            )
            launch {
                delay(400L)
                chatRepo.updateMessageStatus(
                    chat.id,
                    msg.id,
                    if (userPrefs.value.readReceiptsEnabled) MessageStatus.READ else MessageStatus.DELIVERED,
                )
            }
        }
    }

    fun votePollOption(messageId: String, optionId: String) {
        viewModelScope.launch {
            chatRepo.togglePollVote(messageId, optionId)
        }
    }

    fun sendSharedContactMessage(name: String, rawPhone: String) {
        val chat = activeChat.value ?: return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val normalizedPhone = when (val res = PhoneNumberUtils.normalizeToE164(rawPhone, "+880")) {
            is PhoneNormalizationResult.Valid -> res.e164
            is PhoneNormalizationResult.Invalid -> rawPhone.trim()
        }
        if (normalizedPhone.isEmpty()) return

        viewModelScope.launch {
            val payload = MessagePayloadHelper.encodeContact(cleanName, normalizedPhone)
            val msg = chatRepo.addMessage(
                chatId = chat.id,
                sender = MessageSender.ME,
                type = MessageType.CONTACT,
                text = payload,
                status = MessageStatus.SENT,
            )
            launch {
                delay(400L)
                chatRepo.updateMessageStatus(
                    chat.id,
                    msg.id,
                    if (userPrefs.value.readReceiptsEnabled) MessageStatus.READ else MessageStatus.DELIVERED,
                )
            }
        }
    }

    fun openSharedContactChat(name: String, rawPhone: String) {
        val normalized = when (val res = PhoneNumberUtils.normalizeToE164(rawPhone, "+880")) {
            is PhoneNormalizationResult.Valid -> res.e164
            is PhoneNormalizationResult.Invalid -> rawPhone
        }
        viewModelScope.launch {
            val target = chatRepo.openOrCreateDirectChat(
                displayName = name,
                phoneE164 = normalized,
                remoteUserId = null,
                defaultDisappearingHours = userPrefs.value.defaultDisappearingHours,
            )
            selectChat(target.id)
        }
    }

    fun importScannedContact(name: String, rawPhone: String, about: String) {
        val cleanName = name.trim().ifBlank { "Scanned Contact" }
        val normalized = when (val res = PhoneNumberUtils.normalizeToE164(rawPhone, "+880")) {
            is PhoneNormalizationResult.Valid -> res.e164
            is PhoneNormalizationResult.Invalid -> rawPhone.trim()
        }
        if (normalized.isBlank()) {
            showToast("Scanned QR code did not contain a valid phone number")
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    chatRepo.saveContact(
                        ContactEntity(
                            phoneE164 = normalized,
                            displayName = cleanName,
                            aboutText = about.trim().ifBlank { "Imported via vCard QR" },
                            isRegistered = false,
                        )
                    )
                }
                showToast("Saved contact: $cleanName ($normalized)")
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                Log.e(TAG, "Failed to import scanned QR contact", t)
                showToast("Could not save scanned contact")
            }
        }
    }

    fun sendLocationMessage(title: String, lat: Double, lng: Double) {
        val chat = activeChat.value ?: return
        viewModelScope.launch {
            val payload = MessagePayloadHelper.encodeLocation(title, lat, lng)
            val msg = chatRepo.addMessage(
                chatId = chat.id,
                sender = MessageSender.ME,
                type = MessageType.LOCATION,
                text = payload,
                status = MessageStatus.SENT,
            )
            launch {
                delay(400L)
                chatRepo.updateMessageStatus(
                    chat.id,
                    msg.id,
                    if (userPrefs.value.readReceiptsEnabled) MessageStatus.READ else MessageStatus.DELIVERED,
                )
            }
        }
    }

    fun startVoiceRecording(): Boolean {
        return voiceNoteManager.startRecording()
    }

    fun sendVoiceRecording() {
        val chat = activeChat.value ?: return
        val result = voiceNoteManager.finishRecording()
        if (result == null) {
            showToast("Voice note was too short")
            return
        }
        val (uriStr, durationSec) = result
        viewModelScope.launch {
            val msg = chatRepo.addMessage(
                chatId = chat.id,
                sender = MessageSender.ME,
                type = MessageType.VOICE,
                text = "Voice note (${durationSec}s)",
                mediaUri = uriStr,
                mediaMimeType = "audio/mp4",
                mediaDurationSec = durationSec,
                status = MessageStatus.SENT,
            )
            if (chat.type == ChatType.BROADCAST) {
                chatRepo.deliverBroadcastCopies(
                    broadcastChat = chat,
                    type = MessageType.VOICE,
                    text = "Voice note (${durationSec}s)",
                    mediaUri = uriStr,
                    mediaMimeType = "audio/mp4",
                    mediaDurationSec = durationSec,
                    status = MessageStatus.SENT,
                )
            }
            launch {
                delay(400L)
                chatRepo.updateMessageStatus(chat.id, msg.id, MessageStatus.DELIVERED)
                if (userPrefs.value.readReceiptsEnabled) {
                    delay(600L)
                    chatRepo.updateMessageStatus(chat.id, msg.id, MessageStatus.READ)
                }
            }
        }
    }

    fun cancelVoiceRecording() {
        voiceNoteManager.cancelRecording()
    }

    fun toggleVoicePlayback(messageId: String, mediaUri: String) {
        voiceNoteManager.togglePlayback(messageId, mediaUri)
    }
}
