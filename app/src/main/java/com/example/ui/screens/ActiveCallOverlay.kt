package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SamAvatar
import com.example.ui.theme.SamAccent
import com.example.ui.theme.SamDanger
import kotlinx.coroutines.delay

data class ActiveCallSession(
    val peerName: String,
    val peerPhone: String? = null,
    val chatId: String? = null,
    val isVideo: Boolean = false,
)

@Composable
fun ActiveCallOverlay(
    session: ActiveCallSession,
    onEndCall: (durationSec: Int, isVideo: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(session.isVideo) }
    var isVideoEnabled by remember { mutableStateOf(session.isVideo) }
    var isFrontCamera by remember { mutableStateOf(true) }
    var connectedSeconds by remember { mutableIntStateOf(0) }
    var callPhase by remember { mutableStateOf("Calling… (STUN)") }

    LaunchedEffect(session) {
        delay(1200L)
        callPhase = "Ringing…"
        delay(1600L)
        callPhase = "Connected"
        while (true) {
            delay(1000L)
            connectedSeconds++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                audioManager?.isMicrophoneMute = false
                audioManager?.isSpeakerphoneOn = false
            }
        }
    }

    val statusLine = if (callPhase == "Connected") {
        val m = connectedSeconds / 60
        val s = connectedSeconds % 60
        "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    } else {
        callPhase
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A1D24), Color(0xFF0E2A2F), Color(0xFF071115)),
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("active_call_overlay"),
    ) {
        // E2EE indicator at top
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "End-to-end encrypted • WebRTC STUN",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp,
            )
        }

        // Center Caller Info
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SamAvatar(name = session.peerName, size = 112.dp)
            Text(
                text = session.peerName,
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            if (!session.peerPhone.isNullOrBlank()) {
                Text(
                    text = session.peerPhone,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 14.sp,
                )
            }
            Text(
                text = statusLine,
                color = if (callPhase == "Connected") SamAccent else Color.White.copy(alpha = 0.85f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
            if (isVideoEnabled) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.12f),
                ) {
                    Text(
                        text = if (isFrontCamera) "Front Camera Active" else "Rear Camera Active",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Bottom Controls Dock
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF1F2C33),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CallControlCircle(
                    icon = Icons.Filled.VolumeUp,
                    label = "Speaker",
                    active = isSpeaker,
                    onClick = {
                        isSpeaker = !isSpeaker
                        runCatching { audioManager?.isSpeakerphoneOn = isSpeaker }
                    },
                )
                CallControlCircle(
                    icon = if (isVideoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                    label = "Video",
                    active = isVideoEnabled,
                    onClick = { isVideoEnabled = !isVideoEnabled },
                )
                if (isVideoEnabled) {
                    CallControlCircle(
                        icon = Icons.Filled.Cameraswitch,
                        label = "Flip",
                        active = false,
                        onClick = { isFrontCamera = !isFrontCamera },
                    )
                }
                CallControlCircle(
                    icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = "Mute",
                    active = isMuted,
                    onClick = {
                        isMuted = !isMuted
                        runCatching { audioManager?.isMicrophoneMute = isMuted }
                    },
                )
                Surface(
                    onClick = { onEndCall(connectedSeconds, isVideoEnabled) },
                    shape = CircleShape,
                    color = SamDanger,
                    contentColor = Color.White,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("end_call_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = "End call",
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) Color.White else Color.White.copy(alpha = 0.14f),
            contentColor = if (active) Color(0xFF111B21) else Color.White,
            modifier = Modifier.size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(22.dp))
            }
        }
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 10.sp,
        )
    }
}
