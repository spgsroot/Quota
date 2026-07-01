package com.example.quota.domain.repository

import com.example.quota.domain.model.DailySettlement
import kotlinx.coroutines.flow.Flow

interface DailySettlementRepository {
    suspend fun save(settlement: DailySettlement): Long
    suspend fun delete(settlement: DailySettlement)
    fun getByPeriodId(periodId: Long): Flow<List<DailySettlement>>
    suspend fun getByPeriodAndDate(periodId: Long, dateEpochDay: Long): DailySettlement?
}
