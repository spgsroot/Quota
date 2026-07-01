package com.example.quota.data.repository

import com.example.quota.data.local.dao.DailySettlementDao
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.repository.DailySettlementRepository
import kotlinx.coroutines.flow.Flow

class DailySettlementRepositoryImpl(
    private val dailySettlementDao: DailySettlementDao
) : DailySettlementRepository {

    override suspend fun save(settlement: DailySettlement): Long {
        return if (settlement.id == 0L) {
            dailySettlementDao.insert(settlement)
        } else {
            dailySettlementDao.update(settlement)
            settlement.id
        }
    }

    override suspend fun delete(settlement: DailySettlement) {
        dailySettlementDao.delete(settlement)
    }

    override fun getByPeriodId(periodId: Long): Flow<List<DailySettlement>> {
        return dailySettlementDao.getByPeriodId(periodId)
    }

    override suspend fun getByPeriodAndDate(periodId: Long, dateEpochDay: Long): DailySettlement? {
        return dailySettlementDao.getByPeriodAndDate(periodId, dateEpochDay)
    }
}
