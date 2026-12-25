package com.example.idialer.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.data.IDialerStore
import com.example.idialer.ui.components.ContactImageCache
import com.example.idialer.ui.theme.IOSBlue
import com.example.idialer.ui.theme.IOSGrayText
import com.example.idialer.ui.theme.IOSGreen
import com.example.idialer.ui.theme.IOSRed
import com.example.idialer.ui.theme.IOSWhite

private data class ExtraContactInfo(
    val birthday: String?,
    val email: String?,
    val hasWhatsApp: Boolean,
    val waVoiceDataId: Long?,
    val waVideoDataId: Long?
)

private fun loadExtraContactInfo(context: Context, number: String): ExtraContactInfo {
    var birthday: String? = null
    var email: String? = null
    var hasWhatsApp = false
    var waVoiceId: Long? = null
    var waVideoId: Long? = null

    runCatching {
        val lookupUri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        val contactId = context.contentResolver.query(lookupUri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

        if (contactId != null) {
            birthday = context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Event.START_DATE),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ? AND ${ContactsContract.CommonDataKinds.Event.TYPE} = ?",
                arrayOf(contactId, ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE, ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY.toString()),
                null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

            email = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
                "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
                arrayOf(contactId), null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID, ContactsContract.Data.MIMETYPE),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} LIKE ?",
                arrayOf(contactId, "vnd.android.cursor.item/vnd.com.whatsapp%"),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    val dataId = c.getLong(0)
                    when (c.getString(1)) {
                        "vnd.android.cursor.item/vnd.com.whatsapp.profile" -> hasWhatsApp = true
                        "vnd.android.cursor.item/vnd.com.whatsapp.voip.call" -> { hasWhatsApp = true; waVoiceId = dataId }
                        "vnd.android.cursor.item/vnd.com.whatsapp.video.call" -> { hasWhatsApp = true; waVideoId = dataId }
                    }
                }
            }
        }
    }
    return ExtraContactInfo(
        birthday = IDialerStore.getBirthdayOverride(context, number) ?: birthday,
        email = IDialerStore.getEmailOverride(context, number) ?: email,
        hasWhatsApp = hasWhatsApp,
        waVoiceDataId = waVoiceId,
        waVideoDataId = waVideoId
    )
}

private fun launchWhatsAppDirectCall(context: Context, dataId: Long?, mimeType: String, fallbackNumber: String) {
    val launched = if (dataId != null) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse("content://com.android.contacts/data/$dataId"), mimeType)
                setPackage("com.whatsapp")
            }
            context.startActivity(intent)
        }.isSuccess
    } else false

    if (!launched) {
        val clean = IDialerStore.normalizeNumber(fallbackNumber).removePrefix("+")
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$clean"))) }
    }
}

private fun initialsOf(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts.first().first()}${parts.last().first()}".uppercase()
    }
}

@Composable
fun ContactInfoScreen(
    name: String,
    number: String,
    isDark: Boolean,
    onCall: (name: String, number: String) -> Unit,
    onDataChanged: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var refresh by remember { mutableIntStateOf(0) }
    var displayName by remember(number, refresh) { mutableStateOf(IDialerStore.getNameOverride(context, number) ?: name) }
    var displayNumber by remember(number) { mutableStateOf(number) }
    var blocked by remember(displayNumber, refresh) { mutableStateOf(IDialerStore.isBlocked(context, displayNumber)) }
    var favorite by remember(displayNumber, refresh) { mutableStateOf(IDialerStore.isFavorite(context, displayNumber)) }
    var notes by remember(displayNumber, refresh) { mutableStateOf(IDialerStore.getNote(context, displayNumber)) }
    var ringtoneUriStr by remember(displayNumber, refresh) { mutableStateOf(IDialerStore.getContactRingtone(context, displayNumber)) }
    val extra = remember(displayNumber, refresh) { loadExtraContactInfo(context, displayNumber) }

    var showEditSheet by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }
    var showSpeedDialDialog by remember { mutableStateOf(false) }

    val photoUriStr = remember(displayNumber, refresh) { IDialerStore.getContactPhoto(context, displayNumber) }
    var posterBitmap by remember(photoUriStr, refresh) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(photoUriStr, refresh) {
        posterBitmap = if (photoUriStr != null) ContactImageCache.load(context, photoUriStr, 600) else null
    }

    val ringtoneTitle = remember(ringtoneUriStr) {
        ringtoneUriStr?.let {
            runCatching { RingtoneManager.getRingtone(context, Uri.parse(it))?.getTitle(context) }.getOrNull()
        } ?: "Default Ringtone"
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            IDialerStore.setContactPhoto(context, displayNumber, uri)
            refresh++
            onDataChanged()
        }
    }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val picked: Uri? = res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            IDialerStore.setContactRingtone(context, displayNumber, picked)
            refresh++
        }
    }

    val ambientBg = remember {
        Brush.verticalGradient(listOf(Color(0xFF666B82), Color(0xFF4A4166), Color(0xFF28223C), Color(0xFF191628)))
    }
    val glassCardBg = Color(0xFF2D2745).copy(alpha = 0.62f)
    val glassCardBorder = remember {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f)))
    }
    val waCleanNumber = IDialerStore.normalizeNumber(displayNumber).removePrefix("+")

    Box(modifier = Modifier.fillMaxSize().background(ambientBg)) {
        posterBitmap?.let { bmp ->
            Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(28.dp))
            Box(modifier = Modifier.fillMaxSize().background(Color(0x70151222)))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBack()
                    },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = IOSWhite, modifier = Modifier.size(20.dp)) }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showEditSheet = true
                        }
                        .padding(horizontal = 18.dp, vertical = 7.dp)
                ) { Text("Edit", color = IOSWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Large Glass Avatar / Photo
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(
                        1.4.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.72f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.40f))),
                        CircleShape
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showEditSheet = true
                    },
                contentAlignment = Alignment.Center
            ) {
                val bmp = posterBitmap
                if (bmp != null) {
                    Image(bitmap = bmp, contentDescription = displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                } else {
                    Text(initialsOf(displayName), color = IOSWhite, fontSize = 64.sp, fontWeight = FontWeight.Light)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(displayName, color = IOSWhite, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ContactCircleAction(Icons.Default.ChatBubble, "Message", true) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$displayNumber"))) }
                }
                ContactCircleAction(Icons.Default.Call, "Call", true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCall(displayName, displayNumber)
                }
                ContactCircleAction(Icons.Default.Videocam, "Video", true) {
                    launchWhatsAppDirectCall(context, extra.waVideoDataId, "vnd.android.cursor.item/vnd.com.whatsapp.video.call", displayNumber)
                }
                ContactCircleAction(Icons.Default.Email, "Mail", extra.email != null) {
                    extra.email?.let { runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$it"))) } }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Mobile Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(glassCardBg)
                    .border(0.7.dp, glassCardBorder, RoundedCornerShape(18.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCall(displayName, displayNumber)
                    }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("mobile", color = Color(0xFFD1D1E0), fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(displayNumber, color = IOSWhite, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
                Icon(Icons.Default.Call, "Call", tint = IOSWhite, modifier = Modifier.size(20.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))

            // WhatsApp Section (Message | Direct Voice Call | Direct Video Call)
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(glassCardBg).border(0.7.dp, glassCardBorder, RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text(if (extra.hasWhatsApp) "WhatsApp" else "WhatsApp (Quick Actions)", color = IOSGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WhatsAppChip(Icons.Default.ChatBubble, "Message", Modifier.weight(1f)) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waCleanNumber"))) }
                    }
                    WhatsAppChip(Icons.Default.Call, "Voice Call", Modifier.weight(1f)) {
                        launchWhatsAppDirectCall(context, extra.waVoiceDataId, "vnd.android.cursor.item/vnd.com.whatsapp.voip.call", displayNumber)
                    }
                    WhatsAppChip(Icons.Default.Videocam, "Video Call", Modifier.weight(1f)) {
                        launchWhatsAppDirectCall(context, extra.waVideoDataId, "vnd.android.cursor.item/vnd.com.whatsapp.video.call", displayNumber)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Notes Card
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(min = 82.dp).clip(RoundedCornerShape(18.dp)).background(glassCardBg).border(0.7.dp, glassCardBorder, RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text("Notes", color = Color(0xFFD1D1E0), fontSize = 13.sp)
                Spacer(modifier = Modifier.height(4.dp))
                BasicTextField(
                    value = notes,
                    onValueChange = { notes = it; IDialerStore.setNote(context, displayNumber, it) },
                    textStyle = LocalTextStyle.current.copy(color = IOSWhite, fontSize = 15.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Share | Add to Favourites | Assign Speed Dial
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(glassCardBg).border(0.7.dp, glassCardBorder, RoundedCornerShape(18.dp))
            ) {
                GlassRowAction("Share Contact") {
                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "$displayName: $displayNumber") }
                    runCatching { context.startActivity(Intent.createChooser(send, "Share Contact")) }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f), modifier = Modifier.padding(horizontal = 18.dp))
                GlassRowAction(if (favorite) "Remove from Favourites" else "Add to Favourites") {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    favorite = IDialerStore.toggleFavorite(context, displayNumber)
                    onDataChanged()
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f), modifier = Modifier.padding(horizontal = 18.dp))
                GlassRowAction("Assign Speed Dial (1–9)") { showSpeedDialDialog = true }
            }

            Spacer(modifier = Modifier.height(12.dp))

            GlassRowAction("Ringtone  •  $ringtoneTitle", cardBg = glassCardBg, cardBorder = glassCardBorder) {
                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Ringtone for $displayName")
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    ringtoneUriStr?.let { putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
                }
                ringtonePicker.launch(intent)
            }

            if (extra.birthday != null) {
                Spacer(modifier = Modifier.height(10.dp))
                GlassRowAction("Birthday  •  ${extra.birthday}", cardBg = glassCardBg, cardBorder = glassCardBorder) {}
            }

            Spacer(modifier = Modifier.height(10.dp))
            GlassRowAction(
                label = if (blocked) "Unblock Contact" else "Block Contact",
                textColor = if (blocked) IOSGreen else IOSRed,
                cardBg = glassCardBg,
                cardBorder = glassCardBorder
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (blocked) {
                    IDialerStore.setBlocked(context, displayNumber, false)
                    blocked = false
                } else {
                    showBlockConfirm = true
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Full Edit Contact Sheet (Name, Number, Email, Birthday, Notes, Change/Remove Photo)
    if (showEditSheet) {
        var editName by remember { mutableStateOf(displayName) }
        var editNumber by remember { mutableStateOf(displayNumber) }
        var editEmail by remember { mutableStateOf(extra.email ?: "") }
        var editBday by remember { mutableStateOf(extra.birthday ?: "") }
        var editNotes by remember { mutableStateOf(notes) }

        AlertDialog(
            containerColor = Color(0xF51C1C1E),
            onDismissRequest = { showEditSheet = false },
            title = { Text("Edit Contact", color = IOSWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { photoPicker.launch(arrayOf("image/*")) }) {
                            Text("Change Photo", color = IOSBlue)
                        }
                        if (photoUriStr != null) {
                            TextButton(onClick = {
                                photoUriStr.let { ContactImageCache.clearFor(it) }
                                IDialerStore.setContactPhoto(context, displayNumber, null)
                                refresh++
                                onDataChanged()
                            }) {
                                Text("Remove Photo", color = IOSRed)
                            }
                        }
                    }
                    EditField("Name", editName) { editName = it }
                    EditField("Phone Number", editNumber) { editNumber = it }
                    EditField("Email", editEmail) { editEmail = it }
                    EditField("Birthday", editBday) { editBday = it }
                    EditField("Notes", editNotes) { editNotes = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val targetNum = editNumber.trim().ifEmpty { displayNumber }
                    IDialerStore.saveContactOverrides(context, targetNum, editName, editEmail, editBday, editNotes)
                    displayName = editName.trim().ifEmpty { displayName }
                    displayNumber = targetNum
                    notes = editNotes
                    refresh++
                    onDataChanged()
                    showEditSheet = false
                }) { Text("Save", color = IOSBlue, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showEditSheet = false }) { Text("Cancel", color = IOSGrayText) }
            }
        )
    }

    // Block Confirmation Warning Dialog
    if (showBlockConfirm) {
        AlertDialog(
            containerColor = Color(0xF51C1C1E),
            onDismissRequest = { showBlockConfirm = false },
            title = { Text("Block $displayName?", color = IOSWhite) },
            text = { Text("You will not receive phone calls from $displayNumber.", color = IOSGrayText) },
            confirmButton = {
                TextButton(onClick = {
                    IDialerStore.setBlocked(context, displayNumber, true)
                    blocked = true
                    showBlockConfirm = false
                }) { Text("Block Contact", color = IOSRed, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirm = false }) { Text("Cancel", color = IOSBlue) }
            }
        )
    }

    // Speed Dial Assignment (1–9)
    if (showSpeedDialDialog) {
        AlertDialog(
            containerColor = Color(0xF51C1C1E),
            onDismissRequest = { showSpeedDialDialog = false },
            title = { Text("Assign Speed Dial Key", color = IOSWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { d ->
                                Box(
                                    modifier = Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF2C2C2E)).clickable {
                                        IDialerStore.setSpeedDial(context, d, displayNumber)
                                        showSpeedDialDialog = false
                                    },
                                    contentAlignment = Alignment.Center
                                ) { Text(d, color = IOSWhite, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialDialog = false }) { Text("Close", color = IOSBlue) }
            }
        )
    }
}

@Composable
private fun EditField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = IOSGrayText) },
        singleLine = label != "Notes",
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = IOSWhite,
            unfocusedTextColor = IOSWhite,
            focusedBorderColor = IOSBlue,
            unfocusedBorderColor = Color(0x44FFFFFF)
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ContactCircleAction(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = if (enabled) 0.22f else 0.10f)).clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = if (enabled) IOSWhite else Color.White.copy(alpha = 0.4f), modifier = Modifier.size(22.dp)) }
}

@Composable
private fun WhatsAppChip(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.10f)).clickable { onClick() }.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = IOSGreen, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(label, color = IOSWhite, fontSize = 11.sp)
    }
}

@Composable
private fun GlassRowAction(
    label: String,
    textColor: Color = IOSWhite,
    cardBg: Color? = null,
    cardBorder: Brush? = null,
    onClick: () -> Unit
) {
    val mod = if (cardBg != null && cardBorder != null) {
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg).border(0.7.dp, cardBorder, RoundedCornerShape(18.dp))
    } else Modifier.fillMaxWidth()
    Box(modifier = mod.clickable { onClick() }.padding(horizontal = 18.dp, vertical = 14.dp), contentAlignment = Alignment.CenterStart) {
        Text(label, color = textColor, fontSize = 15.sp)
    }
}
