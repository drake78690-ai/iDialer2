package com.example.idialer.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.ui.components.MonogramAvatar
import com.example.idialer.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun InCallScreen(
    callerName: String,
    callerNumber: String,
    isIncoming: Boolean,
    onEndCall: () -> Unit
) {
    val context = LocalContext.current
    var answered by remember { mutableStateOf(!isIncoming) }
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }
    var aiTranslateOn by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IOSBlack)
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(modifier = Modifier.height(24.dp))
            MonogramAvatar(name = callerName, size = 88.dp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = callerName,
                color = IOSWhite,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (!answered) "Incoming call • $callerNumber" else "00:12 • Active",
                color = IOSGrayText,
                fontSize = 16.sp
            )

            if (answered && aiTranslateOn) {
                Spacer(modifier = Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(IOSSurface)
                        .padding(14.dp),
                    horizontalAlignment = Alignment.Start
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
            SlideToAnswerBar(onAnswered = { answered = true })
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
                        onClick = { muted = !muted }
                    )
                    CallActionButton(
                        icon = Icons.Default.VolumeUp,
                        label = "Speaker",
                        active = speaker,
                        onClick = { speaker = !speaker }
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
                        .clickable { onEndCall() },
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
            .background(IOSSurface)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .padding(6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = "slide to answer",
            color = IOSGrayText,
            fontSize = 18.sp,
            modifier = Modifier.align(Alignment.Center)
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .size(64.dp)
                .clip(CircleShape)
                .background(IOSGreen)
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
                tint = IOSWhite,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}