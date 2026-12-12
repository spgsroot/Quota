package com.example.quota.presentation.main.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quota.R
import com.example.quota.core.theme.income
import com.example.quota.presentation.common.PreviewResult
import com.example.quota.presentation.common.formatWholeAmount
import com.example.quota.presentation.main.TransactionMode

@Composable
fun DailyLimitDisplay(
    todayRemainingAmount: Double,
    previewResult: PreviewResult,
    transactionMode: TransactionMode,
    inputAmount: String
) {
    val hasInput = inputAmount.isNotEmpty() && inputAmount != "0"
    val displayValue = if (hasInput) previewResult.todayPreview else todayRemainingAmount
    val formattedValue = displayValue.formatWholeAmount()

    val isOverLimit = previewResult.isDailyOverLimit
    val isIncomeActive = transactionMode == TransactionMode.INCOME

    val numberColor = when {
        isOverLimit -> MaterialTheme.colorScheme.error
        isIncomeActive -> MaterialTheme.colorScheme.income
        else -> MaterialTheme.colorScheme.onBackground
    }

    val labelColor = when {
        isOverLimit -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
        isIncomeActive -> MaterialTheme.colorScheme.income.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = formattedValue,
            color = numberColor,
            fontSize = if (formattedValue.length > 9) 38.sp else 56.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            style = MaterialTheme.typography.displayLarge
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.today),
            color = labelColor,
            fontSize = 16.sp
        )
        if (isOverLimit && previewResult.overLimitNextDailyBudget != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.new_daily_budget),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = previewResult.overLimitNextDailyBudget.formatWholeAmount(),
                fontSize = 20.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
