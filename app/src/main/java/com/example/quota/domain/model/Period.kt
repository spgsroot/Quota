package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Period(
    val id: Long,
    val totalAmount: Money,
    val startDate: Long,
    val endDate: Long,
    val isActive: Boolean,
    val rolloverMode: RolloverMode
)
