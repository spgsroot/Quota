package com.example.quota.domain.usecase

import com.example.quota.domain.model.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CalculateDailyLimitUseCase(
    private val getBudgetSnapshotUseCase: GetBudgetSnapshotUseCase
) {
    operator fun invoke(): Flow<Money> {
        return getBudgetSnapshotUseCase().map { snapshot ->
            snapshot?.dailyLimit ?: 0
        }
    }
}
