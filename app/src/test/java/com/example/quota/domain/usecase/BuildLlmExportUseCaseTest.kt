package com.example.quota.domain.usecase

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.Goal
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.DailySettlementRepository
import com.example.quota.domain.repository.GoalRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildLlmExportUseCaseTest {

    private val now = System.currentTimeMillis()
    private val msPerDay = 24 * 60 * 60 * 1000L

    private val activePeriod = Period(
        id = 2L,
        totalAmount = 30_000,
        startDate = now - 5 * msPerDay,
        endDate = now + 25 * msPerDay,
        isActive = true,
        rolloverMode = RolloverMode.DISTRIBUTE
    )

    private val accounts = listOf(
        Account(id = 1L, name = "Тинькофф", balance = 18_500, icon = "💳", isDefault = true),
        Account(id = 2L, name = "Наличные", balance = 4_500, icon = "💵", isDefault = false)
    )

    private val subscriptions = listOf(
        RegularPayment(
            id = 10L,
            name = "Яндекс Плюс",
            amount = 399,
            category = "Subscriptions",
            frequency = Frequency.MONTHLY,
            startDate = now - 30 * msPerDay,
            isActive = true,
            accountId = 1L,
            billingDay = 5
        ),
        RegularPayment(
            id = 11L,
            name = "Netflix",
            amount = 1200,
            category = "Subscriptions",
            frequency = Frequency.MONTHLY,
            startDate = now - 30 * msPerDay,
            isActive = false,
            accountId = 1L,
            billingDay = 20
        )
    )

    private val goals = listOf(
        Goal(id = 1L, name = "Отпуск", targetAmount = 100_000, currentAmount = 25_000, deadline = null, icon = "✈️")
    )

    private val currentPeriodTx = listOf(
        Transaction(
            id = 101L,
            periodId = 2L,
            amount = 850,
            category = "Food",
            note = "Кофе и обед",
            timestamp = now - 3600_000L,
            type = TransactionType.EXPENSE,
            accountId = 1L
        ),
        Transaction(
            id = 102L,
            periodId = 2L,
            amount = 300,
            category = "Transport",
            note = "Такси",
            timestamp = now - 7200_000L,
            type = TransactionType.EXPENSE,
            accountId = 2L
        )
    )

    private val oldPeriodTx = Transaction(
        id = 50L,
        periodId = 1L,
        amount = 2500,
        category = "Shopping",
        note = "Кроссовки",
        timestamp = now - 40 * msPerDay,
        type = TransactionType.EXPENSE,
        accountId = 1L
    )

    private fun createUseCase(currentPeriodTx: List<Transaction> = this.currentPeriodTx): BuildLlmExportUseCase {
        val periodRepo = object : PeriodRepository {
            override suspend fun createPeriod(period: Period): Long = 0L
            override suspend fun updatePeriod(period: Period) {}
            override fun getActivePeriod(): Flow<Period?> = flowOf(activePeriod)
            override suspend fun getPeriodById(id: Long): Period? = activePeriod
            override suspend fun closePeriod(id: Long) {}
        }
        val txRepo = object : TransactionRepository {
            override suspend fun addTransaction(transaction: Transaction): Long = 0L
            override suspend fun updateTransaction(transaction: Transaction) {}
            override suspend fun deleteTransaction(id: Long) {}
            override fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>> = flowOf(currentPeriodTx)
            override fun getAllTransactions(): Flow<List<Transaction>> = flowOf(currentPeriodTx + oldPeriodTx)
            override suspend fun getSumByType(periodId: Long, type: TransactionType): Money = 0
        }
        val accountRepo = object : AccountRepository {
            override fun getAllAccounts(): Flow<List<Account>> = flowOf(accounts)
            override suspend fun getAccountById(id: Long): Account? = accounts.find { it.id == id }
            override suspend fun createAccount(account: Account): Long = 0L
            override suspend fun updateAccount(account: Account) {}
            override suspend fun deleteAccount(id: Long) {}
            override suspend fun adjustBalance(accountId: Long, delta: Money) {}
            override suspend fun transferBetweenAccounts(fromAccountId: Long, toAccountId: Long, amount: Money) {}
        }
        val regularRepo = object : RegularPaymentRepository {
            override suspend fun create(payment: RegularPayment): Long = 0L
            override suspend fun update(payment: RegularPayment) {}
            override suspend fun delete(id: Long) {}
            override fun getActive(): Flow<List<RegularPayment>> = flowOf(subscriptions.filter { it.isActive })
            override fun getAll(): Flow<List<RegularPayment>> = flowOf(subscriptions)
        }
        val goalRepo = object : GoalRepository {
            override suspend fun createGoal(goal: Goal): Long = 0L
            override suspend fun updateGoal(goal: Goal) {}
            override suspend fun deleteGoal(id: Long) {}
            override fun getGoals(): Flow<List<Goal>> = flowOf(goals)
            override suspend fun getGoalById(id: Long): Goal? = goals.first()
        }
        val settlementRepo = object : DailySettlementRepository {
            override suspend fun save(settlement: DailySettlement): Long = 0L
            override suspend fun delete(settlement: DailySettlement) {}
            override fun getByPeriodId(periodId: Long): Flow<List<DailySettlement>> = flowOf(emptyList())
            override suspend fun getByPeriodAndDate(periodId: Long, dateEpochDay: Long): DailySettlement? = null
        }

        val snapshotUseCase = GetBudgetSnapshotUseCase(
            periodRepo, txRepo, regularRepo, settlementRepo
        )

        return BuildLlmExportUseCase(
            periodRepository = periodRepo,
            transactionRepository = txRepo,
            accountRepository = accountRepo,
            regularPaymentRepository = regularRepo,
            goalRepository = goalRepo,
            getBudgetSnapshotUseCase = snapshotUseCase,
            nowMillis = { now }
        )
    }

    @Test
    fun `expense split contributes shares to totals and a single history entry`() = runBlocking {
        val tx = currentPeriodTx.first().copy(amount = 101, additionalCategories = listOf("Transport"))
        val report = createUseCase(listOf(tx, currentPeriodTx.last()))(LlmExportScope.CURRENT_PERIOD, false, "ru")
        assertEquals(2, report.transactionCount)
        assertTrue(report.text.contains("Всего расходов: 401"))
        assertTrue(report.text.contains("- Еда: 51 ("))
        assertTrue(report.text.contains("- Транспорт: 350 ("))
        assertTrue(report.text.contains("Еда: 51, Транспорт: 50"))
    }

    @Test
    fun `russian all-history export contains balances, accounts, subscriptions, goals, and full history`() = runBlocking {
        val report = createUseCase()(
            scope = LlmExportScope.ALL_HISTORY,
            includePrompt = true,
            language = "ru"
        )

        assertEquals(3, report.transactionCount)
        assertEquals(2, report.accountCount)
        assertEquals(2, report.subscriptionCount)
        assertEquals(23_000, report.totalAccountsBalance)

        assertTrue(report.text.contains("Проанализируй мои личные финансы"))
        assertTrue(report.text.contains("# Финансовый отчёт Quota"))
        assertTrue(report.text.contains("## 1. Остаток средств и бюджет"))
        assertTrue(report.text.contains("## 2. Распределение по счетам"))
        assertTrue(report.text.contains("Тинькофф"))
        assertTrue(report.text.contains("[основной / бюджет]"))
        assertTrue(report.text.contains("Наличные"))
        assertTrue(report.text.contains("[накопления]"))
        assertTrue(report.text.contains("Накопления (остальные счета): 4 500"))
        assertTrue(report.text.contains("списано 3 350")) // 850 + 2500 on account 1
        assertTrue(report.text.contains("списано 300"))   // 300 on account 2
        assertTrue(report.text.contains("## 3. Ежемесячные траты и подписки"))
        assertTrue(report.text.contains("Яндекс Плюс"))
        assertTrue(report.text.contains("Netflix"))
        assertTrue(report.text.contains("## 5. Цели накопления"))
        assertTrue(report.text.contains("Отпуск"))
        assertTrue(report.text.contains("## 6. История операций (3)"))
        assertTrue(report.text.contains("Кофе и обед"))
        assertTrue(report.text.contains("Кроссовки"))
    }

    @Test
    fun `current period scope excludes older periods and omits prompt when disabled`() = runBlocking {
        val report = createUseCase()(
            scope = LlmExportScope.CURRENT_PERIOD,
            includePrompt = false,
            language = "en"
        )

        assertEquals(2, report.transactionCount)
        assertFalse(report.text.contains("Analyze my personal finances"))
        assertTrue(report.text.contains("# Quota Financial Export"))
        assertTrue(report.text.contains("Current period"))
        assertTrue(report.text.contains("Кофе и обед"))
        assertFalse(report.text.contains("Кроссовки"))
    }

    @Test
    fun `deleted account spending is accounted for under unassigned spending in section 2`() = runBlocking {
        val deletedAccountTx = Transaction(
            id = 200L,
            periodId = 2L,
            amount = 777,
            category = "Food",
            note = "Old card lunch",
            timestamp = now - 1000L,
            type = TransactionType.EXPENSE,
            accountId = 999L
        )
        val periodRepo = object : PeriodRepository {
            override suspend fun createPeriod(period: Period): Long = 0L
            override suspend fun updatePeriod(period: Period) {}
            override fun getActivePeriod(): Flow<Period?> = flowOf(activePeriod)
            override suspend fun getPeriodById(id: Long): Period? = activePeriod
            override suspend fun closePeriod(id: Long) {}
        }
        val txRepo = object : TransactionRepository {
            override suspend fun addTransaction(transaction: Transaction): Long = 0L
            override suspend fun updateTransaction(transaction: Transaction) {}
            override suspend fun deleteTransaction(id: Long) {}
            override fun getTransactionsByPeriod(periodId: Long): Flow<List<Transaction>> = flowOf(listOf(deletedAccountTx))
            override fun getAllTransactions(): Flow<List<Transaction>> = flowOf(listOf(deletedAccountTx))
            override suspend fun getSumByType(periodId: Long, type: TransactionType): Money = 0
        }
        val accountRepo = object : AccountRepository {
            override fun getAllAccounts(): Flow<List<Account>> = flowOf(accounts)
            override suspend fun getAccountById(id: Long): Account? = accounts.find { it.id == id }
            override suspend fun createAccount(account: Account): Long = 0L
            override suspend fun updateAccount(account: Account) {}
            override suspend fun deleteAccount(id: Long) {}
            override suspend fun adjustBalance(accountId: Long, delta: Money) {}
            override suspend fun transferBetweenAccounts(fromAccountId: Long, toAccountId: Long, amount: Money) {}
        }
        val regularRepo = object : RegularPaymentRepository {
            override suspend fun create(payment: RegularPayment): Long = 0L
            override suspend fun update(payment: RegularPayment) {}
            override suspend fun delete(id: Long) {}
            override fun getActive(): Flow<List<RegularPayment>> = flowOf(emptyList())
            override fun getAll(): Flow<List<RegularPayment>> = flowOf(emptyList())
        }
        val goalRepo = object : GoalRepository {
            override suspend fun createGoal(goal: Goal): Long = 0L
            override suspend fun updateGoal(goal: Goal) {}
            override suspend fun deleteGoal(id: Long) {}
            override fun getGoals(): Flow<List<Goal>> = flowOf(emptyList())
            override suspend fun getGoalById(id: Long): Goal? = null
        }
        val settlementRepo = object : DailySettlementRepository {
            override suspend fun save(settlement: DailySettlement): Long = 0L
            override suspend fun delete(settlement: DailySettlement) {}
            override fun getByPeriodId(periodId: Long): Flow<List<DailySettlement>> = flowOf(emptyList())
            override suspend fun getByPeriodAndDate(periodId: Long, dateEpochDay: Long): DailySettlement? = null
        }

        val useCase = BuildLlmExportUseCase(
            periodRepository = periodRepo,
            transactionRepository = txRepo,
            accountRepository = accountRepo,
            regularPaymentRepository = regularRepo,
            goalRepository = goalRepo,
            getBudgetSnapshotUseCase = GetBudgetSnapshotUseCase(periodRepo, txRepo, regularRepo, settlementRepo),
            nowMillis = { now }
        )

        val report = useCase(scope = LlmExportScope.ALL_HISTORY, includePrompt = false, language = "en")

        assertTrue(report.text.contains("Unassigned / deleted accounts: spent 777"))
    }
}
