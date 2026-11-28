package com.example.quota.domain.repository

import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface TransactionRepository {
    suspend fun addTransaction(transaction: Transaction): Long
    suspend fun updateTransaction(transaction: Transaction)
    suspend fun deleteTransaction(id: Long)
    fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>>
    fun getAllTransactions(): Flow<List<Transaction>> = flowOf(emptyList())
    suspend fun getSumByType(periodId: Long, type: TransactionType): Money
}
