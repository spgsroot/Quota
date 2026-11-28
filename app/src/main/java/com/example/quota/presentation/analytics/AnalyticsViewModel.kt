package com.example.quota.presentation.analytics

import androidx.lifecycle.viewModelScope
import com.example.quota.R
import com.example.quota.di.AppContainer
import com.example.quota.domain.model.Account
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.usecase.LlmExportReport
import com.example.quota.domain.usecase.LlmExportScope
import com.example.quota.presentation.common.BaseViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.util.Calendar

class AnalyticsViewModel(
    private val getActivePeriodUseCase: () -> Flow<Period?> = { AppContainer.getActivePeriodUseCase() },
    private val getTransactionsUseCase: (Long) -> Flow<List<Transaction>> = { AppContainer.getTransactionsUseCase(it) },
    private val getBudgetSnapshotUseCase: () -> Flow<BudgetSnapshot?> = { AppContainer.getBudgetSnapshotUseCase() },
    private val getDailySettlementsForPeriodUseCase: (Long) -> Flow<List<DailySettlement>> = { AppContainer.getDailySettlementsForPeriodUseCase(it) },
    private val getAiInsightsUseCase: suspend (List<Transaction>) -> String = { AppContainer.getAiInsightsUseCase(it) },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    initialState: AnalyticsState = AnalyticsState(),
    private val accountsFlow: () -> Flow<List<Account>> = {
        runCatching { AppContainer.accountRepository.getAllAccounts() }.getOrElse { flowOf(emptyList()) }
    },
    private val buildLlmExport: suspend (LlmExportScope, Boolean, String) -> LlmExportReport = { scope, includePrompt, language ->
        AppContainer.buildLlmExportUseCase(scope, includePrompt, language)
    },
    private val getLanguage: suspend () -> String = {
        runCatching { AppContainer.userPreferencesDataStore.getLanguage().first() }.getOrElse { "ru" }
    }
) : BaseViewModel<AnalyticsState, AnalyticsEvent, AnalyticsEffect>(initialState) {

    private var dataJob: Job? = null
    private var llmExportJob: Job? = null

    init {
        observeAccounts()
        handleEvent(AnalyticsEvent.LoadData)
    }

    override fun handleEvent(event: AnalyticsEvent) {
        when (event) {
            is AnalyticsEvent.LoadData -> loadData()
            is AnalyticsEvent.SelectTab -> {
                updateState { copy(selectedTab = event.tab) }
                if (event.tab == AnalyticsTab.AI_INSIGHTS) {
                    refreshLlmExport()
                }
            }
            is AnalyticsEvent.SelectPeriodFilter -> {
                updateState { copy(selectedPeriodFilter = event.filter) }
                loadData()
            }
            is AnalyticsEvent.ShowCustomPeriodStartDialog -> {
                updateState { copy(customPeriodDialogStep = CustomPeriodDialogStep.START) }
            }
            is AnalyticsEvent.SelectCustomPeriodStart -> {
                updateState {
                    copy(
                        customPeriodStart = event.millis,
                        customPeriodDialogStep = CustomPeriodDialogStep.END
                    )
                }
            }
            is AnalyticsEvent.SelectCustomPeriodEnd -> {
                val start = state.value.customPeriodStart ?: 0L
                if (event.millis >= start) {
                    updateState {
                        copy(
                            customPeriodEnd = event.millis,
                            customPeriodDialogStep = CustomPeriodDialogStep.NONE,
                            selectedPeriodFilter = PeriodFilter.CUSTOM
                        )
                    }
                    loadData()
                } else {
                    updateState { copy(customPeriodDialogStep = CustomPeriodDialogStep.NONE) }
                    sendEffect(AnalyticsEffect.ShowToast(AppContainer.context.getString(R.string.error_invalid_period)))
                }
            }
            is AnalyticsEvent.DismissCustomPeriodDialog -> {
                updateState { copy(customPeriodDialogStep = CustomPeriodDialogStep.NONE) }
            }
            is AnalyticsEvent.SelectLlmScope -> {
                updateState { copy(llmExportScope = event.scope) }
                refreshLlmExport()
            }
            is AnalyticsEvent.ToggleLlmIncludePrompt -> {
                updateState { copy(llmIncludePrompt = event.include) }
                refreshLlmExport()
            }
            is AnalyticsEvent.RefreshLlmExport -> {
                refreshLlmExport()
            }
        }
    }

    private fun observeAccounts() {
        viewModelScope.launch {
            try {
                accountsFlow().collect { accounts ->
                    updateState { copy(accounts = accounts) }
                    if (state.value.selectedTab == AnalyticsTab.AI_INSIGHTS) {
                        refreshLlmExport()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep empty accounts fallback in isolated tests
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun loadData() {
        dataJob?.cancel()
        dataJob = viewModelScope.launch {
            updateState { copy(isLoading = true, error = null) }
            try {
                getActivePeriodUseCase()
                    .flatMapLatest { period ->
                        if (period == null) {
                            flowOf(AnalyticsData(emptyList(), emptyList(), 0.0, 0, false))
                        } else {
                            combine(
                                getTransactionsUseCase(period.id),
                                getDailySettlementsForPeriodUseCase(period.id),
                                getBudgetSnapshotUseCase()
                            ) { transactions, settlements, snapshot ->
                                AnalyticsData(
                                    transactions = transactions,
                                    settlements = settlements,
                                    limit = snapshot?.dailyLimit?.toDouble() ?: 0.0,
                                    days = snapshot?.remainingDays ?: 0,
                                    hasPeriod = true
                                )
                            }
                        }
                    }
                    .collect { data ->
                        if (!data.hasPeriod) {
                            updateState { copy(isLoading = false, error = AppContainer.context.getString(R.string.error_no_active_period)) }
                        } else {
                            val filteredTransactions = filterTransactionsByPeriod(data.transactions)
                            val filteredSettlements = filterSettlementsByPeriod(data.settlements)
                            val expenseTransactions = filteredTransactions.filter { it.type == TransactionType.EXPENSE }
                            val incomeTransactions = filteredTransactions.filter { it.type == TransactionType.INCOME }
                            val goalTransferTransactions = filteredTransactions.filter { it.type == TransactionType.GOAL_TRANSFER }
                            updateState {
                                copy(
                                    transactions = expenseTransactions,
                                    incomeTransactions = incomeTransactions,
                                    goalTransferTransactions = goalTransferTransactions,
                                    settlements = filteredSettlements,
                                    periodDays = data.days,
                                    dailyLimit = data.limit,
                                    isLoading = false,
                                    error = null
                                )
                            }
                            if (state.value.selectedTab == AnalyticsTab.AI_INSIGHTS) {
                                refreshLlmExport()
                            }
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = AppContainer.context.getString(R.string.error_loading_data)
                updateState { copy(isLoading = false, error = message) }
                sendEffect(AnalyticsEffect.ShowToast(message))
            }
        }
    }

    private fun filterTransactionsByPeriod(transactions: List<Transaction>): List<Transaction> {
        val currentTime = nowMillis()
        return when (state.value.selectedPeriodFilter) {
            PeriodFilter.CURRENT_PERIOD -> transactions
            PeriodFilter.DAY -> {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val startOfDay = cal.timeInMillis
                val endOfDay = startOfDay + 24 * 60 * 60 * 1000 - 1
                transactions.filter { it.timestamp in startOfDay..endOfDay }
            }
            PeriodFilter.LAST_7_DAYS -> transactions.filter { currentTime - it.timestamp <= 7 * 24 * 60 * 60 * 1000 }
            PeriodFilter.LAST_MONTH -> transactions.filter { currentTime - it.timestamp <= 30L * 24 * 60 * 60 * 1000 }
            PeriodFilter.CUSTOM -> {
                val start = state.value.customPeriodStart ?: currentTime
                val end = state.value.customPeriodEnd ?: currentTime
                val startDay = Calendar.getInstance().apply {
                    timeInMillis = start
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val endDay = Calendar.getInstance().apply {
                    timeInMillis = end
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                transactions.filter { it.timestamp in startDay.timeInMillis..endDay.timeInMillis }
            }
        }
    }

    private fun filterSettlementsByPeriod(settlements: List<DailySettlement>): List<DailySettlement> {
        val currentTime = nowMillis()
        val msPerDay = 24 * 60 * 60 * 1000L
        return when (state.value.selectedPeriodFilter) {
            PeriodFilter.CURRENT_PERIOD -> settlements
            PeriodFilter.DAY -> {
                val todayEpochDay = currentTime / msPerDay
                settlements.filter { it.dateEpochDay == todayEpochDay }
            }
            PeriodFilter.LAST_7_DAYS -> {
                val todayEpochDay = currentTime / msPerDay
                settlements.filter { it.dateEpochDay in (todayEpochDay - 6)..todayEpochDay }
            }
            PeriodFilter.LAST_MONTH -> {
                val todayEpochDay = currentTime / msPerDay
                settlements.filter { it.dateEpochDay >= todayEpochDay - 29 }
            }
            PeriodFilter.CUSTOM -> {
                val start = state.value.customPeriodStart ?: currentTime
                val end = state.value.customPeriodEnd ?: currentTime
                val startDay = start / msPerDay
                val endDay = end / msPerDay
                settlements.filter { it.dateEpochDay in startDay..endDay }
            }
        }
    }

    private fun refreshLlmExport() {
        llmExportJob?.cancel()
        llmExportJob = viewModelScope.launch {
            updateState { copy(isLlmExportLoading = true) }
            try {
                val language = getLanguage()
                val currentState = state.value
                val report = buildLlmExport(
                    currentState.llmExportScope,
                    currentState.llmIncludePrompt,
                    language
                )
                updateState {
                    copy(
                        llmExportReport = report,
                        isLlmExportLoading = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                updateState { copy(isLlmExportLoading = false) }
            }
        }
    }

    private data class AnalyticsData(
        val transactions: List<Transaction>,
        val settlements: List<DailySettlement>,
        val limit: Double,
        val days: Int,
        val hasPeriod: Boolean
    )
}
