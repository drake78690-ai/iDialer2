package com.example.idialer.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.*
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
import com.example.idialer.ui.theme.*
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
        arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE
        ),
        null,
        null,
        "${CallLog.Calls.DATE} DESC"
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
            val name = cached.ifEmpty { number }
            val type = it.getInt(typeIdx)
            val date = it.getLong(dateIdx)

            val last = raw.lastOrNull()
            if (last != null &&
                IDialerStore.normalizeNumber(last.number) == IDialerStore.normalizeNumber(number) &&
                last.type == type
            ) {
                raw[raw.lastIndex] = last.copy(count = last.count + 1)
            } else {
                raw.add(GroupedCallLog(id, name, number, type, 1, formatCallTime(date)))
            }
            limit++
        }
    }
    return raw
}

@Composable
fun RecentsScreen(
    glassIntensity: Float,
    onCall: (name: String, number: String) -> Unit,
    onSimulateIncoming: (name: String, number: String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var showMissedOnly by remember { mutableStateOf(false) }
    var callLogs by remember { mutableStateOf(emptyList<GroupedCallLog>()) }
    var selectedInfo by remember { mutableStateOf<GroupedCallLog?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val info = selectedInfo
        if (uri != null && info != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            IDialerStore.setContactPhoto(context, info.number, uri)
            refreshTick++
        }
    }

    LaunchedEffect(refreshTick) {
        callLogs = loadGroupedCallLogs(context)
    }

    val displayed = remember(callLogs, showMissedOnly) {
        if (showMissedOnly) callLogs.filter { it.type == CallLog.Calls.MISSED_TYPE }
        else callLogs
    }

    val glassFill = Color.White.copy(alpha = (0.12f * glassIntensity).coerceIn(0.05f, 0.25f))
    val glassBorder = Color.White.copy(alpha = (0.25f * glassIntensity).coerceIn(0.08f, 0.4f))
    val maxSwipePx = with(density) { 186.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IOSBlack)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                            .background(if (showMissedOnly == missedTab) IOSButton else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showMissedOnly = missedTab
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(label, color = IOSWhite, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Text(
                text = "Test Call",
                color = IOSBlue,
                fontSize = 14.sp,
                modifier = Modifier.clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSimulateIncoming("Test Caller", "+91 98765 43210")
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("Recents", color = IOSWhite, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        if (displayed.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (showMissedOnly) "No missed calls." else "No recent calls found.",
                    color = IOSGrayText,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                items(displayed, key = { "${it.id}_$refreshTick" }) { item ->
                    val isMissed = item.type == CallLog.Calls.MISSED_TYPE
                    val isOutgoing = item.type == CallLog.Calls.OUTGOING_TYPE
                    val blocked = IDialerStore.isBlocked(context, item.number)
                    var offsetX by remember { mutableFloatStateOf(0f) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        // Swipe-revealed actions behind row (Message | Block | Delete)
                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .width(186.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(IOSBlue)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        offsetX = 0f
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${item.number}"))
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.ChatBubble, "Message", tint = IOSWhite, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(Color(0xFF48484A))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        IDialerStore.toggleBlock(context, item.number)
                                        offsetX = 0f
                                        refreshTick++
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Block, "Block", tint = IOSWhite, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(IOSRed)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        runCatching {
                                            context.contentResolver.delete(
                                                CallLog.Calls.CONTENT_URI,
                                                "${CallLog.Calls._ID} = ?",
                                                arrayOf(item.id)
                                            )
                                        }
                                        callLogs = callLogs.filterNot { it.id == item.id }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Delete, "Delete", tint = IOSWhite, modifier = Modifier.size(18.dp))
                            }
                        }

                        // Foreground call log row
                        Row(
                            modifier = Modifier
                                .offset { IntOffset(offsetX.roundToInt(), 0) }
                                .fillMaxWidth()
                                .background(IOSBlack)
                                .draggable(
                                    orientation = Orientation.Horizontal,
                                    state = rememberDraggableState { delta ->
                                        offsetX = (offsetX + delta).coerceIn(-maxSwipePx, 0f)
                                    },
                                    onDragStopped = {
                                        offsetX = if (offsetX < -maxSwipePx * 0.35f) -maxSwipePx else 0f
                                    }
                                )
                                .clickable {
                                    if (offsetX < 0f) {
                                        offsetX = 0f
                                    } else {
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
                            ContactPhotoOrMonogram(name = item.name, number = item.number, sizeDp = 36)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val title = if (item.count > 1) "${item.name} (${item.count})" else item.name
                                Text(
                                    text = title,
                                    color = if (isMissed) IOSRed else IOSWhite,
                                    fontSize = 16.sp
                                )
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
                                imageVector = Icons.Default.Info,
                                contentDescription = "Info",
                                tint = IOSBlue,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedInfo = item
                                    }
                            )
                        }
                    }
                    HorizontalDivider(color = IOSSurface)
                }
            }
        }
    }

    // Frosted-Glass Contact Card Dialog (Info ⓘ button)
    selectedInfo?.let { info ->
        val blocked = IDialerStore.isBlocked(context, info.number)
        var notes by remember(info.number) {
            mutableStateOf(
                context.getSharedPreferences("idialer_prefs", Context.MODE_PRIVATE)
                    .getString("note_${IDialerStore.normalizeNumber(info.number)}", "") ?: ""
            )
        }

        AlertDialog(
            containerColor = Color(0xEB1C1C1E),
            onDismissRequest = { selectedInfo = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ContactPhotoOrMonogram(name = info.name, number = info.number, sizeDp = 44)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(info.name, color = IOSWhite, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(info.number, color = IOSGrayText, fontSize = 13.sp)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recent calls grouped: ${info.count}  •  Status: ${if (blocked) "Blocked" else "Allowed"}",
                        color = IOSGrayText,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = {
                            notes = it
                            context.getSharedPreferences("idialer_prefs", Context.MODE_PRIVATE)
                                .edit()
                                .putString("note_${IDialerStore.normalizeNumber(info.number)}", it)
                                .apply()
                        },
                        label = { Text("Notes", color = IOSGrayText) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = IOSWhite,
                            unfocusedTextColor = IOSWhite,
                            focusedBorderColor = IOSBlue,
                            unfocusedBorderColor = Color(0x44FFFFFF)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = { photoPicker.launch(arrayOf("image/*")) },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Change Contact Poster Photo", color = IOSBlue)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    IDialerStore.toggleBlock(context, info.number)
                    refreshTick++
                    selectedInfo = null
                }) {
                    Text(
                        text = if (blocked) "Unblock Caller" else "Block Caller",
                        color = if (blocked) IOSGreen else IOSRed
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedInfo = null }) {
                    Text("Close", color = IOSBlue)
                }
            }
        )
    }
}
