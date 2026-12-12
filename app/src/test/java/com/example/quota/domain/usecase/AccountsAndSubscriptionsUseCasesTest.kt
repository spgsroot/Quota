package com.example.quota.domain.usecase

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountsAndSubscriptionsUseCasesTest {

    private class FakeAccountRepository(
        initial: List<Account> = emptyList()
    ) : AccountRepository {
        val state = MutableStateFlow(initial)
        var failNextAdjust: Boolean = false
        private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1L

        override fun getAllAccounts(): Flow<List<Account>> = state

        override suspend fun getAccountById(id: Long): Account? =
            state.value.find { it.id == id }

        override suspend fun createAccount(account: Account): Long {
            val id = if (account.id == 0L) nextId++ else account.id
            val created = account.copy(id = id, isDefault = account.isDefault || state.value.isEmpty())
            state.value = if (created.isDefault) {
                state.value.map { it.copy(isDefault = false) } + created
            } else {
                state.value + created
            }
            return id
        }

        override suspend fun updateAccount(account: Account) {
            state.value = state.value.map { if (it.id == account.id) account else it }
        }

        override suspend fun deleteAccount(id: Long) {
            state.value = state.value.filterNot { it.id == id }
        }

        override suspend fun adjustBalance(accountId: Long, delta: Money) {
            if (failNextAdjust) {
                failNextAdjust = false
                throw RuntimeException("Simulated balance update failure")
            }
            state.value = state.value.map {
                if (it.id == accountId) it.copy(balance = it.balance + delta) else it
            }
        }

        override suspend fun transferBetweenAccounts(fromAccountId: Long, toAccountId: Long, amount: Money) {
            state.value = state.value.map {
                when (it.id) {
                    fromAccountId -> it.copy(balance = it.balance - amount)
                    toAccountId -> it.copy(balance = it.balance + amount)
                    else -> it
                }
            }
        }
    }

    private fun makeEnv(accounts: List<Account>): Env {
        val period = Period(
            id = 1L,
            totalAmount = 10_000,
            startDate = 0L,
            endDate = Long.MAX_VALUE,
            isActive = true,
            rolloverMode = RolloverMode.BURN
        )
        val periodFlow = MutableStateFlow<Period?>(period)
        val transactionsFlow = MutableStateFlow<List<Transaction>>(emptyList())
        val regularPaymentsFlow = MutableStateFlow<List<RegularPayment>>(emptyList())
        val accountRepo = FakeAccountRepository(accounts)

        val periodRepo = object : PeriodRepository {
            override suspend fun createPeriod(period: Period): Long = 1L
            override suspend fun updatePeriod(period: Period) {}
            override fun getActivePeriod(): Flow<Period?> = periodFlow
            override suspend fun getPeriodById(id: Long): Period? = period
            override suspend fun closePeriod(id: Long) {}
        }

        val txRepo = object : TransactionRepository {
            private var nextId = 1L
            override suspend fun addTransaction(transaction: Transaction): Long {
                val id = nextId++
                transactionsFlow.value = transactionsFlow.value + transaction.copy(id = id)
                return id
            }
            override suspend fun updateTransaction(transaction: Transaction) {}
            override suspend fun deleteTransaction(id: Long) {
                transactionsFlow.value = transactionsFlow.value.filterNot { it.id == id }
            }
            override fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>> = transactionsFlow
            override fun getAllTransactions(): Flow<List<Transaction>> = transactionsFlow
            override suspend fun getSumByType(periodId: Long, type: TransactionType): Money =
                transactionsFlow.value.filter { it.type == type }.sumOf { it.amount }
        }

        val regularRepo = object : RegularPaymentRepository {
            override suspend fun create(payment: RegularPayment): Long = 1L
            override suspend fun update(payment: RegularPayment) {}
            override suspend fun delete(id: Long) {}
            override fun getActive(): Flow<List<RegularPayment>> = regularPaymentsFlow
            override fun getAll(): Flow<List<RegularPayment>> = regularPaymentsFlow
        }

        val settlementRepo = object : DailySettlementRepository {
            override suspend fun save(settlement: DailySettlement): Long = 1L
            override suspend fun delete(settlement: DailySettlement) {}
            override fun getByPeriodId(periodId: Long): Flow<List<DailySettlement>> = flowOf(emptyList())
            override suspend fun getByPeriodAndDate(periodId: Long, dateEpochDay: Long): DailySettlement? = null
        }

        val guard = BudgetMutationGuard()
        val addTransactionUseCase = AddTransactionUseCase(
            txRepo, periodRepo, regularRepo, settlementRepo, guard, accountRepo
        )
        return Env(accountRepo, periodRepo, txRepo, guard, addTransactionUseCase)
    }

    private data class Env(
        val accountRepo: FakeAccountRepository,
        val periodRepo: PeriodRepository,
        val txRepo: TransactionRepository,
        val guard: BudgetMutationGuard,
        val addTransactionUseCase: AddTransactionUseCase
    )

    @Test
    fun `expense deducts from specified account and income credits specified account`() = runBlocking {
        val env = makeEnv(
            listOf(
                Account(id = 1L, name = "Card", balance = 5000, isDefault = true),
                Account(id = 2L, name = "Cash", balance = 2000)
            )
        )

        env.addTransactionUseCase(
            Transaction(0, 1L, 750, "Food", "Lunch", 100L, TransactionType.EXPENSE, accountId = 1L)
        )
        env.addTransactionUseCase(
            Transaction(0, 1L, 1200, "IncomeToday", "Bonus", 200L, TransactionType.INCOME, accountId = 2L)
        )

        assertEquals(4250, env.accountRepo.getAccountById(1L)?.balance)
        assertEquals(3200, env.accountRepo.getAccountById(2L)?.balance)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `expense with unknown account id throws`() = runBlocking {
        val env = makeEnv(listOf(Account(id = 1L, name = "Card", balance = 5000, isDefault = true)))
        env.addTransactionUseCase(
            Transaction(0, 1L, 500, "Food", null, 100L, TransactionType.EXPENSE, accountId = 99L)
        )
    }

    @Test
    fun `split checks full budget and debits one transaction on one account`() = runBlocking {
        val env = makeEnv(listOf(Account(id = 1L, name = "Card", balance = 10_000, isDefault = true)))
        val tx = Transaction(0, 1L, 10_001, "Transport", "Trip", 100L, TransactionType.EXPENSE,
            additionalCategories = listOf("Food", "Shopping"))
        assertTrue(runCatching { env.addTransactionUseCase(tx) }.exceptionOrNull() is IllegalStateException)
        env.addTransactionUseCase(tx.copy(amount = 101))
        val saved = env.txRepo.getTransactionsByPeriod(1L).first().single()
        assertEquals(mapOf("Transport" to 34, "Food" to 34, "Shopping" to 33), saved.categoryShares())
        assertEquals(9899, env.accountRepo.getAccountById(1L)?.balance)
    }

    @Test
    fun `expense rolls back transaction if account balance update fails`() = runBlocking {
        val env = makeEnv(listOf(Account(id = 1L, name = "Card", balance = 5000, isDefault = true)))
        env.accountRepo.failNextAdjust = true

        val result = runCatching {
            env.addTransactionUseCase(
                Transaction(0, 1L, 500, "Food", null, 100L, TransactionType.EXPENSE, accountId = 1L)
            )
        }

        assertTrue(result.isFailure)
        assertEquals(5000, env.accountRepo.getAccountById(1L)?.balance)
        assertEquals(0, env.txRepo.getSumByType(1L, TransactionType.EXPENSE))
    }

    @Test
    fun `transfer between accounts moves balance atomically`() = runBlocking {
        val env = makeEnv(
            listOf(
                Account(id = 1L, name = "Card", balance = 5000, isDefault = true),
                Account(id = 2L, name = "Savings", balance = 1000)
            )
        )
        val transfer = TransferBetweenAccountsUseCase(env.accountRepo, env.guard)

        transfer(fromAccountId = 1L, toAccountId = 2L, amount = 1500)

        assertEquals(3500, env.accountRepo.getAccountById(1L)?.balance)
        assertEquals(2500, env.accountRepo.getAccountById(2L)?.balance)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `transfer to same account throws`() = runBlocking {
        val env = makeEnv(listOf(Account(id = 1L, name = "Card", balance = 5000, isDefault = true)))
        val transfer = TransferBetweenAccountsUseCase(env.accountRepo, env.guard)
        transfer(fromAccountId = 1L, toAccountId = 1L, amount = 500)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `transfer with non-positive amount throws`() = runBlocking {
        val env = makeEnv(
            listOf(
                Account(id = 1L, name = "Card", balance = 5000, isDefault = true),
                Account(id = 2L, name = "Cash", balance = 1000)
            )
        )
        val transfer = TransferBetweenAccountsUseCase(env.accountRepo, env.guard)
        transfer(fromAccountId = 1L, toAccountId = 2L, amount = 0)
    }

    @Test
    fun `charge regular payment creates expense linked to subscription account`() = runBlocking {
        val env = makeEnv(
            listOf(
                Account(id = 1L, name = "Card", balance = 5000, isDefault = true),
                Account(id = 2L, name = "SubCard", balance = 3000)
            )
        )
        val charge = ChargeRegularPaymentUseCase(env.periodRepo, env.addTransactionUseCase, nowMillis = { 123456L })
        val sub = RegularPayment(
            id = 7L,
            name = "Spotify",
            amount = 299,
            category = "Subscriptions",
            frequency = Frequency.MONTHLY,
            startDate = 100L,
            isActive = true,
            accountId = 2L,
            billingDay = 15
        )

        charge(sub)

        assertEquals(2701, env.accountRepo.getAccountById(2L)?.balance)
        assertEquals(299, env.txRepo.getSumByType(1L, TransactionType.EXPENSE))
    }

    @Test
    fun `ensure default account creates one only when empty`() = runBlocking {
        val env = makeEnv(emptyList())
        val ensureDefault = EnsureDefaultAccountUseCase(env.accountRepo, env.guard)

        ensureDefault(defaultName = "Основной счёт", initialBalance = 15_000)
        ensureDefault(defaultName = "Другой", initialBalance = 99_999)

        assertEquals(1, env.accountRepo.state.value.size)
        assertEquals("Основной счёт", env.accountRepo.state.value.first().name)
        assertEquals(15_000, env.accountRepo.state.value.first().balance)
        assertTrue(env.accountRepo.state.value.first().isDefault)
    }

    @Test
    fun `charge regular payment falls back to default account when linked account was deleted`() = runBlocking {
        val env = makeEnv(
            listOf(Account(id = 1L, name = "Card", balance = 5000, isDefault = true))
        )
        val charge = ChargeRegularPaymentUseCase(
            periodRepository = env.periodRepo,
            addTransactionUseCase = env.addTransactionUseCase,
            accountRepository = env.accountRepo,
            nowMillis = { 123456L }
        )
        val subWithDeletedAccount = RegularPayment(
            id = 9L,
            name = "DeletedCardSub",
            amount = 400,
            category = "Subscriptions",
            frequency = Frequency.MONTHLY,
            startDate = 100L,
            isActive = true,
            accountId = 999L,
            billingDay = 10
        )

        charge(subWithDeletedAccount)

        assertEquals(4600, env.accountRepo.getAccountById(1L)?.balance)
        assertEquals(400, env.txRepo.getSumByType(1L, TransactionType.EXPENSE))
    }

    @Test
    fun `expense without accountId deducts from default account`() = runBlocking {
        val env = makeEnv(
            listOf(
                Account(id = 1L, name = "Main", balance = 10_000, isDefault = true),
                Account(id = 2L, name = "Savings", balance = 50_000, isDefault = false)
            )
        )

        env.addTransactionUseCase(
            Transaction(0, 1L, 1200, "Food", "Dinner", 100L, TransactionType.EXPENSE, accountId = null)
        )

        assertEquals(8_800, env.accountRepo.getAccountById(1L)?.balance)
        assertEquals(50_000, env.accountRepo.getAccountById(2L)?.balance)
    }

    @Test
    fun `expense from savings account does not reduce main budget and is not blocked by main budget limit`() = runBlocking {
        val env = makeEnv(
            listOf(
                Account(id = 1L, name = "Main", balance = 10_000, isDefault = true),
                Account(id = 2L, name = "Savings", balance = 50_000, isDefault = false)
            )
        )

        // Spend 25_000 from savings — exceeds the 10_000 main period budget, must succeed and leave main budget untouched
        env.addTransactionUseCase(
            Transaction(0, 1L, 25_000, "Shopping", "Laptop", 100L, TransactionType.EXPENSE, accountId = 2L)
        )

        assertEquals(10_000, env.accountRepo.getAccountById(1L)?.balance)
        assertEquals(25_000, env.accountRepo.getAccountById(2L)?.balance)

        // Main budget should still allow spending full 10_000 from default account
        env.addTransactionUseCase(
            Transaction(0, 1L, 10_000, "Bills", "Rent", 200L, TransactionType.EXPENSE, accountId = 1L)
        )
        assertEquals(0, env.accountRepo.getAccountById(1L)?.balance)
    }

    @Test
    fun `transfer between default and savings adjusts active period budget while savings-to-savings does not`() = runBlocking {
        val env = makeEnv(
            listOf(
                Account(id = 1L, name = "Main", balance = 10_000, isDefault = true),
                Account(id = 2L, name = "Reserve", balance = 20_000, isDefault = false),
                Account(id = 3L, name = "Deposit", balance = 30_000, isDefault = false)
            )
        )
        val transfer = TransferBetweenAccountsUseCase(
            accountRepository = env.accountRepo,
            budgetMutationGuard = env.guard,
            periodRepository = env.periodRepo,
            transactionRepository = env.txRepo,
            nowMillis = { 1000L }
        )

        // Default -> Savings: reduces main budget by 3000
        transfer(fromAccountId = 1L, toAccountId = 2L, amount = 3_000)
        assertEquals(7_000, env.accountRepo.getAccountById(1L)?.balance)
        assertEquals(23_000, env.accountRepo.getAccountById(2L)?.balance)
        assertEquals(3_000, env.txRepo.getSumByType(1L, TransactionType.EXPENSE))

        // Savings -> Default: increases main budget by 1000
        transfer(fromAccountId = 2L, toAccountId = 1L, amount = 1_000)
        assertEquals(8_000, env.accountRepo.getAccountById(1L)?.balance)
        assertEquals(22_000, env.accountRepo.getAccountById(2L)?.balance)
        assertEquals(1_000, env.txRepo.getSumByType(1L, TransactionType.INCOME))

        // Savings -> Savings: must NOT add any period adjustment transactions
        transfer(fromAccountId = 2L, toAccountId = 3L, amount = 5_000)
        assertEquals(17_000, env.accountRepo.getAccountById(2L)?.balance)
        assertEquals(35_000, env.accountRepo.getAccountById(3L)?.balance)
        assertEquals(3_000, env.txRepo.getSumByType(1L, TransactionType.EXPENSE))
        assertEquals(1_000, env.txRepo.getSumByType(1L, TransactionType.INCOME))
    }
}

