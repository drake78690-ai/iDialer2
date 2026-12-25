package com.example.idialer

import android.os.Bundle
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IDialerTheme {
                var currentTab by remember { mutableStateOf(DialerTab.Keypad) }
                var activeCall by remember { mutableStateOf<ActiveCallState?>(null) }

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
                                        activeCall = ActiveCallState(num, num, isIncoming = false)
                                    }
                                )
                                DialerTab.Recents -> RecentsScreen(
                                    onCall = { name, num ->
                                        activeCall = ActiveCallState(name, num, isIncoming = false)
                                    },
                                    onSimulateIncoming = { name, num ->
                                        activeCall = ActiveCallState(name, num, isIncoming = true)
                                    }
                                )
                                DialerTab.Contacts -> ContactsScreen(
                                    onCall = { name, num ->
                                        activeCall = ActiveCallState(name, num, isIncoming = false)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}