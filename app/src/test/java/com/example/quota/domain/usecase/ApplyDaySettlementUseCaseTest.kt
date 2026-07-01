package com.example.quota.domain.usecase

import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ApplyDaySettlementUseCaseTest {

    private val today: LocalDate = LocalDate.now()

    private fun epochMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun makePeriod(
        id: Long = 1,
        startDate: LocalDate,
        endDate: LocalDate,
        totalAmount: Int = 1000
    ) = Period(
        id = id,
        totalAmount = totalAmount,
        startDate = epochMillis(startDate),
        endDate = epochMillis(endDate),
        isActive = true,
        rolloverMode = RolloverMode.BURN
    )

    private class FakePeriodRepository : PeriodRepository {
        val activePeriod = MutableStateFlow<Period?>(null)
        var periodById: Period? = null

        override suspend fun createPeriod(period: Period): Long = 0
        override suspend fun updatePeriod(period: Period) {}
        override fun getActivePeriod(): Flow<Period?> = activePeriod
        override suspend fun getPeriodById(id: Long): Period? = periodById
        override suspend fun closePeriod(id: Long) {}
    }

    private class FakeTransactionRepository : TransactionRepository {
        val transactions = MutableStateFlow<List<Transaction>>(emptyList())

        override suspend fun addTransaction(transaction: Transaction): Long = 0
        override suspend fun updateTransaction(transaction: Transaction) {}
        override suspend fun deleteTransaction(id: Long) {}
        override fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>> = transactions
        override suspend fun getSumByType(periodId: Long, type: TransactionType): Int = 0
    }

    private class FakeRegularPaymentRepository : RegularPaymentRepository {
        val payments = MutableStateFlow<List<RegularPayment>>(emptyList())

        override suspend fun create(payment: RegularPayment): Long = 0
        override suspend fun update(payment: RegularPayment) {}
        override suspend fun delete(id: Long) {}
        override fun getActive(): Flow<List<RegularPayment>> = payments
    }

    private class FakeDailySettlementRepository : DailySettlementRepository {
        private val _settlements = MutableStateFlow<List<DailySettlement>>(emptyList())

        override suspend fun save(settlement: DailySettlement): Long {
            val id = (_settlements.value.maxOfOrNull { it.id } ?: 0) + 1
            _settlements.value = _settlements.value + settlement.copy(id = id)
            return id
        }

        override suspend fun delete(settlement: DailySettlement) {
            _settlements.value = _settlements.value - settlement
        }

        override fun getByPeriodId(periodId: Long): Flow<List<DailySettlement>> =
            _settlements.map { list -> list.filter { it.periodId == periodId } }

        override suspend fun getByPeriodAndDate(periodId: Long, dateEpochDay: Long): DailySettlement? =
            _settlements.value.find { it.periodId == periodId && it.dateEpochDay == dateEpochDay }
    }

    @Test
    fun `apply distribute remaining days saves correct amount and mode`() = runBlocking {
        val startDate = today.minusDays(2)
        val endDate = today.plusDays(2)
        val period = makePeriod(startDate = startDate, endDate = endDate)

        val periodRepo = FakePeriodRepository().apply { periodById = period }
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val useCase = ApplyDaySettlementUseCase(
            dailySettlementRepo,
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            BudgetMutationGuard()
        )

        val id = useCase(
            period.id,
            startDate.toEpochDay(),
            DaySettlementMode.DISTRIBUTE_REMAINING_DAYS
        )

        assertEquals(1, id)
        val saved = dailySettlementRepo.getByPeriodAndDate(period.id, startDate.toEpochDay())
        assertNotNull(saved)
        assertEquals(DaySettlementMode.DISTRIBUTE_REMAINING_DAYS, saved!!.mode)
        assertEquals(200, saved.amount)
        assertEquals(startDate.toEpochDay(), saved.dateEpochDay)
    }

    @Test
    fun `apply carry to next day saves correct amount and mode`() = runBlocking {
        val startDate = today.minusDays(2)
        val endDate = today.plusDays(2)
        val period = makePeriod(startDate = startDate, endDate = endDate)

        val periodRepo = FakePeriodRepository().apply { periodById = period }
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val useCase = ApplyDaySettlementUseCase(
            dailySettlementRepo,
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            BudgetMutationGuard()
        )

        val id = useCase(
            period.id,
            startDate.toEpochDay(),
            DaySettlementMode.CARRY_TO_NEXT_DAY
        )

        assertEquals(1, id)
        val saved = dailySettlementRepo.getByPeriodAndDate(period.id, startDate.toEpochDay())
        assertNotNull(saved)
        assertEquals(DaySettlementMode.CARRY_TO_NEXT_DAY, saved!!.mode)
        assertEquals(200, saved.amount)
    }

    @Test(expected = IllegalStateException::class)
    fun `duplicate apply for same day throws`() = runBlocking {
        val startDate = today.minusDays(2)
        val endDate = today.plusDays(2)
        val period = makePeriod(startDate = startDate, endDate = endDate)

        val periodRepo = FakePeriodRepository().apply { periodById = period }
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val useCase = ApplyDaySettlementUseCase(
            dailySettlementRepo,
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            BudgetMutationGuard()
        )

        useCase(period.id, startDate.toEpochDay(), DaySettlementMode.DISTRIBUTE_REMAINING_DAYS)
        useCase(period.id, startDate.toEpochDay(), DaySettlementMode.DISTRIBUTE_REMAINING_DAYS)
        Unit
    }

    @Test(expected = IllegalStateException::class)
    fun `apply for today not closed throws`() = runBlocking {
        val startDate = today
        val endDate = today.plusDays(4)
        val period = makePeriod(startDate = startDate, endDate = endDate)

        val periodRepo = FakePeriodRepository().apply { periodById = period }
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val useCase = ApplyDaySettlementUseCase(
            dailySettlementRepo,
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            BudgetMutationGuard()
        )

        useCase(period.id, today.toEpochDay(), DaySettlementMode.DISTRIBUTE_REMAINING_DAYS)
        Unit
    }

    @Test(expected = IllegalStateException::class)
    fun `apply with leftover less than or equal to zero throws`() = runBlocking {
        val startDate = today.minusDays(1)
        val endDate = today.plusDays(1)
        val period = makePeriod(startDate = startDate, endDate = endDate)

        val periodRepo = FakePeriodRepository().apply { periodById = period }
        val transactionRepo = FakeTransactionRepository().apply {
            transactions.value = listOf(
                Transaction(
                    id = 1,
                    periodId = period.id,
                    amount = 333,
                    category = "Food",
                    note = null,
                    timestamp = epochMillis(startDate),
                    type = TransactionType.EXPENSE
                )
            )
        }
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val useCase = ApplyDaySettlementUseCase(
            dailySettlementRepo,
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            BudgetMutationGuard()
        )

        useCase(period.id, startDate.toEpochDay(), DaySettlementMode.DISTRIBUTE_REMAINING_DAYS)
        Unit
    }
}
