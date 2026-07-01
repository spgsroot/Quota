package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class DailySettlement(
    val id: Long,
    val periodId: Long,
    val dateEpochDay: Long,
    val amount: Money,
    val mode: DaySettlementMode,
    val createdAt: Long
)
