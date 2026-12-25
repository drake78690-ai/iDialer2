package com.example.idialer.ui.screens

import android.content.Intent
import android.provider.ContactsContract
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import com.example.idialer.ui.components.MonogramAvatar
import com.example.idialer.ui.theme.*

private data class KeypadButton(val digit: String, val letters: String)

private val keypadRows = listOf(
    listOf(KeypadButton("1", ""), KeypadButton("2", "ABC"), KeypadButton("3", "DEF")),
    listOf(KeypadButton("4", "GHI"), KeypadButton("5", "JKL"), KeypadButton("6", "MNO")),
    listOf(KeypadButton("7", "PQRS"), KeypadButton("8", "TUV"), KeypadButton("9", "WXYZ")),
    listOf(KeypadButton("*", ""), KeypadButton("0", "+"), KeypadButton("#", ""))
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadScreen(
    glassIntensity: Float = 0.55f,
    onPlaceCall: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var number by remember { mutableStateOf("") }

    val matchedContactName = remember(number) {
        if (number.length >= 3) IDialerStore.lookupContactName(context, number) else null
    }

    val keyFillAlpha = (0.14f + 0.16f * glassIntensity).coerceIn(0.10f, 0.34f)
    val rimTopAlpha = (0.35f + 0.40f * glassIntensity).coerceIn(0.25f, 0.80f)
    val rimBottomAlpha = (0.18f + 0.28f * glassIntensity).coerceIn(0.12f, 0.50f)

    val keyFillBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF2C2C2E).copy(alpha = keyFillAlpha + 0.28f),
            Color(0xFF141416).copy(alpha = keyFillAlpha + 0.42f)
        )
    )
    val specularRimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = rimTopAlpha),
            Color.White.copy(alpha = 0.04f),
            Color.White.copy(alpha = rimBottomAlpha)
        )
    )
    val glossyCallBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF56E878),
            Color(0xFF2FD158),
            Color(0xFF24B84A)
        )
    )

    val displayFontSize = when {
        number.length > 13 -> 24.sp
        number.length > 10 -> 29.sp
        else -> 36.sp
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .padding(horizontal = 28.dp)
            .padding(top = 28.dp, bottom = 108.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top display + Live Contact Monogram & Name
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = number,
                color = IOSWhite,
                fontSize = displayFontSize,
                fontWeight = FontWeight.Light,
                maxLines = 1
            )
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
                    MonogramAvatar(name = matchedContactName, size = 24.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = matchedContactName,
                        color = IOSWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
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

        // Deep Dark-Glass Keypad Grid with Specular White Rim Borders
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            keypadRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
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
                                        number += key.digit
                                    },
                                    onLongClick = {
                                        if (key.digit == "0") {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            number += "+"
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = key.digit,
                                    color = IOSWhite,
                                    fontSize = 33.sp,
                                    fontWeight = FontWeight.Normal
                                )
                                if (key.letters.isNotEmpty()) {
                                    Text(
                                        text = key.letters,
                                        color = Color(0xFFD1D1D6),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.2.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Glossy Green Call + Backspace row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Spacer(modifier = Modifier.size(78.dp))
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .background(glossyCallBrush)
                        .border(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.55f), Color.Transparent)
                            ),
                            CircleShape
                        )
                        .clickable {
                            if (number.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPlaceCall(number)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Call",
                        tint = IOSWhite,
                        modifier = Modifier.size(34.dp)
                    )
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
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Delete",
                            tint = Color(0xFFB0B0B5),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}
