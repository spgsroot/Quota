package com.example.quota.presentation.accounts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quota.R
import com.example.quota.core.components.AccountChip
import com.example.quota.core.components.categoryNameToEmoji
import com.example.quota.core.components.categoryNameToStringResource
import com.example.quota.core.theme.income
import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.INTERNAL_CATEGORY_GOAL
import com.example.quota.domain.model.PREDEFINED_CATEGORIES
import com.example.quota.domain.model.RegularPayment
import com.example.quota.presentation.common.formatWholeAmount

private val ACCOUNT_SEGMENT_COLORS = listOf(
    Color(0xFFE7A7BE),
    Color(0xFF9DD4BE),
    Color(0xFF90AEC8),
    Color(0xFFC0ACD9),
    Color(0xFFC97A9B),
    Color(0xFFE3C19F)
)

@Composable
fun AccountsScreen(
    initialTab: WalletTab = WalletTab.ACCOUNTS,
    viewModel: AccountsViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var tabInitialized by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteAccount by remember { mutableStateOf<Account?>(null) }
    var pendingDeleteSubscription by remember { mutableStateOf<RegularPayment?>(null) }

    LaunchedEffect(initialTab) {
        if (!tabInitialized) {
            viewModel.handleEvent(AccountsEvent.SelectTab(initialTab))
            tabInitialized = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AccountsEffect.ShowToast -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (state.selectedTab) {
                        WalletTab.ACCOUNTS -> viewModel.handleEvent(AccountsEvent.OpenAddAccount)
                        WalletTab.SUBSCRIPTIONS -> viewModel.handleEvent(AccountsEvent.OpenAddSubscription)
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = if (state.selectedTab == WalletTab.ACCOUNTS) {
                        stringResource(R.string.add_account)
                    } else {
                        stringResource(R.string.add_subscription)
                    }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (state.selectedTab == WalletTab.ACCOUNTS) {
                    stringResource(R.string.accounts)
                } else {
                    stringResource(R.string.subscriptions)
                },
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Segmented tabs: Accounts | Subscriptions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                WalletTab.entries.forEach { tab ->
                    val isSelected = state.selectedTab == tab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .padding(8.dp)
                            .clickable { viewModel.handleEvent(AccountsEvent.SelectTab(tab)) }
                    ) {
                        Text(
                            text = when (tab) {
                                WalletTab.ACCOUNTS -> stringResource(R.string.accounts)
                                WalletTab.SUBSCRIPTIONS -> stringResource(R.string.subscriptions)
                            },
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 16.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(2.dp)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (state.selectedTab) {
                WalletTab.ACCOUNTS -> AccountsTabContent(
                    state = state,
                    onAddClick = { viewModel.handleEvent(AccountsEvent.OpenAddAccount) },
                    onEditClick = { viewModel.handleEvent(AccountsEvent.OpenEditAccount(it)) },
                    onDeleteClick = { pendingDeleteAccount = it },
                    onTransferClick = { viewModel.handleEvent(AccountsEvent.OpenTransferSheet) },
                    onSyncBudgetClick = { viewModel.handleEvent(AccountsEvent.SyncBudgetToAccounts) }
                )

                WalletTab.SUBSCRIPTIONS -> SubscriptionsTabContent(
                    state = state,
                    onAddClick = { viewModel.handleEvent(AccountsEvent.OpenAddSubscription) },
                    onEditClick = { viewModel.handleEvent(AccountsEvent.OpenEditSubscription(it)) },
                    onToggleActive = { viewModel.handleEvent(AccountsEvent.ToggleSubscriptionActive(it)) },
                    onChargeNow = { viewModel.handleEvent(AccountsEvent.ChargeSubscriptionNow(it)) },
                    onDeleteClick = { pendingDeleteSubscription = it }
                )
            }
        }

        if (state.showAccountEditor) {
            AccountEditorDialog(
                editingAccount = state.editingAccount,
                isSaving = state.isSaving,
                onDismiss = { viewModel.handleEvent(AccountsEvent.DismissAccountEditor) },
                onSave = { name, balanceText, icon, isDefault ->
                    viewModel.handleEvent(
                        AccountsEvent.SaveAccount(
                            id = state.editingAccount?.id,
                            name = name,
                            balanceText = balanceText,
                            icon = icon,
                            isDefault = isDefault
                        )
                    )
                }
            )
        }

        if (state.showTransferSheet && state.accounts.size >= 2) {
            AccountTransferBottomSheet(
                accounts = state.accounts,
                isSaving = state.isSaving,
                onDismiss = { viewModel.handleEvent(AccountsEvent.DismissTransferSheet) },
                onConfirm = { fromId, toId, amountText ->
                    viewModel.handleEvent(AccountsEvent.ConfirmAccountTransfer(fromId, toId, amountText))
                }
            )
        }

        if (state.showSubscriptionEditor) {
            SubscriptionEditorBottomSheet(
                editingPayment = state.editingSubscription,
                accounts = state.accounts,
                isSaving = state.isSaving,
                onDismiss = { viewModel.handleEvent(AccountsEvent.DismissSubscriptionEditor) },
                onSave = { name, amountText, category, frequency, billingDayText, accountId, isActive ->
                    viewModel.handleEvent(
                        AccountsEvent.SaveSubscription(
                            id = state.editingSubscription?.id,
                            name = name,
                            amountText = amountText,
                            category = category,
                            frequency = frequency,
                            billingDayText = billingDayText,
                            accountId = accountId,
                            isActive = isActive
                        )
                    )
                }
            )
        }

        pendingDeleteAccount?.let { accountToDelete ->
            AlertDialog(
                onDismissRequest = { pendingDeleteAccount = null },
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = stringResource(R.string.confirm_delete_account_title),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.confirm_delete_account_message, accountToDelete.name),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = !state.isSaving,
                        onClick = {
                            viewModel.handleEvent(AccountsEvent.DeleteAccount(accountToDelete.id))
                            pendingDeleteAccount = null
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.delete),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteAccount = null }) {
                        Text(
                            text = stringResource(R.string.cancel),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }

        pendingDeleteSubscription?.let { subscriptionToDelete ->
            AlertDialog(
                onDismissRequest = { pendingDeleteSubscription = null },
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = stringResource(R.string.confirm_delete_subscription_title),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.confirm_delete_subscription_message, subscriptionToDelete.name),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = !state.isSaving,
                        onClick = {
                            viewModel.handleEvent(AccountsEvent.DeleteSubscription(subscriptionToDelete.id))
                            pendingDeleteSubscription = null
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.delete),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteSubscription = null }) {
                        Text(
                            text = stringResource(R.string.cancel),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun AccountsTabContent(
    state: AccountsState,
    onAddClick: () -> Unit,
    onEditClick: (Account) -> Unit,
    onDeleteClick: (Account) -> Unit,
    onTransferClick: () -> Unit,
    onSyncBudgetClick: () -> Unit
) {
    if (state.accounts.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = "💳", fontSize = 48.sp, modifier = Modifier.padding(bottom = 16.dp))
            Text(
                text = stringResource(R.string.empty_accounts),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAddClick,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.create_account),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        return
    }

    val positiveTotal = state.accounts.filter { it.balance > 0 }.sumOf { it.balance.toLong() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.total_on_accounts),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.totalAccountsBalance.toDouble().formatWholeAmount(),
                        color = if (state.totalAccountsBalance < 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onBackground
                        },
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // Stacked distribution bar
                    if (positiveTotal > 0L) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ) {
                            state.accounts.forEachIndexed { index, account ->
                                if (account.balance > 0) {
                                    val weight = (account.balance.toFloat() / positiveTotal.toFloat()).coerceAtLeast(0.02f)
                                    Box(
                                        modifier = Modifier
                                            .weight(weight)
                                            .fillMaxHeight()
                                            .background(ACCOUNT_SEGMENT_COLORS[index % ACCOUNT_SEGMENT_COLORS.size])
                                    )
                                }
                            }
                        }
                    }

                    if (state.defaultAccount != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.main_budget_account_label),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                            Text(
                                text = state.defaultAccountBalance.toDouble().formatWholeAmount(),
                                color = if (state.defaultAccountBalance < 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.savings_total_label),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                            Text(
                                text = state.savingsBalance.toDouble().formatWholeAmount(),
                                color = if (state.savingsBalance < 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.income
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    val budgetRemaining = state.budgetRemaining
                    if (budgetRemaining != null && state.defaultAccount != null && budgetRemaining != state.expectedMainBudget) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.accounts_budget_diff,
                                    budgetRemaining.toDouble().formatWholeAmount()
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                            if (state.expectedMainBudget > 0) {
                                Text(
                                    text = stringResource(R.string.sync_budget_to_accounts),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable(onClick = onSyncBudgetClick)
                                        .padding(4.dp)
                                )
                            }
                        }
                    }

                    if (state.accounts.size >= 2) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onTransferClick,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.transfer_between_accounts),
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }

        itemsIndexed(state.accounts, key = { _, acc -> acc.id }) { index, account ->
            val accentColor = ACCOUNT_SEGMENT_COLORS[index % ACCOUNT_SEGMENT_COLORS.size]
            val shareFraction = if (positiveTotal > 0L && account.balance > 0) {
                (account.balance.toFloat() / positiveTotal.toFloat()).coerceIn(0f, 1f)
            } else 0f
            AccountCard(
                account = account,
                shareFraction = shareFraction,
                accentColor = accentColor,
                onEditClick = { onEditClick(account) },
                onDeleteClick = { onDeleteClick(account) }
            )
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun AccountCard(
    account: Account,
    shareFraction: Float,
    accentColor: Color,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val sharePercent = (shareFraction * 100f).toInt()
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEditClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = account.icon, fontSize = 24.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = account.name,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (account.isDefault) {
                                    stringResource(R.string.account_default_budget_label)
                                } else {
                                    stringResource(R.string.account_savings_label)
                                },
                                color = if (account.isDefault) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.income
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = "$sharePercent%",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = account.balance.toDouble().formatWholeAmount(),
                    color = if (account.balance < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { shareFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.edit),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clickable(onClick = onEditClick)
                        .padding(4.dp)
                )
                Text(
                    text = stringResource(R.string.delete),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable(onClick = onDeleteClick)
                        .padding(4.dp)
                )
            }
        }
    }
}

@Composable
private fun SubscriptionsTabContent(
    state: AccountsState,
    onAddClick: () -> Unit,
    onEditClick: (RegularPayment) -> Unit,
    onToggleActive: (RegularPayment) -> Unit,
    onChargeNow: (RegularPayment) -> Unit,
    onDeleteClick: (RegularPayment) -> Unit
) {
    if (state.subscriptions.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = "🔁", fontSize = 48.sp, modifier = Modifier.padding(bottom = 16.dp))
            Text(
                text = stringResource(R.string.empty_subscriptions),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAddClick,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.create_subscription),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        return
    }

    val accountsById = remember(state.accounts) { state.accounts.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(
                            R.string.monthly_subscriptions_total,
                            state.activeSubscriptionsTotal.toDouble().formatWholeAmount()
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.subscriptions_budget_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        }

        items(state.subscriptions, key = { it.id }) { payment ->
            val linkedAccount = payment.accountId?.let { accountsById[it] }
            SubscriptionCard(
                payment = payment,
                linkedAccount = linkedAccount,
                onEditClick = { onEditClick(payment) },
                onToggleActive = { onToggleActive(payment) },
                onChargeNow = { onChargeNow(payment) },
                onDeleteClick = { onDeleteClick(payment) }
            )
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun SubscriptionCard(
    payment: RegularPayment,
    linkedAccount: Account?,
    onEditClick: () -> Unit,
    onToggleActive: () -> Unit,
    onChargeNow: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val freqLabel = when (payment.frequency) {
        Frequency.MONTHLY -> "${stringResource(R.string.frequency_monthly)} · ${stringResource(R.string.billing_day_short, payment.billingDay)}"
        Frequency.WEEKLY -> stringResource(R.string.frequency_weekly)
        Frequency.DAILY -> stringResource(R.string.frequency_daily)
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEditClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = categoryNameToEmoji(payment.category),
                        fontSize = 26.sp,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                    Column {
                        Text(
                            text = payment.name,
                            color = if (payment.isActive) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$freqLabel · ${categoryNameToStringResource(payment.category)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (linkedAccount != null) {
                            Text(
                                text = "${linkedAccount.icon} ${linkedAccount.name}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = payment.amount.toDouble().formatWholeAmount(),
                        color = if (payment.isActive) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Switch(
                        checked = payment.isActive,
                        onCheckedChange = { onToggleActive() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.income
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = stringResource(R.string.charge_now),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onChargeNow)
                            .padding(4.dp)
                    )
                    Text(
                        text = stringResource(R.string.edit),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clickable(onClick = onEditClick)
                            .padding(4.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.delete),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable(onClick = onDeleteClick)
                        .padding(4.dp)
                )
            }
        }
    }
}

@Composable
private fun AccountEditorDialog(
    editingAccount: Account?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, balanceText: String, icon: String, isDefault: Boolean) -> Unit
) {
    var name by remember(editingAccount) { mutableStateOf(editingAccount?.name ?: "") }
    var balanceText by remember(editingAccount) {
        mutableStateOf(editingAccount?.balance?.toString() ?: "0")
    }
    var selectedIcon by remember(editingAccount) { mutableStateOf(editingAccount?.icon ?: "💳") }
    var isDefault by remember(editingAccount) { mutableStateOf(editingAccount?.isDefault ?: false) }

    val icons = listOf("💳", "💵", "🏦", "🪙", "📱", "💼")

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (editingAccount == null) {
                    stringResource(R.string.add_account)
                } else {
                    stringResource(R.string.edit_account)
                },
                color = MaterialTheme.colorScheme.onBackground
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    enabled = !isSaving,
                    label = { Text(stringResource(R.string.account_name), color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                        focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                        unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                TextField(
                    value = balanceText,
                    onValueChange = { input ->
                        val filtered = input.filterIndexed { idx, c -> c.isDigit() || (idx == 0 && c == '-') }
                        val maxLen = if (filtered.startsWith('-')) 10 else 9
                        balanceText = filtered.take(maxLen)
                    },
                    enabled = !isSaving,
                    label = { Text(stringResource(R.string.account_balance), color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                        focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                        unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.account_icon), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    icons.forEach { icon ->
                        Text(
                            text = icon,
                            fontSize = 22.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selectedIcon == icon) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent
                                )
                                .clickable(enabled = !isSaving) { selectedIcon = icon }
                                .padding(8.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.set_as_default_account),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isDefault,
                        enabled = !isSaving,
                        onCheckedChange = { isDefault = it }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.set_as_default_account_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = { onSave(name, balanceText, selectedIcon, isDefault) }
            ) {
                Text(
                    text = if (editingAccount == null) stringResource(R.string.create) else stringResource(R.string.save),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss
            ) {
                Text(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountTransferBottomSheet(
    accounts: List<Account>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (fromAccountId: Long, toAccountId: Long, amountText: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fromId by remember(accounts) { mutableStateOf(accounts.first().id) }
    var toId by remember(accounts) { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.first().id) }
    var amountText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.transfer_between_accounts),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Text(
                text = stringResource(R.string.from_account),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { it.id }) { account ->
                    AccountChip(
                        account = account,
                        selected = account.id == fromId,
                        onClick = {
                            if (!isSaving) {
                                val previousFrom = fromId
                                fromId = account.id
                                if (toId == account.id) {
                                    toId = if (previousFrom != account.id) {
                                        previousFrom
                                    } else {
                                        accounts.firstOrNull { it.id != account.id }?.id ?: toId
                                    }
                                }
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.to_account),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { it.id }) { account ->
                    AccountChip(
                        account = account,
                        selected = account.id == toId,
                        onClick = {
                            if (!isSaving) {
                                val previousTo = toId
                                toId = account.id
                                if (fromId == account.id) {
                                    fromId = if (previousTo != account.id) {
                                        previousTo
                                    } else {
                                        accounts.firstOrNull { it.id != account.id }?.id ?: fromId
                                    }
                                }
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextField(
                value = amountText,
                onValueChange = { amountText = it.filter { c -> c.isDigit() }.take(9) },
                enabled = !isSaving,
                label = { Text(stringResource(R.string.amount), color = MaterialTheme.colorScheme.onSurfaceVariant) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = { onConfirm(fromId, toId, amountText) },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.transfer),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionEditorBottomSheet(
    editingPayment: RegularPayment?,
    accounts: List<Account>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        amountText: String,
        category: String,
        frequency: Frequency,
        billingDayText: String,
        accountId: Long?,
        isActive: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectableCategories = remember {
        PREDEFINED_CATEGORIES.filter { it.name != INTERNAL_CATEGORY_GOAL }
    }

    var name by remember(editingPayment) { mutableStateOf(editingPayment?.name ?: "") }
    var amountText by remember(editingPayment) {
        mutableStateOf(editingPayment?.amount?.toString() ?: "")
    }
    var selectedCategory by remember(editingPayment) {
        mutableStateOf(editingPayment?.category ?: "Subscriptions")
    }
    var frequency by remember(editingPayment) {
        mutableStateOf(editingPayment?.frequency ?: Frequency.MONTHLY)
    }
    var billingDayText by remember(editingPayment) {
        mutableStateOf((editingPayment?.billingDay ?: 1).toString())
    }
    var selectedAccountId by remember(editingPayment, accounts) {
        val validExistingId = editingPayment?.accountId?.takeIf { id -> accounts.any { it.id == id } }
        mutableStateOf(
            validExistingId
                ?: accounts.firstOrNull { it.isDefault }?.id
                ?: accounts.firstOrNull()?.id
        )
    }
    var isActive by remember(editingPayment) {
        mutableStateOf(editingPayment?.isActive ?: true)
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = if (editingPayment == null) {
                    stringResource(R.string.add_subscription)
                } else {
                    stringResource(R.string.edit_subscription)
                },
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            TextField(
                value = name,
                onValueChange = { name = it },
                enabled = !isSaving,
                label = { Text(stringResource(R.string.subscription_name), color = MaterialTheme.colorScheme.onSurfaceVariant) },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            TextField(
                value = amountText,
                onValueChange = { amountText = it.filter { c -> c.isDigit() }.take(9) },
                enabled = !isSaving,
                label = { Text(stringResource(R.string.subscription_cost), color = MaterialTheme.colorScheme.onSurfaceVariant) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Frequency selector
            Text(
                text = stringResource(R.string.subscription_frequency),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    Frequency.MONTHLY to stringResource(R.string.frequency_monthly),
                    Frequency.WEEKLY to stringResource(R.string.frequency_weekly),
                    Frequency.DAILY to stringResource(R.string.frequency_daily)
                ).forEach { (freq, label) ->
                    val selected = frequency == freq
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !isSaving) { frequency = freq }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (frequency == Frequency.MONTHLY) {
                Spacer(modifier = Modifier.height(12.dp))
                TextField(
                    value = billingDayText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }.take(2)
                        billingDayText = digits
                    },
                    enabled = !isSaving,
                    label = { Text(stringResource(R.string.billing_day_label), color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                        focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                        unfocusedIndicatorColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Category selector
            Text(
                text = stringResource(R.string.categories),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(selectableCategories, key = { it.id }) { cat ->
                    val selected = cat.name == selectedCategory
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.clickable(enabled = !isSaving) { selectedCategory = cat.name }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = categoryNameToEmoji(cat.name), fontSize = 16.sp)
                            Text(
                                text = categoryNameToStringResource(cat.name),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Account selector
            if (accounts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.expense_from_account),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accounts, key = { it.id }) { account ->
                        AccountChip(
                            account = account,
                            selected = account.id == selectedAccountId,
                            onClick = { if (!isSaving) selectedAccountId = account.id }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isActive) stringResource(R.string.subscription_active) else stringResource(R.string.subscription_paused),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp
                )
                Switch(
                    checked = isActive,
                    enabled = !isSaving,
                    onCheckedChange = { isActive = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.income
                    )
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    onSave(
                        name,
                        amountText,
                        selectedCategory,
                        frequency,
                        billingDayText,
                        selectedAccountId,
                        isActive
                    )
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.save),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}
