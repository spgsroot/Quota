package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Account(
    val id: Long,
    val name: String,
    val balance: Money,
    val icon: String = "💳",
    val isDefault: Boolean = false
)
