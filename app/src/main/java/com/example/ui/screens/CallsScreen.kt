package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.local.ChatEntity
import com.example.data.local.ChatType
import com.example.data.local.ContactEntity
import com.example.ui.components.SamAvatar
import com.example.ui.components.formatChatListTime
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent
import java.util.UUID

@Composable
fun CallsScreen(
    callLogs: List<CallLogEntity>,
    contacts: List<ContactEntity>,
    chats: List<ChatEntity>,
    onStartCall: (peerName: String, peerPhone: String?, chatId: String?, isVideo: Boolean) -> Unit,
    onDeleteCallLog: (String) -> Unit,
    onClearCallLogs: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    val context = LocalContext.current
    var showNewCallPicker by rememberSaveable { mutableStateOf(false) }
    var activeCallLink by remember { mutableStateOf<String?>(null) }

    fun generateCallLink(): String {
        val roomId = "sam-chat-${UUID.randomUUID().toString().take(10)}"
        return "https://meet.jit.si/$roomId"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = sam.panel,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewCallPicker = true },
                containerColor = SamAccent,
                contentColor = sam.fabIcon,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("fab_new_call"),
            ) {
                Icon(imageVector = Icons.Filled.AddIcCall, contentDescription = "Start new call")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Surface(
                color = sam.topBarContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Calls",
                            color = sam.topBarContent,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Free P2P Voice & Video • STUN/Jitsi",
                            color = sam.topBarSubContent,
                            fontSize = 12.sp,
                        )
                    }
                    if (callLogs.isNotEmpty()) {
                        IconButton(onClick = onClearCallLogs) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear call history",
                                tint = sam.topBarContent,
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("calls_list"),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                // Create call link row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeCallLink = generateCallLink() }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("create_call_link_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(SamAccent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = Color.White,
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Create call link",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = sam.textPrimary,
                            )
                            Text(
                                text = "Share a free encrypted room link for voice or video",
                                fontSize = 13.sp,
                                color = sam.textMuted,
                            )
                        }
                    }
                    HorizontalDivider(color = sam.divider)
                }

                item {
                    Text(
                        text = "Recent",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = sam.textMuted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }

                if (callLogs.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Call,
                                    contentDescription = null,
                                    tint = SamAccent,
                                    modifier = Modifier.size(40.dp),
                                )
                                Text(
                                    text = "No recent calls yet",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = sam.textPrimary,
                                )
                                Text(
                                    text = "Tap the call button below or call directly from any chat.",
                                    fontSize = 13.sp,
                                    color = sam.textMuted,
                                )
                            }
                        }
                    }
                } else {
                    items(callLogs, key = { it.id }) { log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onStartCall(log.peerName, log.peerPhone, log.chatId, log.isVideo)
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("call_log_${log.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SamAvatar(name = log.peerName, size = 48.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = log.peerName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (log.direction == CallDirection.MISSED) sam.danger else sam.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val dirIcon = when (log.direction) {
                                        CallDirection.MISSED -> Icons.Filled.CallMissed
                                        CallDirection.INCOMING -> Icons.AutoMirrored.Filled.CallReceived
                                        else -> Icons.AutoMirrored.Filled.CallMade
                                    }
                                    val dirTint = if (log.direction == CallDirection.MISSED) sam.danger else SamAccent
                                    Icon(
                                        imageVector = dirIcon,
                                        contentDescription = null,
                                        tint = dirTint,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    val dur = if (log.durationSec > 0) {
                                        " • ${log.durationSec / 60}:${(log.durationSec % 60).toString().padStart(2, '0')}"
                                    } else {
                                        ""
                                    }
                                    Text(
                                        text = "${formatChatListTime(log.timestamp)}$dur",
                                        fontSize = 13.sp,
                                        color = sam.textMuted,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onStartCall(log.peerName, log.peerPhone, log.chatId, log.isVideo) },
                            ) {
                                Icon(
                                    imageVector = if (log.isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                    contentDescription = "Call back",
                                    tint = SamAccent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (activeCallLink != null) {
        val link = activeCallLink!!
        AlertDialog(
            onDismissRequest = { activeCallLink = null },
            title = { Text("Free Call Link Ready") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Share this encrypted Jitsi/WebRTC room link with anyone to join a free voice or video call:",
                        fontSize = 13.sp,
                        color = sam.textMuted,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = sam.panelSecondary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = link,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = SamAccent,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Join my S.A.M-CHAT call: $link")
                        }
                        context.startActivity(Intent.createChooser(share, "Share call link"))
                    },
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Call Link", link))
                            onShowToast("Call link copied")
                            activeCallLink = null
                        },
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy")
                    }
                    TextButton(onClick = { activeCallLink = null }) { Text("Close") }
                }
            },
        )
    }

    if (showNewCallPicker) {
        val dmTargets = chats.filter { it.type == ChatType.DM || it.type == ChatType.GROUP }
        AlertDialog(
            onDismissRequest = { showNewCallPicker = false },
            title = { Text("Start Voice or Video Call") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (contacts.isEmpty() && dmTargets.isEmpty()) {
                        Text(
                            text = "No contacts yet. Add a contact from New Chat or test a call with S.A.M Echo Test below.",
                            fontSize = 13.sp,
                            color = sam.textMuted,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SamAvatar(name = "S.A.M Test", size = 38.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("S.A.M Call Test", modifier = Modifier.weight(1f), color = sam.textPrimary)
                            IconButton(
                                onClick = {
                                    showNewCallPicker = false
                                    onStartCall("S.A.M Call Test", null, null, false)
                                },
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = SamAccent)
                            }
                            IconButton(
                                onClick = {
                                    showNewCallPicker = false
                                    onStartCall("S.A.M Call Test", null, null, true)
                                },
                            ) {
                                Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = SamAccent)
                            }
                        }
                    } else {
                        contacts.forEach { contact ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SamAvatar(name = contact.displayName, size = 38.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.displayName, color = sam.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(contact.phoneE164, color = sam.textMuted, fontSize = 11.sp)
                                }
                                IconButton(
                                    onClick = {
                                        showNewCallPicker = false
                                        onStartCall(contact.displayName, contact.phoneE164, null, false)
                                    },
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = SamAccent)
                                }
                                IconButton(
                                    onClick = {
                                        showNewCallPicker = false
                                        onStartCall(contact.displayName, contact.phoneE164, null, true)
                                    },
                                ) {
                                    Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = SamAccent)
                                }
                            }
                        }
                        dmTargets.forEach { chat ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SamAvatar(name = chat.name, chatType = chat.type, size = 38.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(chat.name, modifier = Modifier.weight(1f), color = sam.textPrimary, fontSize = 14.sp)
                                IconButton(
                                    onClick = {
                                        showNewCallPicker = false
                                        onStartCall(chat.name, chat.peerPhoneE164, chat.id, false)
                                    },
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = SamAccent)
                                }
                                IconButton(
                                    onClick = {
                                        showNewCallPicker = false
                                        onStartCall(chat.name, chat.peerPhoneE164, chat.id, true)
                                    },
                                ) {
                                    Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = SamAccent)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showNewCallPicker = false }) { Text("Cancel") }
            },
        )
    }
}
