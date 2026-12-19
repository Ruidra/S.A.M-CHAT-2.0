package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.R
import com.example.data.ai.AiMessageAction
import com.example.data.ai.AiProviderId
import com.example.data.local.AiConfig
import com.example.data.local.ChatEntity
import com.example.data.local.ChatType
import com.example.data.local.ContactEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MessageSender
import com.example.data.local.MessageType
import com.example.data.media.VoicePlaybackState
import com.example.data.media.VoiceRecordingState
import com.example.ui.AiChatUiState
import com.example.ui.InChatAiToolUiState
import com.example.ui.PendingAiConsentRequest
import com.example.ui.components.ChatInfoBottomSheet
import com.example.ui.components.ContactMessageBubbleContent
import com.example.ui.components.ContactShareDialog
import com.example.ui.components.DocumentMessageBubbleContent
import com.example.ui.components.EmojiPickerPanel
import com.example.ui.components.LocationMessageBubbleContent
import com.example.ui.components.LocationShareDialog
import com.example.ui.components.MarkdownFormattedText
import com.example.ui.components.MessageStatusTicks
import com.example.ui.components.PollComposerDialog
import com.example.ui.components.PollMessageBubbleContent
import com.example.ui.components.SamAvatar
import com.example.ui.components.SecurityVerificationDialog
import com.example.ui.components.StarredMessagesDialog
import com.example.ui.components.VoiceMessageBubbleContent
import com.example.ui.components.WhatsAppAttachmentSheet
import com.example.ui.components.dayKey
import com.example.ui.components.formatDayHeader
import com.example.ui.components.formatMessageTime
import com.example.ui.components.whatsappWallpaper
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent

private val QUICK_REACTIONS = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chat: ChatEntity,
    allChats: List<ChatEntity>,
    messages: List<MessageEntity>,
    inChatSearchQuery: String,
    aiState: AiChatUiState,
    aiConfig: AiConfig = AiConfig(),
    replyingToMessage: MessageEntity?,
    editingMessage: MessageEntity?,
    forwardingMessage: MessageEntity?,
    pendingAiConsent: PendingAiConsentRequest?,
    inChatAiToolState: InChatAiToolUiState,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onInChatSearchChange: (String) -> Unit,
    onSendText: (String) -> Unit,
    onPickImage: (Uri, String) -> Unit,
    onStartReply: (MessageEntity) -> Unit,
    onCancelReply: () -> Unit,
    onStartEdit: (MessageEntity) -> Unit,
    onCancelEdit: () -> Unit,
    onRequestForward: (MessageEntity) -> Unit,
    onDismissForward: () -> Unit,
    onForwardToChat: (String) -> Unit,
    onToggleStar: (MessageEntity) -> Unit,
    onReactMessage: (String, String) -> Unit,
    onDeleteForMe: (String) -> Unit,
    onDeleteForEveryone: (String) -> Unit,
    onTriggerAiAction: (MessageEntity, AiMessageAction) -> Unit,
    onGrantAiConsent: () -> Unit,
    onDenyAiConsent: () -> Unit,
    onDismissInChatAiResult: () -> Unit,
    onClearChat: () -> Unit,
    onDeleteChat: () -> Unit,
    onRetryAi: () -> Unit,
    onDismissAiError: () -> Unit,
    onShowToast: (String) -> Unit,
    contacts: List<ContactEntity> = emptyList(),
    starredMessages: List<MessageEntity> = emptyList(),
    voiceRecordingState: VoiceRecordingState = VoiceRecordingState(),
    voicePlaybackState: VoicePlaybackState = VoicePlaybackState(),
    onStartVoiceCall: () -> Unit = {},
    onStartVideoCall: () -> Unit = {},
    onToggleMuteChat: () -> Unit = {},
    onSetDisappearingTimer: (Int) -> Unit = {},
    onOpenChatById: (String) -> Unit = {},
    onSendDocument: (Uri) -> Unit = {},
    onSendPoll: (String, List<String>) -> Unit = { _, _ -> },
    onVotePollOption: (String, String) -> Unit = { _, _ -> },
    onSendSharedContact: (String, String) -> Unit = { _, _ -> },
    onOpenSharedContactChat: (String, String) -> Unit = { _, _ -> },
    onSendLocation: (String, Double, Double) -> Unit = { _, _, _ -> },
    onStartVoiceRecording: () -> Boolean = { false },
    onSendVoiceRecording: () -> Unit = {},
    onCancelVoiceRecording: () -> Unit = {},
    onToggleVoicePlayback: (String, String) -> Unit = { _, _ -> },
    onCreateCameraUri: () -> Uri? = { null },
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var inputText by rememberSaveable(chat.id) { mutableStateOf("") }
    var showEmojiPanel by rememberSaveable(chat.id) { mutableStateOf(false) }
    var isSearchOpen by rememberSaveable(chat.id) { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showContactDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showChatInfo by remember { mutableStateOf(false) }
    var showStarredDialog by remember { mutableStateOf(false) }
    var showSecurityVerification by rememberSaveable(chat.id) { mutableStateOf(false) }
    var isEncryptionVerified by rememberSaveable(chat.id) { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewImageUri by remember { mutableStateOf<String?>(null) }
    var selectedMessage by remember { mutableStateOf<MessageEntity?>(null) }

    LaunchedEffect(editingMessage?.id) {
        if (editingMessage != null) {
            inputText = editingMessage.text
        }
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val isAiBusy = (aiState as? AiChatUiState.Loading)?.chatId == chat.id ||
        (aiState as? AiChatUiState.Streaming)?.chatId == chat.id
    val streamingText = (aiState as? AiChatUiState.Streaming)?.takeIf { it.chatId == chat.id }?.partialText
    val aiError = (aiState as? AiChatUiState.Error)?.takeIf { it.chatId == chat.id }

    val displayedMessages = remember(messages, inChatSearchQuery) {
        val q = inChatSearchQuery.trim().lowercase()
        if (q.isEmpty()) messages
        else messages.filter { it.text.lowercase().contains(q) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickImage(uri, inputText)
            inputText = ""
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            onPickImage(uri, inputText)
            inputText = ""
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onSendDocument(uri)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
                .trim()
            if (spoken.isNotEmpty()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
        }
    }

    fun launchSpeechRecognizer() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_PROMPT, "কথা বলুন…")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            onShowToast("এই ডিভাইসে ভয়েস ইনপুট পাওয়া যায়নি")
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            if (!onStartVoiceRecording()) {
                launchSpeechRecognizer()
            }
        } else {
            onShowToast("ভয়েস ইনপুটের জন্য মাইক্রোফোন অনুমতি প্রয়োজন")
        }
    }

    LaunchedEffect(displayedMessages.size, streamingText, isAiBusy) {
        val total = displayedMessages.size + if (isAiBusy) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(sam.chatBackground)
            .imePadding(),
    ) {
        // Chat Top Bar
        Surface(
            color = sam.topBarContainer,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = {
                                keyboardController?.hide()
                                onBack()
                            },
                            modifier = Modifier.testTag("chat_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = sam.topBarContent,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showChatInfo = true }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SamAvatar(
                            name = chat.name,
                            chatType = chat.type,
                            size = 40.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = chat.name,
                                    color = sam.topBarContent,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (chat.disappearingDurationHours > 0) {
                                    Icon(
                                        imageVector = Icons.Filled.Timer,
                                        contentDescription = "Disappearing messages active",
                                        tint = sam.topBarSubContent,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            val statusText = when {
                                isAiBusy -> stringResource(R.string.status_typing)
                                chat.type == ChatType.AI -> stringResource(R.string.status_gemini_assistant)
                                chat.type == ChatType.SELF -> "Message yourself • Personal Notes"
                                chat.type == ChatType.BROADCAST -> "${chat.membersCount} recipients • Broadcast list"
                                chat.type == ChatType.GROUP -> "${chat.membersCount} members"
                                !chat.peerPhoneE164.isNullOrBlank() -> chat.peerPhoneE164
                                else -> "tap here for contact info"
                            }
                            Text(
                                text = statusText,
                                color = sam.topBarSubContent,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (chat.type == ChatType.DM || chat.type == ChatType.GROUP) {
                        IconButton(
                            onClick = onStartVideoCall,
                            modifier = Modifier.testTag("chat_video_call_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Video call",
                                tint = sam.topBarContent,
                            )
                        }
                        IconButton(
                            onClick = onStartVoiceCall,
                            modifier = Modifier.testTag("chat_voice_call_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = "Voice call",
                                tint = sam.topBarContent,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            isSearchOpen = !isSearchOpen
                            if (!isSearchOpen) onInChatSearchChange("")
                        },
                        modifier = Modifier.testTag("chat_search_toggle_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search messages",
                            tint = sam.topBarContent,
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("chat_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Chat menu",
                                tint = sam.topBarContent,
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Chat info & disappearing") },
                                onClick = {
                                    showMenu = false
                                    showChatInfo = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Starred messages") },
                                onClick = {
                                    showMenu = false
                                    showStarredDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Verify End-to-End Encryption") },
                                onClick = {
                                    showMenu = false
                                    showSecurityVerification = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_clear_chat)) },
                                onClick = {
                                    showMenu = false
                                    showClearConfirm = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.menu_delete_chat),
                                        color = sam.danger,
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showDeleteConfirm = true
                                },
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isSearchOpen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(sam.panel)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = sam.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (inChatSearchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_messages_placeholder),
                                    color = sam.textMuted,
                                    fontSize = 14.sp,
                                )
                            }
                            BasicTextField(
                                value = inChatSearchQuery,
                                onValueChange = onInChatSearchChange,
                                singleLine = true,
                                textStyle = TextStyle(color = sam.textPrimary, fontSize = 14.sp),
                                cursorBrush = SolidColor(SamAccent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (inChatSearchQuery.isNotBlank()) {
                            Text(
                                text = "${displayedMessages.size} found",
                                fontSize = 12.sp,
                                color = SamAccent,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                isSearchOpen = false
                                onInChatSearchChange("")
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close search",
                                tint = sam.textMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Messages Thread with WhatsApp Doodle Wallpaper
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .whatsappWallpaper(sam.wallpaperStroke),
        ) {
            if (displayedMessages.isEmpty() && !isAiBusy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = sam.systemPillBg,
                        shadowElevation = 1.dp,
                    ) {
                        Text(
                            text = if (inChatSearchQuery.isNotBlank()) {
                                stringResource(R.string.empty_list_search)
                            } else {
                                stringResource(R.string.empty_messages_hint)
                            },
                            color = sam.systemPillText,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("message_list"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (chat.type == ChatType.BROADCAST) {
                        item(key = "broadcast_notice") {
                            DaySeparatorChip(
                                label = "BROADCAST LIST • MESSAGES SENT TO ${chat.membersCount} RECIPIENTS INDIVIDUALLY"
                            )
                        }
                    }
                    itemsIndexed(displayedMessages, key = { _, msg -> msg.id }) { index, msg ->
                        val prevDay = if (index > 0) dayKey(displayedMessages[index - 1].timestamp) else null
                        val currentDay = dayKey(msg.timestamp)
                        if (prevDay != currentDay) {
                            DaySeparatorChip(label = formatDayHeader(msg.timestamp))
                        }

                        MessageBubbleRow(
                            message = msg,
                            isAiChat = chat.type == ChatType.AI,
                            voicePlaybackState = voicePlaybackState,
                            onImageClick = { uri -> previewImageUri = uri },
                            onToggleVoicePlayback = onToggleVoicePlayback,
                            onVotePollOption = onVotePollOption,
                            onOpenSharedContactChat = onOpenSharedContactChat,
                            onShowToast = onShowToast,
                            onSwipeReply = { onStartReply(msg) },
                            onReplyQuoteClick = { targetId ->
                                val targetIdx = displayedMessages.indexOfFirst { it.id == targetId }
                                if (targetIdx >= 0) {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(targetIdx)
                                    }
                                }
                            },
                            onOpenActions = { selectedMessage = msg },
                        )
                    }

                    if (isAiBusy) {
                        item(key = "ai_streaming_bubble") {
                            AiStreamingBubble(partialText = streamingText)
                        }
                    }
                }
            }
        }

        // Transparent AI Error Banner
        if (aiError != null) {
            Surface(
                color = if (sam.isDark) Color(0xFF3A1A20) else Color(0xFFFFEBEE),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = aiError.message,
                        color = sam.danger,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRetryAi) {
                        Text(stringResource(R.string.action_retry), color = sam.danger)
                    }
                    IconButton(onClick = onDismissAiError) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss error",
                            tint = sam.danger,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Reply or Edit Context Banner above Composer
        if (replyingToMessage != null || editingMessage != null) {
            Surface(
                color = sam.panelSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(34.dp)
                            .background(SamAccent, RoundedCornerShape(2.dp)),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val title = if (editingMessage != null) {
                            "Editing message"
                        } else {
                            "Replying to ${if (replyingToMessage?.sender == MessageSender.ME) "You" else chat.name}"
                        }
                        Text(
                            text = title,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SamAccent,
                        )
                        val body = editingMessage?.text ?: replyingToMessage?.text.orEmpty()
                        Text(
                            text = body.ifBlank { "📷 Photo" },
                            fontSize = 12.sp,
                            color = sam.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = {
                            if (editingMessage != null) {
                                onCancelEdit()
                                inputText = ""
                            } else {
                                onCancelReply()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cancel",
                            tint = sam.textMuted,
                        )
                    }
                }
            }
        }

        // Bottom Message Input Bar — pinned above keyboard & navigation bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(sam.chatBackground)
                .navigationBarsPadding(),
        ) {
            if (voiceRecordingState.isRecording) {
                // Active WhatsApp Voice Note Recording Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = sam.panel,
                        shadowElevation = 2.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onCancelVoiceRecording,
                                modifier = Modifier.testTag("cancel_voice_recording"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Cancel recording",
                                    tint = sam.danger,
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = SamAccent,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val m = voiceRecordingState.elapsedSec / 60
                            val s = voiceRecordingState.elapsedSec % 60
                            Text(
                                text = "Recording ${m}:${s.toString().padStart(2, '0')}",
                                color = sam.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    onCancelVoiceRecording()
                                    launchSpeechRecognizer()
                                },
                            ) {
                                Text("Dictate", fontSize = 12.sp, color = SamAccent)
                            }
                        }
                    }
                    Surface(
                        onClick = onSendVoiceRecording,
                        shape = CircleShape,
                        color = SamAccent,
                        contentColor = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_voice_recording"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send voice message",
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = sam.panel,
                        shadowElevation = 2.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            IconButton(
                                onClick = {
                                    showEmojiPanel = !showEmojiPanel
                                    if (showEmojiPanel) keyboardController?.hide()
                                },
                                modifier = Modifier.testTag("emoji_button"),
                            ) {
                                Icon(
                                    imageVector = if (showEmojiPanel) {
                                        Icons.Outlined.Keyboard
                                    } else {
                                        Icons.Outlined.EmojiEmotions
                                    },
                                    contentDescription = "Emoji",
                                    tint = sam.textMuted,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp, max = 140.dp)
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.type_message_placeholder),
                                        color = sam.textMuted,
                                        fontSize = 15.sp,
                                    )
                                }
                                BasicTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    textStyle = TextStyle(
                                        color = sam.textPrimary,
                                        fontSize = 15.sp,
                                        lineHeight = 20.sp,
                                    ),
                                    cursorBrush = SolidColor(SamAccent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("message_input"),
                                )
                            }

                            if (editingMessage == null) {
                                IconButton(
                                    onClick = {
                                        showEmojiPanel = false
                                        keyboardController?.hide()
                                        showAttachSheet = true
                                    },
                                    modifier = Modifier.testTag("attach_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AttachFile,
                                        contentDescription = "Attach",
                                        tint = sam.textMuted,
                                    )
                                }
                            }
                        }
                    }

                    val hasText = inputText.trim().isNotEmpty()
                    Surface(
                        onClick = {
                            if (hasText) {
                                val toSend = inputText
                                inputText = ""
                                showEmojiPanel = false
                                onSendText(toSend)
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    if (!onStartVoiceRecording()) {
                                        launchSpeechRecognizer()
                                    }
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        shape = CircleShape,
                        color = SamAccent,
                        contentColor = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(if (hasText) "send_button" else "mic_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (hasText) Icons.AutoMirrored.Filled.Send else Icons.Filled.Mic,
                                contentDescription = if (hasText) "Send" else "Record voice note",
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showEmojiPanel) {
                EmojiPickerPanel(
                    onEmojiSelected = { emoji -> inputText += emoji },
                )
            }
        }
    }

    // Message Action Sheet (Reply, React, Copy, Forward, Star, Edit, Delete, S.A.M AI Tools)
    val msg = selectedMessage
    if (msg != null) {
        val isMine = msg.sender == MessageSender.ME
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            containerColor = sam.panel,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!msg.isDeletedForEveryone) {
                    // Quick Emoji Reaction Bar (>= 48.dp targets)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        QUICK_REACTIONS.forEach { emoji ->
                            val isSelected = msg.reactionEmoji == emoji
                            Surface(
                                onClick = {
                                    selectedMessage = null
                                    onReactMessage(msg.id, emoji)
                                },
                                shape = CircleShape,
                                color = if (isSelected) sam.chipActiveBg else sam.panelSecondary,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = sam.divider)

                    MessageActionRow(
                        icon = Icons.AutoMirrored.Filled.Reply,
                        label = "Reply",
                        onClick = {
                            selectedMessage = null
                            onStartReply(msg)
                        },
                    )
                    if (msg.text.isNotBlank()) {
                        MessageActionRow(
                            icon = Icons.Filled.ContentCopy,
                            label = "Copy",
                            onClick = {
                                selectedMessage = null
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("Message", msg.text))
                                onShowToast("মেসেজ কপি হয়েছে")
                            },
                        )
                    }
                    MessageActionRow(
                        icon = Icons.AutoMirrored.Filled.Forward,
                        label = "Forward",
                        onClick = {
                            selectedMessage = null
                            onRequestForward(msg)
                        },
                    )
                    MessageActionRow(
                        icon = if (msg.isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        label = if (msg.isStarred) "Unstar message" else "Star message",
                        onClick = {
                            selectedMessage = null
                            onToggleStar(msg)
                        },
                    )
                    if (isMine && msg.type == MessageType.TEXT) {
                        MessageActionRow(
                            icon = Icons.Filled.Edit,
                            label = "Edit message",
                            onClick = {
                                selectedMessage = null
                                onStartEdit(msg)
                            },
                        )
                    }
                    if (msg.text.isNotBlank()) {
                        HorizontalDivider(color = sam.divider)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = SamAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "S.A.M AI Tools (Explicit Consent)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SamAccent,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AiMessageAction.entries.forEach { action ->
                                AssistChip(
                                    onClick = {
                                        selectedMessage = null
                                        onTriggerAiAction(msg, action)
                                    },
                                    label = { Text(action.label, fontSize = 12.sp) },
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = sam.divider)
                MessageActionRow(
                    icon = Icons.Filled.Delete,
                    label = "Delete for me",
                    tint = sam.danger,
                    onClick = {
                        selectedMessage = null
                        onDeleteForMe(msg.id)
                    },
                )
                if (isMine && !msg.isDeletedForEveryone) {
                    MessageActionRow(
                        icon = Icons.Filled.DeleteSweep,
                        label = "Delete for everyone",
                        tint = sam.danger,
                        onClick = {
                            selectedMessage = null
                            onDeleteForEveryone(msg.id)
                        },
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // Forward Message Dialog
    if (forwardingMessage != null) {
        AlertDialog(
            onDismissRequest = onDismissForward,
            title = { Text("Forward message to…") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    allChats.filter { !it.isArchived }.forEach { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onForwardToChat(target.id) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SamAvatar(name = target.name, chatType = target.type, size = 36.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(target.name, color = sam.textPrimary, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissForward) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    // Explicit Privacy Consent Dialog before sending a private chat message to AI
    if (pendingAiConsent != null) {
        val enabledChain = aiConfig.priorityOrder
            .filter { aiConfig.isEnabled(it) }
            .joinToString(" → ") { it.displayName }
            .ifBlank { AiProviderId.GEMINI.displayName }
        AlertDialog(
            onDismissRequest = onDenyAiConsent,
            title = { Text("Allow AI processing for this message?") },
            text = {
                Text(
                    "To run \"${pendingAiConsent.action.label}\", only this selected message's plaintext will be sent according to your active provider priority: $enabledChain.\n\n" +
                        "Privacy notice: Normal chat end-to-end encryption does NOT cover plaintext sent to external cloud AI providers. Private chats are never sent automatically."
                )
            },
            confirmButton = {
                Button(
                    onClick = onGrantAiConsent,
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Allow & Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = onDenyAiConsent) {
                    Text("Cancel")
                }
            },
        )
    }

    // In-Chat AI Result / Loading / Error Dialog
    when (inChatAiToolState) {
        InChatAiToolUiState.Idle -> Unit
        is InChatAiToolUiState.Loading -> {
            AlertDialog(
                onDismissRequest = onDismissInChatAiResult,
                title = { Text(inChatAiToolState.action.label) },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SamAccent)
                        Text("S.A.M AI is processing…")
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onDismissInChatAiResult) { Text("Close") }
                },
            )
        }
        is InChatAiToolUiState.Result -> {
            AlertDialog(
                onDismissRequest = onDismissInChatAiResult,
                title = {
                    Column {
                        Text(inChatAiToolState.action.label)
                        Text(
                            text = "Provider: ${inChatAiToolState.providerDisplayName} • ${inChatAiToolState.modelUsed}",
                            fontSize = 11.sp,
                            color = sam.textMuted,
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 340.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        MarkdownFormattedText(
                            text = inChatAiToolState.outputText,
                            color = sam.textPrimary,
                        )
                    }
                },
                confirmButton = {
                    if (inChatAiToolState.action.canInsertReply) {
                        Button(
                            onClick = {
                                inputText = inChatAiToolState.outputText
                                onDismissInChatAiResult()
                                onShowToast("Draft placed in message box — review before sending")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                        ) {
                            Text("Insert Draft")
                        }
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(
                            onClick = {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("S.A.M AI", inChatAiToolState.outputText))
                                onShowToast("Copied")
                            },
                        ) {
                            Text("Copy")
                        }
                        TextButton(onClick = onDismissInChatAiResult) {
                            Text("Close")
                        }
                    }
                },
            )
        }
        is InChatAiToolUiState.Error -> {
            AlertDialog(
                onDismissRequest = onDismissInChatAiResult,
                title = { Text("S.A.M AI Error") },
                text = { Text(inChatAiToolState.message, color = sam.danger) },
                confirmButton = {
                    TextButton(onClick = onDismissInChatAiResult) { Text("OK") }
                },
            )
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.confirm_clear_title)) },
            text = { Text(stringResource(R.string.confirm_clear_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearChat()
                    },
                ) {
                    Text(stringResource(R.string.menu_clear_chat), color = sam.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.confirm_delete_title)) },
            text = { Text(stringResource(R.string.confirm_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteChat()
                    },
                ) {
                    Text(stringResource(R.string.menu_delete_chat), color = sam.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showAttachSheet) {
        WhatsAppAttachmentSheet(
            onDismiss = { showAttachSheet = false },
            onPickGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onTakePhoto = {
                val uri = onCreateCameraUri()
                if (uri != null) {
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                } else {
                    onShowToast("Camera capture unavailable")
                }
            },
            onPickDocument = {
                documentLauncher.launch(arrayOf("*/*"))
            },
            onCreatePoll = { showPollDialog = true },
            onShareContact = { showContactDialog = true },
            onShareLocation = { showLocationDialog = true },
        )
    }

    if (showPollDialog) {
        PollComposerDialog(
            onDismiss = { showPollDialog = false },
            onSendPoll = { q, opts ->
                showPollDialog = false
                onSendPoll(q, opts)
            },
        )
    }

    if (showContactDialog) {
        ContactShareDialog(
            contacts = contacts,
            onDismiss = { showContactDialog = false },
            onSendContact = { name, phone ->
                showContactDialog = false
                onSendSharedContact(name, phone)
            },
        )
    }

    if (showLocationDialog) {
        LocationShareDialog(
            onDismiss = { showLocationDialog = false },
            onSendLocation = { title, lat, lng ->
                showLocationDialog = false
                onSendLocation(title, lat, lng)
            },
        )
    }

    if (showChatInfo) {
        ChatInfoBottomSheet(
            chat = chat,
            onDismiss = { showChatInfo = false },
            onVoiceCall = onStartVoiceCall,
            onVideoCall = onStartVideoCall,
            onToggleMute = onToggleMuteChat,
            onSetDisappearingTimer = onSetDisappearingTimer,
            onOpenStarred = { showStarredDialog = true },
        )
    }

    if (showStarredDialog) {
        StarredMessagesDialog(
            starredMessages = starredMessages,
            onDismiss = { showStarredDialog = false },
            onOpenChat = onOpenChatById,
        )
    }

    if (showSecurityVerification) {
        val safetyDigits = remember(chat.id, chat.peerPhoneE164) {
            val seed = "${chat.id}:${chat.peerPhoneE164.orEmpty()}:${chat.name}"
            val raw = seed.hashCode().toLong().let { kotlin.math.abs(it) }.toString().padStart(10, '0')
            (raw + raw.reversed() + raw + raw.reversed() + raw + raw.reversed()).take(60)
        }
        SecurityVerificationDialog(
            chatName = chat.name,
            safetyNumber = safetyDigits,
            isVerified = isEncryptionVerified,
            onVerify = {
                isEncryptionVerified = true
                onShowToast("Security code verified for ${chat.name}")
            },
            onDismiss = { showSecurityVerification = false },
        )
    }

    if (previewImageUri != null) {
        Dialog(
            onDismissRequest = { previewImageUri = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { previewImageUri = null },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = previewImageUri,
                    contentDescription = "Full image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                IconButton(
                    onClick = { previewImageUri = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close image",
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = SamAccent,
    onClick: () -> Unit,
) {
    val sam = LocalSamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Text(text = label, fontSize = 15.sp, color = sam.textPrimary)
    }
}

@Composable
private fun DaySeparatorChip(label: String) {
    val sam = LocalSamColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = sam.systemPillBg,
            shadowElevation = 1.dp,
        ) {
            Text(
                text = label,
                color = sam.systemPillText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    message: MessageEntity,
    isAiChat: Boolean,
    voicePlaybackState: VoicePlaybackState,
    onImageClick: (String) -> Unit,
    onToggleVoicePlayback: (String, String) -> Unit,
    onVotePollOption: (String, String) -> Unit,
    onOpenSharedContactChat: (String, String) -> Unit,
    onShowToast: (String) -> Unit,
    onSwipeReply: () -> Unit,
    onReplyQuoteClick: (String) -> Unit,
    onOpenActions: () -> Unit,
) {
    val sam = LocalSamColors.current

    if (message.type == MessageType.SYSTEM) {
        DaySeparatorChip(label = message.text)
        return
    }

    val isOutgoing = message.sender == MessageSender.ME
    val bubbleShape = if (isOutgoing) {
        RoundedCornerShape(topStart = 12.dp, topEnd = 2.dp, bottomStart = 12.dp, bottomEnd = 12.dp)
    } else {
        RoundedCornerShape(topStart = 2.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 12.dp)
    }

    val density = LocalDensity.current
    val maxSwipePx = with(density) { 64.dp.toPx() }
    val triggerSwipePx = with(density) { 42.dp.toPx() }
    val swipeOffset = remember(message.id) { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(message.id, message.isDeletedForEveryone) {
                if (message.isDeletedForEveryone) return@pointerInput
                var triggered = false
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (swipeOffset.value + dragAmount).coerceIn(0f, maxSwipePx)
                        if (next >= triggerSwipePx) {
                            triggered = true
                        }
                        coroutineScope.launch {
                            swipeOffset.snapTo(next)
                        }
                    },
                    onDragEnd = {
                        if (triggered) {
                            onSwipeReply()
                        }
                        triggered = false
                        coroutineScope.launch {
                            swipeOffset.animateTo(0f, animationSpec = spring())
                        }
                    },
                    onDragCancel = {
                        triggered = false
                        coroutineScope.launch {
                            swipeOffset.animateTo(0f, animationSpec = spring())
                        }
                    },
                )
            },
    ) {
        val replyRevealFraction = (swipeOffset.value / triggerSwipePx).coerceIn(0f, 1f)
        if (replyRevealFraction > 0.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(34.dp)
                    .alpha(replyRevealFraction)
                    .clip(CircleShape)
                    .background(sam.panelSecondary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = "Swipe to reply",
                    tint = SamAccent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffset.value.roundToInt(), 0) },
            horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start,
        ) {
            Surface(
                shape = bubbleShape,
                color = if (isOutgoing) sam.bubbleOut else sam.bubbleIn,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .widthIn(min = 80.dp, max = 310.dp)
                    .padding(vertical = 1.dp)
                    .combinedClickable(
                        onClick = {
                            if (message.type == MessageType.IMAGE && !message.imageUri.isNullOrBlank()) {
                                onImageClick(message.imageUri)
                            } else {
                                onOpenActions()
                            }
                        },
                        onLongClick = onOpenActions,
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(
                        start = 9.dp,
                        end = 9.dp,
                        top = 6.dp,
                        bottom = 5.dp,
                    ),
                ) {
                    if (!message.replyToText.isNullOrBlank() && !message.isDeletedForEveryone) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = sam.panelSecondary.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 5.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !message.replyToMessageId.isNullOrBlank()) {
                                    message.replyToMessageId?.let(onReplyQuoteClick)
                                },
                        ) {
                            Row(modifier = Modifier.padding(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(28.dp)
                                        .background(SamAccent, RoundedCornerShape(2.dp)),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = message.replyToSender ?: "Reply",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SamAccent,
                                    )
                                    Text(
                                        text = message.replyToText,
                                        fontSize = 12.sp,
                                        color = sam.textMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                if (message.isDeletedForEveryone) {
                    Text(
                        text = "🚫 This message was deleted",
                        color = sam.textMuted,
                        fontSize = 14.sp,
                        fontStyle = FontStyle.Italic,
                    )
                } else {
                    when (message.type) {
                        MessageType.VOICE -> {
                            VoiceMessageBubbleContent(
                                message = message,
                                playbackState = voicePlaybackState,
                                onTogglePlay = {
                                    val uri = message.mediaUri
                                    if (!uri.isNullOrBlank()) {
                                        onToggleVoicePlayback(message.id, uri)
                                    } else {
                                        onShowToast("Audio file unavailable")
                                    }
                                },
                            )
                        }
                        MessageType.DOCUMENT -> {
                            DocumentMessageBubbleContent(
                                message = message,
                                onOpenFailed = { onShowToast("No app found to open this document") },
                            )
                        }
                        MessageType.POLL -> {
                            PollMessageBubbleContent(
                                message = message,
                                onVoteOption = { optId -> onVotePollOption(message.id, optId) },
                            )
                        }
                        MessageType.CONTACT -> {
                            ContactMessageBubbleContent(
                                message = message,
                                onMessageContact = onOpenSharedContactChat,
                            )
                        }
                        MessageType.LOCATION -> {
                            LocationMessageBubbleContent(message = message)
                        }
                        else -> {
                            if (message.type == MessageType.IMAGE && !message.imageUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = message.imageUri,
                                    contentDescription = "Photo message",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 260.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onImageClick(message.imageUri) },
                                )
                                if (message.text.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }

                            if (message.text.isNotBlank()) {
                                if (isAiChat && !isOutgoing) {
                                    MarkdownFormattedText(
                                        text = message.text,
                                        color = sam.textPrimary,
                                    )
                                } else {
                                    Text(
                                        text = message.text,
                                        color = sam.textPrimary,
                                        fontSize = 15.sp,
                                        lineHeight = 21.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (message.isStarred && !message.isDeletedForEveryone) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Starred",
                            tint = sam.textMuted,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    if (message.isEdited && !message.isDeletedForEveryone) {
                        Text(
                            text = "edited",
                            color = sam.textMuted,
                            fontSize = 10.sp,
                            fontStyle = FontStyle.Italic,
                        )
                    }
                    if (!isOutgoing && isAiChat && !message.senderLabel.isNullOrBlank()) {
                        Text(
                            text = message.senderLabel,
                            color = sam.textMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp),
                        )
                    }
                    Text(
                        text = formatMessageTime(message.timestamp),
                        color = sam.textMuted,
                        fontSize = 11.sp,
                    )
                    if (isOutgoing && !message.isDeletedForEveryone) {
                        MessageStatusTicks(status = message.status)
                    }
                }
            }
        }

        if (!message.reactionEmoji.isNullOrBlank() && !message.isDeletedForEveryone) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = sam.panel,
                shadowElevation = 2.dp,
                modifier = Modifier.padding(top = 1.dp, end = 6.dp, start = 6.dp),
            ) {
                Text(
                    text = message.reactionEmoji,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
    }
}

@Composable
private fun AiStreamingBubble(partialText: String?) {
    val sam = LocalSamColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 2.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
            color = sam.bubbleIn,
            shadowElevation = 1.dp,
            modifier = Modifier
                .widthIn(min = 120.dp, max = 310.dp)
                .padding(vertical = 2.dp),
        ) {
            if (partialText.isNullOrBlank()) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = SamAccent,
                    )
                    Text(
                        text = "S.A.M Assistant ভাবছে…",
                        color = sam.textMuted,
                        fontSize = 14.sp,
                    )
                }
            } else {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    MarkdownFormattedText(
                        text = partialText,
                        color = sam.textPrimary,
                    )
                }
            }
        }
    }
}
