package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ChatType
import com.example.data.local.MessageStatus
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent
import com.example.ui.theme.SamAccentDark
import com.example.ui.theme.SamUnreadGreen
import com.example.ui.theme.avatarColorFor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun SamLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    cornerRadius: Dp = 18.dp,
) {
    Image(
        painter = painterResource(id = R.drawable.sam_chat_logo),
        contentDescription = "S.A.M-CHAT Logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
    )
}

@Composable
fun SamAvatar(
    name: String,
    chatType: String = ChatType.DM,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    val bgColor = when (chatType) {
        ChatType.AI -> SamAccentDark
        ChatType.SELF -> SamAccent
        else -> avatarColorFor(name)
    }
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            when (chatType) {
                ChatType.GROUP -> Icon(
                    imageVector = Icons.Filled.Group,
                    contentDescription = name,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.54f),
                )
                ChatType.BROADCAST -> Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = name,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.54f),
                )
                ChatType.SELF -> Icon(
                    imageVector = Icons.Filled.Bookmark,
                    contentDescription = name,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.50f),
                )
                else -> Text(
                    text = initialsFor(name),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.38f).sp,
                )
            }
        }
        if (chatType == ChatType.AI) {
            Box(
                modifier = Modifier
                    .size(size * 0.38f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(sam.panel)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(SamAccent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Gemini AI",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.22f),
                )
            }
        }
    }
}

@Composable
fun MarkdownFormattedText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    val segments = text.split("```")
    androidx.compose.foundation.layout.Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        segments.forEachIndexed { index, segment ->
            val trimmed = segment.trim('\n', '\r')
            if (trimmed.isEmpty()) return@forEachIndexed
            if (index % 2 == 1) {
                val lines = trimmed.lines()
                val codeBody = if (lines.size > 1 && lines.first().length <= 16 && !lines.first().contains(' ')) {
                    lines.drop(1).joinToString("\n")
                } else {
                    trimmed
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (sam.isDark) Color(0xFF0E161B) else Color(0xFF1F2933),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = codeBody,
                        color = Color(0xFFE5F2EC),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            } else {
                Text(
                    text = parseInlineMarkdown(trimmed),
                    color = color,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
            }
        }
    }
}

private fun parseInlineMarkdown(raw: String) = buildAnnotatedString {
    var i = 0
    while (i < raw.length) {
        if (raw.startsWith("**", i)) {
            val end = raw.indexOf("**", i + 2)
            if (end != -1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(raw.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        if (raw[i] == '`') {
            val end = raw.indexOf('`', i + 1)
            if (end != -1) {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                    )
                ) {
                    append(raw.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        append(raw[i])
        i++
    }
}

@Composable
fun MessageStatusTicks(
    status: String,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    val (icon, tint, desc) = when (status) {
        MessageStatus.PENDING -> Triple(Icons.Outlined.Schedule, sam.tickDefault, "Pending")
        MessageStatus.SENT -> Triple(Icons.Filled.Done, sam.tickDefault, "Sent")
        MessageStatus.DELIVERED -> Triple(Icons.Filled.DoneAll, sam.tickDefault, "Delivered")
        MessageStatus.READ -> Triple(Icons.Filled.DoneAll, sam.tickRead, "Read")
        else -> Triple(Icons.Filled.Done, sam.tickDefault, "Sent")
    }
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = modifier.size(16.dp),
    )
}

fun Modifier.whatsappWallpaper(strokeColor: Color): Modifier = this.drawBehind {
    val cell = 140.dp.toPx()
    val cols = (size.width / cell).toInt() + 2
    val rows = (size.height / cell).toInt() + 2
    val stroke = Stroke(width = 1.5.dp.toPx())

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val ox = c * cell + if (r % 2 == 1) cell * 0.5f else 0f
            val oy = r * cell
            // Mini chat bubble
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(ox + cell * 0.14f, oy + cell * 0.16f),
                size = Size(cell * 0.22f, cell * 0.15f),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = stroke,
            )
            // Smiley circle
            val cx = ox + cell * 0.65f
            val cy = oy + cell * 0.55f
            drawCircle(
                color = strokeColor,
                radius = cell * 0.09f,
                center = Offset(cx, cy),
                style = stroke,
            )
            // Small diamond / star mark
            val sx = ox + cell * 0.25f
            val sy = oy + cell * 0.72f
            val d = cell * 0.06f
            val star = Path().apply {
                moveTo(sx, sy - d)
                lineTo(sx + d, sy)
                lineTo(sx, sy + d)
                lineTo(sx - d, sy)
                close()
            }
            drawPath(star, color = strokeColor, style = stroke)
        }
    }
}

val CHAT_EMOJIS = listOf(
    "😀", "😁", "😂", "🤣", "😊", "😍", "😘", "😎",
    "🤔", "😢", "🙏", "👍", "👎", "🔥", "❤️", "🎉",
    "✅", "✨", "💬", "📷", "😅", "😉", "🤝", "💯",
    "🥰", "😭", "😴", "🤷", "🙌", "👀", "💪", "🌙",
    "☀️", "⭐", "🍕", "☕",
)

@Composable
fun EmojiPickerPanel(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = sam.panel,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 48.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(CHAT_EMOJIS) { emoji ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onEmojiSelected(emoji) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = emoji, fontSize = 24.sp)
                }
            }
        }
    }
}

fun initialsFor(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "?"
    if (parts.size == 1) return parts[0].take(2).uppercase()
    return "${parts[0].first()}${parts[1].first()}".uppercase()
}

fun formatMessageTime(ts: Long): String {
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts))
}

fun formatChatListTime(ts: Long): String {
    if (ts <= 0L) return ""
    val cal = Calendar.getInstance().apply { timeInMillis = ts }
    val today = Calendar.getInstance()
    if (isSameDay(cal, today)) {
        return formatMessageTime(ts)
    }
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (isSameDay(cal, yesterday)) {
        return "Yesterday"
    }
    return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ts))
}

fun dayKey(ts: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = ts }
    return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
}

fun formatDayHeader(ts: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = ts }
    val today = Calendar.getInstance()
    if (isSameDay(cal, today)) return "TODAY"
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (isSameDay(cal, yesterday)) return "YESTERDAY"
    return SimpleDateFormat("d MMMM yyyy", Locale.getDefault())
        .format(Date(ts))
        .uppercase(Locale.getDefault())
}

private fun isSameDay(a: Calendar, b: Calendar): Boolean {
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

@Composable
fun SecurityVerificationDialog(
    chatName: String,
    safetyNumber: String,
    isVerified: Boolean,
    onVerify: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sam = LocalSamColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Filled.Lock,
                    contentDescription = null,
                    tint = SamAccent,
                )
                Text("End-to-End Encryption", color = sam.textPrimary, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Messages and calls in this chat with $chatName are secured with end-to-end encryption. Neither S.A.M CHAT nor third parties can read or listen to them.",
                    fontSize = 13.sp,
                    color = sam.textMuted,
                    lineHeight = 18.sp,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = sam.panelSecondary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Safety Number Fingerprint",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = sam.textPrimary,
                        )
                        // Display safety number in 5-digit groups
                        val formattedSafety = safetyNumber.chunked(5).joinToString(" ")
                        Text(
                            text = formattedSafety,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            color = SamAccent,
                            lineHeight = 20.sp,
                        )
                        Text(
                            text = if (isVerified) "✓ Security status: Verified with $chatName" else "Unverified safety code",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isVerified) SamUnreadGreen else sam.textMuted,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onVerify()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SamAccent),
                modifier = Modifier.testTag("verify_security_confirm_button"),
            ) {
                Text(if (isVerified) "Re-Verify Code" else "Verify Safety Number", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = sam.textMuted)
            }
        },
        containerColor = sam.panel,
    )
}

@Composable
fun QrCodeCardDialog(
    title: String,
    qrData: String,
    subtitle: String,
    onDismiss: () -> Unit,
) {
    val sam = LocalSamColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(title, color = sam.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = sam.textMuted,
                )
                // Draw simulated QR Code Matrix
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier.size(200.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cellSize = size.width / 21f
                            // Draw corner alignment squares
                            val drawFinderPattern = { startX: Int, startY: Int ->
                                for (dx in 0..6) {
                                    for (dy in 0..6) {
                                        val isBorder = dx == 0 || dx == 6 || dy == 0 || dy == 6
                                        val isInner = dx in 2..4 && dy in 2..4
                                        if (isBorder || isInner) {
                                            drawRect(
                                                color = Color.Black,
                                                topLeft = Offset((startX + dx) * cellSize, (startY + dy) * cellSize),
                                                size = Size(cellSize, cellSize)
                                            )
                                        }
                                    }
                                }
                            }
                            drawFinderPattern(0, 0)
                            drawFinderPattern(14, 0)
                            drawFinderPattern(0, 14)

                            // Pseudo-random data blocks based on qrData hash
                            val hash = qrData.hashCode()
                            for (x in 0 until 21) {
                                for (y in 0 until 21) {
                                    if ((x < 8 && y < 8) || (x > 12 && y < 8) || (x < 8 && y > 12)) continue
                                    if (((x * 31 + y * 17 + hash) % 3) == 0) {
                                        drawRect(
                                            color = Color.DarkGray,
                                            topLeft = Offset(x * cellSize, y * cellSize),
                                            size = Size(cellSize, cellSize)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = qrData,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = sam.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = SamAccent),
                modifier = Modifier.testTag("qr_card_done_button"),
            ) {
                Text("Done", color = Color.White)
            }
        },
        containerColor = sam.panel,
    )
}

@Composable
fun ScanQrCodeDialog(
    onContactScanned: (name: String, phone: String, about: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sam = LocalSamColors.current
    var scannedText by rememberSaveable {
        mutableStateOf("BEGIN:VCARD\nVERSION:3.0\nFN:Alex Vance\nTEL:+15550199\nNOTE:Developer & Gamer\nEND:VCARD")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Scan vCard QR Code", color = sam.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Point camera at a S.A.M CHAT contact QR code or simulate scan with sample vCard:",
                    fontSize = 13.sp,
                    color = sam.textMuted,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = sam.panelSecondary,
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Filled.QrCodeScanner,
                                contentDescription = null,
                                tint = SamAccent,
                                modifier = Modifier.size(40.dp),
                            )
                            Text("Camera Viewfinder Active", fontSize = 12.sp, color = sam.textPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                androidx.compose.material3.OutlinedTextField(
                    value = scannedText,
                    onValueChange = { scannedText = it },
                    label = { Text("Scanned vCard Raw Data") },
                    modifier = Modifier.fillMaxWidth().testTag("scanned_vcard_input"),
                    textStyle = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    maxLines = 4,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    // Parse vCard
                    var name = "Scanned Contact"
                    var phone = "+15550000"
                    var about = "Imported via vCard QR"
                    scannedText.lines().forEach { line ->
                        if (line.startsWith("FN:")) name = line.removePrefix("FN:").trim()
                        if (line.startsWith("TEL:")) phone = line.removePrefix("TEL:").trim()
                        if (line.startsWith("NOTE:")) about = line.removePrefix("NOTE:").trim()
                    }
                    onContactScanned(name, phone, about)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SamAccent),
                modifier = Modifier.testTag("import_scanned_contact_button"),
            ) {
                Text("Import Contact", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = sam.textMuted)
            }
        },
        containerColor = sam.panel,
    )
}

