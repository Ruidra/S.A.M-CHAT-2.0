package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChatEntity
import com.example.data.local.ChatType
import com.example.data.local.ContactEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MessagePayloadHelper
import com.example.data.media.VoicePlaybackState
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppAttachmentSheet(
    onDismiss: () -> Unit,
    onPickGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickDocument: () -> Unit,
    onCreatePoll: () -> Unit,
    onShareContact: () -> Unit,
    onShareLocation: () -> Unit,
) {
    val sam = LocalSamColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sam.panel,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AttachmentTile(
                    icon = Icons.Filled.PhotoLibrary,
                    label = "Gallery",
                    bgColor = Color(0xFF8E24AA),
                    tag = "attach_gallery",
                    onClick = { onDismiss(); onPickGallery() },
                )
                AttachmentTile(
                    icon = Icons.Filled.PhotoCamera,
                    label = "Camera",
                    bgColor = Color(0xFFD81B60),
                    tag = "attach_camera",
                    onClick = { onDismiss(); onTakePhoto() },
                )
                AttachmentTile(
                    icon = Icons.Filled.Description,
                    label = "Document",
                    bgColor = Color(0xFF5E35B1),
                    tag = "attach_document",
                    onClick = { onDismiss(); onPickDocument() },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AttachmentTile(
                    icon = Icons.Filled.Poll,
                    label = "Poll",
                    bgColor = Color(0xFF00897B),
                    tag = "attach_poll",
                    onClick = { onDismiss(); onCreatePoll() },
                )
                AttachmentTile(
                    icon = Icons.Filled.Person,
                    label = "Contact",
                    bgColor = Color(0xFF1E88E5),
                    tag = "attach_contact",
                    onClick = { onDismiss(); onShareContact() },
                )
                AttachmentTile(
                    icon = Icons.Filled.LocationOn,
                    label = "Location",
                    bgColor = Color(0xFF43A047),
                    tag = "attach_location",
                    onClick = { onDismiss(); onShareLocation() },
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AttachmentTile(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    tag: String,
    onClick: () -> Unit,
) {
    val sam = LocalSamColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Text(text = label, fontSize = 12.sp, color = sam.textPrimary)
    }
}

@Composable
fun PollComposerDialog(
    onDismiss: () -> Unit,
    onSendPoll: (question: String, options: List<String>) -> Unit,
) {
    var question by rememberSaveable { mutableStateOf("") }
    var opt1 by rememberSaveable { mutableStateOf("") }
    var opt2 by rememberSaveable { mutableStateOf("") }
    var opt3 by rememberSaveable { mutableStateOf("") }
    var opt4 by rememberSaveable { mutableStateOf("") }

    val validOptions = listOf(opt1, opt2, opt3, opt4).map { it.trim() }.filter { it.isNotEmpty() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Poll") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 140) question = it },
                    label = { Text("Ask a question") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_question_input"),
                )
                OutlinedTextField(
                    value = opt1,
                    onValueChange = { if (it.length <= 60) opt1 = it },
                    label = { Text("Option 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("poll_opt_1"),
                )
                OutlinedTextField(
                    value = opt2,
                    onValueChange = { if (it.length <= 60) opt2 = it },
                    label = { Text("Option 2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("poll_opt_2"),
                )
                OutlinedTextField(
                    value = opt3,
                    onValueChange = { if (it.length <= 60) opt3 = it },
                    label = { Text("Option 3 (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = opt4,
                    onValueChange = { if (it.length <= 60) opt4 = it },
                    label = { Text("Option 4 (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendPoll(question, validOptions) },
                enabled = question.trim().isNotEmpty() && validOptions.size >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                modifier = Modifier.testTag("send_poll_button"),
            ) {
                Text("Send Poll")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun ContactShareDialog(
    contacts: List<ContactEntity>,
    onDismiss: () -> Unit,
    onSendContact: (name: String, phone: String) -> Unit,
) {
    val sam = LocalSamColors.current
    var customName by rememberSaveable { mutableStateOf("") }
    var customPhone by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Contact") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (contacts.isNotEmpty()) {
                    Text("Saved contacts", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = sam.textMuted)
                    contacts.take(8).forEach { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSendContact(c.displayName, c.phoneE164) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SamAvatar(name = c.displayName, size = 34.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(c.displayName, fontSize = 14.sp, color = sam.textPrimary)
                                Text(c.phoneE164, fontSize = 12.sp, color = sam.textMuted)
                            }
                        }
                    }
                    HorizontalDivider(color = sam.divider)
                }
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Contact name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = customPhone,
                    onValueChange = { customPhone = it },
                    label = { Text("Phone number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendContact(customName, customPhone) },
                enabled = customName.trim().isNotEmpty() && customPhone.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
            ) {
                Text("Send Contact")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun LocationShareDialog(
    onDismiss: () -> Unit,
    onSendLocation: (title: String, lat: Double, lng: Double) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("Dhaka, Bangladesh") }
    var latText by rememberSaveable { mutableStateOf("23.8103") }
    var lngText by rememberSaveable { mutableStateOf("90.4125") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Location Pin") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Place / Landmark") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Latitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Longitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull() ?: 23.8103
                    val lng = lngText.toDoubleOrNull() ?: 90.4125
                    onSendLocation(title.ifBlank { "Shared Location" }, lat, lng)
                },
                colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
            ) {
                Text("Share Pin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInfoBottomSheet(
    chat: ChatEntity,
    onDismiss: () -> Unit,
    onVoiceCall: () -> Unit,
    onVideoCall: () -> Unit,
    onToggleMute: () -> Unit,
    onSetDisappearingTimer: (Int) -> Unit,
    onOpenStarred: () -> Unit,
) {
    val sam = LocalSamColors.current
    var showTimerPicker by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sam.panel,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SamAvatar(name = chat.name, chatType = chat.type, size = 72.dp)
            Text(text = chat.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = sam.textPrimary)
            if (!chat.peerPhoneE164.isNullOrBlank()) {
                Text(text = chat.peerPhoneE164, fontSize = 14.sp, color = SamAccent)
            } else if (chat.type == ChatType.GROUP) {
                Text(text = "Group • ${chat.membersCount} participants", fontSize = 13.sp, color = sam.textMuted)
            } else if (chat.type == ChatType.BROADCAST) {
                Text(text = "Broadcast list • ${chat.membersCount} recipients", fontSize = 13.sp, color = sam.textMuted)
            }

            if (chat.type == ChatType.DM || chat.type == ChatType.GROUP) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    OutlinedButton(
                        onClick = { onDismiss(); onVoiceCall() },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = SamAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Audio")
                    }
                    OutlinedButton(
                        onClick = { onDismiss(); onVideoCall() },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = SamAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Video")
                    }
                }
            }

            HorizontalDivider(color = sam.divider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, tint = SamAccent)
                    Text("Mute notifications", color = sam.textPrimary, fontSize = 15.sp)
                }
                Switch(checked = chat.isMuted, onCheckedChange = { onToggleMute() })
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showTimerPicker = true }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = SamAccent)
                    Column {
                        Text("Disappearing messages", color = sam.textPrimary, fontSize = 15.sp)
                        val timerLabel = when (chat.disappearingDurationHours) {
                            24 -> "24 hours"
                            168 -> "7 days"
                            2160 -> "90 days"
                            else -> "Off"
                        }
                        Text(timerLabel, color = sam.textMuted, fontSize = 12.sp)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        onDismiss()
                        onOpenStarred()
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = SamAccent)
                Text("Starred messages", color = sam.textPrimary, fontSize = 15.sp)
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showTimerPicker) {
        val options = listOf(0 to "Off", 24 to "24 hours", 168 to "7 days", 2160 to "90 days")
        var selectedHours by rememberSaveable(chat.disappearingDurationHours) {
            mutableIntStateOf(chat.disappearingDurationHours)
        }
        AlertDialog(
            onDismissRequest = { showTimerPicker = false },
            title = { Text("Disappearing messages") },
            text = {
                Column {
                    options.forEach { (hours, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedHours = hours }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selectedHours == hours, onClick = { selectedHours = hours })
                            Text(label, color = sam.textPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTimerPicker = false
                        onSetDisappearingTimer(selectedHours)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimerPicker = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun StarredMessagesDialog(
    starredMessages: List<MessageEntity>,
    onDismiss: () -> Unit,
    onOpenChat: (String) -> Unit,
) {
    val sam = LocalSamColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Starred Messages (${starredMessages.size})") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (starredMessages.isEmpty()) {
                    Text(
                        text = "Tap and hold any message in a chat and choose Star to save important messages here.",
                        fontSize = 13.sp,
                        color = sam.textMuted,
                    )
                } else {
                    starredMessages.forEach { msg ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = sam.panelSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onDismiss()
                                    onOpenChat(msg.chatId)
                                },
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = msg.text.ifBlank { "[Media message]" },
                                    fontSize = 14.sp,
                                    color = sam.textPrimary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatMessageTime(msg.timestamp),
                                    fontSize = 11.sp,
                                    color = sam.textMuted,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun VoiceMessageBubbleContent(
    message: MessageEntity,
    playbackState: VoicePlaybackState,
    onTogglePlay: () -> Unit,
) {
    val sam = LocalSamColors.current
    val isThisPlaying = playbackState.playingMessageId == message.id && playbackState.isPlaying
    val progress = if (playbackState.playingMessageId == message.id) playbackState.progress.coerceIn(0f, 1f) else 0f
    val shownSec = if (playbackState.playingMessageId == message.id && playbackState.isPlaying) {
        playbackState.positionSec
    } else {
        message.mediaDurationSec
    }
    val formattedDur = "${shownSec / 60}:${(shownSec % 60).toString().padStart(2, '0')}"
    val waveformHeights = listOf(8, 14, 10, 18, 22, 12, 16, 20, 10, 15, 22, 17, 11, 19, 13, 21, 16, 9, 14, 18, 12, 15, 10, 8)
    val activeBars = (progress * waveformHeights.size).toInt()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier.testTag("voice_play_${message.id}"),
        ) {
            Icon(
                imageVector = if (isThisPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isThisPlaying) "Pause voice note" else "Play voice note",
                tint = SamAccent,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            ) {
                waveformHeights.forEachIndexed { idx, barDp ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(barDp.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (idx < activeBars) SamAccent else sam.divider),
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(text = "🎤 $formattedDur", fontSize = 11.sp, color = sam.textMuted)
        }
    }
}

@Composable
fun DocumentMessageBubbleContent(
    message: MessageEntity,
    onOpenFailed: () -> Unit,
) {
    val sam = LocalSamColors.current
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = sam.panelSecondary.copy(alpha = 0.7f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                val uriStr = message.mediaUri
                if (!uriStr.isNullOrBlank()) {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(uriStr), message.mediaMimeType ?: "*/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(intent) }.onFailure { onOpenFailed() }
                } else {
                    onOpenFailed()
                }
            },
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Filled.Description, contentDescription = null, tint = SamAccent)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.mediaName ?: "Document",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = sam.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(text = "Tap to open", fontSize = 11.sp, color = sam.textMuted)
            }
        }
    }
}

@Composable
fun PollMessageBubbleContent(
    message: MessageEntity,
    onVoteOption: (optionId: String) -> Unit,
) {
    val sam = LocalSamColors.current
    val poll = MessagePayloadHelper.decodePoll(message.text)
    if (poll == null) {
        Text(text = message.text, color = sam.textPrimary, fontSize = 14.sp)
        return
    }
    val totalVotes = poll.options.sumOf { it.votes }.coerceAtLeast(1)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Poll, contentDescription = null, tint = SamAccent, modifier = Modifier.size(16.dp))
            Text(
                text = poll.question,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = sam.textPrimary,
            )
        }
        poll.options.forEach { opt ->
            val fraction = opt.votes.toFloat() / totalVotes.toFloat()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        width = 1.dp,
                        color = if (opt.votedByMe) SamAccent else sam.divider,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .clickable { onVoteOption(opt.id) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("poll_opt_${message.id}_${opt.id}"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (opt.votedByMe) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Voted",
                                tint = SamAccent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(text = opt.label, fontSize = 14.sp, color = sam.textPrimary)
                    }
                    Text(text = "${opt.votes}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SamAccent)
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    color = SamAccent,
                    trackColor = sam.divider.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                )
            }
        }
    }
}

@Composable
fun ContactMessageBubbleContent(
    message: MessageEntity,
    onMessageContact: (name: String, phone: String) -> Unit,
) {
    val sam = LocalSamColors.current
    val contact = MessagePayloadHelper.decodeContact(message.text)
    if (contact == null) {
        Text(text = message.text, color = sam.textPrimary)
        return
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = sam.panelSecondary.copy(alpha = 0.7f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onMessageContact(contact.name, contact.phoneE164) },
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SamAvatar(name = contact.name, size = 38.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(contact.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = sam.textPrimary)
                Text(contact.phoneE164, fontSize = 12.sp, color = SamAccent)
            }
        }
    }
}

@Composable
fun LocationMessageBubbleContent(
    message: MessageEntity,
) {
    val sam = LocalSamColors.current
    val context = LocalContext.current
    val loc = MessagePayloadHelper.decodeLocation(message.text)
    if (loc == null) {
        Text(text = message.text, color = sam.textPrimary)
        return
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = sam.panelSecondary.copy(alpha = 0.7f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                val geoUri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(${Uri.encode(loc.title)})")
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geoUri)) }
            },
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Color(0xFF43A047), modifier = Modifier.size(28.dp))
            Column {
                Text(loc.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = sam.textPrimary)
                Text("${loc.latitude}, ${loc.longitude} • Tap for Maps", fontSize = 11.sp, color = sam.textMuted)
            }
        }
    }
}
