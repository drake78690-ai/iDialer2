package com.example.idialer.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.idialer.ui.components.MonogramAvatar
import com.example.idialer.ui.theme.*

data class PhoneContact(
    val name: String,
    val number: String
)

private fun loadDeviceContacts(context: Context): List<PhoneContact> {
    val hasPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasPermission) return emptyList()

    val contacts = mutableListOf<PhoneContact>()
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
        val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        while (it.moveToNext()) {
            val name = it.getString(nameIndex)?.trim().orEmpty()
            val rawNumber = it.getString(numberIndex)?.trim().orEmpty()
            if (name.isNotEmpty() && rawNumber.isNotEmpty()) {
                val key = "$name|${rawNumber.replace(" ", "")}"
                if (seen.add(key)) {
                    contacts.add(PhoneContact(name, rawNumber))
                }
            }
        }
    }
    return contacts
}

@Composable
fun ContactsScreen(
    onCall: (name: String, number: String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf(emptyList<PhoneContact>()) }

    LaunchedEffect(Unit) {
        contacts = loadDeviceContacts(context)
    }

    val filtered = remember(contacts, searchQuery) {
        if (searchQuery.isBlank()) contacts
        else contacts.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.number.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IOSBlack)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Contacts",
            color = IOSWhite,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search", color = IOSGrayText) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = IOSSurface,
                unfocusedContainerColor = IOSSurface,
                focusedTextColor = IOSWhite,
                unfocusedTextColor = IOSWhite,
                focusedBorderColor = IOSSurface,
                unfocusedBorderColor = IOSSurface
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No contacts found. Make sure Contacts permission is allowed.",
                    color = IOSGrayText,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn {
                items(filtered) { contact ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCall(contact.name, contact.number) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonogramAvatar(name = contact.name, size = 40.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = contact.name,
                                color = IOSWhite,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Normal
                            )
                            Text(
                                text = contact.number,
                                color = IOSGrayText,
                                fontSize = 13.sp
                            )
                        }
                    }
                    HorizontalDivider(color = IOSSurface)
                }
            }
        }
    }
}
