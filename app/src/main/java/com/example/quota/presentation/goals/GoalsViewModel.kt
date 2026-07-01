package com.example.quota.presentation.goals

import androidx.lifecycle.viewModelScope
import com.example.quota.R
import com.example.quota.di.AppContainer
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.Goal
import com.example.quota.domain.model.Money
import com.example.quota.domain.repository.GoalRepository
import com.example.quota.domain.usecase.GetGoalsUseCase
import com.example.quota.domain.util.parseMoneyInput
import com.example.quota.domain.util.toMoney
import com.example.quota.presentation.common.BaseViewModel
import com.example.quota.presentation.common.mapDomainErrorToMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class GoalsViewModel(
    private val getGoalsUseCase: GetGoalsUseCase = AppContainer.getGoalsUseCase,
    private val budgetSnapshotFlow: Flow<BudgetSnapshot?> = AppContainer.getBudgetSnapshotUseCase(),
    private val transferToGoal: suspend (goalId: Long, amount: Money) -> Unit = { goalId, amount ->
        AppContainer.transferToGoalUseCase(goalId, amount)
    },
    private val goalRepository: GoalRepository = AppContainer.goalRepository,
    private val getString: (Int) -> String = { AppContainer.context.getString(it) },
    initialState: GoalsState = GoalsState()
) : BaseViewModel<GoalsState, GoalsEvent, GoalsEffect>(initialState) {

    private var dataJob: Job? = null
    private var budgetJob: Job? = null

    init {
        handleEvent(GoalsEvent.LoadData)
    }

    override fun handleEvent(event: GoalsEvent) {
        when (event) {
            is GoalsEvent.LoadData -> loadData()
            is GoalsEvent.AddGoalClicked -> updateState { copy(showAddDialog = true) }
            is GoalsEvent.DismissAddDialog -> updateState { copy(showAddDialog = false) }
            is GoalsEvent.CreateGoal -> createGoal(event)
            is GoalsEvent.TransferToGoalClicked -> {
                updateState { copy(showTransferSheet = true, selectedGoalId = event.goalId) }
            }
            is GoalsEvent.DismissTransferSheet -> {
                updateState { copy(showTransferSheet = false, selectedGoalId = null) }
            }
            is GoalsEvent.ConfirmTransfer -> confirmTransfer(event.amount)
            is GoalsEvent.DeleteGoal -> deleteGoal(event.goalId)
        }
    }

    private fun loadData() {
        dataJob?.cancel()
        dataJob = viewModelScope.launch {
            updateState { copy(isLoading = true, error = null) }
            try {
                getGoalsUseCase().collect { goals ->
                    updateState {
                        copy(
                            goals = goals,
                            isLoading = false,
                            error = null
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateState { copy(isLoading = false, error = e.message) }
                sendEffect(GoalsEffect.ShowToast(getString(R.string.error_loading_goals)))
            }
        }

        budgetJob?.cancel()
        budgetJob = viewModelScope.launch {
            try {
                budgetSnapshotFlow.collect { snapshot ->
                    updateState {
                        copy(
                            availableAmount = snapshot?.remainingAmount?.toDouble() ?: 0.0
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // budget snapshot is best-effort; do not surface to user
            }
        }
    }

    private fun createGoal(event: GoalsEvent.CreateGoal) {
        viewModelScope.launch {
            try {
                val target = event.targetAmount.parseMoneyInput()
                if (target == null || target <= 0) {
                    sendEffect(GoalsEffect.ShowToast(getString(R.string.correct_amount)))
                    return@launch
                }
                if (event.name.isBlank()) {
                    sendEffect(GoalsEffect.ShowToast(getString(R.string.goal_name)))
                    return@launch
                }
                val goal = Goal(
                    id = 0,
                    name = event.name,
                    targetAmount = target,
                    currentAmount = 0,
                    deadline = event.deadline,
                    icon = event.icon
                )
                goalRepository.createGoal(goal)
                updateState { copy(showAddDialog = false) }
                loadData()
                sendEffect(GoalsEffect.ShowToast(getString(R.string.goal_created)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(GoalsEffect.ShowToast(getString(R.string.error_creating_goal)))
            }
        }
    }

    private fun confirmTransfer(amountStr: String) {
        viewModelScope.launch {
            try {
                val amount = amountStr.parseMoneyInput()
                if (amount == null || amount <= 0) {
                    sendEffect(GoalsEffect.ShowToast(getString(R.string.correct_amount)))
                    return@launch
                }
                val goalId = state.value.selectedGoalId
                if (goalId == null) {
                    sendEffect(GoalsEffect.ShowToast(getString(R.string.error_transfer)))
                    return@launch
                }
                transferToGoal(goalId, amount)
                updateState { copy(showTransferSheet = false, selectedGoalId = null) }
                loadData()
                sendEffect(GoalsEffect.ShowToast(getString(R.string.transfer_done)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                updateState { copy(showTransferSheet = false, selectedGoalId = null) }
                sendEffect(GoalsEffect.ShowToast(mapTransferError(e.message)))
            } catch (e: IllegalStateException) {
                updateState { copy(showTransferSheet = false, selectedGoalId = null) }
                sendEffect(GoalsEffect.ShowToast(mapTransferError(e.message)))
            } catch (_: Exception) {
                updateState { copy(showTransferSheet = false, selectedGoalId = null) }
                sendEffect(GoalsEffect.ShowToast(getString(R.string.error_transfer)))
            }
        }
    }

    private fun deleteGoal(goalId: Long) {
        viewModelScope.launch {
            try {
                goalRepository.deleteGoal(goalId)
                loadData()
                sendEffect(GoalsEffect.ShowToast(getString(R.string.goal_deleted)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(GoalsEffect.ShowToast(getString(R.string.error_deleting_goal)))
            }
        }
    }

    private fun mapTransferError(message: String?): String {
        return mapDomainErrorToMessage(AppContainer.context, message)
    }
}
