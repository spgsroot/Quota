package com.example.quota.domain.usecase

import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.PeriodRepository
import kotlinx.coroutines.flow.first

class ChargeRegularPaymentUseCase(
    private val periodRepository: PeriodRepository,
    private val addTransactionUseCase: AddTransactionUseCase,
    private val accountRepository: AccountRepository? = null,
    private val nowMillis: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(payment: RegularPayment, accountIdOverride: Long? = null) {
        val period = periodRepository.getActivePeriod().first()
            ?: throw IllegalStateException("No active period")

        val resolvedAccountId = when {
            accountIdOverride != null -> accountIdOverride
            payment.accountId != null && accountRepository != null -> {
                if (accountRepository.getAccountById(payment.accountId) != null) {
                    payment.accountId
                } else {
                    null
                }
            }
            else -> payment.accountId
        }

        val transaction = Transaction(
            id = 0L,
            periodId = period.id,
            amount = payment.amount,
            category = payment.category,
            note = payment.name,
            timestamp = nowMillis(),
            type = TransactionType.EXPENSE,
            accountId = resolvedAccountId
        )
        addTransactionUseCase(transaction)
    }
}
