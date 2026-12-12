package com.example.quota.presentation.main

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Category
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.model.PendingSettlement
import com.example.quota.presentation.common.PreviewResult

data class MainState(
    val dailyLimit: Double = 0.0,
    val todayRemainingAmount: Double = 0.0,
    val remainingGlobal: Double = 0.0,
    val remainingDays: Int = 0,
    val inputAmount: String = "",
    val expenseError: String? = null,
    val accounts: List<Account> = emptyList(),
    val selectedAccountId: Long? = null,
    val note: String = "",
    val isCategorySheetVisible: Boolean = false,
    val isExpenseSaving: Boolean = false,
    val isTopUpDialogVisible: Boolean = false,
    val pendingTopUpAmount: Double = 0.0,
    val pendingTopUpMode: TopUpDistributionMode = TopUpDistributionMode.TODAY,
    val topUpComment: String = "",
    val isTopUpSaving: Boolean = false,
    val pendingSettlement: PendingSettlement? = null,
    val isSettlementSheetVisible: Boolean = false,
    val isSettlementSaving: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val transactionMode: TransactionMode = TransactionMode.EXPENSE,
    val previewResult: PreviewResult = PreviewResult(
        todayPreview = 0.0,
        isDailyOverLimit = false,
        overLimitNextDailyBudget = null
    )
)

enum class TransactionMode {
    EXPENSE,
    INCOME
}

enum class TopUpDistributionMode {
    TODAY,
    DISTRIBUTED
}

sealed class MainEvent {
    data class NumpadDigit(val digit: String) : MainEvent()
    object NumpadBackspace : MainEvent()
    object NumpadEnter : MainEvent()
    data class SelectCategories(
        val categories: List<Category>,
        val note: String = "",
        val accountId: Long? = null,
        val amountOverride: Int? = null
    ) : MainEvent()
    data class SelectAccount(val accountId: Long) : MainEvent()
    object DismissCategorySheet : MainEvent()
    data class SetNote(val note: String) : MainEvent()
    object OpenSettings : MainEvent()
    data class SelectTransactionMode(val mode: TransactionMode) : MainEvent()
    data class TopUpCommentChanged(val comment: String) : MainEvent()
    data class SelectTopUpMode(val mode: TopUpDistributionMode) : MainEvent()
    object ConfirmTopUp : MainEvent()
    object DismissTopUpDialog : MainEvent()
    data class ShowPendingSettlement(val settlement: PendingSettlement) : MainEvent()
    data class ApplySettlement(val mode: DaySettlementMode) : MainEvent()
    object DismissSettlementSheet : MainEvent()
}

sealed class MainEffect {
    object NavigateToSettings : MainEffect()
    object RestartApp : MainEffect()
    data class ShowToast(val message: String) : MainEffect()
}
