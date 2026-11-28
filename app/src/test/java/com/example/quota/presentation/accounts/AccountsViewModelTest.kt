@file:OptIn(ExperimentalCoroutinesApi::class)

package com.example.quota.presentation.accounts

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class AccountsMainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description?) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description?) {
        Dispatchers.resetMain()
    }
}

class AccountsViewModelTest {

    @get:Rule
    val mainDispatcherRule = AccountsMainDispatcherRule()

    private class FakeAccountRepo(initial: List<Account> = emptyList()) : AccountRepository {
        val accountsFlow = MutableStateFlow(initial)
        private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1L

        override fun getAllAccounts(): Flow<List<Account>> = accountsFlow
        override suspend fun getAccountById(id: Long): Account? = accountsFlow.value.find { it.id == id }
        override suspend fun createAccount(account: Account): Long {
            val id = nextId++
            val shouldBeDefault = account.isDefault || accountsFlow.value.isEmpty()
            val normalized = if (shouldBeDefault) {
                accountsFlow.value.map { it.copy(isDefault = false) }
            } else {
                accountsFlow.value
            }
            accountsFlow.value = normalized + account.copy(id = id, isDefault = shouldBeDefault)
            return id
        }
        override suspend fun updateAccount(account: Account) {
            val current = accountsFlow.value
            val updated = if (account.isDefault) {
                current.map { if (it.id == account.id) account else it.copy(isDefault = false) }
            } else {
                val mapped = current.map { if (it.id == account.id) account else it }.toMutableList()
                if (mapped.none { it.isDefault } && mapped.isNotEmpty()) {
                    mapped[0] = mapped[0].copy(isDefault = true)
                }
                mapped
            }
            accountsFlow.value = updated
        }
        override suspend fun deleteAccount(id: Long) {
            val remaining = accountsFlow.value.filterNot { it.id == id }.toMutableList()
            if (remaining.isNotEmpty() && remaining.none { it.isDefault }) {
                remaining[0] = remaining[0].copy(isDefault = true)
            }
            accountsFlow.value = remaining
        }
        override suspend fun adjustBalance(accountId: Long, delta: Money) {}
        override suspend fun transferBetweenAccounts(fromAccountId: Long, toAccountId: Long, amount: Money) {}
    }

    private class FakeRegularPaymentRepo(initial: List<RegularPayment> = emptyList()) : RegularPaymentRepository {
        val allFlow = MutableStateFlow(initial)
        private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1L

        override suspend fun create(payment: RegularPayment): Long {
            val id = nextId++
            allFlow.value = allFlow.value + payment.copy(id = id)
            return id
        }
        override suspend fun update(payment: RegularPayment) {
            allFlow.value = allFlow.value.map { if (it.id == payment.id) payment else it }
        }
        override suspend fun delete(id: Long) {
            allFlow.value = allFlow.value.filterNot { it.id == id }
        }
        override fun getActive(): Flow<List<RegularPayment>> = MutableStateFlow(allFlow.value.filter { it.isActive })
        override fun getAll(): Flow<List<RegularPayment>> = allFlow
    }

    @Test
    fun `saving account adds to repository and computes total balance`() = runTest(mainDispatcherRule.dispatcher) {
        val accountRepo = FakeAccountRepo(
            listOf(Account(id = 1L, name = "Card", balance = 5000, isDefault = true))
        )
        val regularRepo = FakeRegularPaymentRepo()
        val vm = AccountsViewModel(
            accountRepository = accountRepo,
            regularPaymentRepository = regularRepo,
            budgetSnapshotFlow = flowOf(null),
            activePeriodFlow = flowOf(null),
            transferBetweenAccounts = { _, _, _ -> },
            chargeRegularPayment = {},
            updateActivePeriodSettings = { _, _, _ -> true },
            getString = { "msg" },
            mapDomainError = { it ?: "err" }
        )
        advanceUntilIdle()

        vm.handleEvent(
            AccountsEvent.SaveAccount(
                id = null,
                name = "Наличные",
                balanceText = "3500",
                icon = "💵",
                isDefault = false
            )
        )
        advanceUntilIdle()

        assertEquals(2, vm.state.value.accounts.size)
        assertEquals(8500, vm.state.value.totalAccountsBalance)
        assertFalse(vm.state.value.showAccountEditor)
    }

    @Test
    fun `creating, toggling, and charging subscription works`() = runTest(mainDispatcherRule.dispatcher) {
        val accountRepo = FakeAccountRepo(
            listOf(Account(id = 1L, name = "Card", balance = 5000, isDefault = true))
        )
        val regularRepo = FakeRegularPaymentRepo()
        val charged = mutableListOf<RegularPayment>()
        val vm = AccountsViewModel(
            accountRepository = accountRepo,
            regularPaymentRepository = regularRepo,
            budgetSnapshotFlow = flowOf(null),
            activePeriodFlow = flowOf(null),
            transferBetweenAccounts = { _, _, _ -> },
            chargeRegularPayment = { charged.add(it) },
            updateActivePeriodSettings = { _, _, _ -> true },
            getString = { "msg" },
            mapDomainError = { it ?: "err" },
            nowMillis = { 1000L }
        )
        advanceUntilIdle()

        vm.handleEvent(
            AccountsEvent.SaveSubscription(
                id = null,
                name = "Spotify",
                amountText = "299",
                category = "Subscriptions",
                frequency = Frequency.MONTHLY,
                accountId = 1L,
                billingDayText = "15",
                isActive = true
            )
        )
        advanceUntilIdle()

        assertEquals(1, vm.state.value.subscriptions.size)
        val sub = vm.state.value.subscriptions.first()
        assertEquals("Spotify", sub.name)
        assertEquals(299, vm.state.value.activeSubscriptionsTotal)
        assertEquals(15, sub.billingDay)

        vm.handleEvent(AccountsEvent.ChargeSubscriptionNow(sub))
        advanceUntilIdle()
        assertEquals(listOf(sub), charged)

        vm.handleEvent(AccountsEvent.ToggleSubscriptionActive(sub))
        advanceUntilIdle()
        assertFalse(vm.state.value.subscriptions.first().isActive)
        assertEquals(0, vm.state.value.activeSubscriptionsTotal)
    }

    @Test
    fun `transfer between accounts invokes callback and closes sheet`() = runTest(mainDispatcherRule.dispatcher) {
        val accountRepo = FakeAccountRepo(
            listOf(
                Account(id = 1L, name = "Card", balance = 5000, isDefault = true),
                Account(id = 2L, name = "Cash", balance = 1000)
            )
        )
        val transfers = mutableListOf<Triple<Long, Long, Money>>()
        val vm = AccountsViewModel(
            accountRepository = accountRepo,
            regularPaymentRepository = FakeRegularPaymentRepo(),
            budgetSnapshotFlow = flowOf(null),
            activePeriodFlow = flowOf(null),
            transferBetweenAccounts = { from, to, amount -> transfers.add(Triple(from, to, amount)) },
            chargeRegularPayment = {},
            updateActivePeriodSettings = { _, _, _ -> true },
            getString = { "msg" },
            mapDomainError = { it ?: "err" }
        )
        advanceUntilIdle()

        vm.handleEvent(AccountsEvent.OpenTransferSheet)
        assertTrue(vm.state.value.showTransferSheet)

        vm.handleEvent(AccountsEvent.ConfirmAccountTransfer(fromAccountId = 1L, toAccountId = 2L, amountText = "1200"))
        advanceUntilIdle()

        assertEquals(listOf(Triple(1L, 2L, 1200)), transfers)
        assertFalse(vm.state.value.showTransferSheet)
    }

    @Test
    fun `sync budget to accounts updates active period balance to default account only`() = runTest(mainDispatcherRule.dispatcher) {
        val accountRepo = FakeAccountRepo(
            listOf(
                Account(id = 1L, name = "Card", balance = 10_000, isDefault = true),
                Account(id = 2L, name = "Savings", balance = 5_000, isDefault = false)
            )
        )
        val period = Period(1L, 12_000, 0L, Long.MAX_VALUE, true, RolloverMode.DISTRIBUTE)
        val synced = mutableListOf<Money>()
        val vm = AccountsViewModel(
            accountRepository = accountRepo,
            regularPaymentRepository = FakeRegularPaymentRepo(),
            budgetSnapshotFlow = flowOf(
                BudgetSnapshot(1L, 12_000, 0, 0, 0, 0, 12_000, 10, 1200, 1200, false)
            ),
            activePeriodFlow = flowOf(period),
            transferBetweenAccounts = { _, _, _ -> },
            chargeRegularPayment = {},
            updateActivePeriodSettings = { balance, _, _ ->
                synced.add(balance)
                true
            },
            getString = { "msg" },
            mapDomainError = { it ?: "err" }
        )
        advanceUntilIdle()

        assertEquals(10_000, vm.state.value.defaultAccountBalance)
        assertEquals(5_000, vm.state.value.savingsBalance)

        vm.handleEvent(AccountsEvent.SyncBudgetToAccounts)
        advanceUntilIdle()

        assertEquals(listOf(10_000), synced)
    }

    @Test
    fun `switching default account or editing default balance auto-syncs active period while editing savings does not`() = runTest(mainDispatcherRule.dispatcher) {
        val accountRepo = FakeAccountRepo(
            listOf(
                Account(id = 1L, name = "Card", balance = 10_000, isDefault = true),
                Account(id = 2L, name = "Savings", balance = 25_000, isDefault = false)
            )
        )
        val period = Period(1L, 10_000, 0L, Long.MAX_VALUE, true, RolloverMode.DISTRIBUTE)
        val synced = mutableListOf<Money>()
        val vm = AccountsViewModel(
            accountRepository = accountRepo,
            regularPaymentRepository = FakeRegularPaymentRepo(),
            budgetSnapshotFlow = flowOf(
                BudgetSnapshot(1L, 10_000, 0, 0, 0, 0, 10_000, 10, 1000, 1000, false)
            ),
            activePeriodFlow = flowOf(period),
            transferBetweenAccounts = { _, _, _ -> },
            chargeRegularPayment = {},
            updateActivePeriodSettings = { balance, _, _ ->
                synced.add(balance)
                true
            },
            getString = { "msg" },
            mapDomainError = { it ?: "err" }
        )
        advanceUntilIdle()

        // Editing savings account must NOT sync active period
        vm.handleEvent(
            AccountsEvent.SaveAccount(
                id = 2L,
                name = "Savings",
                balanceText = "30000",
                icon = "🏦",
                isDefault = false
            )
        )
        advanceUntilIdle()
        assertEquals(emptyList<Money>(), synced)

        // Switching savings account to default MUST auto-sync active period to its balance (30_000)
        vm.handleEvent(
            AccountsEvent.SaveAccount(
                id = 2L,
                name = "Savings",
                balanceText = "30000",
                icon = "🏦",
                isDefault = true
            )
        )
        advanceUntilIdle()
        assertEquals(listOf(30_000), synced)
    }

    @Test
    fun `deleting account unlinks subscriptions referencing that account`() = runTest(mainDispatcherRule.dispatcher) {
        val accountRepo = FakeAccountRepo(
            listOf(
                Account(id = 1L, name = "Card", balance = 5000, isDefault = true),
                Account(id = 2L, name = "OldCard", balance = 1000)
            )
        )
        val regularRepo = FakeRegularPaymentRepo(
            listOf(
                RegularPayment(
                    id = 10L,
                    name = "Music",
                    amount = 300,
                    category = "Subscriptions",
                    frequency = Frequency.MONTHLY,
                    startDate = 100L,
                    isActive = true,
                    accountId = 2L,
                    billingDay = 5
                ),
                RegularPayment(
                    id = 11L,
                    name = "Cloud",
                    amount = 200,
                    category = "Subscriptions",
                    frequency = Frequency.MONTHLY,
                    startDate = 100L,
                    isActive = true,
                    accountId = 1L,
                    billingDay = 10
                )
            )
        )
        val vm = AccountsViewModel(
            accountRepository = accountRepo,
            regularPaymentRepository = regularRepo,
            budgetSnapshotFlow = flowOf(null),
            activePeriodFlow = flowOf(null),
            transferBetweenAccounts = { _, _, _ -> },
            chargeRegularPayment = {},
            updateActivePeriodSettings = { _, _, _ -> true },
            getString = { "msg" },
            mapDomainError = { it ?: "err" }
        )
        advanceUntilIdle()

        vm.handleEvent(AccountsEvent.DeleteAccount(2L))
        advanceUntilIdle()

        assertEquals(1, vm.state.value.accounts.size)
        assertEquals(null, regularRepo.allFlow.value.first { it.id == 10L }.accountId)
        assertEquals(1L, regularRepo.allFlow.value.first { it.id == 11L }.accountId)
    }

    @Test
    fun `duplicate charge subscription taps execute at most once`() = runTest(mainDispatcherRule.dispatcher) {
        val sub = RegularPayment(
            id = 1L,
            name = "Spotify",
            amount = 299,
            category = "Subscriptions",
            frequency = Frequency.MONTHLY,
            startDate = 100L,
            isActive = true,
            accountId = 1L,
            billingDay = 15
        )
        var chargeCount = 0
        val vm = AccountsViewModel(
            accountRepository = FakeAccountRepo(),
            regularPaymentRepository = FakeRegularPaymentRepo(listOf(sub)),
            budgetSnapshotFlow = flowOf(null),
            activePeriodFlow = flowOf(null),
            transferBetweenAccounts = { _, _, _ -> },
            chargeRegularPayment = { chargeCount++ },
            updateActivePeriodSettings = { _, _, _ -> true },
            getString = { "msg" },
            mapDomainError = { it ?: "err" }
        )
        advanceUntilIdle()

        vm.handleEvent(AccountsEvent.ChargeSubscriptionNow(sub))
        vm.handleEvent(AccountsEvent.ChargeSubscriptionNow(sub))
        advanceUntilIdle()

        assertEquals(1, chargeCount)
        assertFalse(vm.state.value.isSaving)
    }
}
