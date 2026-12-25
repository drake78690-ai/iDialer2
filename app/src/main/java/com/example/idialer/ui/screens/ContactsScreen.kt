package com.example.idialer.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.idialer.data.IDialerStore
import com.example.idialer.ui.components.CachedContactAvatar
import com.example.idialer.ui.theme.IOSBlue
import com.example.idialer.ui.theme.IOSGrayText
import com.example.idialer.ui.theme.IOSWhite
import kotlinx.coroutines.launch

data class DeviceContact(val id: String, val name: String, val number: String)

private fun loadDeviceContacts(context: Context): List<DeviceContact> {
    val hasPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasPermission) return emptyList()

    val result = mutableListOf<DeviceContact>()
    val seen = mutableSetOf<String>()

    val cursor = context.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
        null, null, "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
    )

    cursor?.use {
        val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val numIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        while (it.moveToNext()) {
            val rawName = it.getString(nameIdx)?.trim().orEmpty().ifEmpty { "Unknown" }
            val number = it.getString(numIdx)?.trim().orEmpty()
            val name = IDialerStore.getNameOverride(context, number) ?: rawName
            val key = "$name|${IDialerStore.normalizeNumber(number)}"
            if (number.isNotEmpty() && seen.add(key)) {
                result.add(DeviceContact(id = key, name = name, number = number))
            }
        }
    }
    return result
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsScreen(
    isDark: Boolean = true,
    refreshKey: Int = 0,
    onOpenContactInfo: (name: String, number: String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf(emptyList<DeviceContact>()) }
    var favSet by remember { mutableStateOf(IDialerStore.getFavorites(context)) }

    LaunchedEffect(refreshKey) {
        contacts = loadDeviceContacts(context)
        favSet = IDialerStore.getFavorites(context)
    }

    val filtered = remember(contacts, query) {
        if (query.isBlank()) contacts
        else contacts.filter {
            it.name.contains(query, ignoreCase = true) || it.number.contains(query, ignoreCase = true)
        }
    }

    val favorites = remember(filtered, favSet) {
        filtered.filter { IDialerStore.isFavoriteInSet(favSet, it.number) }
    }

    val grouped = remember(filtered) {
        filtered.groupBy {
            val ch = it.name.firstOrNull()?.uppercaseChar() ?: '#'
            if (ch in 'A'..'Z') ch else '#'
        }.toSortedMap()
    }

    val letterIndexMap = remember(grouped, favorites) {
        val map = mutableMapOf<Char, Int>()
        var idx = if (favorites.isNotEmpty()) 1 + favorites.size else 0
        grouped.forEach { (letter, list) ->
            map[letter] = idx
            idx += 1 + list.size
        }
        map
    }

    val bg = if (isDark) Color.Black else Color(0xFFF2F2F7)
    val headerBg = if (isDark) Color(0xE6000000) else Color(0xE6F2F2F7)
    val textPrimary = if (isDark) IOSWhite else Color(0xFF1C1C1E)
    val dividerCol = if (isDark) Color(0xFF1C1C1E) else Color(0xFFDCDCE1)
    val searchBg = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)

    val alphabet = remember { ('A'..'Z').toList() + '#' }
    var scrubberHeightPx by remember { mutableIntStateOf(1) }
    var lastScrubbedLetter by remember { mutableStateOf<Char?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(bg).statusBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 28.dp, top = 16.dp)) {
            Text("Contacts", color = textPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(searchBg).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, null, tint = IOSGrayText, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(color = textPrimary, fontSize = 16.sp),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("Search", color = IOSGrayText, fontSize = 16.sp)
                        inner()
                    }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (grouped.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No contacts found.", color = IOSGrayText, fontSize = 14.sp)
                }
            } else {
                LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 110.dp)) {
                    if (favorites.isNotEmpty()) {
                        stickyHeader(key = "header_fav") {
                            Row(
                                modifier = Modifier.fillMaxWidth().background(headerBg).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Star, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("FAVOURITES", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        items(favorites, key = { "fav_${it.id}" }) { contact ->
                            ContactRow(contact, textPrimary, refreshKey) { onOpenContactInfo(contact.name, contact.number) }
                            HorizontalDivider(color = dividerCol)
                        }
                    }

                    grouped.forEach { (letter, sectionItems) ->
                        stickyHeader(key = "header_$letter") {
                            Box(modifier = Modifier.fillMaxWidth().background(headerBg).padding(vertical = 4.dp)) {
                                Text(letter.toString(), color = IOSGrayText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        items(sectionItems, key = { it.id }) { contact ->
                            ContactRow(contact, textPrimary, refreshKey) { onOpenContactInfo(contact.name, contact.number) }
                            HorizontalDivider(color = dividerCol)
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 4.dp, top = 80.dp, bottom = 100.dp)
                .width(20.dp)
                .onSizeChanged { scrubberHeightPx = it.height.coerceAtLeast(1) }
                .pointerInput(letterIndexMap) {
                    detectVerticalDragGestures(
                        onDragEnd = { lastScrubbedLetter = null },
                        onDragCancel = { lastScrubbedLetter = null }
                    ) { change, _ ->
                        val ratio = (change.position.y / scrubberHeightPx.toFloat()).coerceIn(0f, 0.999f)
                        val idx = (ratio * alphabet.size).toInt().coerceIn(0, alphabet.lastIndex)
                        val letter = alphabet[idx]
                        if (letter != lastScrubbedLetter) {
                            lastScrubbedLetter = letter
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            letterIndexMap[letter]?.let { scope.launch { listState.scrollToItem(it) } }
                        }
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            alphabet.forEach { ch ->
                Text(
                    text = ch.toString(),
                    color = if (letterIndexMap.containsKey(ch)) IOSBlue else Color(0x558E8E93),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        letterIndexMap[ch]?.let { scope.launch { listState.scrollToItem(it) } }
                    }
                )
            }
        }
    }
}

@Composable
private fun ContactRow(
    contact: DeviceContact,
    textPrimary: Color,
    refreshKey: Int,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CachedContactAvatar(name = contact.name, number = contact.number, sizeDp = 40, refreshKey = refreshKey)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(contact.name, color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(contact.number, color = IOSGrayText, fontSize = 12.sp)
        }
    }
}
