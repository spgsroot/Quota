package com.example.quota.domain.repository

import com.example.quota.domain.model.Period
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface PeriodRepository {
    suspend fun createPeriod(period: Period): Long
    suspend fun updatePeriod(period: Period)
    fun getActivePeriod(): Flow<Period?>
    fun getAllPeriods(): Flow<List<Period>> = getActivePeriod().map { listOfNotNull(it) }
    suspend fun getPeriodById(id: Long): Period?
    suspend fun closePeriod(id: Long)
}
