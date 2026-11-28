package com.example.quota.presentation.accounts

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.RegularPayment

enum class WalletTab {
    ACCOUNTS,
    SUBSCRIPTIONS
}

data class AccountsState(
    val selectedTab: WalletTab = WalletTab.ACCOUNTS,
    val accounts: List<Account> = emptyList(),
    val subscriptions: List<RegularPayment> = emptyList(),
    val budgetRemaining: Int? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val showAccountEditor: Boolean = false,
    val editingAccount: Account? = null,
    val showTransferSheet: Boolean = false,
    val showSubscriptionEditor: Boolean = false,
    val editingSubscription: RegularPayment? = null
) {
    val totalAccountsBalance: Int
        get() = accounts.sumOf { it.balance }

    val defaultAccount: Account?
        get() = accounts.firstOrNull { it.isDefault }

    val savingsAccounts: List<Account>
        get() = accounts.filter { !it.isDefault }

    val defaultAccountBalance: Int
        get() = defaultAccount?.balance ?: 0

    val savingsBalance: Int
        get() = savingsAccounts.sumOf { it.balance }

    val activeSubscriptionsTotal: Int
        get() = subscriptions.filter { it.isActive }.sumOf { it.amount }

    val activeDefaultSubscriptionsTotal: Int
        get() {
            val defaultId = defaultAccount?.id
            return subscriptions
                .filter { it.isActive && (defaultId == null || it.accountId == null || it.accountId == defaultId) }
                .sumOf { it.amount }
        }

    val expectedMainBudget: Int
        get() = defaultAccountBalance - activeDefaultSubscriptionsTotal
}

sealed class AccountsEvent {
    data class SelectTab(val tab: WalletTab) : AccountsEvent()

    // Accounts
    object OpenAddAccount : AccountsEvent()
    data class OpenEditAccount(val account: Account) : AccountsEvent()
    object DismissAccountEditor : AccountsEvent()
    data class SaveAccount(
        val id: Long?,
        val name: String,
        val balanceText: String,
        val icon: String,
        val isDefault: Boolean
    ) : AccountsEvent()
    data class DeleteAccount(val accountId: Long) : AccountsEvent()
    object OpenTransferSheet : AccountsEvent()
    object DismissTransferSheet : AccountsEvent()
    data class ConfirmAccountTransfer(
        val fromAccountId: Long,
        val toAccountId: Long,
        val amountText: String
    ) : AccountsEvent()
    object SyncBudgetToAccounts : AccountsEvent()

    // Subscriptions
    object OpenAddSubscription : AccountsEvent()
    data class OpenEditSubscription(val payment: RegularPayment) : AccountsEvent()
    object DismissSubscriptionEditor : AccountsEvent()
    data class SaveSubscription(
        val id: Long?,
        val name: String,
        val amountText: String,
        val category: String,
        val frequency: Frequency,
        val billingDayText: String,
        val accountId: Long?,
        val isActive: Boolean
    ) : AccountsEvent()
    data class ToggleSubscriptionActive(val payment: RegularPayment) : AccountsEvent()
    data class ChargeSubscriptionNow(val payment: RegularPayment) : AccountsEvent()
    data class DeleteSubscription(val id: Long) : AccountsEvent()
}

sealed class AccountsEffect {
    data class ShowToast(val message: String) : AccountsEffect()
}
