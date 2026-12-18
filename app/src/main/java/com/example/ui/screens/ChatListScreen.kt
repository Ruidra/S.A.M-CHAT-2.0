package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ChatEntity
import com.example.data.local.ChatType
import com.example.data.local.MessageEntity
import com.example.data.local.UserProfile
import com.example.ui.ChatFilter
import com.example.ui.components.MessageStatusTicks
import com.example.ui.components.SamAvatar
import com.example.ui.components.SamLogoMark
import com.example.ui.components.StarredMessagesDialog
import com.example.ui.components.formatChatListTime
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    profile: UserProfile,
    chats: List<ChatEntity>,
    activeChatId: String?,
    filter: ChatFilter,
    searchQuery: String,
    showArchivedChats: Boolean,
    archivedCount: Int,
    themeMode: ThemeMode,
    onSelectChat: (String) -> Unit,
    onFilterChange: (ChatFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleArchivedView: () -> Unit,
    onTogglePinChat: (ChatEntity) -> Unit,
    onToggleArchiveChat: (ChatEntity) -> Unit,
    onToggleMuteChat: (ChatEntity) -> Unit,
    onToggleFavoriteChat: (ChatEntity) -> Unit,
    onCycleTheme: () -> Unit,
    onOpenNewChatScreen: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    starredMessages: List<MessageEntity> = emptyList(),
    onOpenStarredChat: (String) -> Unit = {},
    onCreateCameraUri: () -> Uri? = { null },
    onQuickPhotoStatus: (Uri) -> Unit = {},
    onShowToast: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    var showStarredDialog by rememberSaveable { mutableStateOf(false) }
    var actionTargetChat by remember { mutableStateOf<ChatEntity?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val quickCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            onQuickPhotoStatus(uri)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = sam.panel,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenNewChatScreen,
                containerColor = SamAccent,
                contentColor = sam.fabIcon,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("fab_new_chat"),
            ) {
                Icon(
                    imageVector = Icons.Filled.AddComment,
                    contentDescription = stringResource(R.string.menu_new_chat),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SidebarHeader(
                profile = profile,
                themeMode = themeMode,
                menuExpanded = showOverflowMenu,
                starredCount = starredMessages.size,
                onToggleMenu = { showOverflowMenu = it },
                onQuickCamera = {
                    val uri = onCreateCameraUri()
                    if (uri != null) {
                        pendingCameraUri = uri
                        quickCameraLauncher.launch(uri)
                    } else {
                        onShowToast("Camera unavailable")
                    }
                },
                onCycleTheme = onCycleTheme,
                onOpenNewChat = onOpenNewChatScreen,
                onOpenStarred = { showStarredDialog = true },
                onOpenSettings = onOpenSettings,
                onRequestLogout = { showLogoutConfirm = true },
            )

            ChatSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
            )

            FilterTabsRow(
                currentFilter = filter,
                onFilterChange = onFilterChange,
            )

            if (archivedCount > 0 || showArchivedChats) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sam.panel)
                        .clickable { onToggleArchivedView() }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("archived_chats_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (showArchivedChats) Icons.Filled.Unarchive else Icons.Filled.Archive,
                            contentDescription = "Archived chats",
                            tint = SamAccent,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (showArchivedChats) "Showing Archived Chats (tap for Inbox)" else "Archived",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = sam.textPrimary,
                        )
                    }
                    if (!showArchivedChats) {
                        Text(
                            text = archivedCount.toString(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SamAccent,
                        )
                    }
                }
            }

            HorizontalDivider(color = sam.divider, thickness = 1.dp)

            if (chats.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) {
                            stringResource(R.string.empty_list_search)
                        } else if (showArchivedChats) {
                            "No archived chats."
                        } else {
                            stringResource(R.string.empty_list_default)
                        },
                        color = sam.textMuted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_list"),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    items(chats, key = { it.id }) { chat ->
                        ConversationListItem(
                            chat = chat,
                            selected = chat.id == activeChatId,
                            onClick = { onSelectChat(chat.id) },
                            onLongClick = { actionTargetChat = chat },
                        )
                        HorizontalDivider(
                            color = sam.divider,
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(start = 78.dp),
                        )
                    }
                }
            }
        }
    }

    if (actionTargetChat != null) {
        val target = actionTargetChat!!
        ModalBottomSheet(
            onDismissRequest = { actionTargetChat = null },
            containerColor = sam.panel,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = target.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = sam.textPrimary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                ChatSheetActionRow(
                    icon = Icons.Filled.PushPin,
                    label = if (target.isPinned) "Unpin chat" else "Pin chat",
                    onClick = {
                        actionTargetChat = null
                        onTogglePinChat(target)
                    },
                )
                ChatSheetActionRow(
                    icon = if (target.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    label = if (target.isFavorite) "Remove from Favorites" else "Add to Favorites",
                    onClick = {
                        actionTargetChat = null
                        onToggleFavoriteChat(target)
                    },
                )
                ChatSheetActionRow(
                    icon = Icons.AutoMirrored.Filled.VolumeOff,
                    label = if (target.isMuted) "Unmute notifications" else "Mute notifications",
                    onClick = {
                        actionTargetChat = null
                        onToggleMuteChat(target)
                    },
                )
                ChatSheetActionRow(
                    icon = if (target.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                    label = if (target.isArchived) "Unarchive chat" else "Archive chat",
                    onClick = {
                        actionTargetChat = null
                        onToggleArchiveChat(target)
                    },
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showStarredDialog) {
        StarredMessagesDialog(
            starredMessages = starredMessages,
            onDismiss = { showStarredDialog = false },
            onOpenChat = onOpenStarredChat,
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(stringResource(R.string.confirm_logout_title)) },
            text = { Text(stringResource(R.string.confirm_logout_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                ) {
                    Text(stringResource(R.string.menu_logout), color = sam.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun ChatSheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val sam = LocalSamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = SamAccent)
        Text(text = label, fontSize = 15.sp, color = sam.textPrimary)
    }
}

@Composable
private fun SidebarHeader(
    profile: UserProfile,
    themeMode: ThemeMode,
    menuExpanded: Boolean,
    starredCount: Int,
    onToggleMenu: (Boolean) -> Unit,
    onQuickCamera: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenNewChat: () -> Unit,
    onOpenStarred: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestLogout: () -> Unit,
) {
    val sam = LocalSamColors.current
    Surface(
        color = sam.topBarContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .fillMaxWidth()
                .height(64.dp)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SamLogoMark(size = 32.dp, cornerRadius = 9.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    color = sam.topBarContent,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = if (profile.name.isNotBlank()) {
                    "${profile.name} • ${stringResource(R.string.status_online)}"
                } else {
                    stringResource(R.string.status_online)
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
                onClick = onQuickCamera,
                modifier = Modifier.testTag("header_camera_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoCamera,
                    contentDescription = "Camera status",
                    tint = sam.topBarContent,
                )
            }

            IconButton(
                onClick = onCycleTheme,
                modifier = Modifier.testTag("theme_toggle_button"),
            ) {
                val themeIcon = when (themeMode) {
                    ThemeMode.AUTO -> Icons.Outlined.BrightnessAuto
                    ThemeMode.DARK -> Icons.Outlined.DarkMode
                    ThemeMode.LIGHT -> Icons.Outlined.LightMode
                }
                Icon(
                    imageVector = themeIcon,
                    contentDescription = "Theme: ${themeMode.name}",
                    tint = sam.topBarContent,
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("open_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = sam.topBarContent,
                )
            }

            Box {
                IconButton(
                    onClick = { onToggleMenu(true) },
                    modifier = Modifier.testTag("main_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Menu",
                        tint = sam.topBarContent,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { onToggleMenu(false) },
                ) {
                    DropdownMenuItem(
                        text = { Text("New group & broadcast") },
                        onClick = {
                            onToggleMenu(false)
                            onOpenNewChat()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_new_chat)) },
                        onClick = {
                            onToggleMenu(false)
                            onOpenNewChat()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Starred messages ($starredCount)") },
                        onClick = {
                            onToggleMenu(false)
                            onOpenStarred()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Settings & AI Privacy") },
                        onClick = {
                            onToggleMenu(false)
                            onOpenSettings()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.menu_logout),
                                color = sam.danger,
                            )
                        },
                        onClick = {
                            onToggleMenu(false)
                            onRequestLogout()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val sam = LocalSamColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(sam.panel)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = sam.panelSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = sam.textMuted,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_chats_placeholder),
                            color = sam.textMuted,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = sam.textPrimary,
                            fontSize = 15.sp,
                        ),
                        cursorBrush = SolidColor(SamAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_search_input"),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = sam.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterTabsRow(
    currentFilter: ChatFilter,
    onFilterChange: (ChatFilter) -> Unit,
) {
    val sam = LocalSamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(sam.panel)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val tabs = listOf(
            ChatFilter.ALL to stringResource(R.string.tab_all),
            ChatFilter.UNREAD to stringResource(R.string.tab_unread),
            ChatFilter.GROUPS to stringResource(R.string.tab_groups),
            ChatFilter.FAVORITES to stringResource(R.string.tab_favorites),
        )
        tabs.forEach { (tabFilter, label) ->
            val selected = currentFilter == tabFilter
            FilterChip(
                selected = selected,
                onClick = { onFilterChange(tabFilter) },
                label = {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                },
                shape = RoundedCornerShape(999.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = sam.chipActiveBg,
                    selectedLabelColor = sam.chipActiveText,
                    containerColor = sam.panelSecondary,
                    labelColor = sam.textMuted,
                ),
                border = null,
                modifier = Modifier.testTag("filter_tab_${tabFilter.name.lowercase()}"),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationListItem(
    chat: ChatEntity,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val sam = LocalSamColors.current
    val hasUnread = chat.unreadCount > 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) sam.active else sam.panel)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("chat_item_${chat.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SamAvatar(
            name = chat.name,
            chatType = chat.type,
            size = 50.dp,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = chat.name,
                        fontSize = 16.sp,
                        fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Medium,
                        color = sam.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (chat.type == ChatType.AI) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = sam.chipActiveBg,
                        ) {
                            Text(
                                text = "AI",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = sam.chipActiveText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    } else if (chat.type == ChatType.SELF) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = sam.chipActiveBg,
                        ) {
                            Text(
                                text = "Notes",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = sam.chipActiveText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    } else if (chat.type == ChatType.BROADCAST) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = sam.chipActiveBg,
                        ) {
                            Text(
                                text = "Broadcast",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = sam.chipActiveText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatChatListTime(chat.lastTimestamp),
                    fontSize = 12.sp,
                    fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (hasUnread) sam.unreadBadge else sam.textMuted,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (chat.lastMessageFromMe && chat.lastMessagePreview.isNotEmpty()) {
                        MessageStatusTicks(status = chat.lastMessageStatus)
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = chat.lastMessagePreview.ifEmpty { "No messages yet" },
                        fontSize = 14.sp,
                        color = sam.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (chat.disappearingDurationHours > 0) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "Disappearing messages",
                            tint = SamAccent,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (chat.isMuted) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Muted",
                            tint = sam.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (chat.isPinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned",
                            tint = sam.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (hasUnread) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(sam.unreadBadge),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
