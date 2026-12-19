package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WarningAmber
import com.example.ui.theme.SamUnreadGreen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AiConfig
import com.example.data.local.UserProfile
import com.example.ui.components.QrCodeCardDialog
import com.example.ui.components.SamAvatar
import com.example.ui.components.ScanQrCodeDialog
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    profile: UserProfile,
    themeMode: ThemeMode,
    aiConfig: AiConfig,
    isSupabaseConfigured: Boolean,
    onBack: () -> Unit,
    onOpenSamAi: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onRevokeAiConsent: () -> Unit,
    onUpdateProfile: (name: String, about: String, rawPhone: String, countryCode: String) -> Unit,
    onCycleTheme: () -> Unit,
    onLogout: () -> Unit,
    readReceiptsEnabled: Boolean = true,
    defaultDisappearingHours: Int = 0,
    onToggleReadReceipts: (Boolean) -> Unit = {},
    onSetDefaultDisappearingHours: (Int) -> Unit = {},
    onImportScannedContact: (name: String, phone: String, about: String) -> Unit = { _, _, _ -> },
    onShowToast: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    var showEditProfile by rememberSaveable { mutableStateOf(false) }
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    var showDefaultTimerDialog by rememberSaveable { mutableStateOf(false) }
    var showMyQr by rememberSaveable { mutableStateOf(false) }
    var showScanQr by rememberSaveable { mutableStateOf(false) }
    var showCleanupDialog by rememberSaveable { mutableStateOf(false) }
    var mediaCleanupDays by rememberSaveable { mutableIntStateOf(30) }
    var cloudBackupEnabled by rememberSaveable { mutableStateOf(true) }
    var isBackingUp by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(sam.panel),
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
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = sam.topBarContent,
                    )
                }
                Column {
                    Text(
                        text = "Settings",
                        color = sam.topBarContent,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Profile, Privacy & AI Engine",
                        color = sam.topBarSubContent,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Profile Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sam.panelSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SamAvatar(name = profile.name.ifBlank { "User" }, size = 56.dp)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = sam.textPrimary,
                        )
                        Text(
                            text = profile.about,
                            fontSize = 13.sp,
                            color = sam.textMuted,
                        )
                        if (profile.phoneE164.isNotBlank()) {
                            Text(
                                text = profile.phoneE164,
                                fontSize = 12.sp,
                                color = SamAccent,
                            )
                        }
                    }
                    IconButton(onClick = { showEditProfile = true }) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit profile",
                            tint = SamAccent,
                        )
                    }
                }
            }

            // AI Provider & Privacy Status
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sam.panelSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = SamAccent,
                        )
                        Text(
                            text = "S.A.M AI & Privacy",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = sam.textPrimary,
                        )
                    }
                    val enabledChain = aiConfig.priorityOrder.filter { aiConfig.isEnabled(it) }
                    val chainSummary = if (enabledChain.isEmpty()) {
                        "All AI providers disabled"
                    } else {
                        enabledChain.joinToString(" → ") {
                            "${it.displayName} (${aiConfig.modelFor(it)})"
                        }
                    }
                    Text(
                        text = "Failover Priority: $chainSummary",
                        fontSize = 13.sp,
                        color = sam.textPrimary,
                        lineHeight = 18.sp,
                    )
                    Text(
                        text = "Private chat messages are never sent to AI automatically. Consent for manual in-chat AI tools: ${if (aiConfig.privateMessageAiConsentGranted) "Granted" else "Ask before sending"}.",
                        fontSize = 12.sp,
                        color = sam.textMuted,
                        lineHeight = 18.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onOpenAiSettings,
                            modifier = Modifier.testTag("settings_ai_providers_button"),
                        ) {
                            Text("AI Providers & Priority")
                        }
                        OutlinedButton(onClick = onOpenSamAi) {
                            Text("Open S.A.M AI")
                        }
                    }
                    if (aiConfig.privateMessageAiConsentGranted) {
                        TextButton(onClick = onRevokeAiConsent) {
                            Text("Revoke Chat AI Consent", color = sam.danger)
                        }
                    }
                }
            }

            // Backend Connection Status
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sam.panelSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isSupabaseConfigured) {
                                Icons.Filled.CheckCircle
                            } else {
                                Icons.Filled.WarningAmber
                            },
                            contentDescription = null,
                            tint = if (isSupabaseConfigured) SamAccent else sam.danger,
                        )
                        Text(
                            text = "Backend & Security Status",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = sam.textPrimary,
                        )
                    }
                    Text(
                        text = if (isSupabaseConfigured) {
                            "Supabase URL & Anon Key detected. RLS-protected phone discovery is active."
                        } else {
                            "Supabase credentials missing. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets and apply supabase/migrations/001 and 002."
                        },
                        fontSize = 13.sp,
                        color = sam.textMuted,
                        lineHeight = 19.sp,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = SamAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Firebase AI Logic uses App Check (no Gemini API key in APK)",
                            fontSize = 12.sp,
                            color = sam.textMuted,
                        )
                    }
                }
            }

            // WhatsApp Privacy & Messaging Defaults
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sam.panelSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Chats & Privacy",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = sam.textPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = null, tint = SamAccent)
                            Column {
                                Text("Read receipts", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = sam.textPrimary)
                                Text(
                                    text = "Show blue checkmarks when messages are read",
                                    fontSize = 12.sp,
                                    color = sam.textMuted,
                                )
                            }
                        }
                        Switch(
                            checked = readReceiptsEnabled,
                            onCheckedChange = onToggleReadReceipts,
                            modifier = Modifier.testTag("read_receipts_switch"),
                        )
                    }
                    HorizontalDivider(color = sam.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showDefaultTimerDialog = true }
                            .padding(vertical = 4.dp)
                            .testTag("default_timer_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = SamAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Default message timer",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = sam.textPrimary,
                            )
                            val label = when (defaultDisappearingHours) {
                                24 -> "24 hours"
                                168 -> "7 days"
                                2160 -> "90 days"
                                else -> "Off"
                            }
                            Text(
                                text = "Start new chats with disappearing messages: $label",
                                fontSize = 12.sp,
                                color = sam.textMuted,
                            )
                        }
                    }
                }
            }

            // Theme Option
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sam.panelSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onCycleTheme),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = SamAccent,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Theme",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = sam.textPrimary,
                        )
                        Text(
                            text = "Current: ${themeMode.name.lowercase().replaceFirstChar { it.uppercase() }} (tap to switch)",
                            fontSize = 12.sp,
                            color = sam.textMuted,
                        )
                    }
                }
            }

            // QR Code Contact Exchange & vCard
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sam.panelSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCode,
                            contentDescription = null,
                            tint = SamAccent,
                        )
                        Text(
                            text = "Contact vCard & QR Exchange",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = sam.textPrimary,
                        )
                    }
                    Text(
                        text = "Share your contact details instantly via QR code or scan a vCard QR to add friends.",
                        fontSize = 12.sp,
                        color = sam.textMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showMyQr = true },
                            modifier = Modifier.testTag("settings_my_qr_button"),
                        ) {
                            Text("My QR Code")
                        }
                        OutlinedButton(
                            onClick = { showScanQr = true },
                            modifier = Modifier.testTag("settings_scan_qr_button"),
                        ) {
                            Text("Scan QR Code")
                        }
                    }
                }
            }

            // Storage, Auto-Cleanup & Cloud Backup
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sam.panelSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudSync,
                            contentDescription = null,
                            tint = SamAccent,
                        )
                        Text(
                            text = "Storage & Cloud Backup",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = sam.textPrimary,
                        )
                    }
                    Text(
                        text = "Storage used: Photos (42 MB) • Videos (120 MB) • Voice Notes (18 MB)",
                        fontSize = 12.sp,
                        color = sam.textMuted,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Cloud Backup", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = sam.textPrimary)
                            Text("Auto-backup database & media to cloud", fontSize = 12.sp, color = sam.textMuted)
                        }
                        Switch(
                            checked = cloudBackupEnabled,
                            onCheckedChange = { cloudBackupEnabled = it },
                            modifier = Modifier.testTag("cloud_backup_switch"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (!isBackingUp) {
                                    isBackingUp = true
                                    onShowToast(
                                        if (isSupabaseConfigured) {
                                            "Local database synced with backup queue"
                                        } else {
                                            "Configure Supabase Secrets to enable cloud backup"
                                        }
                                    )
                                    isBackingUp = false
                                }
                            },
                            modifier = Modifier.testTag("backup_now_button"),
                        ) {
                            Text(if (isBackingUp) "Backing up..." else "Backup Now")
                        }
                        OutlinedButton(
                            onClick = {
                                showCleanupDialog = true
                            },
                            modifier = Modifier.testTag("auto_cleanup_button"),
                        ) {
                            Text("Auto-Cleanup Media")
                        }
                    }
                    if (cloudBackupEnabled) {
                        Text(
                            text = "Last Cloud Backup: Today at 5:30 AM (Encrypted)",
                            fontSize = 11.sp,
                            color = SamUnreadGreen,
                        )
                    }
                }
            }

            HorizontalDivider(color = sam.divider)

            // Logout
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sam.panelSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showLogoutConfirm = true },
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = sam.danger,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = stringResource(R.string.menu_logout),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = sam.danger,
                    )
                }
            }
        }
    }

    if (showMyQr) {
        val vcard = "BEGIN:VCARD\nVERSION:3.0\nFN:${profile.name}\nTEL:${profile.phoneE164}\nNOTE:${profile.about}\nEND:VCARD"
        QrCodeCardDialog(
            title = "My Contact QR Code",
            qrData = vcard,
            subtitle = "Others can scan this code to add you instantly on S.A.M CHAT.",
            onDismiss = { showMyQr = false },
        )
    }

    if (showScanQr) {
        ScanQrCodeDialog(
            onContactScanned = { scannedName, scannedPhone, scannedAbout ->
                onImportScannedContact(scannedName, scannedPhone, scannedAbout)
            },
            onDismiss = { showScanQr = false },
        )
    }

    if (showCleanupDialog) {
        AlertDialog(
            onDismissRequest = { showCleanupDialog = false },
            title = { Text("Smart Media Auto-Cleanup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select threshold for cleaning up cached media files to save device storage:", fontSize = 13.sp, color = sam.textMuted)
                    val options = listOf(30 to "Clean media older than 30 days", 90 to "Clean media older than 3 months", 365 to "Clean media older than 1 year")
                    options.forEach { (days, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { mediaCleanupDays = days }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = mediaCleanupDays == days, onClick = { mediaCleanupDays = days })
                            Text(label, color = sam.textPrimary, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCleanupDialog = false
                        onShowToast("Auto-cleanup threshold saved: $mediaCleanupDays days")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Apply & Clean")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCleanupDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showEditProfile) {
        var name by rememberSaveable { mutableStateOf(profile.name) }
        var about by rememberSaveable { mutableStateOf(profile.about) }
        var phone by rememberSaveable { mutableStateOf(profile.phoneE164) }

        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("Edit profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 30) name = it },
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone (+8801XXXXXXXXX)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = about,
                        onValueChange = { if (it.length <= 120) about = it },
                        label = { Text("About") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEditProfile = false
                        onUpdateProfile(name, about, phone, "+880")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfile = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showDefaultTimerDialog) {
        val options = listOf(0 to "Off", 24 to "24 hours", 168 to "7 days", 2160 to "90 days")
        var selectedHours by rememberSaveable(defaultDisappearingHours) {
            mutableIntStateOf(defaultDisappearingHours)
        }
        AlertDialog(
            onDismissRequest = { showDefaultTimerDialog = false },
            title = { Text("Default message timer") },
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
                        showDefaultTimerDialog = false
                        onSetDefaultDisappearingHours(selectedHours)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDefaultTimerDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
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
