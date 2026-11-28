package com.example.quota.presentation.goals

import androidx.lifecycle.viewModelScope
import com.example.quota.R
import com.example.quota.di.AppContainer
import com.example.quota.domain.model.Account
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class GoalsViewModel(
    private val getGoalsUseCase: GetGoalsUseCase = AppContainer.getGoalsUseCase,
    private val budgetSnapshotFlow: Flow<BudgetSnapshot?> = AppContainer.getBudgetSnapshotUseCase(),
    private val transferToGoal: suspend (goalId: Long, amount: Money) -> Unit = { goalId, amount ->
        AppContainer.transferToGoalUseCase(goalId, amount)
    },
    private val transferToGoalFromAccount: (suspend (goalId: Long, amount: Money, accountId: Long) -> Unit)? = null,
    private val accountsFlow: Flow<List<Account>> = runCatching { AppContainer.accountRepository.getAllAccounts() }.getOrElse { flowOf(emptyList()) },
    private val goalRepository: GoalRepository = AppContainer.goalRepository,
    private val getString: (Int) -> String = { AppContainer.context.getString(it) },
    private val mapDomainError: (String?) -> String = { mapDomainErrorToMessage(AppContainer.context, it) },
    initialState: GoalsState = GoalsState()
) : BaseViewModel<GoalsState, GoalsEvent, GoalsEffect>(initialState) {

    private var dataJob: Job? = null
    private var budgetJob: Job? = null
    private var accountsJob: Job? = null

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
                updateState { copy(showTransferSheet = true, selectedGoalId = event.goalId, isTransferSaving = false) }
            }
            is GoalsEvent.DismissTransferSheet -> {
                if (!state.value.isTransferSaving) {
                    updateState { copy(showTransferSheet = false, selectedGoalId = null) }
                }
            }
            is GoalsEvent.ConfirmTransfer -> confirmTransfer(event.amount, event.accountId)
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

        accountsJob?.cancel()
        accountsJob = viewModelScope.launch {
            try {
                accountsFlow.collect { accounts ->
                    updateState {
                        val validId = selectedAccountId?.takeIf { id -> accounts.any { it.id == id } }
                            ?: accounts.firstOrNull { it.isDefault }?.id
                            ?: accounts.firstOrNull()?.id
                        copy(accounts = accounts, selectedAccountId = validId)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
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

    private fun confirmTransfer(amountStr: String, accountId: Long?) {
        if (state.value.isTransferSaving) return
        val amount = amountStr.parseMoneyInput()
        if (amount == null || amount <= 0) {
            sendEffect(GoalsEffect.ShowToast(getString(R.string.correct_amount)))
            return
        }
        val goalId = state.value.selectedGoalId
        if (goalId == null) {
            sendEffect(GoalsEffect.ShowToast(getString(R.string.error_transfer)))
            return
        }
        updateState { copy(isTransferSaving = true) }
        viewModelScope.launch {
            try {
                val resolvedAccountId = accountId ?: state.value.selectedAccountId
                if (resolvedAccountId != null) {
                    if (transferToGoalFromAccount != null) {
                        transferToGoalFromAccount.invoke(goalId, amount, resolvedAccountId)
                    } else if (runCatching { AppContainer.transferToGoalUseCase }.isSuccess) {
                        AppContainer.transferToGoalUseCase(goalId, amount, resolvedAccountId)
                    } else {
                        transferToGoal(goalId, amount)
                    }
                } else {
                    transferToGoal(goalId, amount)
                }
                updateState { copy(showTransferSheet = false, selectedGoalId = null, isTransferSaving = false) }
                loadData()
                sendEffect(GoalsEffect.ShowToast(getString(R.string.transfer_done)))
            } catch (e: CancellationException) {
                updateState { copy(isTransferSaving = false) }
                throw e
            } catch (e: IllegalArgumentException) {
                updateState { copy(showTransferSheet = false, selectedGoalId = null, isTransferSaving = false) }
                sendEffect(GoalsEffect.ShowToast(mapDomainError(e.message)))
            } catch (e: IllegalStateException) {
                updateState { copy(showTransferSheet = false, selectedGoalId = null, isTransferSaving = false) }
                sendEffect(GoalsEffect.ShowToast(mapDomainError(e.message)))
            } catch (_: Exception) {
                updateState { copy(showTransferSheet = false, selectedGoalId = null, isTransferSaving = false) }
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
}
