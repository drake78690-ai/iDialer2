package com.example.idialer.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.idialer.data.IDialerStore
import com.example.idialer.ui.components.MonogramAvatar
import com.example.idialer.ui.theme.*
import kotlinx.coroutines.launch

data class DeviceContact(
    val id: String,
    val name: String,
    val number: String
)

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
        arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        ),
        null,
        null,
        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
    )

    cursor?.use {
        val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val numIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        while (it.moveToNext()) {
            val name = it.getString(nameIdx)?.trim().orEmpty().ifEmpty { "Unknown" }
            val number = it.getString(numIdx)?.trim().orEmpty()
            val key = "$name|${IDialerStore.normalizeNumber(number)}"
            if (number.isNotEmpty() && seen.add(key)) {
                result.add(DeviceContact(id = key, name = name, number = number))
            }
        }
    }
    return result
}

@Composable
fun ContactPhotoOrMonogram(name: String, number: String, sizeDp: Int) {
    val context = LocalContext.current
    val photoUriStr = remember(number) { IDialerStore.getContactPhoto(context, number) }
    val bitmap = remember(photoUriStr) {
        photoUriStr?.let { uriStr ->
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                    BitmapFactory.decodeStream(it)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(sizeDp.dp).clip(CircleShape)
        )
    } else {
        MonogramAvatar(name = name, size = sizeDp.dp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsScreen(
    onCall: (name: String, number: String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf(emptyList<DeviceContact>()) }
    var selectedForPhoto by remember { mutableStateOf<DeviceContact?>(null) }
    var photoRefresh by remember { mutableIntStateOf(0) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val target = selectedForPhoto
        if (uri != null && target != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            IDialerStore.setContactPhoto(context, target.number, uri)
            photoRefresh++
        }
        selectedForPhoto = null
    }

    LaunchedEffect(Unit) {
        contacts = loadDeviceContacts(context)
    }

    val filtered = remember(contacts, query) {
        if (query.isBlank()) contacts
        else contacts.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.number.contains(query, ignoreCase = true)
        }
    }

    val favorites = remember(filtered, photoRefresh) {
        filtered.filter { IDialerStore.isFavorite(context, it.number) }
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

    val alphabet = remember { ('A'..'Z').toList() + '#' }
    var scrubberHeightPx by remember { mutableIntStateOf(1) }
    var lastScrubbedLetter by remember { mutableStateOf<Char?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 28.dp, top = 16.dp)
        ) {
            Text("Contacts", color = IOSWhite, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = IOSGrayText, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(color = IOSWhite, fontSize = 16.sp),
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
                    // Pinned Favourites section at the top of Contacts
                    if (favorites.isNotEmpty()) {
                        stickyHeader(key = "header_fav") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xE6000000))
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Star, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("FAVOURITES", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        items(favorites, key = { "fav_${it.id}_$photoRefresh" }) { contact ->
                            ContactRow(
                                contact = contact,
                                onCall = { onCall(contact.name, contact.number) },
                                onPickPhoto = {
                                    selectedForPhoto = contact
                                    imagePicker.launch(arrayOf("image/*"))
                                }
                            )
                            HorizontalDivider(color = IOSSurface)
                        }
                    }

                    grouped.forEach { (letter, sectionItems) ->
                        stickyHeader(key = "header_$letter") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xE6000000))
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(letter.toString(), color = IOSGrayText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        items(sectionItems, key = { "${it.id}_$photoRefresh" }) { contact ->
                            ContactRow(
                                contact = contact,
                                onCall = { onCall(contact.name, contact.number) },
                                onPickPhoto = {
                                    selectedForPhoto = contact
                                    imagePicker.launch(arrayOf("image/*"))
                                }
                            )
                            HorizontalDivider(color = IOSSurface)
                        }
                    }
                }
            }
        }

        // Right-edge Alphabetical A–Z Quick-Scroll Scrubber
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
                            letterIndexMap[letter]?.let { targetIdx ->
                                scope.launch { listState.scrollToItem(targetIdx) }
                            }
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
                        letterIndexMap[ch]?.let { targetIdx ->
                            scope.launch { listState.scrollToItem(targetIdx) }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ContactRow(
    contact: DeviceContact,
    onCall: () -> Unit,
    onPickPhoto: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onCall()
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactPhotoOrMonogram(name = contact.name, number = contact.number, sizeDp = 40)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(contact.name, color = IOSWhite, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(contact.number, color = IOSGrayText, fontSize = 12.sp)
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPickPhoto()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.PhotoCamera, "Change Photo", tint = IOSBlue, modifier = Modifier.size(16.dp))
        }
    }
}
