package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.data.local.ChatEntity
import com.example.data.local.CommunityEntity
import com.example.ui.components.SamAvatar
import com.example.ui.components.formatChatListTime
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent

@Composable
fun CommunitiesScreen(
    communities: List<CommunityEntity>,
    allChats: List<ChatEntity>,
    onOpenChat: (String) -> Unit,
    onCreateCommunity: (name: String, description: String) -> Unit,
    onAddGroupToCommunity: (communityId: String, groupName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    val context = LocalContext.current
    var showNewCommunityDialog by rememberSaveable { mutableStateOf(false) }
    var addGroupTarget by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = sam.panel,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewCommunityDialog = true },
                containerColor = SamAccent,
                contentColor = sam.fabIcon,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("fab_new_community"),
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "New community")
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
                            text = "Communities",
                            color = sam.topBarContent,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Topic groups & announcements",
                            color = sam.topBarSubContent,
                            fontSize = 12.sp,
                        )
                    }
                    IconButton(
                        onClick = { showNewCommunityDialog = true },
                        modifier = Modifier.testTag("new_community_header_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "New community",
                            tint = sam.topBarContent,
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("communities_list"),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // "New community" WhatsApp Entry Row
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = sam.panelSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showNewCommunityDialog = true }
                            .testTag("new_community_row"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SamAccent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = Color.White,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "New community",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sam.textPrimary,
                                )
                                Text(
                                    text = "Bring neighborhood, study, or project groups together",
                                    fontSize = 12.sp,
                                    color = sam.textMuted,
                                )
                            }
                        }
                    }
                }

                items(communities, key = { it.id }) { community ->
                    val linkedChats = allChats.filter { it.communityId == community.id }
                    val announcementChat = linkedChats.firstOrNull { it.isAnnouncementChannel }
                    val topicGroups = linkedChats.filter { !it.isAnnouncementChannel }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = sam.panelSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("community_card_${community.id}"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(sam.chipActiveBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Groups,
                                        contentDescription = null,
                                        tint = sam.chipActiveText,
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = community.name,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = sam.textPrimary,
                                    )
                                    Text(
                                        text = "${community.memberCount} members • ${community.description}",
                                        fontSize = 12.sp,
                                        color = sam.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "Join my community \"${community.name}\" on S.A.M-CHAT!",
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share community"))
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = "Share invite",
                                        tint = SamAccent,
                                    )
                                }
                            }

                            HorizontalDivider(
                                color = sam.divider,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )

                            // Announcements row
                            val announceTargetId = announcementChat?.id ?: community.announcementChatId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenChat(announceTargetId) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SamAccent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Campaign,
                                        contentDescription = null,
                                        tint = SamAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Announcements",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sam.textPrimary,
                                    )
                                    Text(
                                        text = announcementChat?.lastMessagePreview?.ifBlank { "Tap to view announcements" }
                                            ?: "Tap to view announcements",
                                        fontSize = 12.sp,
                                        color = sam.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = sam.textMuted)
                            }

                            // Linked topic groups
                            topicGroups.forEach { group ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenChat(group.id) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SamAvatar(name = group.name, chatType = group.type, size = 38.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = group.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = sam.textPrimary,
                                        )
                                        Text(
                                            text = group.lastMessagePreview.ifBlank { "${group.membersCount} members" },
                                            fontSize = 12.sp,
                                            color = sam.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = formatChatListTime(group.lastTimestamp),
                                        fontSize = 11.sp,
                                        color = sam.textMuted,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { addGroupTarget = community.id },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("add_group_${community.id}"),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Topic Group")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewCommunityDialog) {
        var name by rememberSaveable { mutableStateOf("") }
        var desc by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCommunityDialog = false },
            title = { Text("Create Community") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 40) name = it },
                        label = { Text("Community name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("community_name_input"),
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { if (it.length <= 120) desc = it },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().isNotEmpty()) {
                            onCreateCommunity(name, desc)
                            showNewCommunityDialog = false
                        }
                    },
                    enabled = name.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_create_community_button"),
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewCommunityDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (addGroupTarget != null) {
        val targetCommId = addGroupTarget!!
        var groupName by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addGroupTarget = null },
            title = { Text("Add Group to Community") },
            text = {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 40) groupName = it },
                    label = { Text("Topic group name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (groupName.trim().isNotEmpty()) {
                            onAddGroupToCommunity(targetCommId, groupName)
                            addGroupTarget = null
                        }
                    },
                    enabled = groupName.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Add Group")
                }
            },
            dismissButton = {
                TextButton(onClick = { addGroupTarget = null }) { Text("Cancel") }
            },
        )
    }
}
