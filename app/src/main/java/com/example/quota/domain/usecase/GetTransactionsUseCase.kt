package com.example.quota.domain.usecase

import com.example.quota.domain.model.Transaction
import com.example.quota.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow

class GetTransactionsUseCase(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(periodId: Long): Flow<List<Transaction>> {
        return transactionRepository.getTransactionsByPeriod(periodId)
    }
}
