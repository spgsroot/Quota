package com.example.quota.domain.usecase

import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.repository.DailySettlementRepository
import kotlinx.coroutines.flow.Flow

class GetDailySettlementsForPeriodUseCase(
    private val dailySettlementRepository: DailySettlementRepository
) {
    operator fun invoke(periodId: Long): Flow<List<DailySettlement>> {
        return dailySettlementRepository.getByPeriodId(periodId)
    }
}
