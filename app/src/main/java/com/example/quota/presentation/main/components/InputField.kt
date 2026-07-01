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
import com.example.quota.core.theme.IncomeGreen

@Composable
fun InputField(
    amount: String,
    isIncomeMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val hasValue = amount.isNotEmpty() && amount != "0"
    val color = when {
        isIncomeMode -> IncomeGreen
        hasValue -> MaterialTheme.colorScheme.onBackground
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = if (amount.isEmpty() || amount == "0") "0" else amount,
        color = color,
        fontSize = 50.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.End,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}
