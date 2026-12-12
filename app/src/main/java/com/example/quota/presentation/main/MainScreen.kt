package com.example.quota.presentation.main

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quota.R
import com.example.quota.core.components.CategoryBottomSheet
import com.example.quota.core.components.Numpad
import com.example.quota.core.theme.income
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.model.EXPENSE_CATEGORIES
import com.example.quota.domain.util.parseMoneyInput
import com.example.quota.presentation.main.components.DailyLimitDisplay
import com.example.quota.presentation.main.components.DashboardHeader
import com.example.quota.presentation.main.components.InputField
import com.example.quota.presentation.main.components.SettlementBottomSheet
import com.example.quota.presentation.main.components.TopUpBottomSheet
import com.example.quota.presentation.main.components.TransactionModeToggle

@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel(),
    onNavigateToSettings: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is MainEffect.NavigateToSettings -> onNavigateToSettings()
                is MainEffect.ShowToast -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
                is MainEffect.RestartApp -> {
                    (context as? Activity)?.recreate()
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(paddingValues)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DashboardHeader(
                    remainingAmount = state.remainingGlobal,
                    remainingDays = state.remainingDays,
                    onSettingsClick = { viewModel.handleEvent(MainEvent.OpenSettings) }
                )

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    thickness = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
                Spacer(modifier = Modifier.weight(1f))

                DailyLimitDisplay(
                    todayRemainingAmount = state.todayRemainingAmount,
                    previewResult = state.previewResult,
                    transactionMode = state.transactionMode,
                    inputAmount = state.inputAmount
                )

                Spacer(modifier = Modifier.height(16.dp))

                Spacer(modifier = Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TransactionModeToggle(
                        currentMode = state.transactionMode,
                        onModeSelected = { mode ->
                            viewModel.handleEvent(MainEvent.SelectTransactionMode(mode))
                        }
                    )
                    InputField(
                        amount = state.inputAmount,
                        isIncomeMode = state.transactionMode == TransactionMode.INCOME,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Numpad(
                    onDigitClick = { digit ->
                        viewModel.handleEvent(MainEvent.NumpadDigit(digit))
                    },
                    onBackspace = {
                        viewModel.handleEvent(MainEvent.NumpadBackspace)
                    },
                    onEnter = {
                        viewModel.handleEvent(MainEvent.NumpadEnter)
                    },
                    enterColor = if (state.transactionMode == TransactionMode.INCOME) MaterialTheme.colorScheme.income else MaterialTheme.colorScheme.primary
                )
            }
        }

        if (state.isCategorySheetVisible) {
            CategoryBottomSheet(
                onDismiss = { viewModel.handleEvent(MainEvent.DismissCategorySheet) },
                onCategoriesSelected = { selected, note, accountId, amount ->
                    viewModel.handleEvent(
                        MainEvent.SelectCategories(
                            categories = selected,
                            note = note,
                            accountId = accountId,
                            amountOverride = amount
                        )
                    )
                },
                categories = EXPENSE_CATEGORIES,
                saveError = state.expenseError,
                initialAmount = state.inputAmount.parseMoneyInput() ?: 0,
                accounts = state.accounts,
                initialAccountId = state.selectedAccountId,
                isSaving = state.isExpenseSaving
            )
        }

        if (state.isTopUpDialogVisible) {
            TopUpBottomSheet(
                amount = state.pendingTopUpAmount,
                selectedMode = state.pendingTopUpMode,
                comment = state.topUpComment,
                isSaving = state.isTopUpSaving,
                onModeSelected = { mode ->
                    viewModel.handleEvent(MainEvent.SelectTopUpMode(mode))
                },
                onCommentChanged = { comment ->
                    viewModel.handleEvent(MainEvent.TopUpCommentChanged(comment))
                },
                onConfirm = { viewModel.handleEvent(MainEvent.ConfirmTopUp) },
                onDismiss = { viewModel.handleEvent(MainEvent.DismissTopUpDialog) },
                accounts = state.accounts,
                selectedAccountId = state.selectedAccountId,
                onAccountSelected = { accountId ->
                    viewModel.handleEvent(MainEvent.SelectAccount(accountId))
                }
            )
        }

        val pendingSettlement = state.pendingSettlement
        if (state.isSettlementSheetVisible && pendingSettlement != null) {
            SettlementBottomSheet(
                amount = pendingSettlement.amount,
                isSaving = state.isSettlementSaving,
                onDistribute = { viewModel.handleEvent(MainEvent.ApplySettlement(DaySettlementMode.DISTRIBUTE_REMAINING_DAYS)) },
                onCarry = { viewModel.handleEvent(MainEvent.ApplySettlement(DaySettlementMode.CARRY_TO_NEXT_DAY)) },
                onDismiss = { viewModel.handleEvent(MainEvent.DismissSettlementSheet) }
            )
        }
    }
}
