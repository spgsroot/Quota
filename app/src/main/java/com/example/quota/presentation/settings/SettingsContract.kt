package com.example.quota.presentation.settings

import com.example.quota.domain.model.RolloverMode

data class SettingsState(
    val totalAmount: String = "",
    val startDate: Long = System.currentTimeMillis(),
    val endDate: Long = System.currentTimeMillis(),
    val calculatedDailyLimit: String = "",
    val rolloverMode: RolloverMode = RolloverMode.BURN,
    val language: String = "ru",
    val theme: String = "system",
    val isLoading: Boolean = false,
    val error: String? = null,
    val showDatePicker: Boolean = false,
    val showRolloverPicker: Boolean = false
)

sealed class SettingsEvent {
    data class AmountChanged(val amount: String) : SettingsEvent()
    data class StartDateChanged(val date: Long) : SettingsEvent()
    data class EndDateChanged(val date: Long) : SettingsEvent()
    data object SaveClicked : SettingsEvent()
    data object CancelClicked : SettingsEvent()
    data object OpenDatePicker : SettingsEvent()
    data object DismissDatePicker : SettingsEvent()
    data object OpenRolloverPicker : SettingsEvent()
    data class SelectRolloverMode(val mode: RolloverMode) : SettingsEvent()
    data object DismissRolloverPicker : SettingsEvent()
    data class ChangeLanguage(val lang: String) : SettingsEvent()
    data class ChangeTheme(val theme: String) : SettingsEvent()
}

sealed class SettingsEffect {
    data object NavigateBack : SettingsEffect()
    data object RestartApp : SettingsEffect()
    data class ShowToast(val message: String) : SettingsEffect()
}