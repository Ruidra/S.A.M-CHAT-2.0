package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ContactEntity
import com.example.data.remote.DiscoveredProfile
import com.example.domain.phone.PhoneNormalizationResult
import com.example.domain.phone.PhoneNumberUtils
import com.example.domain.phone.SUPPORTED_COUNTRY_CODES
import com.example.ui.ContactSyncUiState
import com.example.ui.PhoneLookupUiState
import com.example.ui.components.SamAvatar
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent
import com.example.ui.theme.SamAccentDark

@Composable
fun NewChatScreen(
    contacts: List<ContactEntity>,
    recentContacts: List<ContactEntity>,
    phoneLookupState: PhoneLookupUiState,
    contactSyncState: ContactSyncUiState,
    isSupabaseConfigured: Boolean,
    onBack: () -> Unit,
    onSearchPhone: (rawInput: String, countryCode: String) -> Unit,
    onResetPhoneSearch: () -> Unit,
    onMessageProfile: (DiscoveredProfile) -> Unit,
    onMessageContact: (ContactEntity) -> Unit,
    onSaveNewContact: (name: String, rawPhone: String, countryCode: String) -> Unit,
    onCreateGroup: (name: String) -> Unit,
    onSyncDeviceContacts: () -> Unit,
    onCreateGroupWithMembers: ((name: String, members: List<ContactEntity>) -> Unit)? = null,
    onCreateBroadcast: (name: String, recipients: List<ContactEntity>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    val context = LocalContext.current

    var selectedCountryCode by rememberSaveable { mutableStateOf("+880") }
    var countryDropdownExpanded by remember { mutableStateOf(false) }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var contactFilter by rememberSaveable { mutableStateOf("") }
    var showNewContactDialog by rememberSaveable { mutableStateOf(false) }
    var showNewGroupDialog by rememberSaveable { mutableStateOf(false) }
    var showNewBroadcastDialog by rememberSaveable { mutableStateOf(false) }
    var showContactsRationale by rememberSaveable { mutableStateOf(false) }
    var permissionDeclined by rememberSaveable { mutableStateOf(false) }
    var previewProfile by remember { mutableStateOf<DiscoveredProfile?>(null) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionDeclined = false
            onSyncDeviceContacts()
        } else {
            permissionDeclined = true
        }
    }

    val hasContactsPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS,
    ) == PackageManager.PERMISSION_GRANTED

    val filteredContacts = remember(contacts, contactFilter) {
        val q = contactFilter.trim().lowercase()
        if (q.isEmpty()) contacts
        else contacts.filter {
            it.displayName.lowercase().contains(q) ||
                it.phoneE164.lowercase().contains(q) ||
                it.username.orEmpty().lowercase().contains(q)
        }
    }

    fun shareInvite(targetNumber: String? = null) {
        val text = if (targetNumber != null) {
            "Hey! Join me on S.A.M CHAT using your number $targetNumber for fast, private messaging."
        } else {
            "Hey! Let's chat on S.A.M CHAT — fast, secure messaging with S.A.M Assistant."
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Invite to S.A.M CHAT"))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(sam.panel),
    ) {
        // Header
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
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("new_chat_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = sam.topBarContent,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.new_chat_title),
                        color = sam.topBarContent,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Phone discovery & contacts",
                        color = sam.topBarSubContent,
                        fontSize = 12.sp,
                    )
                }
                IconButton(
                    onClick = {
                        if (hasContactsPermission) {
                            onSyncDeviceContacts()
                        } else {
                            showContactsRationale = true
                        }
                    },
                    modifier = Modifier.testTag("sync_contacts_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh contacts",
                        tint = sam.topBarContent,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("new_chat_lazy_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Search by Phone Number (E.164 + Bangladesh +880)
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = sam.panelSecondary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = SamAccent,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Search by phone number",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = sam.textPrimary,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { countryDropdownExpanded = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(54.dp),
                                ) {
                                    Text(
                                        text = selectedCountryCode,
                                        color = sam.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                DropdownMenu(
                                    expanded = countryDropdownExpanded,
                                    onDismissRequest = { countryDropdownExpanded = false },
                                ) {
                                    SUPPORTED_COUNTRY_CODES.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            onClick = {
                                                selectedCountryCode = option.code
                                                countryDropdownExpanded = false
                                                onResetPhoneSearch()
                                            },
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = {
                                    phoneInput = it
                                    if (phoneLookupState !is PhoneLookupUiState.Idle) {
                                        onResetPhoneSearch()
                                    }
                                },
                                label = { Text("Phone number") },
                                placeholder = { Text("017XXXXXXXX or +8801...") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Search,
                                ),
                                keyboardActions = KeyboardActions(
                                    onSearch = { onSearchPhone(phoneInput, selectedCountryCode) },
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SamAccent,
                                    focusedLabelColor = SamAccent,
                                    focusedContainerColor = sam.panel,
                                    unfocusedContainerColor = sam.panel,
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("phone_discovery_input"),
                            )
                        }

                        if (phoneInput.isNotBlank()) {
                            val preview = PhoneNumberUtils.normalizeToE164(phoneInput, selectedCountryCode)
                            val previewText = when (preview) {
                                is PhoneNormalizationResult.Valid -> "E.164: ${preview.e164}"
                                is PhoneNormalizationResult.Invalid -> preview.reason
                            }
                            Text(
                                text = previewText,
                                fontSize = 12.sp,
                                color = if (preview is PhoneNormalizationResult.Valid) SamAccent else sam.danger,
                            )
                        }

                        Button(
                            onClick = { onSearchPhone(phoneInput, selectedCountryCode) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SamAccent,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("phone_discovery_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Find Account", fontWeight = FontWeight.SemiBold)
                        }

                        PhoneLookupResultCard(
                            state = phoneLookupState,
                            onMessageProfile = onMessageProfile,
                            onViewProfile = { previewProfile = it },
                            onInvite = { e164 -> shareInvite(e164) },
                        )
                    }
                }
            }

            // 2. Quick Actions: New Contact, New Group, Invite Friends
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ActionTile(
                        icon = Icons.Filled.PersonAdd,
                        title = "New contact",
                        subtitle = "Save a name and E.164 phone number",
                        onClick = { showNewContactDialog = true },
                        testTag = "action_new_contact",
                    )
                    ActionTile(
                        icon = Icons.Filled.GroupAdd,
                        title = "New group",
                        subtitle = "Select members and start a group chat",
                        onClick = { showNewGroupDialog = true },
                        testTag = "action_new_group",
                    )
                    ActionTile(
                        icon = Icons.Filled.Campaign,
                        title = "New broadcast",
                        subtitle = "Send a message to multiple contacts at once",
                        onClick = { showNewBroadcastDialog = true },
                        testTag = "action_new_broadcast",
                    )
                    ActionTile(
                        icon = Icons.Filled.Share,
                        title = "Invite friends",
                        subtitle = "Share S.A.M CHAT with friends",
                        onClick = { shareInvite(null) },
                        testTag = "action_invite_friends",
                    )
                }
            }

            // 3. Optional Device Contact Sync Card
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = sam.panelSecondary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Contacts,
                                    contentDescription = null,
                                    tint = SamAccent,
                                )
                                Text(
                                    text = "Phone contacts sync",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = sam.textPrimary,
                                )
                            }
                            TextButton(
                                onClick = {
                                    if (hasContactsPermission) {
                                        onSyncDeviceContacts()
                                    } else {
                                        showContactsRationale = true
                                    }
                                },
                                modifier = Modifier.testTag("sync_contacts_button"),
                            ) {
                                Text(
                                    text = if (hasContactsPermission) "Sync now" else "Allow & Sync",
                                    color = SamAccent,
                                )
                            }
                        }

                        when (contactSyncState) {
                            ContactSyncUiState.Idle -> {
                                val msg = if (permissionDeclined) {
                                    "Contacts permission declined. You can still search or add numbers manually."
                                } else {
                                    "Optional: Match phone book contacts using SHA-256 hashes without exposing your directory."
                                }
                                Text(text = msg, fontSize = 12.sp, color = sam.textMuted)
                            }
                            ContactSyncUiState.Syncing -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = SamAccent,
                                    )
                                    Text("Syncing contacts…", fontSize = 12.sp, color = sam.textMuted)
                                }
                            }
                            is ContactSyncUiState.Synced -> {
                                Text(
                                    text = "Synced ${contactSyncState.totalContacts} contacts • ${contactSyncState.registeredCount} on S.A.M CHAT",
                                    fontSize = 12.sp,
                                    color = SamAccent,
                                )
                            }
                            is ContactSyncUiState.NotConfigured -> {
                                Text(
                                    text = "Saved ${contactSyncState.localCount} normalized contacts locally. ${contactSyncState.message}",
                                    fontSize = 12.sp,
                                    color = sam.textMuted,
                                )
                            }
                            is ContactSyncUiState.Error -> {
                                Text(
                                    text = contactSyncState.message,
                                    fontSize = 12.sp,
                                    color = sam.danger,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Search Contacts Filter
            item {
                OutlinedTextField(
                    value = contactFilter,
                    onValueChange = { contactFilter = it },
                    placeholder = { Text("Search contacts by name or +880…") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SamAccent,
                        unfocusedBorderColor = sam.divider,
                        focusedContainerColor = sam.panelSecondary,
                        unfocusedContainerColor = sam.panelSecondary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_contacts_input"),
                )
            }

            // 5. Recently Contacted Users
            if (recentContacts.isNotEmpty() && contactFilter.isBlank()) {
                item {
                    Text(
                        text = "Recently contacted",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = sam.textMuted,
                    )
                }
                items(recentContacts, key = { "recent_${it.phoneE164}" }) { contact ->
                    ContactRow(
                        contact = contact,
                        onClick = { onMessageContact(contact) },
                        onInvite = { shareInvite(contact.phoneE164) },
                    )
                }
            }

            // 6. All / Synced Contacts
            item {
                Text(
                    text = if (isSupabaseConfigured) "Contacts on S.A.M CHAT & saved" else "Saved contacts",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = sam.textMuted,
                )
            }

            if (filteredContacts.isEmpty()) {
                item {
                    Text(
                        text = "No contacts saved yet. Search a phone number or tap New contact above.",
                        fontSize = 13.sp,
                        color = sam.textMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(filteredContacts, key = { it.phoneE164 }) { contact ->
                    ContactRow(
                        contact = contact,
                        onClick = { onMessageContact(contact) },
                        onInvite = { shareInvite(contact.phoneE164) },
                    )
                    HorizontalDivider(color = sam.divider, thickness = 0.5.dp)
                }
            }
        }
    }

    if (showContactsRationale) {
        AlertDialog(
            onDismissRequest = { showContactsRationale = false },
            title = { Text("Sync phone contacts?") },
            text = {
                Text(
                    "S.A.M CHAT needs Contacts permission only to normalize your saved numbers to E.164 " +
                        "and match SHA-256 hashes against registered accounts. Your full contact list is never " +
                        "shared publicly, and you can decline and search numbers manually instead."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showContactsRationale = false
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showContactsRationale = false
                        permissionDeclined = true
                    },
                ) {
                    Text("Decline")
                }
            },
        )
    }

    if (showNewContactDialog) {
        NewContactDialog(
            defaultCountryCode = selectedCountryCode,
            onDismiss = { showNewContactDialog = false },
            onSave = { name, phone, cc ->
                showNewContactDialog = false
                onSaveNewContact(name, phone, cc)
            },
        )
    }

    if (showNewGroupDialog) {
        NewGroupQuickDialog(
            contacts = contacts,
            onDismiss = { showNewGroupDialog = false },
            onCreate = { name, selectedMembers ->
                showNewGroupDialog = false
                val handler = onCreateGroupWithMembers
                if (handler != null) {
                    handler(name, selectedMembers)
                } else {
                    onCreateGroup(name)
                }
            },
        )
    }

    if (showNewBroadcastDialog) {
        NewBroadcastDialog(
            contacts = contacts,
            onDismiss = { showNewBroadcastDialog = false },
            onCreate = { name, recipients ->
                showNewBroadcastDialog = false
                onCreateBroadcast(name, recipients)
            },
        )
    }

    if (previewProfile != null) {
        val p = previewProfile!!
        AlertDialog(
            onDismissRequest = { previewProfile = null },
            title = { Text(p.displayName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Phone: ${p.phoneE164}", color = sam.textPrimary, fontSize = 14.sp)
                    if (!p.username.isNullOrBlank()) {
                        Text(text = "Username: @${p.username}", color = sam.textMuted, fontSize = 14.sp)
                    }
                    if (!p.aboutText.isNullOrBlank()) {
                        Text(text = "About: ${p.aboutText}", color = sam.textMuted, fontSize = 14.sp)
                    }
                    val statusLine = when {
                        p.isOnline -> "Online"
                        !p.lastSeen.isNullOrBlank() -> "Last seen: ${p.lastSeen}"
                        else -> "Status hidden by privacy settings"
                    }
                    Text(text = statusLine, color = SamAccent, fontSize = 13.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        previewProfile = null
                        onMessageProfile(p)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Message")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewProfile = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PhoneLookupResultCard(
    state: PhoneLookupUiState,
    onMessageProfile: (DiscoveredProfile) -> Unit,
    onViewProfile: (DiscoveredProfile) -> Unit,
    onInvite: (String) -> Unit,
) {
    val sam = LocalSamColors.current
    when (state) {
        PhoneLookupUiState.Idle -> Unit
        is PhoneLookupUiState.InvalidFormat -> {
            Text(text = state.message, color = sam.danger, fontSize = 13.sp)
        }
        is PhoneLookupUiState.Searching -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = SamAccent,
                )
                Text(
                    text = "Searching ${state.phoneE164}…",
                    color = sam.textMuted,
                    fontSize = 13.sp,
                )
            }
        }
        is PhoneLookupUiState.Found -> {
            val profile = state.profile
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = sam.panel,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!profile.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile.avatarUrl,
                                contentDescription = profile.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            SamAvatar(name = profile.displayName, size = 48.dp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = sam.textPrimary,
                            )
                            val sub = buildString {
                                if (!profile.username.isNullOrBlank()) append("@${profile.username} • ")
                                append(profile.phoneE164)
                            }
                            Text(text = sub, fontSize = 12.sp, color = sam.textMuted)
                            val statusInfo = when {
                                profile.isOnline -> "Online"
                                !profile.aboutText.isNullOrBlank() -> profile.aboutText
                                !profile.lastSeen.isNullOrBlank() -> "Last seen ${profile.lastSeen}"
                                else -> "Registered on S.A.M CHAT"
                            }
                            Text(
                                text = statusInfo,
                                fontSize = 12.sp,
                                color = SamAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onMessageProfile(profile) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SamAccent,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("discovered_message_button"),
                        ) {
                            Text("Message")
                        }
                        OutlinedButton(
                            onClick = { onViewProfile(profile) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("discovered_view_profile_button"),
                        ) {
                            Text("View Profile")
                        }
                    }
                }
            }
        }
        is PhoneLookupUiState.NotRegistered -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = sam.panel,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "This number is not registered on S.A.M CHAT.",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = sam.textPrimary,
                    )
                    Text(
                        text = state.phoneE164,
                        fontSize = 12.sp,
                        color = sam.textMuted,
                    )
                    OutlinedButton(
                        onClick = { onInvite(state.phoneE164) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("unregistered_invite_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Invite")
                    }
                }
            }
        }
        is PhoneLookupUiState.NotConfigured -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = sam.panel,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Valid E.164: ${state.phoneE164}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SamAccent,
                    )
                    Text(
                        text = state.message,
                        fontSize = 12.sp,
                        color = sam.textMuted,
                    )
                }
            }
        }
        is PhoneLookupUiState.RateLimited -> {
            Text(text = state.message, color = sam.danger, fontSize = 13.sp)
        }
        is PhoneLookupUiState.Error -> {
            Text(text = state.message, color = sam.danger, fontSize = 13.sp)
        }
    }
}

@Composable
private fun ActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val sam = LocalSamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(SamAccent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = sam.textPrimary,
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = sam.textMuted,
            )
        }
    }
}

@Composable
private fun ContactRow(
    contact: ContactEntity,
    onClick: () -> Unit,
    onInvite: () -> Unit,
) {
    val sam = LocalSamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SamAvatar(name = contact.displayName, size = 46.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = contact.displayName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = sam.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (contact.isRegistered) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Registered",
                        tint = SamAccent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = contact.aboutText?.takeIf { it.isNotBlank() } ?: contact.phoneE164,
                fontSize = 13.sp,
                color = sam.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!contact.isRegistered) {
            TextButton(onClick = onInvite) {
                Text("Invite", color = SamAccent)
            }
        }
    }
}

@Composable
private fun NewContactDialog(
    defaultCountryCode: String,
    onDismiss: () -> Unit,
    onSave: (name: String, rawPhone: String, countryCode: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone ($defaultCountryCode or +E.164)") },
                    placeholder = { Text("017XXXXXXXX") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, defaultCountryCode) },
                colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun NewGroupQuickDialog(
    contacts: List<ContactEntity>,
    onDismiss: () -> Unit,
    onCreate: (name: String, selectedMembers: List<ContactEntity>) -> Unit,
) {
    val sam = LocalSamColors.current
    var name by rememberSaveable { mutableStateOf("") }
    val selectedPhones = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_group_name_input"),
                )
                if (contacts.isNotEmpty()) {
                    Text(
                        text = "Add participants (${selectedPhones.size} selected)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = sam.textMuted,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        contacts.forEach { contact ->
                            val isChecked = selectedPhones.contains(contact.phoneE164)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (isChecked) selectedPhones.remove(contact.phoneE164)
                                        else selectedPhones.add(contact.phoneE164)
                                    }
                                    .padding(vertical = 4.dp)
                                    .testTag("group_contact_${contact.phoneE164}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = {
                                        if (isChecked) selectedPhones.remove(contact.phoneE164)
                                        else selectedPhones.add(contact.phoneE164)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = SamAccent),
                                )
                                SamAvatar(name = contact.displayName, size = 32.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(contact.displayName, fontSize = 14.sp, color = sam.textPrimary)
                                    Text(contact.phoneE164, fontSize = 11.sp, color = sam.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = contacts.filter { selectedPhones.contains(it.phoneE164) }
                    onCreate(name, chosen)
                },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = SamAccentDark, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_create_group_button"),
            ) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun NewBroadcastDialog(
    contacts: List<ContactEntity>,
    onDismiss: () -> Unit,
    onCreate: (name: String, recipients: List<ContactEntity>) -> Unit,
) {
    val sam = LocalSamColors.current
    var name by rememberSaveable { mutableStateOf("") }
    val selectedPhones = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New broadcast list") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it },
                    label = { Text("Broadcast name (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("broadcast_name_input"),
                )
                Text(
                    text = "Select at least 2 contacts (${selectedPhones.size} selected)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selectedPhones.size >= 2) SamAccent else sam.textMuted,
                )
                if (contacts.isEmpty()) {
                    Text(
                        text = "Save at least 2 contacts using 'New contact' or 'Search by phone number' first.",
                        fontSize = 13.sp,
                        color = sam.textMuted,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        contacts.forEach { contact ->
                            val isChecked = selectedPhones.contains(contact.phoneE164)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (isChecked) selectedPhones.remove(contact.phoneE164)
                                        else selectedPhones.add(contact.phoneE164)
                                    }
                                    .padding(vertical = 4.dp)
                                    .testTag("broadcast_contact_${contact.phoneE164}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = {
                                        if (isChecked) selectedPhones.remove(contact.phoneE164)
                                        else selectedPhones.add(contact.phoneE164)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = SamAccent),
                                )
                                SamAvatar(name = contact.displayName, size = 32.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(contact.displayName, fontSize = 14.sp, color = sam.textPrimary)
                                    Text(contact.phoneE164, fontSize = 11.sp, color = sam.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = contacts.filter { selectedPhones.contains(it.phoneE164) }
                    onCreate(name, chosen)
                },
                enabled = selectedPhones.size >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_create_broadcast_button"),
            ) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
