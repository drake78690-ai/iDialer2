package com.example.idialer.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.idialer.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CallLogItem(
    val id: String,
    val name: String,
    val number: String,
    val type: Int,
    val timestamp: Long,
    val formattedTime: String
)

private fun formatCallTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    val oneDay = 24 * 60 * 60 * 1000L
    return if (diff < oneDay) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
    } else if (diff < 7 * oneDay) {
        SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timestamp))
    } else {
        SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(timestamp))
    }
}

private fun loadCallLogs(context: Context): List<CallLogItem> {
    val hasPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CALL_LOG
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasPermission) return emptyList()

    val logs = mutableListOf<CallLogItem>()
    val projection = arrayOf(
        CallLog.Calls._ID,
        CallLog.Calls.CACHED_NAME,
        CallLog.Calls.NUMBER,
        CallLog.Calls.TYPE,
        CallLog.Calls.DATE
    )

    val cursor = context.contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        projection,
        null,
        null,
        "${CallLog.Calls.DATE} DESC"
    )

    cursor?.use {
        val idIndex = it.getColumnIndex(CallLog.Calls._ID)
        val nameIndex = it.getColumnIndex(CallLog.Calls.CACHED_NAME)
        val numberIndex = it.getColumnIndex(CallLog.Calls.NUMBER)
        val typeIndex = it.getColumnIndex(CallLog.Calls.TYPE)
        val dateIndex = it.getColumnIndex(CallLog.Calls.DATE)

        var count = 0
        while (it.moveToNext() && count < 100) {
            val id = it.getString(idIndex).orEmpty()
            val rawNumber = it.getString(numberIndex)?.trim().orEmpty()
            val cachedName = it.getString(nameIndex)?.trim().orEmpty()
            val displayName = cachedName.ifEmpty { rawNumber.ifEmpty { "Unknown" } }
            val type = it.getInt(typeIndex)
            val date = it.getLong(dateIndex)

            logs.add(
                CallLogItem(
                    id = id,
                    name = displayName,
                    number = rawNumber.ifEmpty { "Unknown" },
                    type = type,
                    timestamp = date,
                    formattedTime = formatCallTime(date)
                )
            )
            count++
        }
    }
    return logs
}

@Composable
fun RecentsScreen(
    onCall: (name: String, number: String) -> Unit,
    onSimulateIncoming: (name: String, number: String) -> Unit
) {
    val context = LocalContext.current
    var showMissedOnly by remember { mutableStateOf(false) }
    var callLogs by remember { mutableStateOf(emptyList<CallLogItem>()) }

    LaunchedEffect(Unit) {
        callLogs = loadCallLogs(context)
    }

    val displayedLogs = remember(callLogs, showMissedOnly) {
        if (showMissedOnly) {
            callLogs.filter { it.type == CallLog.Calls.MISSED_TYPE }
        } else {
            callLogs
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IOSBlack)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(IOSSurface)
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (!showMissedOnly) IOSButton else IOSSurface)
                        .clickable { showMissedOnly = false }
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text("All", color = IOSWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (showMissedOnly) IOSButton else IOSSurface)
                        .clickable { showMissedOnly = true }
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text("Missed", color = IOSWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }

            Text(
                text = "Test Call",
                color = IOSBlue,
                fontSize = 14.sp,
                modifier = Modifier.clickable {
                    onSimulateIncoming("Test Caller", "+91 98765 43210")
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Recents",
            color = IOSWhite,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (displayedLogs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (showMissedOnly) "No missed calls."
                    else "No recent calls found. Make sure Call Logs permission is allowed.",
                    color = IOSGrayText,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn {
                items(displayedLogs, key = { it.id }) { item ->
                    val isMissed = item.type == CallLog.Calls.MISSED_TYPE
                    val isOutgoing = item.type == CallLog.Calls.OUTGOING_TYPE

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCall(item.name, item.number) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                isMissed -> Icons.Default.CallMissed
                                isOutgoing -> Icons.Default.CallMade
                                else -> Icons.Default.CallReceived
                            },
                            contentDescription = null,
                            tint = if (isMissed) IOSRed else IOSGrayText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                color = if (isMissed) IOSRed else IOSWhite,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Normal
                            )
                            Text(
                                text = when {
                                    isMissed -> "Missed • ${item.number}"
                                    isOutgoing -> "Outgoing • ${item.number}"
                                    else -> "Incoming • ${item.number}"
                                },
                                color = IOSGrayText,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = item.formattedTime,
                            color = IOSGrayText,
                            fontSize = 14.sp
                        )
                    }
                    HorizontalDivider(color = IOSSurface)
                }
            }
        }
    }
}
