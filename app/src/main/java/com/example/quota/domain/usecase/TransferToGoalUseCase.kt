package com.example.quota.domain.usecase

import com.example.quota.domain.model.INTERNAL_CATEGORY_GOAL
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.GoalRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import com.example.quota.domain.repository.getDefaultAccount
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
    private val budgetMutationGuard: BudgetMutationGuard,
    private val accountRepository: AccountRepository? = null
) {
    suspend operator fun invoke(goalId: Long, amount: Money, accountId: Long? = null) {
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

            val defaultAccount = accountRepository?.getDefaultAccount()
            val effectiveAccountId = accountId ?: defaultAccount?.id
            if (accountRepository != null && effectiveAccountId != null) {
                accountRepository.getAccountById(effectiveAccountId)
                    ?: throw IllegalArgumentException("Account not found")
            }

            val affectsMainBudget = defaultAccount == null ||
                effectiveAccountId == null ||
                effectiveAccountId == defaultAccount.id

            if (affectsMainBudget) {
                val transactions = transactionRepository.getTransactionsByPeriod(period.id).first()
                val regularPayments = regularPaymentRepository.getActive().first()
                val settlements = dailySettlementRepository.getByPeriodId(period.id).first()
                val snapshot = BudgetCalculator.calculateSnapshot(
                    period = period,
                    transactions = transactions,
                    regularPayments = regularPayments,
                    settlements = settlements,
                    defaultAccountId = defaultAccount?.id
                )

                if (amount > snapshot.remainingAmount) {
                    throw IllegalStateException("Amount exceeds remaining budget")
                }
            }

            val transaction = Transaction(
                id = 0,
                periodId = period.id,
                amount = amount,
                category = INTERNAL_CATEGORY_GOAL,
                note = "Transfer to ${goal.name}",
                timestamp = System.currentTimeMillis(),
                type = TransactionType.GOAL_TRANSFER,
                accountId = effectiveAccountId
            )

            val transactionId = transactionRepository.addTransaction(transaction)
            var goalUpdated = false
            try {
                goalRepository.updateGoal(goal.copy(currentAmount = goal.currentAmount + amount))
                goalUpdated = true
                if (accountRepository != null && effectiveAccountId != null) {
                    accountRepository.adjustBalance(effectiveAccountId, -amount)
                }
            } catch (e: CancellationException) {
                rollback(transactionId, goal, goalUpdated, e)
                throw e
            } catch (e: Exception) {
                rollback(transactionId, goal, goalUpdated, e)
                throw e
            }
        }
    }

    private suspend fun rollback(
        transactionId: Long,
        originalGoal: com.example.quota.domain.model.Goal,
        goalUpdated: Boolean,
        originalFailure: Throwable
    ) {
        withContext(NonCancellable) {
            if (goalUpdated) {
                runCatching {
                    goalRepository.updateGoal(originalGoal)
                }.onFailure { rollbackFailure ->
                    originalFailure.addSuppressed(rollbackFailure)
                }
            }
            runCatching {
                transactionRepository.deleteTransaction(transactionId)
            }.onFailure { rollbackFailure ->
                originalFailure.addSuppressed(rollbackFailure)
            }
        }
    }
}
