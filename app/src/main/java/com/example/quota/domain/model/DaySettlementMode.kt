package com.example.quota.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class DaySettlementMode {
    DISTRIBUTE_REMAINING_DAYS,
    CARRY_TO_NEXT_DAY
}
