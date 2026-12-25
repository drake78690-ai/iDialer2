package com.example.idialer.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.data.IDialerStore
import com.example.idialer.ui.theme.IOSGreen
import com.example.idialer.ui.theme.IOSRed
import com.example.idialer.ui.theme.IOSWhite

private data class ExtraContactInfo(
    val birthday: String?,
    val email: String?,
    val hasWhatsApp: Boolean
)

private fun loadExtraContactInfo(context: Context, number: String): ExtraContactInfo {
    var birthday: String? = null
    var email: String? = null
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

            email = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
                "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
                arrayOf(contactId),
                null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

            hasWhatsApp = context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(contactId, "vnd.android.cursor.item/vnd.com.whatsapp.profile"),
                null
            )?.use { c -> c.moveToFirst() } ?: false
        }
    }
    return ExtraContactInfo(birthday, email, hasWhatsApp)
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
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var refresh by remember { mutableIntStateOf(0) }
    var blocked by remember(number, refresh) { mutableStateOf(IDialerStore.isBlocked(context, number)) }
    var favorite by remember(number, refresh) { mutableStateOf(IDialerStore.isFavorite(context, number)) }
    var notes by remember(number) { mutableStateOf(IDialerStore.getNote(context, number)) }
    var ringtoneUriStr by remember(number, refresh) { mutableStateOf(IDialerStore.getContactRingtone(context, number)) }
    val extra = remember(number) { loadExtraContactInfo(context, number) }

    val posterBitmap = remember(number, refresh) {
        IDialerStore.getContactPhoto(context, number)?.let { uriStr ->
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                    BitmapFactory.decodeStream(it)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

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

    val ambientBg = Brush.verticalGradient(
        colors = listOf(Color(0xFF666B82), Color(0xFF4A4166), Color(0xFF28223C), Color(0xFF191628))
    )
    val glassCardBg = Color(0xFF2D2745).copy(alpha = 0.62f)
    val glassCardBorder = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f))
    )
    val waCleanNumber = IDialerStore.normalizeNumber(number).removePrefix("+")

    Box(modifier = Modifier.fillMaxSize().background(ambientBg)) {
        if (posterBitmap != null) {
            Image(
                bitmap = posterBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(36.dp)
            )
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
            // Top bar: Back arrow + frosted "Edit" pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBack()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = IOSWhite, modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            photoPicker.launch(arrayOf("image/*"))
                        }
                        .padding(horizontal = 18.dp, vertical = 7.dp)
                ) {
                    Text("Edit", color = IOSWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Large Glass Monogram / Photo Avatar
            Box(
                modifier = Modifier
                    .size(168.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(
                        1.4.dp,
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.72f),
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = 0.40f)
                            )
                        ),
                        CircleShape
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        photoPicker.launch(arrayOf("image/*"))
                    },
                contentAlignment = Alignment.Center
            ) {
                if (posterBitmap != null) {
                    Image(
                        bitmap = posterBitmap,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                } else {
                    Text(
                        text = initialsOf(name),
                        color = IOSWhite,
                        fontSize = 68.sp,
                        fontWeight = FontWeight.Light
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(name, color = IOSWhite, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))

            // 4-Button Circular Action Row (Message | Call | Video | Mail)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ContactCircleAction(Icons.Default.ChatBubble, "Message", enabled = true) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))) }
                }
                ContactCircleAction(Icons.Default.Call, "Call", enabled = true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCall(name, number)
                }
                ContactCircleAction(Icons.Default.Videocam, "Video", enabled = true) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waCleanNumber")))
                    }
                }
                ContactCircleAction(Icons.Default.Email, "Mail", enabled = extra.email != null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    extra.email?.let { mail ->
                        runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$mail"))) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Mobile Number Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(glassCardBg)
                    .border(0.7.dp, glassCardBorder, RoundedCornerShape(18.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCall(name, number)
                    }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("mobile", color = Color(0xFFD1D1E0), fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(number, color = IOSWhite, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
                Icon(Icons.Default.Call, "Call", tint = IOSWhite, modifier = Modifier.size(20.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))

            // WhatsApp Section (Message | Voice Call | Video Call)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(glassCardBg)
                    .border(0.7.dp, glassCardBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text(
                    text = if (extra.hasWhatsApp) "WhatsApp" else "WhatsApp (Quick Actions)",
                    color = IOSGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WhatsAppChip(Icons.Default.ChatBubble, "Message", Modifier.weight(1f)) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waCleanNumber"))) }
                    }
                    WhatsAppChip(Icons.Default.Call, "Voice Call", Modifier.weight(1f)) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waCleanNumber"))) }
                    }
                    WhatsAppChip(Icons.Default.Videocam, "Video Call", Modifier.weight(1f)) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waCleanNumber"))) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Notes Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(glassCardBg)
                    .border(0.7.dp, glassCardBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text("Notes", color = Color(0xFFD1D1E0), fontSize = 13.sp)
                Spacer(modifier = Modifier.height(4.dp))
                BasicTextField(
                    value = notes,
                    onValueChange = {
                        notes = it
                        IDialerStore.setNote(context, number, it)
                    },
                    textStyle = LocalTextStyle.current.copy(color = IOSWhite, fontSize = 15.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Grouped Card: Share Contact | Add to Favourites
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(glassCardBg)
                    .border(0.7.dp, glassCardBorder, RoundedCornerShape(18.dp))
            ) {
                GlassRowAction("Share Contact") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "$name: $number")
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, "Share Contact")) }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f), modifier = Modifier.padding(horizontal = 18.dp))
                GlassRowAction(if (favorite) "Remove from Favourites" else "Add to Favourites") {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    favorite = IDialerStore.toggleFavorite(context, number)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Ringtone Card
            GlassRowAction(
                label = "Ringtone  •  $ringtoneTitle",
                cardBg = glassCardBg,
                cardBorder = glassCardBorder
            ) {
                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Ringtone for $name")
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
            GlassRowAction("Add as Downtime Contact", cardBg = glassCardBg, cardBorder = glassCardBorder) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            Spacer(modifier = Modifier.height(10.dp))
            GlassRowAction("Share My Location", cardBg = glassCardBg, cardBorder = glassCardBorder) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))) }
            }
            Spacer(modifier = Modifier.height(10.dp))
            GlassRowAction(
                label = if (blocked) "Unblock Contact" else "Block Contact",
                textColor = if (blocked) IOSGreen else IOSRed,
                cardBg = glassCardBg,
                cardBorder = glassCardBorder
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                blocked = IDialerStore.toggleBlock(context, number)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ContactCircleAction(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 0.22f else 0.10f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = if (enabled) IOSWhite else Color.White.copy(alpha = 0.4f), modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun WhatsAppChip(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .clickable { onClick() }
            .padding(vertical = 8.dp),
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
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(0.7.dp, cardBorder, RoundedCornerShape(18.dp))
    } else {
        Modifier.fillMaxWidth()
    }
    Box(
        modifier = mod
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(label, color = textColor, fontSize = 15.sp)
    }
}
