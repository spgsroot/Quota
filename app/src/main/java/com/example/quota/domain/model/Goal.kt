package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Goal(
    val id: Long,
    val name: String,
    val targetAmount: Money,
    val currentAmount: Money,
    val deadline: Long?,
    val icon: String?
)
