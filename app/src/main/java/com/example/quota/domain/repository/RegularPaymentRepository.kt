package com.example.quota.domain.repository

import com.example.quota.domain.model.RegularPayment
import kotlinx.coroutines.flow.Flow

interface RegularPaymentRepository {
    suspend fun create(payment: RegularPayment): Long
    suspend fun update(payment: RegularPayment)
    suspend fun delete(id: Long)
    fun getActive(): Flow<List<RegularPayment>>
    fun getAll(): Flow<List<RegularPayment>> = getActive()
    suspend fun getById(id: Long): RegularPayment? = null
}
