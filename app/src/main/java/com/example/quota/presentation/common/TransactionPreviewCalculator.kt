package com.example.quota.presentation.common

import com.example.quota.presentation.main.TransactionMode

data class PreviewResult(
    val todayPreview: Double,
    val isDailyOverLimit: Boolean,
    val overLimitNextDailyBudget: Double?
)

object TransactionPreviewCalculator {
    fun calculate(
        todayRemainingAmount: Double,
        remainingGlobal: Double,
        remainingDays: Int,
        inputAmount: Double,
        mode: TransactionMode
    ): PreviewResult {
        val todayPreview = when (mode) {
            TransactionMode.EXPENSE -> todayRemainingAmount - inputAmount
            TransactionMode.INCOME -> todayRemainingAmount + inputAmount
        }
        val isDailyOverLimit = mode == TransactionMode.EXPENSE && todayPreview < 0
        val overLimitNextDailyBudget = if (isDailyOverLimit && remainingDays > 1) {
            (remainingGlobal - inputAmount) / (remainingDays - 1)
        } else null
        return PreviewResult(
            todayPreview = todayPreview,
            isDailyOverLimit = isDailyOverLimit,
            overLimitNextDailyBudget = overLimitNextDailyBudget
        )
    }
}
