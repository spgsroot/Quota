package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Transaction(
    val id: Long,
    val periodId: Long,
    val amount: Money,
    val category: String,
    val note: String?,
    val timestamp: Long,
    val type: TransactionType,
    val accountId: Long? = null
)
