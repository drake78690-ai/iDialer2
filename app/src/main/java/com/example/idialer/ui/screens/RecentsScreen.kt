package com.example.idialer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.ui.components.MonogramAvatar
import com.example.idialer.ui.theme.*

data class RecentCall(
    val name: String,
    val number: String,
    val time: String,
    val isMissed: Boolean
)

private val sampleRecents = listOf(
    RecentCall("Aarav Sen", "+91 98300 11223", "10:15 AM", false),
    RecentCall("Riya Das", "+91 98301 44556", "Yesterday", true),
    RecentCall("Mom", "+91 98302 77889", "Yesterday", false),
    RecentCall("GNIDSR Office", "033 2553 1234", "Mon", true)
)

@Composable
fun RecentsScreen(
    onCall: (String, String) -> Unit,
    onSimulateIncoming: (String, String) -> Unit
) {
    var showMissedOnly by remember { mutableStateOf(false) }
    val filtered = if (showMissedOnly) sampleRecents.filter { it.isMissed } else sampleRecents

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IOSBlack)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recents",
                color = IOSWhite,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (showMissedOnly) "All" else "Missed",
                color = IOSBlue,
                fontSize = 16.sp,
                modifier = Modifier.clickable { showMissedOnly = !showMissedOnly }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn {
            items(filtered) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCall(item.name, item.number) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonogramAvatar(name = item.name, size = 40.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            color = if (item.isMissed) IOSRed else IOSWhite,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (item.isMissed) "Missed • ${item.number}" else item.number,
                            color = IOSGrayText,
                            fontSize = 14.sp
                        )
                    }
                    Text(
                        text = item.time,
                        color = IOSGrayText,
                        fontSize = 14.sp
                    )
                }
                HorizontalDivider(color = IOSButton, thickness = 0.5.dp)
            }
            item {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Test Incoming Slide-to-Answer",
                    color = IOSBlue,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clickable { onSimulateIncoming("Riya Das", "+91 98301 44556") }
                        .padding(vertical = 8.dp)
                )
            }
        }
    }
}