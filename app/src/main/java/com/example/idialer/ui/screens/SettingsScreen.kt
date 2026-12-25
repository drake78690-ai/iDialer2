package com.example.idialer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.data.IDialerStore
import com.example.idialer.data.ThemeMode
import com.example.idialer.ui.theme.IOSBlue

@Composable
fun SettingsScreen(
    isDark: Boolean,
    themeMode: ThemeMode,
    glassIntensity: Float,
    onThemeModeChange: (ThemeMode) -> Unit,
    onGlassIntensityChange: (Float) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val bg = if (isDark) Color(0xFF0B0B0D) else Color(0xFFF2F2F7)
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color.White
    val primaryText = if (isDark) Color.White else Color(0xFF1C1C1E)
    val secondaryText = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
    val borderCol = if (isDark) Color(0x26FFFFFF) else Color(0x18000000)

    val blockedCount = IDialerStore.getBlockedNumbers(context).size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = IOSBlue)
            }
            Text("Settings", color = primaryText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Appearance: Dark / Light / System Default
        Text("APPEARANCE", color = secondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp, bottom = 6.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(0.6.dp, borderCol, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text("Theme Mode", color = primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = themeMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) (if (isDark) Color(0xFF48484A) else Color.White) else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onThemeModeChange(mode)
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (mode == ThemeMode.SYSTEM) "System" else mode.label,
                            color = if (selected) IOSBlue else primaryText,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Frosted Glass Slider
        Text("LIQUID GLASS", color = secondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp, bottom = 6.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(0.6.dp, borderCol, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text(
                text = "Frosted Glass Intensity: ${(glassIntensity * 100).toInt()}%",
                color = primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = glassIntensity,
                onValueChange = onGlassIntensityChange,
                valueRange = 0.15f..1.0f
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Privacy / Blocked summary
        Text("CALLS & PRIVACY", color = secondaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp, bottom = 6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(0.6.dp, borderCol, RoundedCornerShape(16.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Blocked Contacts", color = primaryText, fontSize = 16.sp)
            Text("$blockedCount", color = secondaryText, fontSize = 16.sp)
        }
    }
}
