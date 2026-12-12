package com.example.quota.domain.usecase

import com.example.quota.domain.model.EXPENSE_CATEGORIES
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import com.example.quota.domain.repository.getDefaultAccount
import com.example.quota.domain.util.BudgetCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class AddTransactionUseCase(
    private val transactionRepository: TransactionRepository,
    private val periodRepository: PeriodRepository,
    private val regularPaymentRepository: RegularPaymentRepository,
    private val dailySettlementRepository: DailySettlementRepository,
    private val budgetMutationGuard: BudgetMutationGuard,
    private val accountRepository: AccountRepository? = null
) {
    suspend operator fun invoke(transaction: Transaction) {
        require(transaction.amount > 0) { "Amount must be positive" }

        if (transaction.type == TransactionType.GOAL_TRANSFER) {
            throw IllegalArgumentException("Goal transfers must go through TransferToGoalUseCase")
        }

        if (transaction.additionalCategories.isNotEmpty()) {
            val names = transaction.categories
            require(transaction.type == TransactionType.EXPENSE)
            require(names.distinct().size == names.size)
            require(names.all { name -> EXPENSE_CATEGORIES.any { it.name == name } })
            require(transaction.amount >= names.size) { "Each category needs at least one unit" }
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

            val defaultAccount = accountRepository?.getDefaultAccount()
            val targetAccountId = transaction.accountId ?: defaultAccount?.id
            if (accountRepository != null && targetAccountId != null) {
                accountRepository.getAccountById(targetAccountId)
                    ?: throw IllegalArgumentException("Account not found")
            }

            val affectsMainBudget = defaultAccount == null ||
                targetAccountId == null ||
                targetAccountId == defaultAccount.id

            if (transaction.type == TransactionType.EXPENSE && affectsMainBudget) {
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
                if (transaction.amount > snapshot.remainingAmount) {
                    throw IllegalStateException("Amount exceeds remaining budget")
                }
            }

            val effectiveTransaction = if (targetAccountId != transaction.accountId) {
                transaction.copy(accountId = targetAccountId)
            } else {
                transaction
            }

            val transactionId = transactionRepository.addTransaction(effectiveTransaction)
            if (accountRepository != null && targetAccountId != null) {
                val delta = when (effectiveTransaction.type) {
                    TransactionType.EXPENSE -> -effectiveTransaction.amount
                    TransactionType.INCOME -> effectiveTransaction.amount
                    TransactionType.GOAL_TRANSFER -> 0
                }
                if (delta != 0) {
                    try {
                        accountRepository.adjustBalance(targetAccountId, delta)
                    } catch (e: CancellationException) {
                        rollbackTransaction(transactionId, e)
                        throw e
                    } catch (e: Exception) {
                        rollbackTransaction(transactionId, e)
                        throw e
                    }
                }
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
