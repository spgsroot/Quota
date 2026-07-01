@file:OptIn(ExperimentalCoroutinesApi::class)

package com.example.quota.presentation.onboarding

import com.example.quota.R
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.usecase.BudgetMutationGuard
import com.example.quota.domain.usecase.CreatePeriodUseCase
import com.example.quota.domain.usecase.GetActivePeriodUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

class OnboardingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 6, 30)
    private val todayMillis = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val futureEndDate = today.plusDays(10)
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val pastEndDate = today.minusDays(1)
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val correctAmountMessage = "Enter correct amount"
    private val invalidPeriodMessage = "Invalid period"
    private val errorSavingMessage = "Error saving"

    private fun createViewModel(
        repo: PeriodRepository,
        amount: String = "1000",
        endDate: Long = futureEndDate
    ): Pair<OnboardingViewModel, MutableList<Boolean>> {
        val guard = BudgetMutationGuard()
        val createUseCase = CreatePeriodUseCase(repo, guard)
        val getUseCase = GetActivePeriodUseCase(repo)
        val onboardingCompleted = mutableListOf<Boolean>()
        val getString: (Int) -> String = { resId ->
            when (resId) {
                R.string.correct_amount -> correctAmountMessage
                R.string.error_invalid_period -> invalidPeriodMessage
                R.string.error_saving -> errorSavingMessage
                else -> throw IllegalArgumentException("Unknown string resource: $resId")
            }
        }
        val viewModel = OnboardingViewModel(
            createPeriodUseCase = createUseCase,
            getActivePeriodUseCase = getUseCase,
            setOnboardingCompleted = { value -> onboardingCompleted.add(value) },
            getString = getString,
            nowMillis = { todayMillis },
            initialState = OnboardingState(
                amount = amount,
                endDate = endDate
            )
        )
        return viewModel to onboardingCompleted
    }

    private class FakeRepo(initialActive: Period? = null) : PeriodRepository {
        val created = mutableListOf<Period>()
        val closed = mutableListOf<Long>()
        var createError: Throwable? = null

        private val activeFlow = MutableStateFlow<Period?>(initialActive)

        override suspend fun createPeriod(period: Period): Long {
            createError?.let { throw it }
            created.add(period)
            return period.id
        }

        override suspend fun updatePeriod(period: Period) {}

        override fun getActivePeriod(): Flow<Period?> = activeFlow

        override suspend fun getPeriodById(id: Long): Period? = null

        override suspend fun closePeriod(id: Long) {
            closed.add(id)
        }
    }

    @Test
    fun `valid submit creates one period, marks completed and navigates`() = runTest(context = mainDispatcherRule.dispatcher) {
        val repo = FakeRepo()
        val (viewModel, onboardingCompleted) = createViewModel(repo)
        val effects = mutableListOf<OnboardingEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(OnboardingEvent.Submit)
        advanceUntilIdle()

        assertEquals(1, repo.created.size)
        val period = repo.created.first()
        assertEquals(1000, period.totalAmount)
        assertEquals(todayMillis, period.startDate)
        assertEquals(futureEndDate, period.endDate)
        assertTrue(period.isActive)
        assertEquals(RolloverMode.BURN, period.rolloverMode)
        assertTrue(repo.closed.isEmpty())
        assertEquals(listOf(true), onboardingCompleted)
        assertEquals(listOf(OnboardingEffect.NavigateToMain), effects)
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.error)

        collectJob.cancel()
    }

    @Test
    fun `active period present skips creation and navigates`() = runTest(context = mainDispatcherRule.dispatcher) {
        val active = Period(
            id = 42,
            totalAmount = 500,
            startDate = 0,
            endDate = futureEndDate,
            isActive = true,
            rolloverMode = RolloverMode.BURN
        )
        val repo = FakeRepo(initialActive = active)
        val (viewModel, onboardingCompleted) = createViewModel(repo)
        val effects = mutableListOf<OnboardingEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(OnboardingEvent.Submit)
        advanceUntilIdle()

        assertTrue(repo.created.isEmpty())
        assertTrue(repo.closed.isEmpty())
        assertEquals(listOf(true), onboardingCompleted)
        assertEquals(listOf(OnboardingEffect.NavigateToMain), effects)
        assertFalse(viewModel.state.value.isLoading)

        collectJob.cancel()
    }

    @Test
    fun `invalid amount does not create or set flag and shows error`() = runTest(context = mainDispatcherRule.dispatcher) {
        val repo = FakeRepo()
        val (viewModel, onboardingCompleted) = createViewModel(repo, amount = "0")
        val effects = mutableListOf<OnboardingEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(OnboardingEvent.Submit)
        advanceUntilIdle()

        assertTrue(repo.created.isEmpty())
        assertTrue(onboardingCompleted.isEmpty())
        assertEquals(correctAmountMessage, viewModel.state.value.error)
        assertEquals(listOf(OnboardingEffect.ShowToast(correctAmountMessage)), effects)
        assertFalse(viewModel.state.value.isLoading)

        collectJob.cancel()
    }

    @Test
    fun `decimal amount is rejected and shows error`() = runTest(context = mainDispatcherRule.dispatcher) {
        val repo = FakeRepo()
        val (viewModel, onboardingCompleted) = createViewModel(repo, amount = "1000.50")
        val effects = mutableListOf<OnboardingEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(OnboardingEvent.Submit)
        advanceUntilIdle()

        assertTrue(repo.created.isEmpty())
        assertTrue(onboardingCompleted.isEmpty())
        assertEquals(correctAmountMessage, viewModel.state.value.error)
        assertEquals(listOf(OnboardingEffect.ShowToast(correctAmountMessage)), effects)
        assertFalse(viewModel.state.value.isLoading)

        collectJob.cancel()
    }

    @Test
    fun `invalid date does not create or set flag and shows error`() = runTest(context = mainDispatcherRule.dispatcher) {
        val repo = FakeRepo()
        val (viewModel, onboardingCompleted) = createViewModel(
            repo,
            amount = "1000",
            endDate = pastEndDate
        )
        val effects = mutableListOf<OnboardingEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(OnboardingEvent.Submit)
        advanceUntilIdle()

        assertTrue(repo.created.isEmpty())
        assertTrue(onboardingCompleted.isEmpty())
        assertEquals(invalidPeriodMessage, viewModel.state.value.error)
        assertEquals(listOf(OnboardingEffect.ShowToast(invalidPeriodMessage)), effects)
        assertFalse(viewModel.state.value.isLoading)

        collectJob.cancel()
    }

    @Test
    fun `create failure leaves flag false and does not navigate`() = runTest(context = mainDispatcherRule.dispatcher) {
        val repo = FakeRepo().apply { createError = RuntimeException("db failure") }
        val (viewModel, onboardingCompleted) = createViewModel(repo)
        val effects = mutableListOf<OnboardingEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(OnboardingEvent.Submit)
        advanceUntilIdle()

        assertTrue(repo.created.isEmpty())
        assertTrue(onboardingCompleted.isEmpty())
        assertEquals(errorSavingMessage, viewModel.state.value.error)
        assertEquals(listOf(OnboardingEffect.ShowToast(errorSavingMessage)), effects)
        assertFalse(viewModel.state.value.isLoading)

        collectJob.cancel()
    }

    @Test
    fun `duplicate submit creates at most one period`() = runTest(context = mainDispatcherRule.dispatcher) {
        val repo = FakeRepo()
        val (viewModel, onboardingCompleted) = createViewModel(repo)
        val effects = mutableListOf<OnboardingEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(OnboardingEvent.Submit)
        viewModel.handleEvent(OnboardingEvent.Submit)
        advanceUntilIdle()

        assertEquals(1, repo.created.size)
        assertEquals(listOf(true), onboardingCompleted)
        assertEquals(listOf(OnboardingEffect.NavigateToMain), effects)
        assertFalse(viewModel.state.value.isLoading)

        collectJob.cancel()
    }
}
