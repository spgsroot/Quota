package com.example.quota.presentation.main.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quota.core.theme.income
import com.example.quota.presentation.main.TransactionMode

@Composable
fun TransactionModeToggle(
    currentMode: TransactionMode,
    onModeSelected: (TransactionMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ToggleButton(
            symbol = "−",
            isActive = currentMode == TransactionMode.EXPENSE,
            activeColor = MaterialTheme.colorScheme.primary,
            onClick = { onModeSelected(TransactionMode.EXPENSE) }
        )
        ToggleButton(
            symbol = "+",
            isActive = currentMode == TransactionMode.INCOME,
            activeColor = MaterialTheme.colorScheme.income,
            onClick = { onModeSelected(TransactionMode.INCOME) }
        )
    }
}

@Composable
private fun ToggleButton(
    symbol: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isActive) activeColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = if (isActive) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 24.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
        )
    }
}
