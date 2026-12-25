package com.example.idialer.ui.screens

import android.content.Intent
import android.net.Uri
import android.telecom.Call
import android.telecom.VideoProfile
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.service.ActiveCallHolder
import com.example.idialer.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val GlassFill = Color(0x2EFFFFFF)
private val GlassBorder = Color(0x40FFFFFF)
private val GlassCardFill = Color(0x26FFFFFF)
private val GlassDarkBg = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF0A3236),
        Color(0xFF144247),
        Color(0xFF10242A),
        Color(0xFF0B1114)
    )
)

@Composable
fun InCallScreen(
    callerName: String,
    callerNumber: String,
    isIncoming: Boolean,
    onEndCall: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val callState by ActiveCallHolder.callState.collectAsState()

    var answered by remember { mutableStateOf(!isIncoming) }
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }
    var onHold by remember { mutableStateOf(false) }
    var showHoldAssistBanner by remember { mutableStateOf(true) }
    var showKeypadOverlay by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showScreeningBanner by remember { mutableStateOf(false) }
    var dtmfDigits by remember { mutableStateOf("") }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(callState) {
        if (callState == Call.STATE_DISCONNECTED && ActiveCallHolder.currentCall == null) {
            onEndCall()
        } else if (callState == Call.STATE_ACTIVE) {
            answered = true
        }
    }

    LaunchedEffect(answered, callState, onHold) {
        if (answered && !onHold && (callState == Call.STATE_ACTIVE || ActiveCallHolder.currentCall == null)) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    val statusText = when {
        !answered -> callerNumber
        onHold -> "On Hold"
        callState == Call.STATE_DIALING || callState == Call.STATE_CONNECTING -> "Calling…"
        else -> {
            val mins = elapsedSeconds / 60
            val secs = elapsedSeconds % 60
            String.format("%02d:%02d", mins, secs)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GlassDarkBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Caller Header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = statusText,
                    color = Color(0xCCFFFFFF),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (showKeypadOverlay && dtmfDigits.isNotEmpty()) dtmfDigits else callerName,
                    color = IOSWhite,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!answered) {
                // Incoming Call Screen (Slide to Answer + optional Screening Card)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (showScreeningBanner) {
                        ScreeningCallBanner(
                            number = callerNumber,
                            onView = { showScreeningBanner = false }
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Alarm,
                                contentDescription = "Remind Me",
                                tint = IOSWhite,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Remind Me", color = IOSWhite, fontSize = 14.sp)
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                            Text("Message", color = IOSWhite, fontSize = 14.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(36.dp))

                    SlideToAnswerBar(
                        onAnswered = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            ActiveCallHolder.currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
                            answered = true
                        }
                    )
                }
            } else {
                // Active Call UI (iOS 26 Liquid Glass Style)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Optional Call Screening Banner preview
                    if (showScreeningBanner) {
                        ScreeningCallBanner(
                            number = callerNumber,
                            onView = { showScreeningBanner = false }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // Hold Assist Glass Card
                    if (showHoldAssistBanner && !showKeypadOverlay) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(GlassCardFill)
                                .border(BorderStroke(0.8.dp, GlassBorder), RoundedCornerShape(24.dp))
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (onHold) "Call On Hold" else "Hold This Call?",
                                    color = IOSWhite,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (onHold) "Tap Resume when ready." else "You'll be notified to pick up.",
                                    color = Color(0xCCFFFFFF),
                                    fontSize = 13.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (onHold) IOSWhite else GlassFill)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onHold = !onHold
                                        if (onHold) ActiveCallHolder.currentCall?.hold()
                                        else ActiveCallHolder.currentCall?.unhold()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = if (onHold) "Resume" else "Hold",
                                    color = if (onHold) IOSBlack else IOSWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = Color(0xCCFFFFFF),
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showHoldAssistBanner = false
                                    }
                            )
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                    }

                    // In-Call DTMF Keypad Overlay
                    if (showKeypadOverlay) {
                        val rows = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9"),
                            listOf("*", "0", "#")
                        )
                        rows.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                row.forEach { digit ->
                                    Box(
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .background(GlassFill)
                                            .border(BorderStroke(0.6.dp, GlassBorder), CircleShape)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                dtmfDigits += digit
                                                ActiveCallHolder.currentCall?.playDtmfTone(digit[0])
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = digit,
                                            color = IOSWhite,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    } else {
                        // Row 1: Speaker, FaceTime (disabled), Mute
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            GlassActionButton(
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                label = "Speaker",
                                active = speaker,
                                enabled = true,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    speaker = !speaker
                                    ActiveCallHolder.setSpeaker(speaker)
                                }
                            )
                            GlassActionButton(
                                icon = Icons.Default.Videocam,
                                label = "FaceTime",
                                active = false,
                                enabled = false,
                                onClick = {}
                            )
                            GlassActionButton(
                                icon = Icons.Default.MicOff,
                                label = "Mute",
                                active = muted,
                                enabled = true,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    muted = !muted
                                    ActiveCallHolder.setMuted(muted)
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                    }

                    // Row 2: More, End (Red Pill), Keypad
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top
                    ) {
                        GlassActionButton(
                            icon = Icons.Default.MoreHoriz,
                            label = "More",
                            active = showMoreMenu,
                            enabled = true,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showMoreMenu = !showMoreMenu
                                showScreeningBanner = showMoreMenu
                            }
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .width(88.dp)
                                    .height(70.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFFFF3B30))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        ActiveCallHolder.currentCall?.disconnect()
                                        onEndCall()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CallEnd,
                                    contentDescription = "End",
                                    tint = IOSWhite,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "End", color = IOSWhite, fontSize = 13.sp)
                        }

                        GlassActionButton(
                            icon = Icons.Default.Dialpad,
                            label = if (showKeypadOverlay) "Hide" else "Keypad",
                            active = showKeypadOverlay,
                            enabled = true,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showKeypadOverlay = !showKeypadOverlay
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreeningCallBanner(number: String, onView: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xE60D0F12))
            .border(BorderStroke(0.8.dp, Color(0x33FFFFFF)), RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Screening Call",
                    color = Color(0xFF32D74B),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = number,
                    color = IOSWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF2C2C2E))
                    .clickable { onView() }
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text("View", color = IOSWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "iDialer is asking the caller for their name and why they are calling.",
            color = Color(0xCCFFFFFF),
            fontSize = 13.sp
        )
    }
}

@Composable
private fun GlassActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val bgColor = when {
        !enabled -> Color(0x16FFFFFF)
        active -> IOSWhite
        else -> GlassFill
    }
    val tintColor = when {
        !enabled -> Color(0x55FFFFFF)
        active -> IOSBlack
        else -> IOSWhite
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(BorderStroke(0.8.dp, if (enabled) GlassBorder else Color(0x1FFFFFFF)), CircleShape)
                .clickable(enabled = enabled) { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tintColor,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = if (enabled) IOSWhite else Color(0x66FFFFFF),
            fontSize = 13.sp
        )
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
