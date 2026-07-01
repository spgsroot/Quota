package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class RolloverMode {
    ROLL_TO_NEXT_DAY,
    DISTRIBUTE,
    BURN,
    GOAL
}
