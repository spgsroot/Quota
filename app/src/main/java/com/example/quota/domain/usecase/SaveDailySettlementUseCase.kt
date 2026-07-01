package com.example.quota.domain.usecase

import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.repository.DailySettlementRepository

class SaveDailySettlementUseCase(
    private val dailySettlementRepository: DailySettlementRepository
) {
    suspend operator fun invoke(settlement: DailySettlement): Long {
        return dailySettlementRepository.save(settlement)
    }
}
