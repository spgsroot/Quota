package com.example.quota.domain.usecase

import com.example.quota.domain.model.INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.RolloverMode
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
import kotlin.math.abs

class UpdateActivePeriodSettingsUseCase(
    private val periodRepository: PeriodRepository,
    private val transactionRepository: TransactionRepository,
    private val regularPaymentRepository: RegularPaymentRepository,
    private val budgetMutationGuard: BudgetMutationGuard,
    private val accountRepository: AccountRepository? = null,
    private val dailySettlementRepository: DailySettlementRepository? = null
) {
    suspend operator fun invoke(
        editedBalance: Money,
        endDate: Long,
        rolloverMode: RolloverMode,
        syncDefaultAccount: Boolean = true
    ): Boolean {
        require(editedBalance > 0) { "Amount must be finite and positive" }

        val endLocal = BudgetCalculator.millisToLocalDate(endDate)
        val today = BudgetCalculator.millisToLocalDate(System.currentTimeMillis())
        if (endLocal.isBefore(today)) {
            throw IllegalArgumentException("End date must be on or after today")
        }

        return budgetMutationGuard.withLock {
            val activePeriod = periodRepository.getActivePeriod().first()
                ?: return@withLock false

            if (BudgetCalculator.isExpired(activePeriod.endDate)) {
                throw IllegalStateException("Active period has expired")
            }

            val transactions = transactionRepository.getTransactionsByPeriod(activePeriod.id).first()
            val regularPayments = regularPaymentRepository.getActive().first()
            val settlements = dailySettlementRepository?.getByPeriodId(activePeriod.id)?.first() ?: emptyList()
            val defaultAccount = accountRepository?.getDefaultAccount()
            val snapshot = BudgetCalculator.calculateSnapshot(
                period = activePeriod,
                transactions = transactions,
                regularPayments = regularPayments,
                settlements = settlements,
                defaultAccountId = defaultAccount?.id
            )

            val updatedPeriod = activePeriod.copy(
                endDate = endDate,
                rolloverMode = rolloverMode
            )
            periodRepository.updatePeriod(updatedPeriod)

            val delta = editedBalance - snapshot.remainingAmount
            if (delta != 0) {
                val adjustment = Transaction(
                    id = 0,
                    periodId = activePeriod.id,
                    amount = abs(delta),
                    category = INTERNAL_CATEGORY_BALANCE_ADJUSTMENT,
                    note = null,
                    timestamp = System.currentTimeMillis(),
                    type = if (delta > 0) TransactionType.INCOME else TransactionType.EXPENSE,
                    accountId = defaultAccount?.id
                )
                val transactionId = transactionRepository.addTransaction(adjustment)
                if (syncDefaultAccount && accountRepository != null && defaultAccount != null) {
                    try {
                        accountRepository.adjustBalance(defaultAccount.id, delta)
                    } catch (e: CancellationException) {
                        rollbackTransaction(transactionId, e)
                        throw e
                    } catch (e: Exception) {
                        rollbackTransaction(transactionId, e)
                        throw e
                    }
                }
            }

            true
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

