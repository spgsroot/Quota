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
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GetPendingDaySettlementUseCaseTest {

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
    fun `no active period emits null`() = runBlocking {
        val periodRepo = FakePeriodRepository()
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val useCase = GetPendingDaySettlementUseCase(
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            dailySettlementRepo
        )

        assertNull(useCase().first())
    }

    @Test
    fun `closed day with leftover and no settlement emits pending settlement`() = runBlocking {
        val periodRepo = FakePeriodRepository()
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val startDate = today.minusDays(1)
        val endDate = today.plusDays(2)
        val period = makePeriod(startDate = startDate, endDate = endDate)
        periodRepo.activePeriod.value = period

        val useCase = GetPendingDaySettlementUseCase(
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            dailySettlementRepo
        )

        val pending = useCase().first()
        assertNotNull(pending)
        assertEquals(period.id, pending!!.periodId)
        assertEquals(startDate.toEpochDay(), pending.dateEpochDay)
        assertEquals(250, pending.amount)
    }

    @Test
    fun `leftover less than or equal to zero emits null`() = runBlocking {
        val periodRepo = FakePeriodRepository()
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val startDate = today.minusDays(1)
        val endDate = today.plusDays(1)
        val period = makePeriod(startDate = startDate, endDate = endDate)
        periodRepo.activePeriod.value = period

        transactionRepo.transactions.value = listOf(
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

        val useCase = GetPendingDaySettlementUseCase(
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            dailySettlementRepo
        )

        assertNull(useCase().first())
    }

    @Test
    fun `existing settlement for the day emits null`() = runBlocking {
        val periodRepo = FakePeriodRepository()
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val startDate = today.minusDays(1)
        val endDate = today.plusDays(2)
        val period = makePeriod(startDate = startDate, endDate = endDate)
        periodRepo.activePeriod.value = period

        dailySettlementRepositorySave(dailySettlementRepo, period.id, startDate.toEpochDay(), 250)

        val useCase = GetPendingDaySettlementUseCase(
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            dailySettlementRepo
        )

        assertNull(useCase().first())
    }

    @Test
    fun `multiple unsettled days returns oldest pending day first`() = runBlocking {
        val periodRepo = FakePeriodRepository()
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val startDate = today.minusDays(3)
        val endDate = today.plusDays(2)
        val period = makePeriod(startDate = startDate, endDate = endDate)
        periodRepo.activePeriod.value = period

        val useCase = GetPendingDaySettlementUseCase(
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            dailySettlementRepo
        )

        val pending = useCase().first()
        assertNotNull(pending)
        assertEquals(startDate.toEpochDay(), pending!!.dateEpochDay)
        assertEquals(166, pending.amount)
    }

    @Test
    fun `after applying a settlement the next pending day is emitted`() = runBlocking {
        val periodRepo = FakePeriodRepository()
        val transactionRepo = FakeTransactionRepository()
        val regularPaymentRepo = FakeRegularPaymentRepository()
        val dailySettlementRepo = FakeDailySettlementRepository()

        val startDate = today.minusDays(3)
        val endDate = today.plusDays(2)
        val period = makePeriod(startDate = startDate, endDate = endDate)
        periodRepo.activePeriod.value = period
        periodRepo.periodById = period

        val getPendingUseCase = GetPendingDaySettlementUseCase(
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            dailySettlementRepo
        )

        val applyUseCase = ApplyDaySettlementUseCase(
            dailySettlementRepo,
            periodRepo,
            transactionRepo,
            regularPaymentRepo,
            BudgetMutationGuard()
        )

        val firstPending = getPendingUseCase().first()
        assertNotNull(firstPending)
        assertEquals(startDate.toEpochDay(), firstPending!!.dateEpochDay)

        applyUseCase(period.id, startDate.toEpochDay(), DaySettlementMode.DISTRIBUTE_REMAINING_DAYS)

        val secondPending = getPendingUseCase().first()
        assertNotNull(secondPending)
        assertEquals(startDate.plusDays(1).toEpochDay(), secondPending!!.dateEpochDay)
        assertEquals(200, secondPending.amount)
    }

    private suspend fun dailySettlementRepositorySave(
        repo: FakeDailySettlementRepository,
        periodId: Long,
        dateEpochDay: Long,
        amount: Int
    ) {
        repo.save(
            DailySettlement(
                id = 0,
                periodId = periodId,
                dateEpochDay = dateEpochDay,
                amount = amount,
                mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS,
                createdAt = System.currentTimeMillis()
            )
        )
    }
}
