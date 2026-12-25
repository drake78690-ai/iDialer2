package com.example.idialer

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.idialer.data.IDialerStore
import com.example.idialer.data.ThemeMode
import com.example.idialer.ui.screens.ContactInfoScreen
import com.example.idialer.ui.screens.ContactsScreen
import com.example.idialer.ui.screens.InCallScreen
import com.example.idialer.ui.screens.KeypadScreen
import com.example.idialer.ui.screens.RecentsScreen
import com.example.idialer.ui.screens.SettingsScreen
import com.example.idialer.ui.theme.*

private enum class DialerTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Keypad("Keypad", Icons.Default.Dialpad),
    Recents("Recents", Icons.Default.History),
    Contacts("Contacts", Icons.Default.Person)
}

private data class ActiveCallState(
    val name: String,
    val number: String,
    val isIncoming: Boolean
)

class MainActivity : ComponentActivity() {

    private val incomingCallState = mutableStateOf<ActiveCallState?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val permissions = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        requestPermissions(permissions.toTypedArray(), 101)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_DIALER) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
            ) {
                startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER), 102)
            }
        }

        handleCallIntent(intent)

        setContent {
            val context = this
            val systemDark = isSystemInDarkTheme()
            var themeMode by remember { mutableStateOf(IDialerStore.getThemeMode(context)) }
            val isDark = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            IDialerTheme {
                val haptic = LocalHapticFeedback.current
                var currentTab by remember { mutableStateOf(DialerTab.Keypad) }
                var activeCall by incomingCallState
                var glassIntensity by remember { mutableFloatStateOf(IDialerStore.getGlassIntensity(context)) }
                var showSettings by remember { mutableStateOf(false) }
                var infoTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

                val call = activeCall
                when {
                    call != null -> InCallScreen(
                        callerName = call.name,
                        callerNumber = call.number,
                        isIncoming = call.isIncoming,
                        glassIntensity = glassIntensity,
                        onAddCall = {
                            activeCall = null
                            currentTab = DialerTab.Keypad
                        },
                        onEndCall = { activeCall = null }
                    )
                    showSettings -> SettingsScreen(
                        isDark = isDark,
                        themeMode = themeMode,
                        glassIntensity = glassIntensity,
                        onThemeModeChange = {
                            themeMode = it
                            IDialerStore.setThemeMode(context, it)
                        },
                        onGlassIntensityChange = {
                            glassIntensity = it
                            IDialerStore.setGlassIntensity(context, it)
                        },
                        onBack = { showSettings = false }
                    )
                    infoTarget != null -> {
                        val (tName, tNum) = infoTarget!!
                        ContactInfoScreen(
                            name = tName,
                            number = tNum,
                            isDark = isDark,
                            onCall = { n, num ->
                                infoTarget = null
                                placeRealCall(n, num)
                            },
                            onBack = { infoTarget = null }
                        )
                    }
                    else -> {
                        val rootBg = if (isDark) IOSBlack else Color(0xFFF2F2F7)
                        Box(modifier = Modifier.fillMaxSize().background(rootBg)) {
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = {
                                    val forward = targetState.ordinal >= initialState.ordinal
                                    (fadeIn() + slideInHorizontally { if (forward) it / 6 else -it / 6 }) togetherWith
                                        (fadeOut() + slideOutHorizontally { if (forward) -it / 6 else it / 6 })
                                },
                                label = "tab_transition"
                            ) { tab ->
                                when (tab) {
                                    DialerTab.Keypad -> KeypadScreen(
                                        glassIntensity = glassIntensity,
                                        onPlaceCall = { num ->
                                            placeRealCall(
                                                IDialerStore.lookupContactName(context, num) ?: num,
                                                num
                                            )
                                        }
                                    )
                                    DialerTab.Recents -> RecentsScreen(
                                        glassIntensity = glassIntensity,
                                        onCall = { name, num -> placeRealCall(name, num) },
                                        onOpenContactInfo = { name, num -> infoTarget = name to num }
                                    )
                                    DialerTab.Contacts -> ContactsScreen(
                                        onCall = { name, num -> placeRealCall(name, num) }
                                    )
                                }
                            }

                            // Top-right Settings Gear Button
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(top = 12.dp, end = 16.dp)
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background((if (isDark) Color.White else Color.Black).copy(alpha = 0.14f * glassIntensity))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.25f * glassIntensity), CircleShape)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showSettings = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Tune,
                                    "Settings",
                                    tint = if (isDark) IOSWhite else Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // Floating Frosted-Glass Bottom Navigation Pill
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(horizontal = 24.dp, vertical = 18.dp)
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(
                                        (if (isDark) Color(0xFF1C1C1E) else Color.White)
                                            .copy(alpha = (0.45f + 0.42f * glassIntensity).coerceIn(0.4f, 0.92f))
                                    )
                                    .border(
                                        0.8.dp,
                                        Color.White.copy(alpha = (0.18f + 0.22f * glassIntensity).coerceIn(0.1f, 0.45f)),
                                        RoundedCornerShape(32.dp)
                                    )
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                DialerTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                currentTab = tab
                                            }
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            tab.icon,
                                            tab.label,
                                            tint = if (selected) IOSBlue else IOSGrayText,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            tab.label,
                                            color = if (selected) IOSBlue else IOSGrayText,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleCallIntent(intent)
    }

    private fun handleCallIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("show_call_screen", false) == true) {
            val number = intent.getStringExtra("caller_number") ?: "Unknown"
            val name = intent.getStringExtra("caller_name")
                ?: IDialerStore.lookupContactName(this, number)
                ?: number
            val isIncoming = intent.getBooleanExtra("is_incoming", false)
            incomingCallState.value = ActiveCallState(name, number, isIncoming)
        }
    }

    private fun placeRealCall(name: String, rawNumber: String) {
        val number = rawNumber.trim()
        if (number.isEmpty()) return

        val hasCallPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCallPermission) {
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), 101)
            return
        }

        val uri = Uri.fromParts("tel", number, null)
        val telecomManager = getSystemService(TelecomManager::class.java)
        try {
            if (telecomManager != null) {
                telecomManager.placeCall(uri, Bundle())
                incomingCallState.value = ActiveCallState(name, number, isIncoming = false)
            } else {
                startActivity(Intent(Intent.ACTION_CALL, uri))
            }
        } catch (_: SecurityException) {
            startActivity(Intent(Intent.ACTION_CALL, uri))
        }
    }
}
