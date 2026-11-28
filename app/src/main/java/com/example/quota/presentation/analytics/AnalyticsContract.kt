package com.example.quota.presentation.analytics

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.usecase.LlmExportReport
import com.example.quota.domain.usecase.LlmExportScope

data class AnalyticsState(
    val transactions: List<Transaction> = emptyList(),
    val incomeTransactions: List<Transaction> = emptyList(),
    val goalTransferTransactions: List<Transaction> = emptyList(),
    val settlements: List<DailySettlement> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val periodDays: Int = 0,
    val dailyLimit: Double = 0.0,
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectedTab: AnalyticsTab = AnalyticsTab.CATEGORIES,
    val selectedPeriodFilter: PeriodFilter = PeriodFilter.CURRENT_PERIOD,
    val aiInsight: String? = null,
    val llmExportReport: LlmExportReport? = null,
    val llmExportScope: LlmExportScope = LlmExportScope.ALL_HISTORY,
    val llmIncludePrompt: Boolean = true,
    val isLlmExportLoading: Boolean = false,
    val customPeriodStart: Long? = null,
    val customPeriodEnd: Long? = null,
    val customPeriodDialogStep: CustomPeriodDialogStep = CustomPeriodDialogStep.NONE
)

enum class AnalyticsTab {
    CATEGORIES,
    DYNAMICS,
    AI_INSIGHTS
}

enum class PeriodFilter {
    CURRENT_PERIOD,
    DAY,
    LAST_7_DAYS,
    LAST_MONTH,
    CUSTOM
}

enum class CustomPeriodDialogStep {
    NONE,
    START,
    END
}

sealed class AnalyticsEvent {
    object LoadData : AnalyticsEvent()
    data class SelectTab(val tab: AnalyticsTab) : AnalyticsEvent()
    data class SelectPeriodFilter(val filter: PeriodFilter) : AnalyticsEvent()
    object ShowCustomPeriodStartDialog : AnalyticsEvent()
    data class SelectCustomPeriodStart(val millis: Long) : AnalyticsEvent()
    data class SelectCustomPeriodEnd(val millis: Long) : AnalyticsEvent()
    object DismissCustomPeriodDialog : AnalyticsEvent()
    data class SelectLlmScope(val scope: LlmExportScope) : AnalyticsEvent()
    data class ToggleLlmIncludePrompt(val include: Boolean) : AnalyticsEvent()
    object RefreshLlmExport : AnalyticsEvent()
}

sealed class AnalyticsEffect {
    data class ShowToast(val message: String) : AnalyticsEffect()
}
