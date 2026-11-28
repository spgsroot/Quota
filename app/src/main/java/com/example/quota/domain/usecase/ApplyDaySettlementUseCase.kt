package com.example.quota.domain.usecase

import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import com.example.quota.domain.repository.getDefaultAccount
import com.example.quota.domain.util.BudgetCalculator
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class ApplyDaySettlementUseCase(
    private val dailySettlementRepository: DailySettlementRepository,
    private val periodRepository: PeriodRepository,
    private val transactionRepository: TransactionRepository,
    private val regularPaymentRepository: RegularPaymentRepository,
    private val budgetMutationGuard: BudgetMutationGuard,
    private val accountRepository: AccountRepository? = null
) {
    suspend operator fun invoke(
        periodId: Long,
        dateEpochDay: Long,
        mode: DaySettlementMode
    ): Long = budgetMutationGuard.withLock {
        val period = periodRepository.getPeriodById(periodId)
            ?: throw IllegalStateException("Period not found")

        val transactions = transactionRepository.getTransactionsByPeriod(periodId).first()
        val regularPayments = regularPaymentRepository.getActive().first()
        val settlements = dailySettlementRepository.getByPeriodId(periodId).first()
        val defaultAccountId = accountRepository?.getDefaultAccount()?.id

        val date = LocalDate.ofEpochDay(dateEpochDay)
        if (!LocalDate.now().isAfter(date)) {
            throw IllegalStateException("Day is not closed yet")
        }

        if (dailySettlementRepository.getByPeriodAndDate(periodId, dateEpochDay) != null) {
            throw IllegalStateException("Settlement already exists for this day")
        }

        val amount = BudgetCalculator.calculateLeftoverForDay(
            period = period,
            transactions = transactions,
            regularPayments = regularPayments,
            settlements = settlements,
            dateEpochDay = dateEpochDay,
            defaultAccountId = defaultAccountId
        )

        if (amount <= 0) {
            throw IllegalStateException("Leftover amount must be positive")
        }

        val settlement = DailySettlement(
            id = 0,
            periodId = periodId,
            dateEpochDay = dateEpochDay,
            amount = amount,
            mode = mode,
            createdAt = System.currentTimeMillis()
        )

        dailySettlementRepository.save(settlement)
    }
}
