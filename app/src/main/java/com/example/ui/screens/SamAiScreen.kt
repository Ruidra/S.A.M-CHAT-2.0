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
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.ai.AiProviderId
import com.example.data.local.AiConfig
import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import com.example.ui.SamAiStreamUiState
import com.example.ui.components.MarkdownFormattedText
import com.example.ui.components.formatMessageTime
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent
import com.example.ui.theme.SamAccentDark
import java.util.Locale

private val SUGGESTED_PROMPTS = listOf(
    "বাংলায় একটি ভদ্র ইমেইল লিখে দাও",
    "Summarize productivity tips in 5 bullets",
    "Explain Kotlin Coroutines Flow simply",
    "Help me plan my daily study schedule",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamAiScreen(
    conversations: List<AiConversationEntity>,
    activeConversation: AiConversationEntity?,
    messages: List<AiMessageEntity>,
    aiConfig: AiConfig,
    currentProviderId: AiProviderId?,
    lastUsedProviderId: AiProviderId?,
    streamState: SamAiStreamUiState,
    onSelectConversation: (String) -> Unit,
    onNewConversation: () -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onSendPrompt: (String, Uri?) -> Unit,
    onRegenerateLast: () -> Unit,
    onRetryError: () -> Unit,
    onDismissError: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    val context = LocalContext.current
    var inputText by rememberSaveable(activeConversation?.id) { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<AiConversationEntity?>(null) }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
                ttsReady = true
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    fun speakText(text: String) {
        if (!ttsReady) return
        val clean = text.replace(Regex("```[\\s\\S]*?```"), "code block").replace("**", "")
        tts.speak(clean.take(1000), TextToSpeech.QUEUE_FLUSH, null, "sam_ai_tts")
    }

    val lastAssistantMsg = remember(messages) { messages.lastOrNull { it.role == "assistant" } }
    var lastSpokenId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(lastAssistantMsg?.id, aiConfig.voiceResponseEnabled) {
        if (aiConfig.voiceResponseEnabled && lastAssistantMsg != null && lastAssistantMsg.id != lastSpokenId) {
            lastSpokenId = lastAssistantMsg.id
            speakText(lastAssistantMsg.text)
        }
    }

    val listState = rememberLazyListState()
    val convId = activeConversation?.id
    val isBusy = (streamState as? SamAiStreamUiState.Loading)?.conversationId == convId ||
        (streamState as? SamAiStreamUiState.Streaming)?.conversationId == convId
    val streamingText = (streamState as? SamAiStreamUiState.Streaming)
        ?.takeIf { it.conversationId == convId }?.partialText
    val aiError = (streamState as? SamAiStreamUiState.Error)
        ?.takeIf { it.conversationId == convId }

    LaunchedEffect(messages.size, streamingText, isBusy) {
        val total = messages.size + if (isBusy) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val caption = inputText
            inputText = ""
            onSendPrompt(caption, uri)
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
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask S.A.M AI…")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            onShowToast("Voice input is unavailable on this device")
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchSpeechRecognizer() else onShowToast("Microphone permission required for voice input")
    }

    val primaryConfigured = aiConfig.priorityOrder.firstOrNull { aiConfig.isEnabled(it) } ?: AiProviderId.GEMINI
    val activeProvider = currentProviderId ?: lastUsedProviderId ?: primaryConfigured

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(sam.chatBackground)
            .imePadding(),
    ) {
        // Top Header
        Surface(
            color = sam.topBarContainer,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SamAccentDark),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "S.A.M AI",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeConversation?.title ?: "S.A.M AI",
                        color = sam.topBarContent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = if (isBusy) {
                        "Trying ${activeProvider.displayName}…"
                    } else {
                        "${activeProvider.displayName} • ${aiConfig.modelFor(activeProvider)}"
                    }
                    Text(
                        text = subtitle,
                        color = sam.topBarSubContent,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onNewConversation,
                    modifier = Modifier.testTag("sam_ai_new_chat_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "New AI chat",
                        tint = sam.topBarContent,
                    )
                }
                IconButton(
                    onClick = { showHistorySheet = true },
                    modifier = Modifier.testTag("sam_ai_history_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = "AI conversation history",
                        tint = sam.topBarContent,
                    )
                }
                IconButton(
                    onClick = onOpenAiSettings,
                    modifier = Modifier.testTag("sam_ai_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "AI provider settings",
                        tint = sam.topBarContent,
                    )
                }
            }
        }

        // Quick Prompt Suggestions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(sam.panel)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SUGGESTED_PROMPTS.forEach { suggestion ->
                AssistChip(
                    onClick = { onSendPrompt(suggestion, null) },
                    label = {
                        Text(
                            text = suggestion,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = sam.panelSecondary,
                        labelColor = sam.textPrimary,
                    ),
                )
            }
        }

        // Conversation Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("sam_ai_message_list"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                val isLastAssistant = !isUser && msg.id == lastAssistantMsg?.id
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = if (isUser) 14.dp else 4.dp,
                            topEnd = if (isUser) 4.dp else 14.dp,
                            bottomStart = 14.dp,
                            bottomEnd = 14.dp,
                        ),
                        color = if (isUser) sam.bubbleOut else sam.bubbleIn,
                        shadowElevation = 1.dp,
                        modifier = Modifier.widthIn(min = 90.dp, max = 330.dp),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            if (!msg.imageUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = msg.imageUri,
                                    contentDescription = "Attached photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 110.dp, max = 220.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            if (isUser) {
                                Text(
                                    text = msg.text,
                                    color = sam.textPrimary,
                                    fontSize = 15.sp,
                                    lineHeight = 21.sp,
                                )
                            } else {
                                MarkdownFormattedText(
                                    text = msg.text,
                                    color = sam.textPrimary,
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val metaText = buildString {
                                    append(formatMessageTime(msg.timestamp))
                                    if (!isUser && !msg.modelUsed.isNullOrBlank()) {
                                        append(" • ")
                                        append(msg.modelUsed)
                                    }
                                    if (!isUser && msg.latencyMs > 0L) {
                                        append(" (${msg.latencyMs}ms)")
                                    }
                                }
                                Text(
                                    text = metaText,
                                    color = sam.textMuted,
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!isUser) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { speakText(msg.text) }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Speak reply",
                                                tint = sam.textMuted,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cb.setPrimaryClip(ClipData.newPlainText("S.A.M AI", msg.text))
                                                onShowToast("Copied to clipboard")
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = "Copy reply",
                                                tint = sam.textMuted,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        if (isLastAssistant && !isBusy) {
                                            IconButton(
                                                onClick = onRegenerateLast,
                                                modifier = Modifier.testTag("sam_ai_regenerate_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Refresh,
                                                    contentDescription = "Regenerate reply",
                                                    tint = SamAccent,
                                                    modifier = Modifier.size(18.dp),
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

            if (isBusy) {
                item(key = "sam_ai_streaming") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = sam.bubbleIn,
                        shadowElevation = 1.dp,
                        modifier = Modifier.widthIn(min = 120.dp, max = 330.dp),
                    ) {
                        if (streamingText.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = SamAccent,
                                )
                                Text(
                                    text = "${activeProvider.displayName} ভাবছে…",
                                    color = sam.textMuted,
                                    fontSize = 14.sp,
                                )
                            }
                        } else {
                            MarkdownFormattedText(
                                text = streamingText,
                                color = sam.textPrimary,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = aiError != null) {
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
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRetryError) {
                            Text("Retry", color = sam.danger)
                        }
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss",
                                tint = sam.danger,
                            )
                        }
                    }
                }
            }
        }

        // Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(sam.chatBackground)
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
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("sam_ai_attach_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Attach image",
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
                                text = "Ask S.A.M AI anything…",
                                color = sam.textMuted,
                                fontSize = 15.sp,
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            textStyle = TextStyle(color = sam.textPrimary, fontSize = 15.sp),
                            cursorBrush = SolidColor(SamAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sam_ai_input"),
                        )
                    }
                }
            }

            val hasText = inputText.trim().isNotEmpty()
            Surface(
                onClick = {
                    if (hasText && !isBusy) {
                        val toSend = inputText
                        inputText = ""
                        onSendPrompt(toSend, null)
                    } else if (!hasText) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) launchSpeechRecognizer()
                        else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                shape = CircleShape,
                color = SamAccent,
                contentColor = Color.White,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(if (hasText) "sam_ai_send_button" else "sam_ai_mic_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hasText) Icons.AutoMirrored.Filled.Send else Icons.Filled.Mic,
                        contentDescription = if (hasText) "Send prompt" else "Voice prompt",
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = sam.panel,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "AI Conversations",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = sam.textPrimary,
                    )
                    Button(
                        onClick = {
                            showHistorySheet = false
                            onNewConversation()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                    ) {
                        Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Chat")
                    }
                }
                HorizontalDivider(color = sam.divider)
                conversations.forEach { conv ->
                    val selected = conv.id == activeConversation?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) sam.chipActiveBg else Color.Transparent)
                            .clickable {
                                showHistorySheet = false
                                onSelectConversation(conv.id)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conv.title,
                                color = sam.textPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = conv.modelId,
                                color = sam.textMuted,
                                fontSize = 11.sp,
                            )
                        }
                        IconButton(onClick = { renameTarget = conv }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Rename",
                                tint = sam.textMuted,
                            )
                        }
                        IconButton(onClick = { onDeleteConversation(conv.id) }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete",
                                tint = sam.danger,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (renameTarget != null) {
        val conv = renameTarget!!
        var draftTitle by rememberSaveable(conv.id) { mutableStateOf(conv.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename AI chat") },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { if (it.length <= 40) draftTitle = it },
                    singleLine = true,
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        renameTarget = null
                        onRenameConversation(conv.id, draftTitle)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}
