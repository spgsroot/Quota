package com.example.quota.domain.usecase

import com.example.quota.domain.model.INTERNAL_CATEGORY_GOAL
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.GoalRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import com.example.quota.domain.util.BudgetCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class TransferToGoalUseCase(
    private val goalRepository: GoalRepository,
    private val transactionRepository: TransactionRepository,
    private val periodRepository: PeriodRepository,
    private val regularPaymentRepository: RegularPaymentRepository,
    private val dailySettlementRepository: DailySettlementRepository,
    private val budgetMutationGuard: BudgetMutationGuard
) {
    suspend operator fun invoke(goalId: Long, amount: Money) {
        require(amount > 0) { "Amount must be positive" }

        budgetMutationGuard.withLock {
            val period = periodRepository.getActivePeriod().first()
                ?: throw IllegalStateException("No active period")

            if (BudgetCalculator.isExpired(period.endDate)) {
                throw IllegalStateException("Active period has expired")
            }

            val goal = goalRepository.getGoalById(goalId)
                ?: throw IllegalArgumentException("Goal not found")

            if (goal.currentAmount >= goal.targetAmount) {
                throw IllegalStateException("Goal is already fully funded")
            }

            val remainingToGoal = goal.targetAmount - goal.currentAmount
            if (amount > remainingToGoal) {
                throw IllegalStateException("Amount exceeds remaining goal target")
            }

            val transactions = transactionRepository.getTransactionsByPeriod(period.id).first()
            val regularPayments = regularPaymentRepository.getActive().first()
            val settlements = dailySettlementRepository.getByPeriodId(period.id).first()
            val snapshot = BudgetCalculator.calculateSnapshot(period, transactions, regularPayments, settlements)

            if (amount > snapshot.remainingAmount) {
                throw IllegalStateException("Amount exceeds remaining budget")
            }

            val transaction = Transaction(
                id = 0,
                periodId = period.id,
                amount = amount,
                category = INTERNAL_CATEGORY_GOAL,
                note = "Transfer to ${goal.name}",
                timestamp = System.currentTimeMillis(),
                type = TransactionType.GOAL_TRANSFER
            )

            val transactionId = transactionRepository.addTransaction(transaction)
            try {
                goalRepository.updateGoal(goal.copy(currentAmount = goal.currentAmount + amount))
            } catch (e: CancellationException) {
                rollbackTransaction(transactionId, e)
                throw e
            } catch (e: Exception) {
                rollbackTransaction(transactionId, e)
                throw e
            }
        }
    }

    private suspend fun rollbackTransaction(transactionId: Long, originalFailure: Throwable) {
        withContext(NonCancellable) {
            runCatching {
                transactionRepository.deleteTransaction(transactionId)
            }.onFailure { rollbackFailure ->
                originalFailure.addSuppressed(rollbackFailure)
            }
        }
    }
}
