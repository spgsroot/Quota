package com.example.quota.domain.usecase

import com.example.quota.domain.model.PendingSettlement
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import com.example.quota.domain.util.BudgetCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class GetPendingDaySettlementUseCase(
    private val periodRepository: PeriodRepository,
    private val transactionRepository: TransactionRepository,
    private val regularPaymentRepository: RegularPaymentRepository,
    private val dailySettlementRepository: DailySettlementRepository,
    private val accountRepository: AccountRepository? = null
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<PendingSettlement?> {
        val defaultAccountIdFlow: Flow<Long?> = accountRepository
            ?.getAllAccounts()
            ?.map { accounts -> accounts.firstOrNull { it.isDefault }?.id }
            ?: flowOf(null)

        return periodRepository.getActivePeriod().flatMapLatest { period ->
            if (period == null) {
                flowOf(null)
            } else {
                combine(
                    transactionRepository.getTransactionsByPeriod(period.id),
                    regularPaymentRepository.getActive(),
                    dailySettlementRepository.getByPeriodId(period.id),
                    defaultAccountIdFlow
                ) { transactions, regularPayments, settlements, defaultAccountId ->
                    BudgetCalculator.findPendingSettlement(
                        period = period,
                        transactions = transactions,
                        regularPayments = regularPayments,
                        settlements = settlements,
                        defaultAccountId = defaultAccountId
                    )
                }
            }
        }
    }
}
