package com.example.quota.domain.model

data class PendingSettlement(
    val periodId: Long,
    val dateEpochDay: Long,
    val amount: Money
)
