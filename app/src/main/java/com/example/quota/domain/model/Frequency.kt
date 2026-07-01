package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class Frequency {
    DAILY,
    WEEKLY,
    MONTHLY
}
