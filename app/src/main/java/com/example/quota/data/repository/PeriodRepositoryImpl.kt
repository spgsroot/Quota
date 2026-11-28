package com.example.quota.data.repository

import com.example.quota.data.local.dao.PeriodDao
import com.example.quota.domain.model.Period
import com.example.quota.domain.repository.PeriodRepository
import kotlinx.coroutines.flow.Flow

class PeriodRepositoryImpl(
    private val periodDao: PeriodDao
) : PeriodRepository {
    override suspend fun createPeriod(period: Period): Long {
        return periodDao.insert(period)
    }

    override suspend fun updatePeriod(period: Period) {
        periodDao.update(period)
    }

    override fun getActivePeriod(): Flow<Period?> {
        return periodDao.getActivePeriod()
    }

    override fun getAllPeriods(): Flow<List<Period>> {
        return periodDao.getAllPeriods()
    }

    override suspend fun getPeriodById(id: Long): Period? {
        return periodDao.getById(id)
    }

    override suspend fun closePeriod(id: Long) {
        val period = periodDao.getById(id)
        if (period != null) {
            periodDao.update(period.copy(isActive = false))
        }
    }
}
