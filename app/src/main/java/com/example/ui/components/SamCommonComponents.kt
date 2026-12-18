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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
