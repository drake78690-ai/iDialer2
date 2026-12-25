package com.example.idialer.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.data.IDialerStore
import com.example.idialer.ui.theme.IOSBlue
import com.example.idialer.ui.theme.IOSGreen
import com.example.idialer.ui.theme.IOSRed

private data class ContactDetails(
    val birthday: String?,
    val hasWhatsApp: Boolean
)

private fun loadExtraContactDetails(context: Context, number: String): ContactDetails {
    var birthday: String? = null
    var hasWhatsApp = false
    runCatching {
        val lookupUri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        val contactId = context.contentResolver.query(
            lookupUri,
            arrayOf(ContactsContract.PhoneLookup._ID),
            null,
            null,
            null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

        if (contactId != null) {
            // Birthday
            birthday = context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Event.START_DATE),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ? AND ${ContactsContract.CommonDataKinds.Event.TYPE} = ?",
                arrayOf(
                    contactId,
                    ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY.toString()
                ),
                null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

            // WhatsApp presence
            hasWhatsApp = context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(contactId, "vnd.android.cursor.item/vnd.com.whatsapp.profile"),
                null
            )?.use { c -> c.moveToFirst() } ?: false
        }
    }
    return ContactDetails(birthday, hasWhatsApp)
}

@Composable
fun ContactInfoScreen(
    name: String,
    number: String,
    isDark: Boolean,
    onCall: (name: String, number: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val bg = if (isDark) Color(0xFF0B0B0D) else Color(0xFFF2F2F7)
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color.White
    val primaryText = if (isDark) Color.White else Color(0xFF1C1C1E)
    val secondaryText = if (isDark) Color(0xFF8E8E93) else Color(0xFF636366)
    val borderCol = if (isDark) Color(0x26FFFFFF) else Color(0x18000000)

    var refresh by remember { mutableIntStateOf(0) }
    var blocked by remember(number, refresh) { mutableStateOf(IDialerStore.isBlocked(context, number)) }
    var notes by remember(number) { mutableStateOf(IDialerStore.getNote(context, number)) }
    var ringtoneUriStr by remember(number, refresh) { mutableStateOf(IDialerStore.getContactRingtone(context, number)) }
    val details = remember(number) { loadExtraContactDetails(context, number) }

    val ringtoneTitle = remember(ringtoneUriStr) {
        ringtoneUriStr?.let {
            runCatching { RingtoneManager.getRingtone(context, Uri.parse(it))?.getTitle(context) }.getOrNull()
        } ?: "Default Ringtone"
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            IDialerStore.setContactPhoto(context, number, uri)
            refresh++
        }
    }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val picked: Uri? = res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            IDialerStore.setContactRingtone(context, number, picked)
            refresh++
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = IOSBlue)
            }
            Text("Contact Info", color = primaryText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(12.dp))
        key(refresh) {
            ContactPhotoOrMonogram(name = name, number = number, sizeDp = 92)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(name, color = primaryText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(number, color = secondaryText, fontSize = 15.sp)

        Spacer(modifier = Modifier.height(20.dp))

        // Quick Action Buttons (Call | Message | WhatsApp | Photo)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoActionChip(Icons.Default.Call, "Call", IOSGreen, cardBg, borderCol, Modifier.weight(1f)) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onCall(name, number)
            }
            InfoActionChip(Icons.Default.ChatBubble, "Message", IOSBlue, cardBg, borderCol, Modifier.weight(1f)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))) }
            }
            InfoActionChip(Icons.Default.PhotoCamera, "Photo", IOSBlue, cardBg, borderCol, Modifier.weight(1f)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                photoPicker.launch(arrayOf("image/*"))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // WhatsApp & Birthday Info Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(0.6.dp, borderCol, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Cake, "Birthday", tint = IOSBlue, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text("Birthday: ${details.birthday ?: "Not saved"}", color = primaryText, fontSize = 15.sp)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val cleaned = IDialerStore.normalizeNumber(number).removePrefix("+")
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleaned")))
                        }
                    }
            ) {
                Icon(Icons.Default.ChatBubble, "WhatsApp", tint = IOSGreen, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (details.hasWhatsApp) "Open WhatsApp Chat" else "Message on WhatsApp",
                    color = IOSGreen,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Custom Ringtone Selector Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(0.6.dp, borderCol, RoundedCornerShape(16.dp))
                .clickable {
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Ringtone for $name")
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        ringtoneUriStr?.let {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                        }
                    }
                    ringtonePicker.launch(intent)
                }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.MusicNote, "Ringtone", tint = IOSBlue, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Custom Ringtone", color = primaryText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(ringtoneTitle, color = secondaryText, fontSize = 13.sp)
            }
            Text("Change", color = IOSBlue, fontSize = 14.sp)
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Notes Card
        OutlinedTextField(
            value = notes,
            onValueChange = {
                notes = it
                IDialerStore.setNote(context, number, it)
            },
            label = { Text("Notes", color = secondaryText) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = primaryText,
                unfocusedTextColor = primaryText,
                focusedBorderColor = IOSBlue,
                unfocusedBorderColor = borderCol
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Block / Unblock Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(0.6.dp, borderCol, RoundedCornerShape(16.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    blocked = IDialerStore.toggleBlock(context, number)
                }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Block, "Block", tint = if (blocked) IOSGreen else IOSRed, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (blocked) "Unblock Caller" else "Block Caller",
                color = if (blocked) IOSGreen else IOSRed,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun InfoActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    cardBg: Color,
    borderCol: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(0.6.dp, borderCol, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
