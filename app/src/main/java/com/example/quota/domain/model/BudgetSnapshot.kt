package com.example.quota.domain.model

data class BudgetSnapshot(
    val periodId: Long,
    val periodTotalAmount: Money,
    val expenses: Money,
    val incomes: Money,
    val goalTransfers: Money,
    val regularPaymentDeduction: Money,
    val remainingAmount: Money,
    val remainingDays: Int,
    val dailyLimit: Money,
    val todayRemainingAmount: Money,
    val isExpired: Boolean
)
