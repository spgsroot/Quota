package com.example.quota.core.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FlagLanguageButton(
    currentLanguage: String,
    onLanguageChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val flag = when (currentLanguage.uppercase()) {
        "RU" -> "\uD83C\uDDF7\uD83C\uDDFA"
        else -> "\uD83C\uDDFA\uD83C\uDDF8"
    }

    Box {
        Row(
            modifier = Modifier
                .clickable { expanded = true }
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flag,
                fontSize = 20.sp
            )
            Text(
                text = when (currentLanguage.uppercase()) {
                    "RU" -> "Русский"
                    else -> "English"
                },
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 4.dp)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select language",
                modifier = Modifier.size(16.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("\uD83C\uDDFA\uD83C\uDDF8 English") },
                onClick = {
                    onLanguageChange("EN")
                    expanded = false
                }
            )
            DropdownMenuItem(
                text = { Text("\uD83C\uDDF7\uD83C\uDDFA Русский") },
                onClick = {
                    onLanguageChange("RU")
                    expanded = false
                }
            )
        }
    }
}
