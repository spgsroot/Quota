package com.example.quota.domain.repository

import com.example.quota.domain.model.Period
import kotlinx.coroutines.flow.Flow

interface PeriodRepository {
    suspend fun createPeriod(period: Period): Long
    suspend fun updatePeriod(period: Period)
    fun getActivePeriod(): Flow<Period?>
    suspend fun getPeriodById(id: Long): Period?
    suspend fun closePeriod(id: Long)
}
