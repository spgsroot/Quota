package com.example.quota.presentation.common

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object SettingsAmountInputFormatter {

    fun formatAmountForInput(amount: Double): String {
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            decimalSeparator = '.'
            groupingSeparator = ','
        }
        val df = DecimalFormat("#,##0", symbols).apply {
            isGroupingUsed = false
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        return df.format(amount)
    }

    fun parseAmountInput(input: String): Double? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        // Reject grouped input with commas or spaces that could be ambiguous
        if (trimmed.contains(',') || trimmed.contains('.')) return null
        return trimmed.toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}
