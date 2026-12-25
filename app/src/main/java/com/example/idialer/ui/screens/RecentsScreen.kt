package com.example.idialer.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.idialer.data.IDialerStore
import com.example.idialer.ui.components.CachedContactAvatar
import com.example.idialer.ui.theme.IOSBlue
import com.example.idialer.ui.theme.IOSGrayText
import com.example.idialer.ui.theme.IOSRed
import com.example.idialer.ui.theme.IOSWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class GroupedCallLog(
    val id: String,
    val name: String,
    val number: String,
    val type: Int,
    val count: Int,
    val dateMillis: Long,
    val formattedTime: String
)

private fun formatCallTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    val oneDay = 24 * 60 * 60 * 1000L
    return when {
        diff < oneDay -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
        diff < 7 * oneDay -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timestamp))
        else -> SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(timestamp))
    }
}

private fun loadGroupedCallLogs(context: Context): List<GroupedCallLog> {
    val hasPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CALL_LOG
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasPermission) return emptyList()

    val raw = mutableListOf<GroupedCallLog>()
    val cursor = context.contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        arrayOf(CallLog.Calls._ID, CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE),
        null, null, "${CallLog.Calls.DATE} DESC"
    )

    cursor?.use {
        val idIdx = it.getColumnIndex(CallLog.Calls._ID)
        val nameIdx = it.getColumnIndex(CallLog.Calls.CACHED_NAME)
        val numIdx = it.getColumnIndex(CallLog.Calls.NUMBER)
        val typeIdx = it.getColumnIndex(CallLog.Calls.TYPE)
        val dateIdx = it.getColumnIndex(CallLog.Calls.DATE)

        var limit = 0
        while (it.moveToNext() && limit < 150) {
            val id = it.getString(idIdx).orEmpty()
            val number = it.getString(numIdx)?.trim().orEmpty().ifEmpty { "Unknown" }
            val cached = it.getString(nameIdx)?.trim().orEmpty()
            val name = IDialerStore.getNameOverride(context, number) ?: cached.ifEmpty { number }
            val type = it.getInt(typeIdx)
            val date = it.getLong(dateIdx)

            val last = raw.lastOrNull()
            if (last != null &&
                IDialerStore.normalizeNumber(last.number) == IDialerStore.normalizeNumber(number) &&
                last.type == type
            ) {
                raw[raw.lastIndex] = last.copy(count = last.count + 1)
            } else {
                raw.add(GroupedCallLog(id, name, number, type, 1, date, formatCallTime(date)))
            }
            limit++
        }
    }
    return raw
}

@Composable
fun RecentsScreen(
    isDark: Boolean = true,
    glassIntensity: Float = 0.55f,
    onCall: (name: String, number: String) -> Unit,
    onOpenContactInfo: (name: String, number: String) -> Unit,
    onMissedCountChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var showMissedOnly by remember { mutableStateOf(false) }
    var callLogs by remember { mutableStateOf(emptyList<GroupedCallLog>()) }
    var blockedSet by remember { mutableStateOf(IDialerStore.getBlockedNumbers(context)) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var pendingBlock by remember { mutableStateOf<GroupedCallLog?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        val loaded = loadGroupedCallLogs(context)
        callLogs = loaded
        blockedSet = IDialerStore.getBlockedNumbers(context)
        val lastSeen = IDialerStore.getMissedSeenTimestamp(context)
        onMissedCountChanged(loaded.any { it.type == CallLog.Calls.MISSED_TYPE && it.dateMillis > lastSeen })
    }

    val displayed = remember(callLogs, showMissedOnly) {
        if (showMissedOnly) callLogs.filter { it.type == CallLog.Calls.MISSED_TYPE } else callLogs
    }

    val bg = if (isDark) Color.Black else Color(0xFFF2F2F7)
    val textPrimary = if (isDark) IOSWhite else Color(0xFF1C1C1E)
    val dividerCol = if (isDark) Color(0xFF1C1C1E) else Color(0xFFDCDCE1)
    val glassFill = (if (isDark) Color.White else Color.Black).copy(alpha = (0.12f * glassIntensity).coerceIn(0.05f, 0.22f))
    val glassBorder = (if (isDark) Color.White else Color.Black).copy(alpha = (0.20f * glassIntensity).coerceIn(0.06f, 0.35f))
    val maxSwipePx = with(density) { 186.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(glassFill)
                    .border(0.6.dp, glassBorder, RoundedCornerShape(10.dp))
                    .padding(2.dp)
            ) {
                listOf(false to "All", true to "Missed").forEach { (missedTab, label) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (showMissedOnly == missedTab) (if (isDark) Color(0xFF2C2C2E) else Color.White) else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showMissedOnly = missedTab
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(label, color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (callLogs.isNotEmpty()) {
                Text(
                    text = "Clear",
                    color = IOSRed,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showClearConfirm = true
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("Recents", color = textPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        if (displayed.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (showMissedOnly) "No missed calls." else "No recent calls found.", color = IOSGrayText, fontSize = 14.sp)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                items(displayed, key = { it.id }) { item ->
                    val isMissed = item.type == CallLog.Calls.MISSED_TYPE
                    val isOutgoing = item.type == CallLog.Calls.OUTGOING_TYPE
                    val blocked = IDialerStore.isBlockedInSet(blockedSet, item.number)
                    var offsetX by remember(item.id) { mutableFloatStateOf(0f) }

                    Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(186.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxHeight().background(IOSBlue).clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    offsetX = 0f
                                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${item.number}"))) }
                                },
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.ChatBubble, "Message", tint = IOSWhite, modifier = Modifier.size(18.dp)) }

                            Box(
                                modifier = Modifier.weight(1f).fillMaxHeight().background(Color(0xFF48484A)).clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    offsetX = 0f
                                    if (blocked) {
                                        IDialerStore.setBlocked(context, item.number, false)
                                        blockedSet = IDialerStore.getBlockedNumbers(context)
                                    } else {
                                        pendingBlock = item
                                    }
                                },
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.Block, "Block", tint = IOSWhite, modifier = Modifier.size(18.dp)) }

                            Box(
                                modifier = Modifier.weight(1f).fillMaxHeight().background(IOSRed).clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    runCatching {
                                        context.contentResolver.delete(CallLog.Calls.CONTENT_URI, "${CallLog.Calls._ID} = ?", arrayOf(item.id))
                                    }
                                    callLogs = callLogs.filterNot { it.id == item.id }
                                },
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.Delete, "Delete", tint = IOSWhite, modifier = Modifier.size(18.dp)) }
                        }

                        Row(
                            modifier = Modifier
                                .offset { IntOffset(offsetX.roundToInt(), 0) }
                                .fillMaxWidth()
                                .background(bg)
                                .draggable(
                                    orientation = Orientation.Horizontal,
                                    state = rememberDraggableState { delta -> offsetX = (offsetX + delta).coerceIn(-maxSwipePx, 0f) },
                                    onDragStopped = { offsetX = if (offsetX < -maxSwipePx * 0.35f) -maxSwipePx else 0f }
                                )
                                .clickable {
                                    if (offsetX < 0f) offsetX = 0f
                                    else {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onCall(item.name, item.number)
                                    }
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    blocked -> Icons.Default.Block
                                    isMissed -> Icons.Default.CallMissed
                                    isOutgoing -> Icons.Default.CallMade
                                    else -> Icons.Default.CallReceived
                                },
                                contentDescription = null,
                                tint = if (isMissed || blocked) IOSRed else IOSGrayText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            CachedContactAvatar(name = item.name, number = item.number, sizeDp = 36, refreshKey = refreshTick)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val title = if (item.count > 1) "${item.name} (${item.count})" else item.name
                                Text(title, color = if (isMissed) IOSRed else textPrimary, fontSize = 16.sp)
                                Text(
                                    text = when {
                                        blocked -> "Blocked • ${item.number}"
                                        isMissed -> "Missed • ${item.number}"
                                        isOutgoing -> "Outgoing • ${item.number}"
                                        else -> "Incoming • ${item.number}"
                                    },
                                    color = IOSGrayText,
                                    fontSize = 12.sp
                                )
                            }
                            Text(item.formattedTime, color = IOSGrayText, fontSize = 13.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Icon(
                                Icons.Default.Info,
                                "Contact Info",
                                tint = IOSBlue,
                                modifier = Modifier.size(22.dp).clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenContactInfo(item.name, item.number)
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = dividerCol)
                }
            }
        }
    }

    // Frosted-Glass Block Confirmation Warning Dialog
    pendingBlock?.let { target ->
        AlertDialog(
            containerColor = if (isDark) Color(0xF01C1C1E) else Color.White,
            onDismissRequest = { pendingBlock = null },
            title = { Text("Block ${target.name}?", color = textPrimary) },
            text = {
                Text(
                    "You will not receive phone calls from ${target.number}. You can unblock this number anytime in Settings or Contact Info.",
                    color = IOSGrayText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    IDialerStore.setBlocked(context, target.number, true)
                    blockedSet = IDialerStore.getBlockedNumbers(context)
                    pendingBlock = null
                }) {
                    Text("Block Contact", color = IOSRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBlock = null }) {
                    Text("Cancel", color = IOSBlue)
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            containerColor = if (isDark) Color(0xF01C1C1E) else Color.White,
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear All Recents?", color = textPrimary) },
            text = { Text("This will delete your recent call history from the phone.", color = IOSGrayText) },
            confirmButton = {
                TextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    runCatching { context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) }
                    callLogs = emptyList()
                    onMissedCountChanged(false)
                    showClearConfirm = false
                }) {
                    Text("Clear All", color = IOSRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = IOSBlue)
                }
            }
        )
    }
}
