package com.example.idialer

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.graphics.Brush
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
import com.example.idialer.ui.theme.IDialerTheme
import com.example.idialer.ui.theme.IOSBlue
import com.example.idialer.ui.theme.IOSRed
import com.example.idialer.ui.theme.IOSWhite
import kotlinx.coroutines.launch

private enum class DialerTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Keypad("Keypad", Icons.Default.Dialpad),
    Recents("Recents", Icons.Default.History),
    Contacts("Contacts", Icons.Default.Person)
}

private data class ActiveCallState(val name: String, val number: String, val isIncoming: Boolean)

class MainActivity : ComponentActivity() {

    private val incomingCallState = mutableStateOf<ActiveCallState?>(null)
    private var simAccounts: List<PhoneAccountHandle> = emptyList()
    private var selectedSimIndex: Int = 0

    @OptIn(ExperimentalFoundationApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val permissions = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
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

        // Load Dual-SIM capable accounts
        simAccounts = runCatching {
            val tm = getSystemService(TelecomManager::class.java)
            tm?.callCapablePhoneAccounts ?: emptyList()
        }.getOrDefault(emptyList())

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
                val pagerState = rememberPagerState(initialPage = 0, pageCount = { DialerTab.entries.size })
                val scope = rememberCoroutineScope()

                var activeCall by incomingCallState
                var glassIntensity by remember { mutableFloatStateOf(IDialerStore.getGlassIntensity(context)) }
                var showSettings by remember { mutableStateOf(false) }
                var infoTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
                var hasUnreadMissed by remember { mutableStateOf(false) }
                var contactsRefresh by remember { mutableIntStateOf(0) }
                var simIdxState by remember { mutableIntStateOf(selectedSimIndex) }

                // Haptic tick & clear missed badge when settling on a tab
                LaunchedEffect(pagerState.settledPage) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (DialerTab.entries[pagerState.settledPage] == DialerTab.Recents) {
                        IDialerStore.markMissedSeen(context)
                        hasUnreadMissed = false
                    }
                }

                // Back button / swipe-back returns to Recents/Contacts instead of exiting the app
                BackHandler(enabled = showSettings || infoTarget != null) {
                    when {
                        showSettings -> showSettings = false
                        infoTarget != null -> infoTarget = null
                    }
                }

                val pillBorderBrush = remember(isDark, glassIntensity) {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = (0.34f + 0.28f * glassIntensity).coerceIn(0.20f, 0.65f)),
                            Color.White.copy(alpha = 0.08f),
                            Color.White.copy(alpha = 0.22f)
                        )
                    )
                }

                val call = activeCall
                when {
                    call != null -> InCallScreen(
                        callerName = call.name,
                        callerNumber = call.number,
                        isIncoming = call.isIncoming,
                        glassIntensity = glassIntensity,
                        onAddCall = {
                            activeCall = null
                            scope.launch { pagerState.animateScrollToPage(0) }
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
                            onDataChanged = { contactsRefresh++ },
                            onBack = { infoTarget = null }
                        )
                    }
                    else -> {
                        val rootBg = if (isDark) Color.Black else Color(0xFFF2F2F7)
                        Box(modifier = Modifier.fillMaxSize().background(rootBg)) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                when (DialerTab.entries[page]) {
                                    DialerTab.Keypad -> KeypadScreen(
                                        isDark = isDark,
                                        glassIntensity = glassIntensity,
                                        simCount = simAccounts.size,
                                        selectedSimIndex = simIdxState,
                                        onSelectSim = {
                                            simIdxState = it
                                            selectedSimIndex = it
                                        },
                                        onPlaceCall = { num ->
                                            placeRealCall(IDialerStore.lookupContactName(context, num) ?: num, num)
                                        }
                                    )
                                    DialerTab.Recents -> RecentsScreen(
                                        isDark = isDark,
                                        glassIntensity = glassIntensity,
                                        onCall = { name, num -> placeRealCall(name, num) },
                                        onOpenContactInfo = { name, num -> infoTarget = name to num },
                                        onMissedCountChanged = { hasUnreadMissed = it }
                                    )
                                    DialerTab.Contacts -> ContactsScreen(
                                        isDark = isDark,
                                        refreshKey = contactsRefresh,
                                        onOpenContactInfo = { name, num -> infoTarget = name to num }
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
                                    .border(0.7.dp, Color.White.copy(alpha = 0.28f * glassIntensity), CircleShape)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showSettings = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Tune, "Settings", tint = if (isDark) IOSWhite else Color.Black, modifier = Modifier.size(18.dp))
                            }

                            // Compact 3-Tab Floating Frosted-Glass Pill Bar
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(horizontal = 36.dp, vertical = 14.dp)
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(30.dp))
                                    .background(
                                        (if (isDark) Color(0xFF141416) else Color.White)
                                            .copy(alpha = (0.58f + 0.30f * glassIntensity).coerceIn(0.50f, 0.92f))
                                    )
                                    .border(0.9.dp, pillBorderBrush, RoundedCornerShape(30.dp))
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                DialerTab.entries.forEachIndexed { index, tab ->
                                    val selected = pagerState.currentPage == index
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(if (selected) (if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)) else Color.Transparent)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                scope.launch { pagerState.animateScrollToPage(index) }
                                            },
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box {
                                            Icon(
                                                tab.icon,
                                                tab.label,
                                                tint = if (selected) IOSBlue else (if (isDark) Color(0xFFD1D1D6) else Color(0xFF636366)),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            if (tab == DialerTab.Recents && hasUnreadMissed) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .align(Alignment.TopEnd)
                                                        .offset(x = 3.dp, y = (-2).dp)
                                                        .clip(CircleShape)
                                                        .background(IOSRed)
                                                )
                                            }
                                        }
                                        Text(
                                            tab.label,
                                            color = if (selected) IOSBlue else (if (isDark) Color(0xFFD1D1D6) else Color(0xFF636366)),
                                            fontSize = 10.sp,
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
        val extras = Bundle().apply {
            if (simAccounts.isNotEmpty()) {
                putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simAccounts[selectedSimIndex.coerceIn(0, simAccounts.lastIndex)])
            }
        }
        try {
            if (telecomManager != null) {
                telecomManager.placeCall(uri, extras)
                incomingCallState.value = ActiveCallState(name, number, isIncoming = false)
            } else {
                startActivity(Intent(Intent.ACTION_CALL, uri))
            }
        } catch (_: SecurityException) {
            startActivity(Intent(Intent.ACTION_CALL, uri))
        }
    }
}
