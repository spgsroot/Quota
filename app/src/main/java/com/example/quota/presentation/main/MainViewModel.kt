package com.example.quota.presentation.main

import androidx.lifecycle.viewModelScope
import com.example.quota.R
import com.example.quota.di.AppContainer
import com.example.quota.domain.model.Account
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.Category
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_DISTRIBUTED
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_TODAY
import com.example.quota.domain.model.PendingSettlement
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.util.parseMoneyInput
import com.example.quota.domain.util.toMoney
import com.example.quota.presentation.common.BaseViewModel
import com.example.quota.presentation.common.PreviewResult
import com.example.quota.presentation.common.TransactionPreviewCalculator
import com.example.quota.presentation.common.mapDomainErrorToMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class MainViewModel(
    private val budgetSnapshotFlow: Flow<BudgetSnapshot?> = AppContainer.getBudgetSnapshotUseCase(),
    private val addTransaction: suspend (Transaction) -> Unit = { AppContainer.addTransactionUseCase(it) },
    private val getPendingDaySettlementUseCase: Flow<PendingSettlement?> = AppContainer.getPendingDaySettlementUseCase(),
    private val applyDaySettlementUseCase: suspend (Long, Long, DaySettlementMode) -> Long = { p, d, m ->
        AppContainer.applyDaySettlementUseCase(p, d, m)
    },
    private val accountsFlow: Flow<List<Account>> = runCatching { AppContainer.accountRepository.getAllAccounts() }.getOrElse { flowOf(emptyList()) },
    private val getString: (Int) -> String = { AppContainer.context.getString(it) },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val mapDomainError: (String?) -> String = { mapDomainErrorToMessage(AppContainer.context, it) },
    initialState: MainState = MainState()
) : BaseViewModel<MainState, MainEvent, MainEffect>(initialState) {

    private var lastDefaultAccountId: Long? = null

    init {
        viewModelScope.launch {
            accountsFlow.collect { accounts ->
                val newDefaultId = accounts.firstOrNull { it.isDefault }?.id
                    ?: accounts.firstOrNull()?.id
                val defaultChanged = newDefaultId != lastDefaultAccountId
                lastDefaultAccountId = newDefaultId
                updateState {
                    val currentValid = selectedAccountId?.takeIf { id -> accounts.any { it.id == id } }
                    val resolvedId = if (defaultChanged) {
                        newDefaultId
                    } else {
                        currentValid ?: newDefaultId
                    }
                    copy(
                        accounts = accounts,
                        selectedAccountId = resolvedId
                    )
                }
            }
        }
        viewModelScope.launch {
            budgetSnapshotFlow.collect { snapshot ->
                if (snapshot != null) {
                    updateState {
                        copy(
                            dailyLimit = snapshot.dailyLimit.toDouble(),
                            todayRemainingAmount = snapshot.todayRemainingAmount.toDouble(),
                            remainingGlobal = snapshot.remainingAmount.toDouble(),
                            remainingDays = snapshot.remainingDays,
                            previewResult = recomputePreview(
                                todayRemainingAmount = snapshot.todayRemainingAmount.toDouble(),
                                remainingGlobal = snapshot.remainingAmount.toDouble(),
                                remainingDays = snapshot.remainingDays,
                                inputAmount = inputAmount,
                                mode = transactionMode
                            )
                        )
                    }
                } else {
                    updateState {
                        copy(
                            dailyLimit = 0.0,
                            todayRemainingAmount = 0.0,
                            remainingGlobal = 0.0,
                            remainingDays = 0,
                            error = getString(R.string.error_no_active_period),
                            previewResult = recomputePreview(
                                todayRemainingAmount = 0.0,
                                remainingGlobal = 0.0,
                                remainingDays = 0,
                                inputAmount = inputAmount,
                                mode = transactionMode
                            )
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            getPendingDaySettlementUseCase.collect { settlement ->
                if (settlement != null && !state.value.isSettlementSheetVisible && !state.value.isSettlementSaving) {
                    updateState {
                        copy(
                            pendingSettlement = settlement,
                            isSettlementSheetVisible = true
                        )
                    }
                } else if (settlement == null && !state.value.isSettlementSaving) {
                    updateState {
                        copy(
                            pendingSettlement = null,
                            isSettlementSheetVisible = false
                        )
                    }
                }
            }
        }
    }

    override fun handleEvent(event: MainEvent) {
        when (event) {
            is MainEvent.NumpadDigit -> {
                updateState {
                    val digit = event.digit
                    if (digit.isEmpty() || !digit.all { it.isDigit() }) return@updateState this
                    val newInput = when {
                        inputAmount.isEmpty() -> if (digit.all { it == '0' }) "0" else digit
                        inputAmount == "0" -> if (digit.all { it == '0' }) "0" else digit
                        else -> inputAmount + digit
                    }
                    if (newInput.length > 9) return@updateState this
                    copy(
                        inputAmount = newInput,
                        previewResult = recomputePreview(
                            todayRemainingAmount = todayRemainingAmount,
                            remainingGlobal = remainingGlobal,
                            remainingDays = remainingDays,
                            inputAmount = newInput,
                            mode = transactionMode
                        )
                    )
                }
            }
            is MainEvent.NumpadBackspace -> {
                updateState {
                    val newInput = when {
                        inputAmount.length <= 1 -> "0"
                        else -> inputAmount.dropLast(1)
                    }
                    copy(
                        inputAmount = newInput,
                        previewResult = recomputePreview(
                            todayRemainingAmount = todayRemainingAmount,
                            remainingGlobal = remainingGlobal,
                            remainingDays = remainingDays,
                            inputAmount = newInput,
                            mode = transactionMode
                        )
                    )
                }
            }
            is MainEvent.NumpadEnter -> {
                val amount = state.value.inputAmount.parseMoneyInput() ?: 0
                if (amount <= 0) {
                    sendEffect(MainEffect.ShowToast(getString(R.string.enter_amount)))
                    return
                }
                when (state.value.transactionMode) {
                    TransactionMode.INCOME -> {
                        updateState {
                            copy(
                                isTopUpDialogVisible = true,
                                pendingTopUpAmount = amount.toDouble(),
                                pendingTopUpMode = TopUpDistributionMode.TODAY,
                                topUpComment = "",
                                isTopUpSaving = false
                            )
                        }
                    }

                    TransactionMode.EXPENSE -> updateState { copy(isCategorySheetVisible = true, expenseError = null) }
                }
            }
            is MainEvent.SelectCategories -> {
                saveExpense(
                    categories = event.categories,
                    note = event.note,
                    accountId = event.accountId ?: state.value.selectedAccountId,
                    amountOverride = event.amountOverride
                )
            }
            is MainEvent.SelectAccount -> {
                updateState { copy(selectedAccountId = event.accountId) }
            }
            is MainEvent.DismissCategorySheet -> {
                if (!state.value.isExpenseSaving) {
                    updateState { copy(isCategorySheetVisible = false) }
                }
            }
            is MainEvent.SetNote -> {
                updateState { copy(note = event.note) }
            }
            is MainEvent.OpenSettings -> {
                sendEffect(MainEffect.NavigateToSettings)
            }
            is MainEvent.SelectTransactionMode -> {
                updateState {
                    copy(
                        transactionMode = event.mode,
                        previewResult = recomputePreview(
                            todayRemainingAmount = todayRemainingAmount,
                            remainingGlobal = remainingGlobal,
                            remainingDays = remainingDays,
                            inputAmount = inputAmount,
                            mode = event.mode
                        )
                    )
                }
            }
            is MainEvent.TopUpCommentChanged -> {
                updateState { copy(topUpComment = event.comment) }
            }
            is MainEvent.SelectTopUpMode -> {
                updateState { copy(pendingTopUpMode = event.mode) }
            }
            is MainEvent.ConfirmTopUp -> confirmTopUp()
            is MainEvent.DismissTopUpDialog -> {
                if (!state.value.isTopUpSaving) {
                    updateState {
                        copy(
                            isTopUpDialogVisible = false,
                            pendingTopUpAmount = 0.0,
                            topUpComment = "",
                            isTopUpSaving = false
                        )
                    }
                }
            }
            is MainEvent.ShowPendingSettlement -> {
                updateState {
                    copy(
                        pendingSettlement = event.settlement,
                        isSettlementSheetVisible = true,
                        isSettlementSaving = false
                    )
                }
            }
            is MainEvent.ApplySettlement -> applySettlement(event.mode)
            is MainEvent.DismissSettlementSheet -> {
                if (!state.value.isSettlementSaving) {
                    updateState {
                        copy(
                            isSettlementSheetVisible = false,
                            pendingSettlement = null,
                            isSettlementSaving = false
                        )
                    }
                }
            }
        }
    }

    private fun confirmTopUp() {
        if (!state.value.isTopUpDialogVisible || state.value.isTopUpSaving) return

        val topUpAmount = state.value.pendingTopUpAmount
        val topUpNote = state.value.topUpComment.ifBlank { null }
        val topUpMode = state.value.pendingTopUpMode
        val targetAccountId = state.value.selectedAccountId
        updateState { copy(isTopUpSaving = true) }
        viewModelScope.launch {
            try {
                val snapshot = budgetSnapshotFlow.first()
                when {
                    snapshot == null -> showPeriodError(getString(R.string.error_no_active_period))
                    snapshot.isExpired -> showPeriodError(getString(R.string.error_period_expired))
                    else -> {
                        val category = when (topUpMode) {
                            TopUpDistributionMode.TODAY -> INTERNAL_CATEGORY_INCOME_TODAY
                            TopUpDistributionMode.DISTRIBUTED -> INTERNAL_CATEGORY_INCOME_DISTRIBUTED
                        }
                        val transaction = Transaction(
                            id = 0L,
                            periodId = snapshot.periodId,
                            amount = topUpAmount.toMoney(),
                            category = category,
                            note = topUpNote,
                            timestamp = nowMillis(),
                            type = TransactionType.INCOME,
                            accountId = targetAccountId
                        )
                            addTransaction(transaction)
                        updateState {
                            val defaultId = accounts.firstOrNull { it.isDefault }?.id ?: selectedAccountId
                            copy(
                                inputAmount = "0",
                                selectedAccountId = defaultId,
                                isTopUpDialogVisible = false,
                                pendingTopUpAmount = 0.0,
                                topUpComment = "",
                                isTopUpSaving = false,
                                transactionMode = TransactionMode.EXPENSE,
                                previewResult = recomputePreview(
                                    todayRemainingAmount = todayRemainingAmount,
                                    remainingGlobal = remainingGlobal,
                                    remainingDays = remainingDays,
                                    inputAmount = "0",
                                    mode = TransactionMode.EXPENSE
                                )
                            )
                        }
                        sendEffect(MainEffect.ShowToast(getString(R.string.transaction_saved)))
                    }
                }
            } catch (e: CancellationException) {
                updateState { copy(isTopUpSaving = false) }
                throw e
            } catch (e: IllegalArgumentException) {
                updateState { copy(isTopUpSaving = false) }
                sendEffect(MainEffect.ShowToast(mapDomainError(e.message)))
            } catch (e: IllegalStateException) {
                updateState { copy(isTopUpSaving = false) }
                sendEffect(MainEffect.ShowToast(mapDomainError(e.message)))
            } catch (_: Exception) {
                updateState { copy(isTopUpSaving = false) }
                sendEffect(MainEffect.ShowToast(getString(R.string.error_transaction_generic)))
            }
        }
    }

    private fun applySettlement(mode: DaySettlementMode) {
        val settlement = state.value.pendingSettlement
        if (settlement == null || !state.value.isSettlementSheetVisible || state.value.isSettlementSaving) return

        updateState { copy(isSettlementSaving = true) }
        viewModelScope.launch {
            try {
                applyDaySettlementUseCase(settlement.periodId, settlement.dateEpochDay, mode)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(MainEffect.ShowToast(mapDomainError(e.message)))
            } finally {
                updateState {
                    copy(
                        isSettlementSaving = false,
                        isSettlementSheetVisible = false,
                        pendingSettlement = null
                    )
                }
            }
        }
    }

    private fun saveExpense(
        categories: List<Category>,
        note: String,
        accountId: Long?,
        amountOverride: Int? = null
    ) {
        if (!state.value.isCategorySheetVisible || state.value.isExpenseSaving || categories.isEmpty()) return
        val amount = amountOverride ?: state.value.inputAmount.parseMoneyInput() ?: 0
        if (amount < categories.size) {
            updateState { copy(expenseError = getString(R.string.split_too_small)) }
            return
        }
        updateState { copy(isExpenseSaving = true, expenseError = null) }
        viewModelScope.launch {
            try {
                val snapshot = budgetSnapshotFlow.first()
                if (snapshot == null || snapshot.isExpired) {
                    showPeriodError(getString(
                        if (snapshot == null) R.string.error_no_active_period else R.string.error_period_expired
                    ))
                    return@launch
                }
                addTransaction(
                    Transaction(
                        id = 0L,
                        periodId = snapshot.periodId,
                        amount = amount,
                        category = categories.first().name,
                        additionalCategories = categories.drop(1).map { it.name },
                        note = note.ifBlank { null },
                        timestamp = nowMillis(),
                        type = TransactionType.EXPENSE,
                        accountId = accountId
                    )
                )
                updateState {
                    copy(
                        inputAmount = "0",
                        selectedAccountId = accounts.firstOrNull { it.isDefault }?.id ?: accountId ?: selectedAccountId,
                        isCategorySheetVisible = false,
                        transactionMode = TransactionMode.EXPENSE,
                        previewResult = recomputePreview(
                            todayRemainingAmount, remainingGlobal, remainingDays, "0", TransactionMode.EXPENSE
                        )
                    )
                }
                sendEffect(MainEffect.ShowToast(getString(R.string.transaction_saved)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = if (e is IllegalArgumentException || e is IllegalStateException) {
                    mapDomainError(e.message)
                } else {
                    getString(R.string.error_transaction_generic)
                }
                updateState { copy(expenseError = message) }
            } finally {
                updateState { copy(isExpenseSaving = false) }
            }
        }
    }

    private fun showPeriodError(message: String) {
        updateState {
            copy(
                isCategorySheetVisible = false,
                isExpenseSaving = false,
                isTopUpDialogVisible = false,
                pendingTopUpAmount = 0.0,
                topUpComment = "",
                isTopUpSaving = false,
                error = message
            )
        }
        sendEffect(MainEffect.ShowToast(message))
        sendEffect(MainEffect.NavigateToSettings)
    }

    private fun recomputePreview(
        todayRemainingAmount: Double,
        remainingGlobal: Double,
        remainingDays: Int,
        inputAmount: String,
        mode: TransactionMode
    ): PreviewResult {
        val input = inputAmount.parseMoneyInput()?.toDouble() ?: 0.0
        return TransactionPreviewCalculator.calculate(
            todayRemainingAmount = todayRemainingAmount,
            remainingGlobal = remainingGlobal,
            remainingDays = remainingDays,
            inputAmount = input,
            mode = mode
        )
    }
}
