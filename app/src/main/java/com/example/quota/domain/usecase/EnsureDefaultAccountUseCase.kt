package com.example.quota.domain.usecase

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Money
import com.example.quota.domain.repository.AccountRepository
import kotlinx.coroutines.flow.first

class EnsureDefaultAccountUseCase(
    private val accountRepository: AccountRepository,
    private val budgetMutationGuard: BudgetMutationGuard
) {
    suspend operator fun invoke(
        defaultName: String,
        initialBalance: Money,
        icon: String = "💳"
    ): Account? {
        return budgetMutationGuard.withLock {
            val existing = accountRepository.getAllAccounts().first()
            if (existing.isNotEmpty()) {
                return@withLock null
            }
            val account = Account(
                id = 0L,
                name = defaultName,
                balance = initialBalance.coerceAtLeast(0),
                icon = icon,
                isDefault = true
            )
            val id = accountRepository.createAccount(account)
            account.copy(id = id)
        }
    }
}
