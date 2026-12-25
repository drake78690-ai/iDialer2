package com.example.idialer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.idialer.ui.components.MonogramAvatar
import com.example.idialer.ui.theme.*

data class ContactItem(val name: String, val number: String)

private val sampleContacts = listOf(
    ContactItem("Aarav Sen", "+91 98300 11223"),
    ContactItem("Ananya Roy", "+91 98305 22334"),
    ContactItem("Mom", "+91 98302 77889"),
    ContactItem("Riya Das", "+91 98301 44556"),
    ContactItem("Sagnik Mondal", "+91 98309 00001")
).sortedBy { it.name }

@Composable
fun ContactsScreen(onCall: (String, String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = sampleContacts.filter {
        it.name.contains(query, ignoreCase = true) || it.number.contains(query)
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

        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search", color = IOSGrayText) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = IOSSurface,
                unfocusedContainerColor = IOSSurface,
                focusedTextColor = IOSWhite,
                unfocusedTextColor = IOSWhite,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn {
            items(filtered) { contact ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCall(contact.name, contact.number) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonogramAvatar(name = contact.name, size = 44.dp)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = contact.name,
                            color = IOSWhite,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = contact.number,
                            color = IOSGrayText,
                            fontSize = 14.sp
                        )
                    }
                }
                HorizontalDivider(color = IOSButton, thickness = 0.5.dp)
            }
        }
    }
}