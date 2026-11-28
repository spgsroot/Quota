package com.example.quota.presentation.accounts

import androidx.lifecycle.viewModelScope
import com.example.quota.R
import com.example.quota.di.AppContainer
import com.example.quota.domain.model.Account
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.getDefaultAccount
import com.example.quota.domain.util.BudgetCalculator
import com.example.quota.domain.util.parseMoneyInput
import com.example.quota.presentation.common.BaseViewModel
import com.example.quota.presentation.common.mapDomainErrorToMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AccountsViewModel(
    private val accountRepository: AccountRepository = AppContainer.accountRepository,
    private val regularPaymentRepository: RegularPaymentRepository = AppContainer.regularPaymentRepository,
    private val budgetSnapshotFlow: Flow<BudgetSnapshot?> = AppContainer.getBudgetSnapshotUseCase(),
    private val activePeriodFlow: Flow<Period?> = AppContainer.getActivePeriodUseCase(),
    private val transferBetweenAccounts: suspend (Long, Long, Money) -> Unit = { from, to, amount ->
        AppContainer.transferBetweenAccountsUseCase(from, to, amount)
    },
    private val chargeRegularPayment: suspend (RegularPayment) -> Unit = { payment ->
        AppContainer.chargeRegularPaymentUseCase(payment)
    },
    private val updateActivePeriodSettings: suspend (Money, Long, RolloverMode) -> Boolean = { balance, endDate, mode ->
        AppContainer.updateActivePeriodSettingsUseCase(
            editedBalance = balance,
            endDate = endDate,
            rolloverMode = mode,
            syncDefaultAccount = false
        )
    },
    private val getString: (Int) -> String = { AppContainer.context.getString(it) },
    private val mapDomainError: (String?) -> String = { mapDomainErrorToMessage(AppContainer.context, it) },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    initialState: AccountsState = AccountsState()
) : BaseViewModel<AccountsState, AccountsEvent, AccountsEffect>(initialState) {

    init {
        viewModelScope.launch {
            accountRepository.getAllAccounts().collect { accounts ->
                updateState { copy(accounts = accounts) }
            }
        }
        viewModelScope.launch {
            regularPaymentRepository.getAll().collect { payments ->
                updateState { copy(subscriptions = payments) }
            }
        }
        viewModelScope.launch {
            budgetSnapshotFlow.collect { snapshot ->
                updateState { copy(budgetRemaining = snapshot?.remainingAmount) }
            }
        }
    }

    override fun handleEvent(event: AccountsEvent) {
        when (event) {
            is AccountsEvent.SelectTab -> updateState { copy(selectedTab = event.tab) }

            is AccountsEvent.OpenAddAccount -> updateState {
                copy(showAccountEditor = true, editingAccount = null)
            }
            is AccountsEvent.OpenEditAccount -> updateState {
                copy(showAccountEditor = true, editingAccount = event.account)
            }
            is AccountsEvent.DismissAccountEditor -> if (!state.value.isSaving) {
                updateState { copy(showAccountEditor = false, editingAccount = null) }
            }
            is AccountsEvent.SaveAccount -> saveAccount(event)
            is AccountsEvent.DeleteAccount -> deleteAccount(event.accountId)
            is AccountsEvent.OpenTransferSheet -> updateState { copy(showTransferSheet = true) }
            is AccountsEvent.DismissTransferSheet -> if (!state.value.isSaving) {
                updateState { copy(showTransferSheet = false) }
            }
            is AccountsEvent.ConfirmAccountTransfer -> confirmTransfer(event)
            is AccountsEvent.SyncBudgetToAccounts -> syncBudgetToAccounts()

            is AccountsEvent.OpenAddSubscription -> updateState {
                copy(showSubscriptionEditor = true, editingSubscription = null)
            }
            is AccountsEvent.OpenEditSubscription -> updateState {
                copy(showSubscriptionEditor = true, editingSubscription = event.payment)
            }
            is AccountsEvent.DismissSubscriptionEditor -> if (!state.value.isSaving) {
                updateState { copy(showSubscriptionEditor = false, editingSubscription = null) }
            }
            is AccountsEvent.SaveSubscription -> saveSubscription(event)
            is AccountsEvent.ToggleSubscriptionActive -> toggleSubscriptionActive(event.payment)
            is AccountsEvent.ChargeSubscriptionNow -> chargeSubscription(event.payment)
            is AccountsEvent.DeleteSubscription -> deleteSubscription(event.id)
        }
    }

    private fun saveAccount(event: AccountsEvent.SaveAccount) {
        if (state.value.isSaving) return
        val trimmedName = event.name.trim()
        if (trimmedName.isEmpty()) {
            sendEffect(AccountsEffect.ShowToast(getString(R.string.error_account_name_empty)))
            return
        }
        val balance = parseSignedInt(event.balanceText)
        if (balance == null) {
            sendEffect(AccountsEffect.ShowToast(getString(R.string.correct_amount)))
            return
        }
        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val previousDefault = accountRepository.getDefaultAccount()
                val account = Account(
                    id = event.id ?: 0L,
                    name = trimmedName,
                    balance = balance,
                    icon = event.icon.ifBlank { "💳" },
                    isDefault = event.isDefault
                )
                if (event.id == null) {
                    accountRepository.createAccount(account)
                    sendEffect(AccountsEffect.ShowToast(getString(R.string.account_created)))
                } else {
                    accountRepository.updateAccount(account)
                    sendEffect(AccountsEffect.ShowToast(getString(R.string.account_updated)))
                }
                val currentDefault = accountRepository.getDefaultAccount()
                val defaultChanged = currentDefault != null && (
                    currentDefault.id != previousDefault?.id ||
                        currentDefault.balance != previousDefault.balance
                    )
                if (defaultChanged) {
                    syncPeriodToDefaultAccountIfNeeded(currentDefault)
                }
                updateState { copy(showAccountEditor = false, editingAccount = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(AccountsEffect.ShowToast(getString(R.string.error_saving)))
            } finally {
                updateState { copy(isSaving = false) }
            }
        }
    }

    private fun deleteAccount(accountId: Long) {
        if (state.value.isSaving) return
        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val previousDefault = accountRepository.getDefaultAccount()
                accountRepository.deleteAccount(accountId)
                regularPaymentRepository.getAll().first()
                    .filter { it.accountId == accountId }
                    .forEach { regularPaymentRepository.update(it.copy(accountId = null)) }
                val currentDefault = accountRepository.getDefaultAccount()
                if (currentDefault != null && currentDefault.id != previousDefault?.id) {
                    syncPeriodToDefaultAccountIfNeeded(currentDefault)
                }
                sendEffect(AccountsEffect.ShowToast(getString(R.string.account_deleted)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(AccountsEffect.ShowToast(getString(R.string.error_saving)))
            } finally {
                updateState { copy(isSaving = false) }
            }
        }
    }

    private suspend fun syncPeriodToDefaultAccountIfNeeded(defaultAccount: Account) {
        val activePeriod = activePeriodFlow.first() ?: return
        if (BudgetCalculator.isExpired(activePeriod.endDate)) return
        val defaultSubscriptionsReserve = regularPaymentRepository.getAll().first()
            .filter { it.isActive && (it.accountId == null || it.accountId == defaultAccount.id) }
            .sumOf { it.amount }
        val targetBudget = defaultAccount.balance - defaultSubscriptionsReserve
        if (targetBudget > 0) {
            try {
                updateActivePeriodSettings(targetBudget, activePeriod.endDate, activePeriod.rolloverMode)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Account mutation succeeded; leave manual sync banner available if period sync fails.
            }
        }
    }

    private fun confirmTransfer(event: AccountsEvent.ConfirmAccountTransfer) {
        if (state.value.isSaving) return
        val amount = event.amountText.parseMoneyInput()
        if (amount == null || amount <= 0) {
            sendEffect(AccountsEffect.ShowToast(getString(R.string.correct_amount)))
            return
        }
        if (event.fromAccountId == event.toAccountId) {
            sendEffect(AccountsEffect.ShowToast(getString(R.string.error_same_account)))
            return
        }
        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                transferBetweenAccounts(event.fromAccountId, event.toAccountId, amount)
                updateState { copy(showTransferSheet = false) }
                sendEffect(AccountsEffect.ShowToast(getString(R.string.account_transfer_done)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                sendEffect(AccountsEffect.ShowToast(mapDomainError(e.message)))
            } catch (e: Exception) {
                sendEffect(AccountsEffect.ShowToast(getString(R.string.error_transfer)))
            } finally {
                updateState { copy(isSaving = false) }
            }
        }
    }

    private fun syncBudgetToAccounts() {
        if (state.value.isSaving) return
        val target = state.value.expectedMainBudget
        if (target <= 0) {
            sendEffect(AccountsEffect.ShowToast(getString(R.string.correct_amount)))
            return
        }
        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val activePeriod = activePeriodFlow.first()
                if (activePeriod == null) {
                    sendEffect(AccountsEffect.ShowToast(getString(R.string.error_no_active_period)))
                    return@launch
                }
                val updated = updateActivePeriodSettings(target, activePeriod.endDate, activePeriod.rolloverMode)
                if (updated) {
                    sendEffect(AccountsEffect.ShowToast(getString(R.string.budget_synced)))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalStateException) {
                sendEffect(AccountsEffect.ShowToast(mapDomainError(e.message)))
            } catch (e: IllegalArgumentException) {
                sendEffect(AccountsEffect.ShowToast(mapDomainError(e.message)))
            } catch (e: Exception) {
                sendEffect(AccountsEffect.ShowToast(getString(R.string.error_saving)))
            } finally {
                updateState { copy(isSaving = false) }
            }
        }
    }

    private fun saveSubscription(event: AccountsEvent.SaveSubscription) {
        if (state.value.isSaving) return
        val trimmedName = event.name.trim()
        if (trimmedName.isEmpty()) {
            sendEffect(AccountsEffect.ShowToast(getString(R.string.error_subscription_name_empty)))
            return
        }
        val amount = event.amountText.parseMoneyInput()
        if (amount == null || amount <= 0) {
            sendEffect(AccountsEffect.ShowToast(getString(R.string.correct_amount)))
            return
        }
        val billingDay = event.billingDayText.trim().toIntOrNull()?.coerceIn(1, 31) ?: 1

        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val existingStartDate = state.value.editingSubscription?.startDate ?: nowMillis()
                val payment = RegularPayment(
                    id = event.id ?: 0L,
                    name = trimmedName,
                    amount = amount,
                    category = event.category,
                    frequency = event.frequency,
                    startDate = existingStartDate,
                    isActive = event.isActive,
                    accountId = event.accountId,
                    billingDay = billingDay
                )
                if (event.id == null) {
                    regularPaymentRepository.create(payment)
                    sendEffect(AccountsEffect.ShowToast(getString(R.string.subscription_created)))
                } else {
                    regularPaymentRepository.update(payment)
                    sendEffect(AccountsEffect.ShowToast(getString(R.string.subscription_updated)))
                }
                updateState { copy(showSubscriptionEditor = false, editingSubscription = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(AccountsEffect.ShowToast(getString(R.string.error_saving)))
            } finally {
                updateState { copy(isSaving = false) }
            }
        }
    }

    private fun toggleSubscriptionActive(payment: RegularPayment) {
        viewModelScope.launch {
            try {
                regularPaymentRepository.update(payment.copy(isActive = !payment.isActive))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(AccountsEffect.ShowToast(getString(R.string.error_saving)))
            }
        }
    }

    private fun chargeSubscription(payment: RegularPayment) {
        if (state.value.isSaving) return
        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                chargeRegularPayment(payment)
                sendEffect(AccountsEffect.ShowToast(getString(R.string.subscription_charged)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                sendEffect(AccountsEffect.ShowToast(mapDomainError(e.message)))
            } catch (e: IllegalStateException) {
                sendEffect(AccountsEffect.ShowToast(mapDomainError(e.message)))
            } catch (e: Exception) {
                sendEffect(AccountsEffect.ShowToast(getString(R.string.error_transaction_generic)))
            } finally {
                updateState { copy(isSaving = false) }
            }
        }
    }

    private fun deleteSubscription(id: Long) {
        if (state.value.isSaving) return
        updateState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                regularPaymentRepository.delete(id)
                sendEffect(AccountsEffect.ShowToast(getString(R.string.subscription_deleted)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(AccountsEffect.ShowToast(getString(R.string.error_saving)))
            } finally {
                updateState { copy(isSaving = false) }
            }
        }
    }

    private fun parseSignedInt(raw: String): Int? {
        val cleaned = raw.trim().replace(" ", "")
        if (cleaned.isEmpty()) return 0
        if (cleaned.contains('.') || cleaned.contains(',')) return null
        return cleaned.toIntOrNull()
    }
}
