@file:OptIn(ExperimentalCoroutinesApi::class)

package com.example.quota.presentation.settings

import com.example.quota.R
import com.example.quota.data.local.datastore.UserPreferences
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.util.BudgetCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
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
import java.time.LocalDate
import java.time.ZoneId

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

class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val correctAmountMessage = "Enter correct amount"
    private val errorSavingMessage = "Error saving"

    private val today = LocalDate.of(2026, 6, 30)
    private val todayMillis = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val futureEndDate = today.plusDays(10)
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun createViewModel(
        activePeriod: Period? = null,
        snapshot: BudgetSnapshot? = null,
        initialState: SettingsState = SettingsState(),
        updateResult: Boolean = false,
        createResult: Result<Unit> = Result.success(Unit),
        nowMillis: () -> Long = { todayMillis }
    ): Pair<SettingsViewModel, TestHarness> {
        val created = mutableListOf<CreatePeriodCall>()
        val updated = mutableListOf<UpdateSettingsCall>()
        val preferences = FakeUserPreferences()

        val viewModel = SettingsViewModel(
            activePeriodFlow = flowOf(activePeriod),
            budgetSnapshotFlow = flowOf(snapshot),
            updateActivePeriodSettings = { editedBalance, endDate, rolloverMode ->
                updated.add(UpdateSettingsCall(editedBalance, endDate, rolloverMode))
                updateResult
            },
            createPeriod = { totalAmount, startDate, endDate, rolloverMode ->
                created.add(CreatePeriodCall(totalAmount, startDate, endDate, rolloverMode))
                createResult.getOrThrow()
            },
            userPreferencesDataStore = preferences,
            getString = { resId ->
                when (resId) {
                    R.string.correct_amount -> correctAmountMessage
                    R.string.error_saving -> errorSavingMessage
                    R.string.error_period_expired -> "Period expired"
                    else -> throw IllegalArgumentException("Unknown string resource: $resId")
                }
            },
            nowMillis = nowMillis,
            initialState = initialState
        )
        return viewModel to TestHarness(created, updated, preferences)
    }

    private data class CreatePeriodCall(
        val totalAmount: Money,
        val startDate: Long,
        val endDate: Long,
        val rolloverMode: RolloverMode
    )

    private data class UpdateSettingsCall(
        val editedBalance: Money,
        val endDate: Long,
        val rolloverMode: RolloverMode
    )

    private class FakeUserPreferences : UserPreferences {
        private val language = MutableStateFlow("ru")
        private val theme = MutableStateFlow("system")
        private val rolloverMode = MutableStateFlow("none")
        private val onboardingCompleted = MutableStateFlow(false)

        val setLanguages = mutableListOf<String>()
        val setRolloverModes = mutableListOf<String>()

        override suspend fun setOnboardingCompleted(value: Boolean) {
            onboardingCompleted.value = value
        }

        override fun getOnboardingCompleted(): Flow<Boolean> = onboardingCompleted

        override suspend fun setLanguage(value: String) {
            setLanguages.add(value)
            language.value = value
        }

        override fun getLanguage(): Flow<String> = language

        override suspend fun setTheme(value: String) {
            theme.value = value
        }

        override fun getTheme(): Flow<String> = theme

        override suspend fun setRolloverMode(value: String) {
            setRolloverModes.add(value)
            rolloverMode.value = value
        }

        override fun getRolloverMode(): Flow<String> = rolloverMode
    }

    private class TestHarness(
        val created: MutableList<CreatePeriodCall>,
        val updated: MutableList<UpdateSettingsCall>,
        val preferences: FakeUserPreferences
    )

    @Test
    fun `decimal amount is rejected and shows error`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = SettingsState(totalAmount = "1000.50", endDate = futureEndDate)
        )
        val effects = mutableListOf<SettingsEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(SettingsEvent.SaveClicked)
        advanceUntilIdle()

        assertTrue(harness.created.isEmpty())
        assertTrue(harness.updated.isEmpty())
        assertEquals(correctAmountMessage, viewModel.state.value.error)
        assertEquals(listOf(SettingsEffect.ShowToast(correctAmountMessage)), effects)
        assertFalse(viewModel.state.value.isLoading)

        collectJob.cancel()
    }

    @Test
    fun `whole amount creates period when no active period`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel(
            initialState = SettingsState(totalAmount = "5000", startDate = todayMillis, endDate = futureEndDate)
        )
        val effects = mutableListOf<SettingsEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(SettingsEvent.SaveClicked)
        advanceUntilIdle()

        assertEquals(1, harness.created.size)
        val created = harness.created.first()
        assertEquals(5000, created.totalAmount)
        assertEquals(todayMillis, created.startDate)
        assertEquals(futureEndDate, created.endDate)
        assertEquals(RolloverMode.BURN, created.rolloverMode)
        assertEquals(listOf(SettingsEffect.NavigateBack), effects)
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.error)

        collectJob.cancel()
    }

    @Test
    fun `whole amount updates active period when present`() = runTest(context = mainDispatcherRule.dispatcher) {
        val active = Period(
            id = 1,
            totalAmount = 3000,
            startDate = todayMillis,
            endDate = futureEndDate,
            isActive = true,
            rolloverMode = RolloverMode.BURN
        )
        val snapshot = BudgetSnapshot(
            periodId = 1,
            periodTotalAmount = 3000,
            expenses = 0,
            incomes = 0,
            goalTransfers = 0,
            regularPaymentDeduction = 0,
            remainingAmount = 3000,
            remainingDays = 10,
            dailyLimit = 300,
            todayRemainingAmount = 300,
            isExpired = false
        )
        val (viewModel, harness) = createViewModel(
            activePeriod = active,
            snapshot = snapshot,
            updateResult = true,
            initialState = SettingsState(endDate = futureEndDate)
        )
        val effects = mutableListOf<SettingsEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(SettingsEvent.AmountChanged("5000"))
        advanceUntilIdle()

        viewModel.handleEvent(SettingsEvent.SaveClicked)
        advanceUntilIdle()

        assertTrue(harness.created.isEmpty())
        assertEquals(1, harness.updated.size)
        assertEquals(5000, harness.updated.first().editedBalance)
        assertEquals(futureEndDate, harness.updated.first().endDate)
        assertEquals(listOf(SettingsEffect.NavigateBack), effects)
        assertFalse(viewModel.state.value.isLoading)

        collectJob.cancel()
    }

    @Test
    fun `daily limit preview shows whole number`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, _) = createViewModel(
            initialState = SettingsState(totalAmount = "1000", endDate = futureEndDate)
        )
        advanceUntilIdle()

        val preview = viewModel.state.value.calculatedDailyLimit
        assertTrue(preview.isNotEmpty())
        assertFalse(preview.contains("."))
        assertFalse(preview.contains(","))
    }

    @Test
    fun `daily limit preview is empty for decimal input`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, _) = createViewModel(
            initialState = SettingsState(totalAmount = "1000.50", endDate = futureEndDate)
        )
        advanceUntilIdle()

        assertEquals("", viewModel.state.value.calculatedDailyLimit)
    }
}
