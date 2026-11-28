package com.example.quota.domain.usecase

import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.getDefaultAccount
import com.example.quota.domain.util.BudgetCalculator
import kotlinx.coroutines.flow.first

class CreatePeriodUseCase(
    private val periodRepository: PeriodRepository,
    private val budgetMutationGuard: BudgetMutationGuard,
    private val accountRepository: AccountRepository? = null
) {
    suspend operator fun invoke(
        totalAmount: Money,
        startDate: Long,
        endDate: Long,
        rolloverMode: RolloverMode = RolloverMode.BURN
    ) {
        requirePositive(totalAmount)

        val startLocal = BudgetCalculator.millisToLocalDate(startDate)
        val endLocal = BudgetCalculator.millisToLocalDate(endDate)
        if (endLocal.isBefore(startLocal)) {
            throw IllegalArgumentException("End date must be on or after start date")
        }

        budgetMutationGuard.withLock {
            val activePeriod = periodRepository.getActivePeriod().first()
            if (activePeriod != null) {
                periodRepository.closePeriod(activePeriod.id)
            }

            val newPeriod = Period(
                id = 0,
                totalAmount = totalAmount,
                startDate = startDate,
                endDate = endDate,
                isActive = true,
                rolloverMode = rolloverMode
            )

            periodRepository.createPeriod(newPeriod)

            val defaultAccount = accountRepository?.getDefaultAccount()
            if (defaultAccount != null && defaultAccount.balance != totalAmount) {
                accountRepository.updateAccount(defaultAccount.copy(balance = totalAmount))
            }
        }
    }

    private fun requirePositive(amount: Money) {
        if (amount <= 0) {
            throw IllegalArgumentException("Amount must be finite and positive")
        }
    }
}
