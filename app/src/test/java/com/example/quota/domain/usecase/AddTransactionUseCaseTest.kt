package com.example.quota.domain.usecase

import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddTransactionUseCaseTest {

    private val period = Period(
        id = 1, totalAmount = 1000, startDate = 0, endDate = Long.MAX_VALUE,
        isActive = true, rolloverMode = RolloverMode.BURN
    )
    private val periodFlow = MutableStateFlow<Period?>(period)
    private val transactionsFlow = MutableStateFlow<List<Transaction>>(emptyList())
    private val regularPaymentsFlow = MutableStateFlow(emptyList<com.example.quota.domain.model.RegularPayment>())

    private val periodRepo = object : PeriodRepository {
        override suspend fun createPeriod(period: Period): Long = 0
        override suspend fun updatePeriod(period: Period) {}
        override fun getActivePeriod(): Flow<Period?> = periodFlow
        override suspend fun getPeriodById(id: Long): Period? = null
        override suspend fun closePeriod(id: Long) {}
    }

    private val transactionRepo = object : TransactionRepository {
        val added = mutableListOf<Transaction>()
        override suspend fun addTransaction(transaction: Transaction): Long {
            added.add(transaction)
            return 1
        }
        override suspend fun updateTransaction(transaction: Transaction) {}
        override suspend fun deleteTransaction(id: Long) {}
        override fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>> = transactionsFlow
        override suspend fun getSumByType(periodId: Long, type: TransactionType): com.example.quota.domain.model.Money = 0
    }

    private val regularPaymentRepo = object : RegularPaymentRepository {
        override suspend fun create(payment: com.example.quota.domain.model.RegularPayment): Long = 0
        override suspend fun update(payment: com.example.quota.domain.model.RegularPayment) {}
        override suspend fun delete(id: Long) {}
        override fun getActive(): Flow<List<com.example.quota.domain.model.RegularPayment>> = regularPaymentsFlow
    }

    private val dailySettlementRepo = object : DailySettlementRepository {
        override suspend fun save(settlement: DailySettlement): Long = 0
        override suspend fun delete(settlement: DailySettlement) {}
        override fun getByPeriodId(periodId: Long): Flow<List<DailySettlement>> = flowOf(emptyList())
        override suspend fun getByPeriodAndDate(periodId: Long, dateEpochDay: Long): DailySettlement? = null
    }

    private val guard = BudgetMutationGuard()
    private val useCase = AddTransactionUseCase(transactionRepo, periodRepo, regularPaymentRepo, dailySettlementRepo, guard)

    @Test(expected = IllegalArgumentException::class)
    fun `invalid amount throws`() = runBlocking {
        useCase(Transaction(0, 1, 0, "Food", null, 0, TransactionType.EXPENSE))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative amount throws`() = runBlocking {
        useCase(Transaction(0, 1, -10, "Food", null, 0, TransactionType.EXPENSE))
    }

    @Test(expected = IllegalStateException::class)
    fun `expired period throws`() = runBlocking {
        periodFlow.value = period.copy(endDate = 0)
        useCase(Transaction(0, 1, 10, "Food", null, 0, TransactionType.EXPENSE))
    }

    @Test(expected = IllegalStateException::class)
    fun `over budget expense throws`() = runBlocking {
        transactionsFlow.value = listOf(
            Transaction(1, 1, 1000, "Food", null, 0, TransactionType.EXPENSE)
        )
        useCase(Transaction(0, 1, 1, "Food", null, 0, TransactionType.EXPENSE))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `goal transfer rejected`() = runBlocking {
        useCase(Transaction(0, 1, 100, "Goal", null, 0, TransactionType.GOAL_TRANSFER))
    }

    @Test
    fun `invalid splits never reach storage`() = runBlocking {
        val tx = Transaction(0, 1, 100, "Food", null, 0, TransactionType.EXPENSE,
            additionalCategories = listOf("Transport"))
        for (invalid in listOf(tx.copy(amount = 1), tx.copy(type = TransactionType.INCOME),
            tx.copy(category = "Transport"), tx.copy(additionalCategories = listOf("Goal")))) {
            assertTrue(runCatching { useCase(invalid) }.exceptionOrNull() is IllegalArgumentException)
        }
        assertTrue(transactionRepo.added.isEmpty())
    }

    @Test
    fun `existing records and split transactions round trip in the same schema`() {
        val oldJson = """{"id":1,"periodId":2,"amount":100,"category":"Food","note":null,"timestamp":3,"type":"EXPENSE"}"""
        val single = Json.decodeFromString(Transaction.serializer(), oldJson)
        assertEquals(mapOf("Food" to 100), single.categoryShares())
        val split = single.copy(additionalCategories = listOf("Shopping"))
        val encoded = Json.encodeToString(Transaction.serializer(), split)
        val loaded = Json.decodeFromString(Transaction.serializer(), encoded)
        assertEquals(mapOf("Food" to 50, "Shopping" to 50), loaded.categoryShares())
    }

    @Test
    fun `valid expense accepted`() = runBlocking {
        useCase(Transaction(0, 1, 100, "Food", null, 0, TransactionType.EXPENSE))
        assertEquals(1, transactionRepo.added.size)
    }
}
