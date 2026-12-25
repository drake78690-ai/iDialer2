package com.example.idialer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val IOSBlack = Color(0xFF000000)
val IOSSurface = Color(0xFF1C1C1E)
val IOSButton = Color(0xFF2C2C2E)
val IOSButtonPressed = Color(0xFF48484A)
val IOSGreen = Color(0xFF34C759)
val IOSRed = Color(0xFFFF3B30)
val IOSBlue = Color(0xFF0A84FF)
val IOSGrayText = Color(0xFF8E8E93)
val IOSWhite = Color(0xFFFFFFFF)

private val DarkColors = darkColorScheme(
    background = IOSBlack,
    surface = IOSSurface,
    primary = IOSGreen,
    secondary = IOSBlue,
    error = IOSRed,
    onBackground = IOSWhite,
    onSurface = IOSWhite
)

@Composable
fun IDialerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}