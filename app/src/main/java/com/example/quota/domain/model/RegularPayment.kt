package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class RegularPayment(
    val id: Long,
    val name: String,
    val amount: Money,
    val category: String,
    val frequency: Frequency,
    val startDate: Long,
    val isActive: Boolean,
    val accountId: Long? = null,
    val billingDay: Int = 1
)
