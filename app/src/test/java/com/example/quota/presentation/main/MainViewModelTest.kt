@file:OptIn(ExperimentalCoroutinesApi::class)

package com.example.quota.presentation.main

import com.example.quota.R
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.DaySettlementMode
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
        pendingSettlementsFlow: MutableStateFlow<PendingSettlement?> = MutableStateFlow(pendingSettlement)
    ): Pair<MainViewModel, TestHarness> {
        val added = mutableListOf<Transaction>()
        val appliedSettlements = mutableListOf<Triple<Long, Long, DaySettlementMode>>()
        val getString: (Int) -> String = { resId ->
            when (resId) {
                R.string.enter_amount -> "Enter amount"
                R.string.note -> "Saved"
                R.string.error_no_active_period -> "No active period"
                R.string.error_period_expired -> "Period expired"
                R.string.error_transaction_generic -> "Transaction failed"
                else -> throw IllegalArgumentException("Unknown string resource: $resId")
            }
        }
        val viewModel = MainViewModel(
            budgetSnapshotFlow = MutableStateFlow(snapshot),
            addTransaction = { transaction -> added.add(transaction) },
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
}
