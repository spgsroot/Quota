package com.example.quota.domain.usecase

import com.example.quota.domain.model.INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.TransactionRepository
import com.example.quota.domain.util.BudgetCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class TransferBetweenAccountsUseCase(
    private val accountRepository: AccountRepository,
    private val budgetMutationGuard: BudgetMutationGuard,
    private val periodRepository: PeriodRepository? = null,
    private val transactionRepository: TransactionRepository? = null,
    private val nowMillis: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(fromAccountId: Long, toAccountId: Long, amount: Money) {
        require(amount > 0) { "Amount must be positive" }
        require(fromAccountId != toAccountId) { "Source and destination accounts must differ" }

        budgetMutationGuard.withLock {
            val fromAccount = accountRepository.getAccountById(fromAccountId)
                ?: throw IllegalArgumentException("Source account not found")
            val toAccount = accountRepository.getAccountById(toAccountId)
                ?: throw IllegalArgumentException("Destination account not found")

            accountRepository.transferBetweenAccounts(fromAccountId, toAccountId, amount)

            if (periodRepository != null && transactionRepository != null &&
                (fromAccount.isDefault || toAccount.isDefault)
            ) {
                val activePeriod = periodRepository.getActivePeriod().first()
                if (activePeriod != null && !BudgetCalculator.isExpired(activePeriod.endDate)) {
                    val adjustment = if (fromAccount.isDefault) {
                        Transaction(
                            id = 0,
                            periodId = activePeriod.id,
                            amount = amount,
                            category = INTERNAL_CATEGORY_BALANCE_ADJUSTMENT,
                            note = "→ ${toAccount.name}",
                            timestamp = nowMillis(),
                            type = TransactionType.EXPENSE,
                            accountId = fromAccount.id
                        )
                    } else {
                        Transaction(
                            id = 0,
                            periodId = activePeriod.id,
                            amount = amount,
                            category = INTERNAL_CATEGORY_BALANCE_ADJUSTMENT,
                            note = "← ${fromAccount.name}",
                            timestamp = nowMillis(),
                            type = TransactionType.INCOME,
                            accountId = toAccount.id
                        )
                    }

                    try {
                        transactionRepository.addTransaction(adjustment)
                    } catch (e: CancellationException) {
                        rollbackTransfer(fromAccountId, toAccountId, amount, e)
                        throw e
                    } catch (e: Exception) {
                        rollbackTransfer(fromAccountId, toAccountId, amount, e)
                        throw e
                    }
                }
            }
        }
    }

    private suspend fun rollbackTransfer(
        fromAccountId: Long,
        toAccountId: Long,
        amount: Money,
        originalFailure: Throwable
    ) {
        withContext(NonCancellable) {
            runCatching {
                accountRepository.transferBetweenAccounts(toAccountId, fromAccountId, amount)
            }.onFailure { rollbackFailure ->
                originalFailure.addSuppressed(rollbackFailure)
            }
        }
    }
}

