package com.example.quota.data.repository

import com.example.quota.data.local.dao.TransactionDao
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow

class TransactionRepositoryImpl(
    private val transactionDao: TransactionDao
) : TransactionRepository {
    override suspend fun addTransaction(transaction: Transaction): Long {
        return transactionDao.insert(transaction)
    }

    override suspend fun updateTransaction(transaction: Transaction) {
        transactionDao.update(transaction)
    }

    override suspend fun deleteTransaction(id: Long) {
        val entity = transactionDao.getById(id)
        if (entity != null) {
            transactionDao.delete(entity)
        }
    }

    override fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>> {
        return transactionDao.getByPeriodId(periodId)
    }

    override fun getAllTransactions(): Flow<List<Transaction>> {
        return transactionDao.getAllTransactions()
    }

    override suspend fun getSumByType(periodId: Long, type: TransactionType): Money {
        return transactionDao.getSumByPeriodIdAndType(periodId, type.name)
    }
}
