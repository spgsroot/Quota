package com.example.quota.domain.usecase

import com.example.quota.domain.model.INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateActivePeriodSettingsUseCaseTest {

    private val now = System.currentTimeMillis()
    private val tomorrow = now + 86400000
    private val yesterday = now - 86400000

    private val period = Period(
        id = 1, totalAmount = 1000, startDate = now, endDate = tomorrow,
        isActive = true, rolloverMode = RolloverMode.BURN
    )
    private val periodFlow = MutableStateFlow<Period?>(period)
    private val transactionsFlow = MutableStateFlow<List<Transaction>>(emptyList())
    private val regularPaymentsFlow = MutableStateFlow(emptyList<RegularPayment>())

    private val updatedPeriods = mutableListOf<Period>()

    private val periodRepo = object : PeriodRepository {
        override suspend fun createPeriod(period: Period): Long = 0
        override suspend fun updatePeriod(period: Period) {
            updatedPeriods.add(period)
        }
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
        override suspend fun create(payment: RegularPayment): Long = 0
        override suspend fun update(payment: RegularPayment) {}
        override suspend fun delete(id: Long) {}
        override fun getActive(): Flow<List<RegularPayment>> = regularPaymentsFlow
    }

    private val guard = BudgetMutationGuard()
    private val useCase = UpdateActivePeriodSettingsUseCase(periodRepo, transactionRepo, regularPaymentRepo, guard)

    @Test
    fun `no active period returns false`() = runBlocking {
        periodFlow.value = null
        val result = useCase(500, tomorrow, RolloverMode.BURN)
        assertFalse(result)
        assertTrue(updatedPeriods.isEmpty())
        assertTrue(transactionRepo.added.isEmpty())
    }

    @Test
    fun `positive delta creates income adjustment and updates period`() = runBlocking {
        val result = useCase(1200, tomorrow, RolloverMode.ROLL_TO_NEXT_DAY)
        assertTrue(result)
        assertEquals(1, updatedPeriods.size)
        assertEquals(tomorrow, updatedPeriods[0].endDate)
        assertEquals(RolloverMode.ROLL_TO_NEXT_DAY, updatedPeriods[0].rolloverMode)
        assertEquals(1, transactionRepo.added.size)
        val tx = transactionRepo.added[0]
        assertEquals(TransactionType.INCOME, tx.type)
        assertEquals(200, tx.amount)
        assertEquals(INTERNAL_CATEGORY_BALANCE_ADJUSTMENT, tx.category)
    }

    @Test
    fun `negative delta creates expense adjustment and updates period`() = runBlocking {
        val result = useCase(800, tomorrow, RolloverMode.DISTRIBUTE)
        assertTrue(result)
        assertEquals(1, updatedPeriods.size)
        assertEquals(1, transactionRepo.added.size)
        val tx = transactionRepo.added[0]
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(200, tx.amount)
        assertEquals(INTERNAL_CATEGORY_BALANCE_ADJUSTMENT, tx.category)
    }

    @Test
    fun `zero delta updates period without transaction`() = runBlocking {
        val result = useCase(1000, tomorrow, RolloverMode.GOAL)
        assertTrue(result)
        assertEquals(1, updatedPeriods.size)
        assertTrue(transactionRepo.added.isEmpty())
    }

    @Test
    fun `existing expense reduces remaining and delta reflects it`() = runBlocking {
        transactionsFlow.value = listOf(
            Transaction(1, 1, 200, "Food", null, now, TransactionType.EXPENSE)
        )
        val result = useCase(900, tomorrow, RolloverMode.BURN)
        assertTrue(result)
        assertEquals(1, transactionRepo.added.size)
        val tx = transactionRepo.added[0]
        assertEquals(TransactionType.INCOME, tx.type)
        assertEquals(100, tx.amount)
    }

    @Test
    fun `existing regular payment reduces remaining and delta reflects it`() = runBlocking {
        regularPaymentsFlow.value = listOf(
            RegularPayment(1, "Rent", 100, "Bills", Frequency.MONTHLY, now, true)
        )
        val result = useCase(950, tomorrow, RolloverMode.BURN)
        assertTrue(result)
        assertEquals(1, transactionRepo.added.size)
        val tx = transactionRepo.added[0]
        assertEquals(TransactionType.INCOME, tx.type)
        assertEquals(50, tx.amount)
    }

    @Test
    fun `existing goal transfer reduces remaining and delta reflects it`() = runBlocking {
        transactionsFlow.value = listOf(
            Transaction(1, 1, 150, INTERNAL_CATEGORY_BALANCE_ADJUSTMENT, null, now, TransactionType.GOAL_TRANSFER)
        )
        val result = useCase(800, tomorrow, RolloverMode.BURN)
        assertTrue(result)
        assertEquals(1, transactionRepo.added.size)
        val tx = transactionRepo.added[0]
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(50, tx.amount)
    }

    @Test
    fun `combined expenses and regular payments affect delta`() = runBlocking {
        transactionsFlow.value = listOf(
            Transaction(1, 1, 100, "Food", null, now, TransactionType.EXPENSE),
            Transaction(2, 1, 50, "Transport", null, now, TransactionType.EXPENSE)
        )
        regularPaymentsFlow.value = listOf(
            RegularPayment(1, "Sub", 30, "Subs", Frequency.MONTHLY, now, true)
        )
        val result = useCase(850, tomorrow, RolloverMode.BURN)
        assertTrue(result)
        assertEquals(1, transactionRepo.added.size)
        val tx = transactionRepo.added[0]
        assertEquals(TransactionType.INCOME, tx.type)
        assertEquals(30, tx.amount)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid amount throws`() {
        runBlocking {
            useCase(0, tomorrow, RolloverMode.BURN)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `end date before today throws`() {
        runBlocking {
            useCase(1000, yesterday, RolloverMode.BURN)
        }
    }

    @Test(expected = IllegalStateException::class)
    fun `expired period throws`() {
        runBlocking {
            periodFlow.value = period.copy(endDate = yesterday)
            useCase(1000, tomorrow, RolloverMode.BURN)
        }
    }

    @Test
    fun `syncDefaultAccount adjusts default account balance when true and skips when false`() = runBlocking {
        val accountsFlow = MutableStateFlow(
            listOf(
                com.example.quota.domain.model.Account(id = 1L, name = "Main", balance = 1000, isDefault = true),
                com.example.quota.domain.model.Account(id = 2L, name = "Savings", balance = 5000, isDefault = false)
            )
        )
        val accountRepo = object : com.example.quota.domain.repository.AccountRepository {
            override fun getAllAccounts(): Flow<List<com.example.quota.domain.model.Account>> = accountsFlow
            override suspend fun getAccountById(id: Long) = accountsFlow.value.find { it.id == id }
            override suspend fun createAccount(account: com.example.quota.domain.model.Account): Long = 0L
            override suspend fun updateAccount(account: com.example.quota.domain.model.Account) {}
            override suspend fun deleteAccount(id: Long) {}
            override suspend fun adjustBalance(accountId: Long, delta: com.example.quota.domain.model.Money) {
                accountsFlow.value = accountsFlow.value.map {
                    if (it.id == accountId) it.copy(balance = it.balance + delta) else it
                }
            }
            override suspend fun transferBetweenAccounts(fromAccountId: Long, toAccountId: Long, amount: com.example.quota.domain.model.Money) {}
        }

        val withAccounts = UpdateActivePeriodSettingsUseCase(
            periodRepo, transactionRepo, regularPaymentRepo, guard, accountRepo
        )

        // syncDefaultAccount = true: balance 1000 -> 1300 adjusts default account by +300, leaves savings untouched
        withAccounts(1300, tomorrow, RolloverMode.BURN, syncDefaultAccount = true)
        assertEquals(1300, accountRepo.getAccountById(1L)?.balance)
        assertEquals(5000, accountRepo.getAccountById(2L)?.balance)

        // syncDefaultAccount = false: does NOT adjust default account again
        withAccounts(900, tomorrow, RolloverMode.BURN, syncDefaultAccount = false)
        assertEquals(1300, accountRepo.getAccountById(1L)?.balance)
        assertEquals(5000, accountRepo.getAccountById(2L)?.balance)
    }
}

