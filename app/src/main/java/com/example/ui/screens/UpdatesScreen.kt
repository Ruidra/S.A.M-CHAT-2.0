package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.ChannelEntity
import com.example.data.local.StatusEntity
import com.example.data.local.UserProfile
import com.example.ui.components.SamAvatar
import com.example.ui.components.formatChatListTime
import com.example.ui.components.formatMessageTime
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent
import com.example.ui.theme.SamAccentDark
import kotlinx.coroutines.delay

private val STATUS_BG_COLORS = listOf(
    0xFF008069L,
    0xFF1F6FEBL,
    0xFF8E24AAL,
    0xFFC96A2BL,
    0xFF2E7D32L,
    0xFFB24B63L,
)

@Composable
fun UpdatesScreen(
    profile: UserProfile,
    statuses: List<StatusEntity>,
    channels: List<ChannelEntity>,
    onPostTextStatus: (text: String, bgColorHex: Long) -> Unit,
    onPostImageStatus: (uri: Uri, caption: String) -> Unit,
    onMarkStatusViewed: (String) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onToggleFollowChannel: (ChannelEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    var showTextComposer by rememberSaveable { mutableStateOf(false) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var viewerStatuses by remember { mutableStateOf<List<StatusEntity>?>(null) }
    var selectedChannel by remember { mutableStateOf<ChannelEntity?>(null) }

    val myStatuses = remember(statuses) { statuses.filter { it.isMine } }
    val recentUpdates = remember(statuses) { statuses.filter { !it.isMine && !it.isViewed } }
    val viewedUpdates = remember(statuses) { statuses.filter { !it.isMine && it.isViewed } }

    val statusPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            pendingPhotoUri = uri
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = sam.panel,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SmallFloatingActionButton(
                    onClick = { showTextComposer = true },
                    containerColor = sam.panelSecondary,
                    contentColor = sam.textPrimary,
                    modifier = Modifier.testTag("fab_text_status"),
                ) {
                    Icon(imageVector = Icons.Filled.Edit, contentDescription = "Add text status")
                }
                FloatingActionButton(
                    onClick = {
                        statusPhotoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    containerColor = SamAccent,
                    contentColor = sam.fabIcon,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("fab_photo_status"),
                ) {
                    Icon(imageVector = Icons.Filled.AddAPhoto, contentDescription = "Add photo status")
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // WhatsApp Updates Header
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
                            text = "Updates",
                            color = sam.topBarContent,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "24-hour Status & Channels",
                            color = sam.topBarSubContent,
                            fontSize = 12.sp,
                        )
                    }
                    IconButton(
                        onClick = { showTextComposer = true },
                        modifier = Modifier.testTag("updates_add_text_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Create status",
                            tint = sam.topBarContent,
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("updates_list"),
                contentPadding = PaddingValues(bottom = 110.dp),
            ) {
                item {
                    Text(
                        text = "Status",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = sam.textPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }

                // My Status Row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (myStatuses.isNotEmpty()) {
                                    viewerStatuses = myStatuses
                                } else {
                                    showTextComposer = true
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("my_status_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (myStatuses.isNotEmpty()) {
                                            Modifier.border(2.5.dp, SamAccent, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(3.dp),
                            ) {
                                SamAvatar(
                                    name = profile.name.ifBlank { "You" },
                                    size = 50.dp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(SamAccent)
                                    .border(1.5.dp, sam.panel, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "My status",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = sam.textPrimary,
                            )
                            Text(
                                text = if (myStatuses.isEmpty()) {
                                    "Tap to add status update (24h)"
                                } else {
                                    "${myStatuses.size} update(s) • ${formatMessageTime(myStatuses.first().createdAt)}"
                                },
                                fontSize = 13.sp,
                                color = sam.textMuted,
                            )
                        }
                        if (myStatuses.isNotEmpty()) {
                            IconButton(
                                onClick = { showTextComposer = true },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Add another status",
                                    tint = SamAccent,
                                )
                            }
                        }
                    }
                }

                if (recentUpdates.isNotEmpty()) {
                    item {
                        Text(
                            text = "Recent updates",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = sam.textMuted,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(recentUpdates, key = { it.id }) { status ->
                        StatusRowItem(
                            status = status,
                            onClick = {
                                onMarkStatusViewed(status.id)
                                viewerStatuses = listOf(status)
                            },
                        )
                    }
                }

                if (viewedUpdates.isNotEmpty()) {
                    item {
                        Text(
                            text = "Viewed updates",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = sam.textMuted,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(viewedUpdates, key = { it.id }) { status ->
                        StatusRowItem(
                            status = status,
                            onClick = { viewerStatuses = listOf(status) },
                        )
                    }
                }

                item {
                    HorizontalDivider(
                        color = sam.divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Channels",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = sam.textPrimary,
                        )
                        Text(
                            text = "Free public broadcasts",
                            fontSize = 12.sp,
                            color = sam.textMuted,
                        )
                    }
                }

                items(channels, key = { it.id }) { channel ->
                    ChannelRowItem(
                        channel = channel,
                        onOpen = { selectedChannel = channel },
                        onToggleFollow = { onToggleFollowChannel(channel) },
                    )
                }
            }
        }
    }

    // Text Status Composer Dialog
    if (showTextComposer) {
        var statusText by rememberSaveable { mutableStateOf("") }
        var colorIdx by rememberSaveable { mutableIntStateOf(0) }
        val bgColor = Color(STATUS_BG_COLORS[colorIdx % STATUS_BG_COLORS.size])

        Dialog(
            onDismissRequest = { showTextComposer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .navigationBarsPadding()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { showTextComposer = false }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                    IconButton(
                        onClick = { colorIdx = (colorIdx + 1) % STATUS_BG_COLORS.size },
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = "Change color", tint = Color.White)
                    }
                }

                OutlinedTextField(
                    value = statusText,
                    onValueChange = { if (it.length <= 280) statusText = it },
                    placeholder = {
                        Text(
                            "Type a status…",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 22.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Color.White,
                        fontSize = 22.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Medium,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .testTag("text_status_input"),
                )

                Button(
                    onClick = {
                        if (statusText.trim().isNotEmpty()) {
                            onPostTextStatus(statusText, STATUS_BG_COLORS[colorIdx % STATUS_BG_COLORS.size])
                            showTextComposer = false
                        }
                    },
                    enabled = statusText.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccentDark, contentColor = Color.White),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .height(48.dp)
                        .testTag("post_status_button"),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Post Status")
                }
            }
        }
    }

    // Photo Status Caption Dialog
    if (pendingPhotoUri != null) {
        var caption by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingPhotoUri = null },
            title = { Text("Post Photo Status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = pendingPhotoUri,
                        contentDescription = "Status photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= 160) caption = it },
                        label = { Text("Caption (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = pendingPhotoUri
                        pendingPhotoUri = null
                        if (uri != null) onPostImageStatus(uri, caption)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Post (24h)")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPhotoUri = null }) { Text("Cancel") }
            },
        )
    }

    // Full-Screen Story / Status Viewer
    if (!viewerStatuses.isNullOrEmpty()) {
        val list = viewerStatuses!!
        var currentIndex by remember(list) { mutableIntStateOf(0) }
        val active = list.getOrNull(currentIndex)
        if (active != null) {
            LaunchedEffect(active.id) {
                if (!active.isViewed) onMarkStatusViewed(active.id)
                delay(5500L)
                if (currentIndex < list.lastIndex) {
                    currentIndex++
                } else {
                    viewerStatuses = null
                }
            }

            Dialog(
                onDismissRequest = { viewerStatuses = null },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(active.backgroundColorHex))
                        .clickable {
                            if (currentIndex < list.lastIndex) currentIndex++ else viewerStatuses = null
                        },
                ) {
                    if (active.type == "image" && !active.imageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = active.imageUri,
                            contentDescription = "Status image",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = active.text,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                lineHeight = 32.sp,
                            )
                        }
                    }

                    // Top Progress + Author Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            list.forEachIndexed { idx, _ ->
                                LinearProgressIndicator(
                                    progress = { if (idx <= currentIndex) 1f else 0.25f },
                                    color = Color.White,
                                    trackColor = Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(3.dp),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SamAvatar(name = active.authorName, size = 38.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (active.isMine) "My status" else active.authorName,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                )
                                Text(
                                    text = formatChatListTime(active.createdAt),
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 12.sp,
                                )
                            }
                            if (active.isMine) {
                                IconButton(
                                    onClick = {
                                        onDeleteStatus(active.id)
                                        viewerStatuses = null
                                    },
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete status", tint = Color.White)
                                }
                            }
                            IconButton(onClick = { viewerStatuses = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close status", tint = Color.White)
                            }
                        }
                    }

                    // Bottom Caption / View Count
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (active.type == "image" && active.text.isNotBlank()) {
                            Text(
                                text = active.text,
                                color = Color.White,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        if (active.isMine) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("${active.viewCount} views • Expires in 24h", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    // Channel Feed Preview Dialog
    if (selectedChannel != null) {
        val ch = selectedChannel!!
        AlertDialog(
            onDismissRequest = { selectedChannel = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(ch.name, fontWeight = FontWeight.Bold)
                    if (ch.isVerified) {
                        Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = SamAccent, modifier = Modifier.size(18.dp))
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(ch.description, fontSize = 13.sp, color = sam.textMuted)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = sam.panelSecondary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Latest update • ${formatChatListTime(ch.latestPostAt)}", fontSize = 11.sp, color = SamAccent)
                            Text(ch.latestPostText, fontSize = 14.sp, color = sam.textPrimary)
                        }
                    }
                    Text("${ch.followerCount} followers", fontSize = 12.sp, color = sam.textMuted)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleFollowChannel(ch)
                        selectedChannel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text(if (ch.isFollowing) "Unfollow" else "Follow")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedChannel = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun StatusRowItem(
    status: StatusEntity,
    onClick: () -> Unit,
) {
    val sam = LocalSamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .border(
                    width = 2.5.dp,
                    color = if (status.isViewed) sam.textMuted.copy(alpha = 0.45f) else SamAccent,
                    shape = CircleShape,
                )
                .padding(3.dp),
        ) {
            SamAvatar(name = status.authorName, size = 50.dp)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = status.authorName,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = sam.textPrimary,
            )
            Text(
                text = formatChatListTime(status.createdAt),
                fontSize = 13.sp,
                color = sam.textMuted,
            )
        }
    }
}

@Composable
private fun ChannelRowItem(
    channel: ChannelEntity,
    onOpen: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    val sam = LocalSamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("channel_row_${channel.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(sam.chipActiveBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Campaign,
                contentDescription = null,
                tint = sam.chipActiveText,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = channel.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = sam.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (channel.isVerified) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "Verified channel",
                        tint = SamAccent,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Text(
                text = channel.latestPostText.ifBlank { channel.description },
                fontSize = 13.sp,
                color = sam.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(
            onClick = onToggleFollow,
            border = BorderStroke(1.dp, if (channel.isFollowing) sam.divider else SamAccent),
            modifier = Modifier
                .height(48.dp)
                .testTag("channel_follow_${channel.id}"),
        ) {
            Text(
                text = if (channel.isFollowing) "Following" else "Follow",
                fontSize = 12.sp,
                color = if (channel.isFollowing) sam.textMuted else SamAccent,
            )
        }
    }
}
