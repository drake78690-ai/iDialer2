package com.example.idialer.ui.screens

import android.content.Intent
import android.net.Uri
import android.telecom.Call
import android.telecom.VideoProfile
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.service.ActiveCallHolder
import com.example.idialer.ui.components.MonogramAvatar
import com.example.idialer.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun InCallScreen(
    callerName: String,
    callerNumber: String,
    isIncoming: Boolean,
    onEndCall: () -> Unit
) {
    val context = LocalContext.current
    val callState by ActiveCallHolder.callState.collectAsState()

    var answered by remember { mutableStateOf(!isIncoming) }
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }
    var aiTranslateOn by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    // Automatically close the call screen when the remote side hangs up
    LaunchedEffect(callState) {
        if (callState == Call.STATE_DISCONNECTED && ActiveCallHolder.currentCall == null) {
            onEndCall()
        } else if (callState == Call.STATE_ACTIVE) {
            answered = true
        }
    }

    // Real ticking call timer once the call is active
    LaunchedEffect(answered, callState) {
        if (answered && (callState == Call.STATE_ACTIVE || ActiveCallHolder.currentCall == null)) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    val statusText = when {
        !answered -> callerNumber
        callState == Call.STATE_DIALING || callState == Call.STATE_CONNECTING -> "Calling…"
        else -> {
            val mins = elapsedSeconds / 60
            val secs = elapsedSeconds % 60
            String.format("%02d:%02d", mins, secs)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1F1D21))
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(modifier = Modifier.height(32.dp))
            MonogramAvatar(name = callerName, size = 84.dp)
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = callerName,
                color = IOSWhite,
                fontSize = 32.sp,
                fontWeight = FontWeight.Normal
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = statusText,
                color = Color(0xFFD1D1D6),
                fontSize = 17.sp
            )

            if (answered && aiTranslateOn) {
                Spacer(modifier = Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(IOSSurface)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "AI Call Translate (Live)",
                        color = IOSBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Listening for speech to translate…",
                        color = IOSWhite,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Open ColorOS Translate →",
                        color = IOSGreen,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            val launch = context.packageManager
                                .getLaunchIntentForPackage("com.coloros.translate")
                                ?: Intent(Intent.ACTION_TRANSLATE)
                            runCatching { context.startActivity(launch) }
                        }
                    )
                }
            }
        }

        if (!answered) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = "Remind Me",
                            tint = IOSWhite,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Remind Me",
                            color = IOSWhite,
                            fontSize = 14.sp
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$callerNumber"))
                            runCatching { context.startActivity(smsIntent) }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubble,
                            contentDescription = "Message",
                            tint = IOSWhite,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Message",
                            color = IOSWhite,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))

                SlideToAnswerBar(
                    onAnswered = {
                        ActiveCallHolder.currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
                        answered = true
                    }
                )
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CallActionButton(
                        icon = Icons.Default.MicOff,
                        label = "Mute",
                        active = muted,
                        onClick = {
                            muted = !muted
                            ActiveCallHolder.setMuted(muted)
                        }
                    )
                    CallActionButton(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Speaker",
                        active = speaker,
                        onClick = {
                            speaker = !speaker
                            ActiveCallHolder.setSpeaker(speaker)
                        }
                    )
                    CallActionButton(
                        icon = Icons.Default.Translate,
                        label = "AI Translate",
                        active = aiTranslateOn,
                        onClick = { aiTranslateOn = !aiTranslateOn }
                    )
                }
                Spacer(modifier = Modifier.height(40.dp))
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(IOSRed)
                        .clickable {
                            ActiveCallHolder.currentCall?.disconnect()
                            onEndCall()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "End Call",
                        tint = IOSWhite,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CallActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (active) IOSWhite else IOSButton)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) IOSBlack else IOSWhite,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = label, color = IOSWhite, fontSize = 12.sp)
    }
}

@Composable
private fun SlideToAnswerBar(onAnswered: () -> Unit) {
    val density = LocalDensity.current
    val thumbSizePx = with(density) { 64.dp.toPx() }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    val maxOffset = (trackWidthPx - thumbSizePx - with(density) { 12.dp.toPx() }).coerceAtLeast(1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(CircleShape)
            .background(Color(0xB8C7C5C8))
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .padding(6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = "slide to answer",
            color = Color(0xFF1C1C1E),
            fontSize = 20.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = 32.dp)
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .size(64.dp)
                .clip(CircleShape)
                .background(IOSWhite)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        offsetX = (offsetX + delta).coerceIn(0f, maxOffset)
                    },
                    onDragStopped = {
                        if (offsetX >= maxOffset * 0.85f) {
                            onAnswered()
                        } else {
                            offsetX = 0f
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Call,
                contentDescription = "Answer",
                tint = Color(0xFF32D74B),
                modifier = Modifier.size(30.dp)
            )
        }
    }
}
