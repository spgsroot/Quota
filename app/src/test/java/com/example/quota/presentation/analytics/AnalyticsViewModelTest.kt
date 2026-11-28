@file:OptIn(ExperimentalCoroutinesApi::class)

package com.example.quota.presentation.analytics

import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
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

class AnalyticsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val nowMillis = 1_700_000_000_000L
    private val msPerDay = 24 * 60 * 60 * 1000L
    private val todayEpochDay = nowMillis / msPerDay

    private val period = Period(
        id = 1L,
        totalAmount = 1000,
        startDate = nowMillis - msPerDay,
        endDate = nowMillis + 30 * msPerDay,
        isActive = true,
        rolloverMode = RolloverMode.ROLL_TO_NEXT_DAY
    )

    private val snapshot = BudgetSnapshot(
        periodId = 1L,
        periodTotalAmount = 1000,
        expenses = 0,
        incomes = 0,
        goalTransfers = 0,
        regularPaymentDeduction = 0,
        remainingAmount = 1000,
        remainingDays = 30,
        dailyLimit = 33,
        todayRemainingAmount = 33,
        isExpired = false
    )

    private fun makeTransaction(
        timestamp: Long = nowMillis,
        type: TransactionType = TransactionType.EXPENSE
    ) = Transaction(
        id = 1L,
        periodId = period.id,
        amount = 100,
        category = "Food",
        note = null,
        timestamp = timestamp,
        type = type
    )

    private fun makeSettlement(
        dateEpochDay: Long = todayEpochDay,
        mode: DaySettlementMode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS
    ) = DailySettlement(
        id = 1L,
        periodId = period.id,
        dateEpochDay = dateEpochDay,
        amount = 50,
        mode = mode,
        createdAt = nowMillis
    )

    private fun createViewModel(
        initialState: AnalyticsState = AnalyticsState(),
        periodFlow: MutableStateFlow<Period?> = MutableStateFlow(period),
        transactions: List<Transaction> = emptyList(),
        settlements: List<DailySettlement> = emptyList()
    ): AnalyticsViewModel {
        return AnalyticsViewModel(
            getActivePeriodUseCase = { periodFlow },
            getTransactionsUseCase = { flowOf(transactions) },
            getBudgetSnapshotUseCase = { flowOf(snapshot) },
            getDailySettlementsForPeriodUseCase = { flowOf(settlements) },
            getAiInsightsUseCase = { "AI insight" },
            nowMillis = { nowMillis },
            initialState = initialState
        )
    }

    @Test
    fun `settlements are loaded and filtered by period`() = runTest(context = mainDispatcherRule.dispatcher) {
        val settlements = listOf(
            makeSettlement(dateEpochDay = todayEpochDay, mode = DaySettlementMode.CARRY_TO_NEXT_DAY),
            makeSettlement(dateEpochDay = todayEpochDay - 2, mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS)
        )
        val viewModel = createViewModel(
            initialState = AnalyticsState(selectedPeriodFilter = PeriodFilter.DAY),
            settlements = settlements
        )
        advanceUntilIdle()

        assertEquals(1, viewModel.state.value.settlements.size)
        assertEquals(todayEpochDay, viewModel.state.value.settlements.first().dateEpochDay)
        assertEquals(DaySettlementMode.CARRY_TO_NEXT_DAY, viewModel.state.value.settlements.first().mode)
    }

    @Test
    fun `DISTRIBUTE and CARRY settlements are kept separate from transactions`() = runTest(context = mainDispatcherRule.dispatcher) {
        val transactions = listOf(makeTransaction())
        val settlements = listOf(
            makeSettlement(mode = DaySettlementMode.DISTRIBUTE_REMAINING_DAYS),
            makeSettlement(mode = DaySettlementMode.CARRY_TO_NEXT_DAY)
        )
        val viewModel = createViewModel(
            transactions = transactions,
            settlements = settlements
        )
        advanceUntilIdle()

        assertEquals(2, viewModel.state.value.settlements.size)
        assertTrue(
            viewModel.state.value.settlements.any { it.mode == DaySettlementMode.DISTRIBUTE_REMAINING_DAYS }
        )
        assertTrue(
            viewModel.state.value.settlements.any { it.mode == DaySettlementMode.CARRY_TO_NEXT_DAY }
        )
        assertEquals(1, viewModel.state.value.transactions.size)
        assertEquals(transactions.first(), viewModel.state.value.transactions.first())
    }

    @Test
    fun `selecting LLM tab generates export report and updates on scope and prompt toggles`() = runTest(context = mainDispatcherRule.dispatcher) {
        val calls = mutableListOf<Triple<com.example.quota.domain.usecase.LlmExportScope, Boolean, String>>()
        val viewModel = AnalyticsViewModel(
            getActivePeriodUseCase = { MutableStateFlow(period) },
            getTransactionsUseCase = { flowOf(listOf(makeTransaction())) },
            getBudgetSnapshotUseCase = { flowOf(snapshot) },
            getDailySettlementsForPeriodUseCase = { flowOf(emptyList()) },
            getAiInsightsUseCase = { "AI insight" },
            nowMillis = { nowMillis },
            initialState = AnalyticsState(),
            accountsFlow = { flowOf(emptyList()) },
            buildLlmExport = { scope, includePrompt, lang ->
                calls.add(Triple(scope, includePrompt, lang))
                com.example.quota.domain.usecase.LlmExportReport(
                    text = "EXPORT:$scope:$includePrompt:$lang",
                    transactionCount = 1,
                    accountCount = 2,
                    subscriptionCount = 1,
                    totalAccountsBalance = 5000
                )
            },
            getLanguage = { "ru" }
        )
        advanceUntilIdle()

        viewModel.handleEvent(AnalyticsEvent.SelectTab(AnalyticsTab.AI_INSIGHTS))
        advanceUntilIdle()

        assertEquals("EXPORT:ALL_HISTORY:true:ru", viewModel.state.value.llmExportReport?.text)

        viewModel.handleEvent(AnalyticsEvent.SelectLlmScope(com.example.quota.domain.usecase.LlmExportScope.CURRENT_PERIOD))
        advanceUntilIdle()
        assertEquals("EXPORT:CURRENT_PERIOD:true:ru", viewModel.state.value.llmExportReport?.text)

        viewModel.handleEvent(AnalyticsEvent.ToggleLlmIncludePrompt(false))
        advanceUntilIdle()
        assertEquals("EXPORT:CURRENT_PERIOD:false:ru", viewModel.state.value.llmExportReport?.text)
        assertTrue(calls.size >= 3)
    }
}
