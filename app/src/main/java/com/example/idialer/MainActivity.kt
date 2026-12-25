package com.example.idialer

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.example.idialer.ui.screens.ContactsScreen
import com.example.idialer.ui.screens.InCallScreen
import com.example.idialer.ui.screens.KeypadScreen
import com.example.idialer.ui.screens.RecentsScreen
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
        super.onCreate(savedInstanceState)

        // 1. Request required phone/contacts/call-log permissions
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

        // 2. Ask ColorOS to set iDialer as the default phone app
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_DIALER) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
            ) {
                startActivityForResult(
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER),
                    102
                )
            }
        }

        handleCallIntent(intent)

        // 3. Load the app UI
        setContent {
            IDialerTheme {
                var currentTab by remember { mutableStateOf(DialerTab.Keypad) }
                var activeCall by incomingCallState

                val call = activeCall
                if (call != null) {
                    InCallScreen(
                        callerName = call.name,
                        callerNumber = call.number,
                        isIncoming = call.isIncoming,
                        onEndCall = { activeCall = null }
                    )
                } else {
                    Scaffold(
                        containerColor = IOSBlack,
                        bottomBar = {
                            NavigationBar(containerColor = IOSBlack) {
                                DialerTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = IOSBlue,
                                            selectedTextColor = IOSBlue,
                                            unselectedIconColor = IOSGrayText,
                                            unselectedTextColor = IOSGrayText,
                                            indicatorColor = IOSBlack
                                        )
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding)) {
                            when (currentTab) {
                                DialerTab.Keypad -> KeypadScreen(
                                    onPlaceCall = { num ->
                                        placeRealCall(num, num)
                                    }
                                )
                                DialerTab.Recents -> RecentsScreen(
                                    onCall = { name, num ->
                                        placeRealCall(name, num)
                                    },
                                    onSimulateIncoming = { name, num ->
                                        activeCall = ActiveCallState(name, num, isIncoming = true)
                                    }
                                )
                                DialerTab.Contacts -> ContactsScreen(
                                    onCall = { name, num ->
                                        placeRealCall(name, num)
                                    }
                                )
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
            val isIncoming = intent.getBooleanExtra("is_incoming", false)
            incomingCallState.value = ActiveCallState(
                name = number,
                number = number,
                isIncoming = isIncoming
            )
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
