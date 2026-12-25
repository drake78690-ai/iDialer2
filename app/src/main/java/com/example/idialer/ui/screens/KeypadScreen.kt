package com.example.idialer.ui.screens

import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.provider.ContactsContract
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.data.IDialerStore
import com.example.idialer.ui.components.CachedContactAvatar
import com.example.idialer.ui.theme.IOSBlue
import com.example.idialer.ui.theme.IOSWhite

private data class KeypadButton(val digit: String, val letters: String, val tone: Int)

private val keypadRows = listOf(
    listOf(
        KeypadButton("1", "", ToneGenerator.TONE_DTMF_1),
        KeypadButton("2", "ABC", ToneGenerator.TONE_DTMF_2),
        KeypadButton("3", "DEF", ToneGenerator.TONE_DTMF_3)
    ),
    listOf(
        KeypadButton("4", "GHI", ToneGenerator.TONE_DTMF_4),
        KeypadButton("5", "JKL", ToneGenerator.TONE_DTMF_5),
        KeypadButton("6", "MNO", ToneGenerator.TONE_DTMF_6)
    ),
    listOf(
        KeypadButton("7", "PQRS", ToneGenerator.TONE_DTMF_7),
        KeypadButton("8", "TUV", ToneGenerator.TONE_DTMF_8),
        KeypadButton("9", "WXYZ", ToneGenerator.TONE_DTMF_9)
    ),
    listOf(
        KeypadButton("*", "", ToneGenerator.TONE_DTMF_S),
        KeypadButton("0", "+", ToneGenerator.TONE_DTMF_0),
        KeypadButton("#", "", ToneGenerator.TONE_DTMF_P)
    )
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadScreen(
    isDark: Boolean = true,
    glassIntensity: Float = 0.55f,
    simCount: Int = 1,
    selectedSimIndex: Int = 0,
    onSelectSim: (Int) -> Unit = {},
    onPlaceCall: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var number by remember { mutableStateOf("") }

    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 45) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { toneGenerator?.release() }
    }

    val matchedContactName = remember(number) {
        if (number.length >= 3) IDialerStore.lookupContactName(context, number) else null
    }

    val bg = if (isDark) Color.Black else Color(0xFFF2F2F7)
    val textPrimary = if (isDark) IOSWhite else Color(0xFF1C1C1E)
    val textSub = if (isDark) Color(0xFFD1D1D6) else Color(0xFF636366)

    // Memoized brushes for 120Hz scrolling/swiping
    val keyFillBrush = remember(isDark, glassIntensity) {
        if (isDark) {
            val a = (0.14f + 0.16f * glassIntensity).coerceIn(0.10f, 0.34f)
            Brush.verticalGradient(listOf(Color(0xFF2C2C2E).copy(alpha = a + 0.28f), Color(0xFF141416).copy(alpha = a + 0.42f)))
        } else {
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.92f), Color(0xFFE5E5EA).copy(alpha = 0.85f)))
        }
    }
    val specularRimBrush = remember(isDark, glassIntensity) {
        if (isDark) {
            val top = (0.35f + 0.40f * glassIntensity).coerceIn(0.25f, 0.80f)
            val bot = (0.18f + 0.28f * glassIntensity).coerceIn(0.12f, 0.50f)
            Brush.verticalGradient(listOf(Color.White.copy(alpha = top), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = bot)))
        } else {
            Brush.verticalGradient(listOf(Color.White, Color(0x22000000)))
        }
    }
    val glossyCallBrush = remember {
        Brush.verticalGradient(listOf(Color(0xFF56E878), Color(0xFF2FD158), Color(0xFF24B84A)))
    }

    val displayFontSize = when {
        number.length > 13 -> 24.sp
        number.length > 10 -> 29.sp
        else -> 36.sp
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .padding(horizontal = 28.dp)
            .padding(top = 24.dp, bottom = 104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().height(110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = number, color = textPrimary, fontSize = displayFontSize, fontWeight = FontWeight.Light, maxLines = 1)
            Spacer(modifier = Modifier.height(6.dp))
            if (matchedContactName != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(keyFillBrush)
                        .border(0.8.dp, specularRimBrush, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPlaceCall(number)
                        }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    CachedContactAvatar(name = matchedContactName, number = number, sizeDp = 24)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(matchedContactName, color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            } else if (number.isNotEmpty()) {
                Text(
                    text = "Add Number",
                    color = IOSBlue,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val intent = Intent(Intent.ACTION_INSERT).apply {
                            type = ContactsContract.Contacts.CONTENT_TYPE
                            putExtra(ContactsContract.Intents.Insert.PHONE, number)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
        }

        // Dual-SIM pill selector (shown only on Dual-SIM devices)
        if (simCount > 1) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isDark) Color(0xFF1C1C1E) else Color(0xFFE5E5EA))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                (0 until simCount).forEach { idx ->
                    val active = selectedSimIndex == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) IOSBlue else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectSim(idx)
                            }
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "SIM ${idx + 1}",
                            color = if (active) Color.White else textSub,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
            keypadRows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { key ->
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(keyFillBrush)
                                .border(1.dp, specularRimBrush, CircleShape)
                                .combinedClickable(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (IDialerStore.isDtmfToneEnabled(context)) {
                                            toneGenerator?.startTone(key.tone, 90)
                                        }
                                        number += key.digit
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (key.digit == "0") {
                                            number += "+"
                                        } else if (key.digit in "1".."9") {
                                            IDialerStore.getSpeedDial(context, key.digit)?.let { sdNum ->
                                                onPlaceCall(sdNum)
                                            }
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(key.digit, color = textPrimary, fontSize = 33.sp, fontWeight = FontWeight.Normal)
                                if (key.letters.isNotEmpty()) {
                                    Text(key.letters, color = textSub, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Spacer(modifier = Modifier.size(78.dp))
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .background(glossyCallBrush)
                        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent)), CircleShape)
                        .clickable {
                            if (number.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPlaceCall(number)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Call, "Call", tint = IOSWhite, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = {
                                if (number.isNotEmpty()) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    number = number.dropLast(1)
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                number = ""
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (number.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, "Delete", tint = textSub, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
    }
}
