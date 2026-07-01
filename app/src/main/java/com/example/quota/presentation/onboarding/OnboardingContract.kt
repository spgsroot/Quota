package com.example.quota.presentation.onboarding

import java.time.LocalDate
import java.time.ZoneId

data class OnboardingState(
    val amount: String = "",
    val endDate: Long = defaultEndDate(),
    val dailyLimitPreview: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val showDatePicker: Boolean = false
) {
    companion object {
        fun defaultEndDate(): Long {
            val today = LocalDate.now()
            return today.plusMonths(1)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }
    }
}

sealed class OnboardingEvent {
    data class AmountChanged(val amount: String) : OnboardingEvent()
    data class EndDateChanged(val date: Long) : OnboardingEvent()
    data object OpenDatePicker : OnboardingEvent()
    data object DismissDatePicker : OnboardingEvent()
    data object Submit : OnboardingEvent()
}

sealed class OnboardingEffect {
    data object NavigateToMain : OnboardingEffect()
    data class ShowToast(val message: String) : OnboardingEffect()
}
