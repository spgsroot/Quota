package com.example.quota.domain.usecase

import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import com.example.quota.domain.util.BudgetCalculator
import kotlinx.coroutines.flow.first

class AddTransactionUseCase(
    private val transactionRepository: TransactionRepository,
    private val periodRepository: PeriodRepository,
    private val regularPaymentRepository: RegularPaymentRepository,
    private val dailySettlementRepository: DailySettlementRepository,
    private val budgetMutationGuard: BudgetMutationGuard
) {
    suspend operator fun invoke(transaction: Transaction) {
        require(transaction.amount > 0) { "Amount must be positive" }

        if (transaction.type == TransactionType.GOAL_TRANSFER) {
            throw IllegalArgumentException("Goal transfers must go through TransferToGoalUseCase")
        }

        budgetMutationGuard.withLock {
            val period = periodRepository.getActivePeriod().first()
                ?: throw IllegalStateException("No active period")

            if (period.id != transaction.periodId) {
                throw IllegalArgumentException("Transaction does not belong to active period")
            }

            if (BudgetCalculator.isExpired(period.endDate)) {
                throw IllegalStateException("Active period has expired")
            }

            if (transaction.type == TransactionType.EXPENSE) {
                val transactions = transactionRepository.getTransactionsByPeriod(period.id).first()
                val regularPayments = regularPaymentRepository.getActive().first()
                val settlements = dailySettlementRepository.getByPeriodId(period.id).first()
                val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, regularPayments, settlements)
                if (transaction.amount > snapshot.remainingAmount) {
                    throw IllegalStateException("Amount exceeds remaining budget")
                }
            }

            transactionRepository.addTransaction(transaction)
        }
    }
}
