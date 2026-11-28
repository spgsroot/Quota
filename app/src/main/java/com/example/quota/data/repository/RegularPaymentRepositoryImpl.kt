package com.example.quota.data.repository

import com.example.quota.data.local.dao.RegularPaymentDao
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.repository.RegularPaymentRepository
import kotlinx.coroutines.flow.Flow

class RegularPaymentRepositoryImpl(
    private val regularPaymentDao: RegularPaymentDao
) : RegularPaymentRepository {
    override suspend fun create(payment: RegularPayment): Long {
        return regularPaymentDao.insert(payment)
    }

    override suspend fun update(payment: RegularPayment) {
        regularPaymentDao.update(payment)
    }

    override suspend fun delete(id: Long) {
        val entity = regularPaymentDao.getById(id)
        if (entity != null) {
            regularPaymentDao.delete(entity)
        }
    }

    override fun getActive(): Flow<List<RegularPayment>> {
        return regularPaymentDao.getAllActive()
    }

    override fun getAll(): Flow<List<RegularPayment>> {
        return regularPaymentDao.getAll()
    }

    override suspend fun getById(id: Long): RegularPayment? {
        return regularPaymentDao.getById(id)
    }
}
