package com.example.quota.presentation.main.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quota.core.theme.income

@Composable
fun InputField(
    amount: String,
    modifier: Modifier = Modifier,
    isIncomeMode: Boolean = false
) {
    val hasValue = amount.isNotEmpty() && amount != "0"
    val color = when {
        isIncomeMode -> MaterialTheme.colorScheme.income
        hasValue -> MaterialTheme.colorScheme.onBackground
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = if (amount.isEmpty() || amount == "0") "0" else amount,
        color = color,
        fontSize = when {
            amount.length > 7 -> 28.sp
            amount.length > 5 -> 36.sp
            else -> 48.sp
        },
        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.End,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}
