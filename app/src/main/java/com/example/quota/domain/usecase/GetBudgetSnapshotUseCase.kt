package com.example.quota.domain.usecase

import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import com.example.quota.domain.util.BudgetCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class GetBudgetSnapshotUseCase(
    private val periodRepository: PeriodRepository,
    private val transactionRepository: TransactionRepository,
    private val regularPaymentRepository: RegularPaymentRepository,
    private val dailySettlementRepository: DailySettlementRepository,
    private val accountRepository: AccountRepository? = null
) {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<BudgetSnapshot?> {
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
                    defaultAccountIdFlow,
                    dayTickerFlow()
                ) { transactions, regularPayments, settlements, defaultAccountId, _ ->
                    BudgetCalculator.calculateSnapshot(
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

    private fun dayTickerFlow(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(60_000L) // recalculate every minute so remaining days update after midnight
        }
    }
}
