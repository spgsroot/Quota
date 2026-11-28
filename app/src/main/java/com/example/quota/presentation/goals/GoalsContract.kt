package com.example.quota.presentation.goals

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Goal

data class GoalsState(
    val goals: List<Goal> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val selectedAccountId: Long? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val showAddDialog: Boolean = false,
    val showTransferSheet: Boolean = false,
    val isTransferSaving: Boolean = false,
    val selectedGoalId: Long? = null,
    val availableAmount: Double = 0.0
)

sealed class GoalsEvent {
    object LoadData : GoalsEvent()
    object AddGoalClicked : GoalsEvent()
    object DismissAddDialog : GoalsEvent()
    data class CreateGoal(
        val name: String,
        val targetAmount: String,
        val deadline: Long?,
        val icon: String?
    ) : GoalsEvent()

    data class TransferToGoalClicked(val goalId: Long) : GoalsEvent()
    object DismissTransferSheet : GoalsEvent()
    data class ConfirmTransfer(val amount: String, val accountId: Long? = null) : GoalsEvent()
    data class DeleteGoal(val goalId: Long) : GoalsEvent()
}

sealed class GoalsEffect {
    data class ShowToast(val message: String) : GoalsEffect()
    object NavigateToAddGoal : GoalsEffect()
}
