@file:OptIn(ExperimentalCoroutinesApi::class)

package com.example.quota.presentation.main

import com.example.quota.R
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.model.EXPENSE_CATEGORIES
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_DISTRIBUTED
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_TODAY
import com.example.quota.domain.model.PendingSettlement
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description?) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description?) {
        Dispatchers.resetMain()
    }
}

class MainViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val todayMillis = 1_700_000_000_000L

    private fun makeSnapshot(): BudgetSnapshot = BudgetSnapshot(
        periodId = 1,
        periodTotalAmount = 1000,
        expenses = 0,
        incomes = 0,
        goalTransfers = 0,
        regularPaymentDeduction = 0,
        remainingAmount = 1000,
        remainingDays = 10,
        dailyLimit = 100,
        todayRemainingAmount = 100,
        isExpired = false
    )

    private fun createViewModel(
        initialState: MainState = MainState(),
        snapshot: BudgetSnapshot? = makeSnapshot(),
        pendingSettlement: PendingSettlement? = null,
        beforeSave: (Transaction) -> Unit = {},
        pendingSettlementsFlow: MutableStateFlow<PendingSettlement?> = MutableStateFlow(pendingSettlement)
    ): Pair<MainViewModel, TestHarness> {
        val added = mutableListOf<Transaction>()
        val appliedSettlements = mutableListOf<Triple<Long, Long, DaySettlementMode>>()
        val getString: (Int) -> String = { resId ->
            when (resId) {
                R.string.enter_amount -> "Enter amount"
                R.string.transaction_saved -> "Saved"
                R.string.split_too_small -> "Too small"
                R.string.error_no_active_period -> "No active period"
                R.string.error_period_expired -> "Period expired"
                R.string.error_transaction_generic -> "Transaction failed"
                else -> throw IllegalArgumentException("Unknown string resource: $resId")
            }
        }
        val viewModel = MainViewModel(
            budgetSnapshotFlow = MutableStateFlow(snapshot),
            addTransaction = { transaction ->
                beforeSave(transaction)
                added.add(transaction)
            },
            getPendingDaySettlementUseCase = pendingSettlementsFlow,
            applyDaySettlementUseCase = { periodId, dateEpochDay, mode ->
                appliedSettlements.add(Triple(periodId, dateEpochDay, mode))
                1L
            },
            getString = getString,
            nowMillis = { todayMillis },
            mapDomainError = { it ?: "error" },
            initialState = initialState
        )
        return viewModel to TestHarness(added, appliedSettlements)
    }

    private class TestHarness(
        val added: MutableList<Transaction>,
        val appliedSettlements: MutableList<Triple<Long, Long, DaySettlementMode>>
    ) {
        val addedTransactions: List<Transaction> get() = added
    }

    @Test
    fun `income NumpadEnter opens top-up dialog and does not save`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = MainState(inputAmount = "100", transactionMode = TransactionMode.INCOME)
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadEnter)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isTopUpDialogVisible)
        assertEquals(100.0, viewModel.state.value.pendingTopUpAmount, 0.0)
        assertEquals(TopUpDistributionMode.TODAY, viewModel.state.value.pendingTopUpMode)
        assertTrue(harness.addedTransactions.isEmpty())
    }

    @Test
    fun `confirm today saves correct category and note`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = MainState(inputAmount = "100", transactionMode = TransactionMode.INCOME)
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadEnter)
        viewModel.handleEvent(MainEvent.TopUpCommentChanged("bonus"))
        viewModel.handleEvent(MainEvent.ConfirmTopUp)
        advanceUntilIdle()

        assertEquals(1, harness.addedTransactions.size)
        val transaction = harness.addedTransactions.first()
        assertEquals(100, transaction.amount)
        assertEquals(TransactionType.INCOME, transaction.type)
        assertEquals(INTERNAL_CATEGORY_INCOME_TODAY, transaction.category)
        assertEquals("bonus", transaction.note)
        assertFalse(viewModel.state.value.isTopUpDialogVisible)
        assertEquals("", viewModel.state.value.topUpComment)
        assertEquals("0", viewModel.state.value.inputAmount)
    }

    @Test
    fun `confirm distributed saves correct category and note`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = MainState(inputAmount = "200", transactionMode = TransactionMode.INCOME)
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadEnter)
        viewModel.handleEvent(MainEvent.TopUpCommentChanged("spread"))
        viewModel.handleEvent(MainEvent.SelectTopUpMode(TopUpDistributionMode.DISTRIBUTED))
        viewModel.handleEvent(MainEvent.ConfirmTopUp)
        advanceUntilIdle()

        assertEquals(1, harness.addedTransactions.size)
        val transaction = harness.addedTransactions.first()
        assertEquals(200, transaction.amount)
        assertEquals(TransactionType.INCOME, transaction.type)
        assertEquals(INTERNAL_CATEGORY_INCOME_DISTRIBUTED, transaction.category)
        assertEquals("spread", transaction.note)
        assertFalse(viewModel.state.value.isTopUpDialogVisible)
        assertEquals("", viewModel.state.value.topUpComment)
    }

    @Test
    fun `duplicate confirm saves at most one transaction`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = MainState(inputAmount = "100", transactionMode = TransactionMode.INCOME)
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadEnter)
        viewModel.handleEvent(MainEvent.ConfirmTopUp)
        viewModel.handleEvent(MainEvent.ConfirmTopUp)
        advanceUntilIdle()

        assertEquals(1, harness.addedTransactions.size)
        assertEquals(INTERNAL_CATEGORY_INCOME_TODAY, harness.addedTransactions.first().category)
        assertFalse(viewModel.state.value.isTopUpSaving)
    }

    @Test
    fun `dismiss clears pending state without saving`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = MainState(inputAmount = "100", transactionMode = TransactionMode.INCOME)
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadEnter)
        viewModel.handleEvent(MainEvent.TopUpCommentChanged("temporary"))
        viewModel.handleEvent(MainEvent.DismissTopUpDialog)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isTopUpDialogVisible)
        assertEquals(0.0, viewModel.state.value.pendingTopUpAmount, 0.0)
        assertEquals("", viewModel.state.value.topUpComment)
        assertTrue(harness.addedTransactions.isEmpty())
    }

    @Test
    fun `expense NumpadEnter still opens category sheet and does not save`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = MainState(inputAmount = "100", transactionMode = TransactionMode.EXPENSE)
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadEnter)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isCategorySheetVisible)
        assertFalse(viewModel.state.value.isTopUpDialogVisible)
        assertTrue(harness.addedTransactions.isEmpty())
    }

    @Test
    fun `pending settlement emission shows settlement sheet`() = runTest(context = mainDispatcherRule.dispatcher) {
        val pendingFlow = MutableStateFlow<PendingSettlement?>(null)
        val (viewModel, _) = createViewModel(pendingSettlementsFlow = pendingFlow)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isSettlementSheetVisible)

        val settlement = PendingSettlement(periodId = 1, dateEpochDay = 12345, amount = 50)
        pendingFlow.value = settlement
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isSettlementSheetVisible)
        assertEquals(settlement, viewModel.state.value.pendingSettlement)
    }

    @Test
    fun `apply settlement calls use case and hides sheet`() = runTest(context = mainDispatcherRule.dispatcher) {
        val pendingFlow = MutableStateFlow<PendingSettlement?>(null)
        val (viewModel, harness) = createViewModel(pendingSettlementsFlow = pendingFlow)
        advanceUntilIdle()

        val settlement = PendingSettlement(periodId = 1, dateEpochDay = 12345, amount = 50)
        pendingFlow.value = settlement
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.ApplySettlement(DaySettlementMode.CARRY_TO_NEXT_DAY))
        advanceUntilIdle()

        assertEquals(
            listOf(Triple(1L, 12345L, DaySettlementMode.CARRY_TO_NEXT_DAY)),
            harness.appliedSettlements
        )
        assertFalse(viewModel.state.value.isSettlementSheetVisible)
        assertFalse(viewModel.state.value.isSettlementSaving)
        assertNull(viewModel.state.value.pendingSettlement)
    }

    @Test
    fun `decimal digit is ignored`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, _) = createViewModel(
            initialState = MainState(inputAmount = "12")
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadDigit("."))
        advanceUntilIdle()

        assertEquals("12", viewModel.state.value.inputAmount)
    }

    @Test
    fun `select category saves expense with accountId, category, and overridden cost`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = MainState(inputAmount = "100", transactionMode = TransactionMode.EXPENSE)
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadEnter)
        viewModel.handleEvent(
            MainEvent.SelectCategories(
                categories = listOf(EXPENSE_CATEGORIES.first { it.name == "Transport" }),
                note = "Metro",
                accountId = 7L,
                amountOverride = 250
            )
        )
        advanceUntilIdle()

        assertEquals(1, harness.addedTransactions.size)
        val tx = harness.addedTransactions.first()
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals("Transport", tx.category)
        assertEquals(250, tx.amount)
        assertEquals(7L, tx.accountId)
        assertEquals("Metro", tx.note)
    }

    @Test
    fun `budget refusal keeps the split editable and a late tap after success is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val (vm, harness) = createViewModel(
            initialState = MainState(inputAmount = "1001"),
            beforeSave = { check(it.amount <= 1000) { "Amount exceeds remaining budget" } }
        )
        vm.handleEvent(MainEvent.NumpadEnter)
        val event = MainEvent.SelectCategories(EXPENSE_CATEGORIES.take(2), note = "Trip", accountId = 7L)
        vm.handleEvent(event)
        advanceUntilIdle()
        assertEquals("Amount exceeds remaining budget", vm.state.value.expenseError)
        assertEquals("1001", vm.state.value.inputAmount)
        assertTrue(vm.state.value.isCategorySheetVisible)
        assertFalse(vm.state.value.isExpenseSaving)
        assertTrue(harness.addedTransactions.isEmpty())

        val corrected = event.copy(amountOverride = 999)
        vm.handleEvent(corrected)
        advanceUntilIdle()
        assertFalse(vm.state.value.isCategorySheetVisible)
        assertNull(vm.state.value.expenseError)
        vm.handleEvent(corrected)
        advanceUntilIdle()
        assertEquals(mapOf("Food" to 500, "Transport" to 499), harness.addedTransactions.single().categoryShares())
    }

    @Test
    fun `small split can be corrected without losing the sheet or posting twice`() = runTest(mainDispatcherRule.dispatcher) {
        val (vm, harness) = createViewModel(MainState(inputAmount = "2"))
        vm.handleEvent(MainEvent.NumpadEnter)
        val event = MainEvent.SelectCategories(EXPENSE_CATEGORIES.take(3), note = "Lunch", accountId = 7L)
        vm.handleEvent(event)
        advanceUntilIdle()
        assertEquals("Too small", vm.state.value.expenseError)
        assertTrue(vm.state.value.isCategorySheetVisible)
        assertTrue(harness.addedTransactions.isEmpty())

        repeat(2) { vm.handleEvent(event.copy(amountOverride = 100)) }
        advanceUntilIdle()
        val tx = harness.addedTransactions.single()
        assertEquals(7L, tx.accountId)
        assertEquals("Lunch", tx.note)
        assertEquals(100, tx.amount)
        assertEquals(mapOf("Food" to 34, "Transport" to 33, "Shopping" to 33), tx.categoryShares())
        assertFalse(vm.state.value.isCategorySheetVisible)
        assertNull(vm.state.value.expenseError)
    }

    @Test
    fun `confirm top up persists selected accountId`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = MainState(
                inputAmount = "500",
                transactionMode = TransactionMode.INCOME,
                selectedAccountId = 3L
            )
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadEnter)
        viewModel.handleEvent(MainEvent.SelectAccount(9L))
        viewModel.handleEvent(MainEvent.ConfirmTopUp)
        advanceUntilIdle()

        assertEquals(1, harness.addedTransactions.size)
        assertEquals(9L, harness.addedTransactions.first().accountId)
    }

    @Test
    fun `duplicate select category taps save at most one expense`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = MainState(inputAmount = "250", transactionMode = TransactionMode.EXPENSE)
        )
        advanceUntilIdle()

        viewModel.handleEvent(MainEvent.NumpadEnter)
        val food = EXPENSE_CATEGORIES.first { it.name == "Food" }
        viewModel.handleEvent(MainEvent.SelectCategories(categories = listOf(food), accountId = 1L, amountOverride = 250))
        viewModel.handleEvent(MainEvent.SelectCategories(categories = listOf(food), accountId = 1L, amountOverride = 250))
        advanceUntilIdle()

        assertEquals(1, harness.addedTransactions.size)
        assertFalse(viewModel.state.value.isExpenseSaving)
    }
}
