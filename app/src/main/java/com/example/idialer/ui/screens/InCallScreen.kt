package com.example.idialer.ui.screens

import com.example.idialer.ui.components.CachedContactAvatar
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.telecom.Call
import android.telecom.VideoProfile
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.data.IDialerStore
import com.example.idialer.service.ActiveCallHolder
import com.example.idialer.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val GlassDarkBg = Brush.verticalGradient(
    colors = listOf(Color(0xFF0A3236), Color(0xFF144247), Color(0xFF10242A), Color(0xFF0B1114))
)

@Composable
fun InCallScreen(
    callerName: String,
    callerNumber: String,
    isIncoming: Boolean,
    glassIntensity: Float,
    onAddCall: () -> Unit,
    onEndCall: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val callState by ActiveCallHolder.callState.collectAsState()

    var answered by remember { mutableStateOf(!isIncoming) }
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }
    var onHold by remember { mutableStateOf(false) }
    var callEnded by remember { mutableStateOf(false) }
    var showHoldAssistBanner by remember { mutableStateOf(true) }
    var showKeypadOverlay by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var dtmfDigits by remember { mutableStateOf("") }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    val glassFill = Color.White.copy(alpha = (0.20f * glassIntensity).coerceIn(0.08f, 0.34f))
    val glassBorder = Color.White.copy(alpha = (0.30f * glassIntensity).coerceIn(0.10f, 0.45f))

    // Load custom Contact Poster bitmap if the user picked one
    val posterBitmap = remember(callerNumber) {
        IDialerStore.getContactPhoto(context, callerNumber)?.let { uriStr ->
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                    BitmapFactory.decodeStream(it)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    LaunchedEffect(callState) {
        if (callState == Call.STATE_DISCONNECTED && ActiveCallHolder.currentCall == null && !callEnded) {
            callEnded = true
            delay(700L)
            onEndCall()
        } else if (callState == Call.STATE_ACTIVE) {
            answered = true
        }
    }

    LaunchedEffect(answered, callState, onHold, callEnded) {
        if (answered && !onHold && !callEnded && (callState == Call.STATE_ACTIVE || ActiveCallHolder.currentCall == null)) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    val statusText = when {
        callEnded -> "Call Ended"
        !answered -> callerNumber
        onHold -> "On Hold"
        callState == Call.STATE_DIALING || callState == Call.STATE_CONNECTING -> "Calling…"
        else -> String.format("%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60)
    }

    Box(modifier = Modifier.fillMaxSize().background(GlassDarkBg)) {
        // Full-Screen Blurred Contact Poster Background
        if (posterBitmap != null) {
            Image(
                bitmap = posterBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(32.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(statusText, color = Color(0xCCFFFFFF), fontSize = 18.sp)
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ContactPhotoOrMonogram(name = callerName, number = callerNumber, sizeDp = 46)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (showKeypadOverlay && dtmfDigits.isNotEmpty()) dtmfDigits else callerName,
                        color = IOSWhite,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (!answered) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        ) {
                            Icon(Icons.Default.Alarm, "Remind Me", tint = IOSWhite, modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Remind Me", color = IOSWhite, fontSize = 14.sp)
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$callerNumber"))) }
                            }
                        ) {
                            Icon(Icons.Default.ChatBubble, "Message", tint = IOSWhite, modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Message", color = IOSWhite, fontSize = 14.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(36.dp))
                    SlideToAnswerBar(onAnswered = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        ActiveCallHolder.currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
                        answered = true
                    })
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (showMoreMenu) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(glassFill)
                                .border(BorderStroke(0.8.dp, glassBorder), RoundedCornerShape(22.dp))
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            GlassActionButton(
                                icon = Icons.Default.Pause,
                                label = if (onHold) "Resume" else "Hold Call",
                                active = onHold,
                                enabled = true,
                                glassFill = glassFill,
                                glassBorder = glassBorder,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onHold = !onHold
                                    if (onHold) ActiveCallHolder.currentCall?.hold()
                                    else ActiveCallHolder.currentCall?.unhold()
                                }
                            )
                            GlassActionButton(
                                icon = Icons.Default.PersonAdd,
                                label = "Add Call",
                                active = false,
                                enabled = true,
                                glassFill = glassFill,
                                glassBorder = glassBorder,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onAddCall()
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    } else if (showHoldAssistBanner && !showKeypadOverlay) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(glassFill)
                                .border(BorderStroke(0.8.dp, glassBorder), RoundedCornerShape(24.dp))
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (onHold) "Call On Hold" else "Hold This Call?", color = IOSWhite, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (onHold) "Tap Resume when ready." else "You'll be notified to pick up.", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (onHold) IOSWhite else glassFill)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onHold = !onHold
                                        if (onHold) ActiveCallHolder.currentCall?.hold()
                                        else ActiveCallHolder.currentCall?.unhold()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(if (onHold) "Resume" else "Hold", color = if (onHold) IOSBlack else IOSWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Icon(
                                Icons.Default.Close,
                                "Dismiss",
                                tint = Color(0xCCFFFFFF),
                                modifier = Modifier.size(20.dp).clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showHoldAssistBanner = false
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                    }

                    if (showKeypadOverlay) {
                        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("*", "0", "#")).forEach { row ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                row.forEach { digit ->
                                    Box(
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .background(glassFill)
                                            .border(BorderStroke(0.6.dp, glassBorder), CircleShape)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                dtmfDigits += digit
                                                ActiveCallHolder.currentCall?.playDtmfTone(digit[0])
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(digit, color = IOSWhite, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            GlassActionButton(
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                label = "Speaker",
                                active = speaker,
                                enabled = true,
                                glassFill = glassFill,
                                glassBorder = glassBorder,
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
                                glassFill = glassFill,
                                glassBorder = glassBorder,
                                onClick = {}
                            )
                            GlassActionButton(
                                icon = Icons.Default.MicOff,
                                label = "Mute",
                                active = muted,
                                enabled = true,
                                glassFill = glassFill,
                                glassBorder = glassBorder,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    muted = !muted
                                    ActiveCallHolder.setMuted(muted)
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                    }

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
                            glassFill = glassFill,
                            glassBorder = glassBorder,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showMoreMenu = !showMoreMenu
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
                                        callEnded = true
                                        onEndCall()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.CallEnd, "End", tint = IOSWhite, modifier = Modifier.size(32.dp))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("End", color = IOSWhite, fontSize = 13.sp)
                        }
                        GlassActionButton(
                            icon = Icons.Default.Dialpad,
                            label = if (showKeypadOverlay) "Hide" else "Keypad",
                            active = showKeypadOverlay,
                            enabled = true,
                            glassFill = glassFill,
                            glassBorder = glassBorder,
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
private fun GlassActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    glassFill: Color,
    glassBorder: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(if (!enabled) Color(0x16FFFFFF) else if (active) IOSWhite else glassFill)
                .border(BorderStroke(0.8.dp, if (enabled) glassBorder else Color(0x1FFFFFFF)), CircleShape)
                .clickable(enabled = enabled) { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = if (!enabled) Color(0x55FFFFFF) else if (active) IOSBlack else IOSWhite, modifier = Modifier.size(30.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(label, color = if (enabled) IOSWhite else Color(0x66FFFFFF), fontSize = 13.sp)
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
        Text("slide to answer", color = Color(0xFF1C1C1E), fontSize = 20.sp, modifier = Modifier.align(Alignment.Center).padding(start = 32.dp))
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .size(64.dp)
                .clip(CircleShape)
                .background(IOSWhite)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta -> offsetX = (offsetX + delta).coerceIn(0f, maxOffset) },
                    onDragStopped = {
                        if (offsetX >= maxOffset * 0.85f) onAnswered() else offsetX = 0f
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Call, "Answer", tint = Color(0xFF32D74B), modifier = Modifier.size(30.dp))
        }
    }
}
