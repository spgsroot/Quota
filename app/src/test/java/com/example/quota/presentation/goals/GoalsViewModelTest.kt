@file:OptIn(ExperimentalCoroutinesApi::class)

package com.example.quota.presentation.goals

import com.example.quota.R
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.Goal
import com.example.quota.domain.repository.GoalRepository
import com.example.quota.domain.usecase.GetGoalsUseCase
import com.example.quota.domain.usecase.TransferToGoalUseCase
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

class GoalsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val correctAmountMessage = "Enter correct amount"
    private val goalCreatedMessage = "Goal created"
    private val transferDoneMessage = "Transfer done"

    private fun createViewModel(
        goals: List<Goal> = emptyList(),
        snapshot: BudgetSnapshot? = null,
        selectedGoalId: Long? = null,
        transferToGoal: suspend (Long, com.example.quota.domain.model.Money) -> Unit = { _, _ -> }
    ): Pair<GoalsViewModel, TestHarness> {
        val goalRepo = FakeGoalRepository(goals)
        val getGoalsUseCase = GetGoalsUseCase(goalRepo)

        val viewModel = GoalsViewModel(
            getGoalsUseCase = getGoalsUseCase,
            budgetSnapshotFlow = MutableStateFlow(snapshot),
            transferToGoal = transferToGoal,
            goalRepository = goalRepo,
            getString = { resId ->
                when (resId) {
                    R.string.correct_amount -> correctAmountMessage
                    R.string.goal_created -> goalCreatedMessage
                    R.string.transfer_done -> transferDoneMessage
                    else -> throw IllegalArgumentException("Unknown string resource: $resId")
                }
            },
            initialState = GoalsState(selectedGoalId = selectedGoalId)
        )
        return viewModel to TestHarness(goalRepo)
    }

    private class FakeGoalRepository(initial: List<Goal> = emptyList()) : GoalRepository {
        private val _goals = MutableStateFlow(initial)
        val created = mutableListOf<Goal>()

        override suspend fun createGoal(goal: Goal): Long {
            created.add(goal)
            _goals.value = _goals.value + goal.copy(id = _goals.value.size.toLong() + 1)
            return _goals.value.last().id
        }

        override suspend fun updateGoal(goal: Goal) {}
        override suspend fun deleteGoal(id: Long) {
            _goals.value = _goals.value.filter { it.id != id }
        }

        override fun getGoals(): Flow<List<Goal>> = _goals
        override suspend fun getGoalById(id: Long): Goal? = _goals.value.find { it.id == id }
    }

    private class TestHarness(val goalRepo: FakeGoalRepository)

    @Test
    fun `create goal with whole amount succeeds`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel()
        val effects = mutableListOf<GoalsEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(
            GoalsEvent.CreateGoal(
                name = "Vacation",
                targetAmount = "5000",
                deadline = null,
                icon = null
            )
        )
        advanceUntilIdle()

        assertEquals(1, harness.goalRepo.created.size)
        assertEquals(5000, harness.goalRepo.created.first().targetAmount)
        assertEquals(0, harness.goalRepo.created.first().currentAmount)
        assertEquals(listOf(GoalsEffect.ShowToast(goalCreatedMessage)), effects)
        assertFalse(viewModel.state.value.showAddDialog)

        collectJob.cancel()
    }

    @Test
    fun `create goal with decimal amount is rejected`() = runTest(context = mainDispatcherRule.dispatcher) {
        val (viewModel, harness) = createViewModel()
        val effects = mutableListOf<GoalsEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(
            GoalsEvent.CreateGoal(
                name = "Vacation",
                targetAmount = "5000.50",
                deadline = null,
                icon = null
            )
        )
        advanceUntilIdle()

        assertTrue(harness.goalRepo.created.isEmpty())
        assertEquals(listOf(GoalsEffect.ShowToast(correctAmountMessage)), effects)

        collectJob.cancel()
    }

    @Test
    fun `confirm transfer with whole amount succeeds`() = runTest(context = mainDispatcherRule.dispatcher) {
        val goal = Goal(id = 1, name = "Vacation", targetAmount = 5000, currentAmount = 0, deadline = null, icon = null)
        val (viewModel, _) = createViewModel(
            goals = listOf(goal),
            snapshot = BudgetSnapshot(
                periodId = 1,
                periodTotalAmount = 10000,
                expenses = 0,
                incomes = 0,
                goalTransfers = 0,
                regularPaymentDeduction = 0,
                remainingAmount = 10000,
                remainingDays = 10,
                dailyLimit = 1000,
                todayRemainingAmount = 1000,
                isExpired = false
            ),
            selectedGoalId = goal.id
        )
        val effects = mutableListOf<GoalsEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(GoalsEvent.ConfirmTransfer("1000"))
        advanceUntilIdle()

        assertFalse(viewModel.state.value.showTransferSheet)
        assertNull(viewModel.state.value.selectedGoalId)
        assertEquals(listOf(GoalsEffect.ShowToast(transferDoneMessage)), effects)

        collectJob.cancel()
    }

    @Test
    fun `confirm transfer with decimal amount is rejected`() = runTest(context = mainDispatcherRule.dispatcher) {
        val goal = Goal(id = 1, name = "Vacation", targetAmount = 5000, currentAmount = 0, deadline = null, icon = null)
        val (viewModel, _) = createViewModel(
            goals = listOf(goal),
            selectedGoalId = goal.id
        )
        val effects = mutableListOf<GoalsEffect>()
        val collectJob = launch { viewModel.effect.collect { effects.add(it) } }
        advanceUntilIdle()

        viewModel.handleEvent(GoalsEvent.ConfirmTransfer("1000.50"))
        advanceUntilIdle()

        assertEquals(listOf(GoalsEffect.ShowToast(correctAmountMessage)), effects)

        collectJob.cancel()
    }

    @Test
    fun `duplicate confirm transfer taps execute at most once`() = runTest(context = mainDispatcherRule.dispatcher) {
        val goal = Goal(id = 1, name = "Vacation", targetAmount = 5000, currentAmount = 0, deadline = null, icon = null)
        var transferCount = 0
        val (viewModel, _) = createViewModel(
            goals = listOf(goal),
            selectedGoalId = goal.id,
            transferToGoal = { _, _ -> transferCount++ }
        )
        advanceUntilIdle()

        viewModel.handleEvent(GoalsEvent.ConfirmTransfer("1000"))
        viewModel.handleEvent(GoalsEvent.ConfirmTransfer("1000"))
        advanceUntilIdle()

        assertEquals(1, transferCount)
        assertFalse(viewModel.state.value.isTransferSaving)
    }
}
