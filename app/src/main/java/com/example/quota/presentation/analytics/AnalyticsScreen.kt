@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.quota.presentation.analytics

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quota.R
import com.example.quota.core.components.categoryIcon
import com.example.quota.core.components.categoryNameToStringResource
import com.example.quota.core.theme.income
import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Category
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.DaySettlementMode
import com.example.quota.domain.model.INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
import com.example.quota.domain.model.PREDEFINED_CATEGORIES
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.categoryTotals
import com.example.quota.domain.usecase.LlmExportReport
import com.example.quota.domain.usecase.LlmExportScope
import com.example.quota.presentation.common.formatMoney
import kotlinx.coroutines.launch
import kotlin.math.abs
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val copiedToastMessage = stringResource(R.string.llm_copied_toast)

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AnalyticsEffect.ShowToast -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    LaunchedEffect(state.selectedTab) {
        if (state.selectedTab == AnalyticsTab.AI_INSIGHTS) {
            viewModel.handleEvent(AnalyticsEvent.RefreshLlmExport)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.analytics),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Period Filter Tabs (shown for Categories and Dynamics tabs)
            if (state.selectedTab != AnalyticsTab.AI_INSIGHTS) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val standardFilters = listOf(
                        PeriodFilter.CURRENT_PERIOD,
                        PeriodFilter.DAY,
                        PeriodFilter.LAST_7_DAYS,
                        PeriodFilter.LAST_MONTH
                    )
                    standardFilters.forEach { filter ->
                        val isSelected = state.selectedPeriodFilter == filter
                        val text = when (filter) {
                            PeriodFilter.DAY -> stringResource(R.string.day)
                            PeriodFilter.LAST_7_DAYS -> stringResource(R.string.week)
                            PeriodFilter.LAST_MONTH -> stringResource(R.string.month)
                            PeriodFilter.CURRENT_PERIOD -> stringResource(R.string.current_period)
                            else -> ""
                        }
                        Text(
                            text = text,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .padding(8.dp)
                                .clickable { viewModel.handleEvent(AnalyticsEvent.SelectPeriodFilter(filter)) }
                        )
                    }

                    val isCustomActive = state.selectedPeriodFilter == PeriodFilter.CUSTOM
                    val rangeText = remember(state.customPeriodStart, state.customPeriodEnd) {
                        val sdf = SimpleDateFormat("dd.MM", Locale.getDefault())
                        val startStr = state.customPeriodStart?.let { sdf.format(Date(it)) } ?: ""
                        val endStr = state.customPeriodEnd?.let { sdf.format(Date(it)) } ?: ""
                        if (startStr.isNotEmpty() && endStr.isNotEmpty()) "$startStr–$endStr" else ""
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .padding(8.dp)
                            .clickable { viewModel.handleEvent(AnalyticsEvent.ShowCustomPeriodStartDialog) }
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = stringResource(R.string.select_period),
                            tint = if (isCustomActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        if (isCustomActive && rangeText.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = rangeText,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Analytics Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AnalyticsTab.entries.forEach { tab ->
                    val isSelected = state.selectedTab == tab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .padding(8.dp)
                            .clickable { viewModel.handleEvent(AnalyticsEvent.SelectTab(tab)) }
                    ) {
                        Text(
                            text = when (tab) {
                                AnalyticsTab.CATEGORIES -> stringResource(R.string.categories)
                                AnalyticsTab.DYNAMICS -> stringResource(R.string.dynamics)
                                AnalyticsTab.AI_INSIGHTS -> stringResource(R.string.llm_tab_title)
                            },
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 16.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(2.dp)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val hasDataForTab = when (state.selectedTab) {
                AnalyticsTab.CATEGORIES -> state.transactions.isNotEmpty() || state.incomeTransactions.isNotEmpty() || state.goalTransferTransactions.isNotEmpty() || state.settlements.isNotEmpty()
                AnalyticsTab.DYNAMICS -> state.transactions.isNotEmpty() || state.incomeTransactions.isNotEmpty() || state.goalTransferTransactions.isNotEmpty() || state.settlements.isNotEmpty()
                AnalyticsTab.AI_INSIGHTS -> true
            }

            when {
                state.isLoading && state.selectedTab != AnalyticsTab.AI_INSIGHTS -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                !hasDataForTab -> {
                    EmptyState()
                }
                else -> {
                    when (state.selectedTab) {
                        AnalyticsTab.CATEGORIES -> CategoriesTab(
                            transactions = state.transactions,
                            incomeTransactions = state.incomeTransactions,
                            goalTransferTransactions = state.goalTransferTransactions,
                            settlements = state.settlements,
                            accounts = state.accounts
                        )
                        AnalyticsTab.DYNAMICS -> DynamicsTab(
                            transactions = state.transactions,
                            incomeTransactions = state.incomeTransactions,
                            goalTransferTransactions = state.goalTransferTransactions,
                            settlements = state.settlements,
                            accounts = state.accounts
                        )
                        AnalyticsTab.AI_INSIGHTS -> LlmExportTab(
                            report = state.llmExportReport,
                            scope = state.llmExportScope,
                            includePrompt = state.llmIncludePrompt,
                            isLoading = state.isLlmExportLoading,
                            onSelectScope = { viewModel.handleEvent(AnalyticsEvent.SelectLlmScope(it)) },
                            onToggleIncludePrompt = { viewModel.handleEvent(AnalyticsEvent.ToggleLlmIncludePrompt(it)) },
                            onCopy = { text ->
                                clipboardManager.setText(AnnotatedString(text))
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(copiedToastMessage)
                                }
                            },
                            onShare = { text ->
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    putExtra(Intent.EXTRA_TEXT, text)
                                    type = "text/plain"
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, null))
                                }
                            }
                        )
                    }
                }
            }

            if (state.customPeriodDialogStep == CustomPeriodDialogStep.START) {
                CustomDatePickerDialog(
                    onConfirm = { millis ->
                        viewModel.handleEvent(AnalyticsEvent.SelectCustomPeriodStart(millis))
                    },
                    onDismiss = { viewModel.handleEvent(AnalyticsEvent.DismissCustomPeriodDialog) }
                )
            }
            if (state.customPeriodDialogStep == CustomPeriodDialogStep.END) {
                CustomDatePickerDialog(
                    onConfirm = { millis ->
                        viewModel.handleEvent(AnalyticsEvent.SelectCustomPeriodEnd(millis))
                    },
                    onDismiss = { viewModel.handleEvent(AnalyticsEvent.DismissCustomPeriodDialog) }
                )
            }
        }
    }
}

@Composable
private fun CategoriesTab(
    transactions: List<Transaction>,
    incomeTransactions: List<Transaction>,
    goalTransferTransactions: List<Transaction>,
    settlements: List<DailySettlement>,
    accounts: List<Account>
) {
    val userTransactions = transactions.filter { it.category != INTERNAL_CATEGORY_BALANCE_ADJUSTMENT }
    val total = userTransactions.sumOf { it.amount.toLong() }.toDouble()
    val goalTransferTotal = goalTransferTransactions.sumOf { it.amount.toLong() }.toDouble()
    val categorySums = remember(userTransactions) {
        val totals = userTransactions.categoryTotals()
        PREDEFINED_CATEGORIES.map { category ->
            category to (totals[category.name] ?: 0L).toDouble()
        }.sortedByDescending { it.second }
    }
    val accountsById = remember(accounts) { accounts.associateBy { it.id } }
    val accountSums = remember(userTransactions, accounts) {
        accounts.map { account ->
            val sum = userTransactions
                .filter { it.accountId == account.id }
                .sumOf { it.amount.toLong() }
                .toDouble()
            account to sum
        }.sortedByDescending { it.second }
    }
    val unassignedSum = remember(userTransactions, accountsById) {
        userTransactions
            .filter { it.accountId == null || it.accountId !in accountsById }
            .sumOf { it.amount.toLong() }
            .toDouble()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.total_spent, total.formatMoney()),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        if (goalTransferTotal > 0) {
            item {
                Text(
                    text = stringResource(
                        R.string.goal_allocations_total,
                        goalTransferTotal.formatMoney()
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }

        items(categorySums) { (category, sum) ->
            CategoryRow(category = category, sum = sum, total = total)
        }

        if ((accountSums.isNotEmpty() || unassignedSum > 0) && total > 0) {
            item {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.spending_by_accounts),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            items(accountSums, key = { "acc_${it.first.id}" }) { (account, sum) ->
                AccountSpendingRow(
                    icon = account.icon,
                    name = account.name,
                    sum = sum,
                    total = total
                )
            }
            if (unassignedSum > 0) {
                item(key = "acc_unassigned") {
                    AccountSpendingRow(
                        icon = "📁",
                        name = stringResource(R.string.no_account),
                        sum = unassignedSum,
                        total = total
                    )
                }
            }
        }

        if (transactions.isNotEmpty() || incomeTransactions.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                ProfitLossBlock(
                    expenseTransactions = transactions,
                    incomeTransactions = incomeTransactions
                )
            }
        }

        if (settlements.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.settlements_header),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            items(settlements.sortedByDescending { it.dateEpochDay }) { settlement ->
                SettlementRow(settlement)
            }
        }
    }
}

@Composable
private fun AccountSpendingRow(icon: String, name: String, sum: Double, total: Double) {
    val percentage = if (total > 0) (sum / total).toFloat().coerceIn(0f, 1f) else 0f

    Column(modifier = Modifier.fillMaxWidth()) {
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
                    text = icon,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = name,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.category_sum_format, sum.formatMoney(), (percentage * 100).toInt()),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(percentage)
                    .height(6.dp)
                    .background(MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.small)
            )
        }
    }
}

@Composable
private fun CategoryRow(category: Category, sum: Double, total: Double) {
    val percentage = if (total > 0) (sum / total).toFloat() else 0f

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = categoryIcon(category.name),
                    contentDescription = null,
                    tint = if (sum > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp).size(20.dp)
                )
                Text(
                    text = categoryNameToStringResource(category.name),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 16.sp
                )
            }
            Text(
                text = stringResource(R.string.category_sum_format, sum.formatMoney(), (percentage * 100).toInt()),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(percentage)
                    .height(6.dp)
                    .background(MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.small)
            )
        }
    }
}

@Composable
private fun DynamicsTab(
    transactions: List<Transaction>,
    incomeTransactions: List<Transaction>,
    goalTransferTransactions: List<Transaction>,
    settlements: List<DailySettlement>,
    accounts: List<Account>
) {
    val accountsById = remember(accounts) { accounts.associateBy { it.id } }
    val goalTransferTotal = goalTransferTransactions.sumOf { it.amount.toLong() }.toDouble()
    val chartTransactions = transactions.filter { it.category != INTERNAL_CATEGORY_BALANCE_ADJUSTMENT }
    val dailySums = remember(chartTransactions) {
        chartTransactions.groupBy { it.timestamp.toDayKey() }
            .map { (day, txs) ->
                day to txs.sumOf { it.amount.toLong() }.toDouble()
            }
            .sortedBy { it.first }
    }

    val maxAmount = dailySums.maxOfOrNull { it.second } ?: 1.0

    Column(modifier = Modifier.fillMaxSize()) {
        if (goalTransferTotal > 0) {
            Text(
                text = stringResource(
                    R.string.goal_allocations_total,
                    goalTransferTotal.formatMoney()
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            dailySums.takeLast(7).forEach { (day, amount) ->
                val barHeightFraction = if (maxAmount > 0) (amount / maxAmount).toFloat() else 0f
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height((barHeightFraction * 100).dp)
                            .background(MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.small)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = day.formatDayShort(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(dailySums) { (day, amount) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = day.formatDayFull(),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 14.sp
                    )
                    Text(
                        text = stringResource(R.string.amount_format, amount.formatMoney()),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.transactions),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            items((transactions + incomeTransactions + goalTransferTransactions).sortedByDescending { it.timestamp }) { transaction ->
                TransactionRow(
                    transaction = transaction,
                    account = transaction.accountId?.let { accountsById[it] }
                )
            }

            if (settlements.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.settlements_header),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                items(settlements.sortedByDescending { it.dateEpochDay }) { settlement ->
                    SettlementRow(settlement)
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(
    transaction: Transaction,
    account: Account? = null
) {
    val shares = transaction.categoryShares()
    val dateFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val timeText = dateFormat.format(Date(transaction.timestamp))
    val metaText = if (account != null) "${account.icon} ${account.name} · $timeText" else timeText

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(end = 8.dp)) {
                shares.forEach { (name, share) ->
                    val label = categoryNameToStringResource(name)
                    Text(
                        text = if (shares.size == 1) label else "$label · ${share.toDouble().formatMoney()}",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 14.sp
                    )
                }
                if (!transaction.note.isNullOrBlank()) {
                    Text(
                        text = transaction.note,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(R.string.amount_format, transaction.amount.toDouble().formatMoney()),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = metaText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun SettlementRow(settlement: DailySettlement) {
    val label = when (settlement.mode) {
        DaySettlementMode.DISTRIBUTE_REMAINING_DAYS -> stringResource(R.string.settlement_distributed_label)
        DaySettlementMode.CARRY_TO_NEXT_DAY -> stringResource(R.string.settlement_carried_label)
    }
    val dateText = remember(settlement.dateEpochDay) {
        val sdf = SimpleDateFormat("dd.MM", Locale.getDefault())
        sdf.format(Date(settlement.dateEpochDay * 24 * 60 * 60 * 1000L))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 14.sp
            )
            Text(
                text = dateText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
        Text(
            text = stringResource(R.string.amount_format, settlement.amount.toDouble().formatMoney()),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun LlmExportTab(
    report: LlmExportReport?,
    scope: LlmExportScope,
    includePrompt: Boolean,
    isLoading: Boolean,
    onSelectScope: (LlmExportScope) -> Unit,
    onToggleIncludePrompt: (Boolean) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.llm_export_title),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.llm_export_description),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )

        // Scope toggle pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                LlmExportScope.ALL_HISTORY to stringResource(R.string.llm_scope_all),
                LlmExportScope.CURRENT_PERIOD to stringResource(R.string.llm_scope_current)
            ).forEach { (option, label) ->
                val selected = scope == option
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface
                        )
                        .clickable { onSelectScope(option) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        // Include prompt switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.llm_include_prompt),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = includePrompt,
                onCheckedChange = onToggleIncludePrompt
            )
        }

        if (report != null) {
            Text(
                text = stringResource(
                    R.string.llm_stats_format,
                    report.accountCount,
                    report.transactionCount,
                    report.subscriptionCount
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }

        // Action buttons: Copy & Share
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { report?.text?.let(onCopy) },
                enabled = report != null && !isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.weight(1.4f)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.llm_copy_button),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedButton(
                onClick = { report?.text?.let(onShare) },
                enabled = report != null && !isLoading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.llm_share_button),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Text(
            text = stringResource(R.string.llm_preview_label),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )

        // Scrollable preview card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            if (isLoading && report == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                SelectionContainer {
                    Text(
                        text = report?.text ?: "",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "📊",
                fontSize = 48.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            Text(
                text = stringResource(R.string.no_analytics_data),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
private fun CustomDatePickerDialog(
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { onConfirm(it) } ?: onDismiss()
                }
            ) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

private data class DonutSegment(val value: Double, val color: androidx.compose.ui.graphics.Color)

@Composable
private fun DonutChart(
    segments: List<DonutSegment>,
    modifier: Modifier = Modifier
) {
    val total = segments.sumOf { it.value }
    if (total <= 0) return

    Canvas(modifier = modifier) {
        val canvasSize = size.minDimension
        val strokeWidth = canvasSize * 0.25f
        val diameter = canvasSize - strokeWidth
        val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
        var startAngle = -90f

        segments.forEach { segment ->
            val sweep = (segment.value / total * 360).toFloat()
            drawArc(
                color = segment.color,
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            startAngle += sweep
        }
    }
}

@Composable
private fun ProfitLossBlock(
    expenseTransactions: List<Transaction>,
    incomeTransactions: List<Transaction>
) {
    val expenseTotal = expenseTransactions
        .filter { classifyForAnalytics(it) == AnalyticsTransactionKind.EXPENSE }
        .sumOf { it.amount.toLong() }.toDouble()
    val todayTopUpTotal = incomeTransactions
        .filter { classifyForAnalytics(it) == AnalyticsTransactionKind.TODAY_TOP_UP }
        .sumOf { it.amount.toLong() }.toDouble()
    val distributedTopUpTotal = incomeTransactions
        .filter { classifyForAnalytics(it) == AnalyticsTransactionKind.DISTRIBUTED_TOP_UP }
        .sumOf { it.amount.toLong() }.toDouble()
    val balanceCorrectionIncome = incomeTransactions
        .filter { classifyForAnalytics(it) == AnalyticsTransactionKind.BALANCE_CORRECTION }
        .sumOf { it.amount.toLong() }.toDouble()
    val balanceCorrectionExpense = expenseTransactions
        .filter { classifyForAnalytics(it) == AnalyticsTransactionKind.BALANCE_CORRECTION }
        .sumOf { it.amount.toLong() }.toDouble()
    val balanceCorrectionNet = balanceCorrectionIncome - balanceCorrectionExpense

    val totalForChart = expenseTotal + todayTopUpTotal + distributedTopUpTotal + maxOf(balanceCorrectionNet, 0.0)

    val segments = buildList {
        if (expenseTotal > 0) add(DonutSegment(expenseTotal, MaterialTheme.colorScheme.error))
        if (todayTopUpTotal > 0) add(DonutSegment(todayTopUpTotal, MaterialTheme.colorScheme.income))
        if (distributedTopUpTotal > 0) add(DonutSegment(distributedTopUpTotal, MaterialTheme.colorScheme.primary))
        if (balanceCorrectionNet > 0) add(DonutSegment(balanceCorrectionNet, MaterialTheme.colorScheme.onSurfaceVariant))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (totalForChart > 0) {
            DonutChart(
                segments = segments,
                modifier = Modifier.size(200.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        ProfitLossRow(
            label = stringResource(R.string.expense),
            amount = expenseTotal,
            total = totalForChart,
            color = MaterialTheme.colorScheme.error
        )

        Spacer(modifier = Modifier.height(12.dp))

        ProfitLossRow(
            label = stringResource(R.string.top_up_today),
            amount = todayTopUpTotal,
            total = totalForChart,
            color = MaterialTheme.colorScheme.income
        )

        Spacer(modifier = Modifier.height(12.dp))

        ProfitLossRow(
            label = stringResource(R.string.top_up_distributed),
            amount = distributedTopUpTotal,
            total = totalForChart,
            color = MaterialTheme.colorScheme.primary
        )

        if (balanceCorrectionNet != 0.0) {
            Spacer(modifier = Modifier.height(12.dp))
            ProfitLossRow(
                label = stringResource(R.string.balance_adjustment),
                amount = abs(balanceCorrectionNet),
                total = totalForChart,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProfitLossRow(
    label: String,
    amount: Double,
    total: Double,
    color: androidx.compose.ui.graphics.Color
) {
    val percent = if (total > 0) (amount / total * 100).toInt() else 0
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(color, shape = CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 16.sp
            )
        }
        Text(
            text = "${amount.formatMoney()} ($percent%)",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun Long.toDayKey(): String {
    val cal = Calendar.getInstance().apply { timeInMillis = this@toDayKey }
    return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH)}-${cal.get(Calendar.DAY_OF_MONTH)}"
}

private fun String.formatDayShort(): String {
    val parts = split("-")
    return "${parts[2]}.${parts[1]}"
}

private fun String.formatDayFull(): String {
    val parts = split("-").map { it.toInt() }
    val cal = Calendar.getInstance().apply { set(parts[0], parts[1], parts[2]) }
    val sdf = SimpleDateFormat("EEE, dd MMM", Locale.getDefault())
    return sdf.format(cal.time)
}
