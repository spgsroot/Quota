package com.example.quota.domain.usecase

import com.example.quota.domain.model.Period
import com.example.quota.domain.repository.PeriodRepository
import kotlinx.coroutines.flow.Flow

class GetActivePeriodUseCase(
    private val periodRepository: PeriodRepository
) {
    operator fun invoke(): Flow<Period?> {
        return periodRepository.getActivePeriod()
    }
}
