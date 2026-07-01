package com.example.quota.presentation.settings

import androidx.lifecycle.viewModelScope
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.example.quota.R
import com.example.quota.data.local.datastore.UserPreferences
import com.example.quota.di.AppContainer
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RolloverMode
import com.example.quota.domain.util.BudgetCalculator
import com.example.quota.domain.util.toMoney
import com.example.quota.presentation.common.BaseViewModel
import com.example.quota.presentation.common.SettingsAmountInputFormatter
import com.example.quota.presentation.common.formatMoney
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

class SettingsViewModel(
    private val activePeriodFlow: Flow<Period?> = AppContainer.getActivePeriodUseCase(),
    private val budgetSnapshotFlow: Flow<BudgetSnapshot?> = AppContainer.getBudgetSnapshotUseCase(),
    private val updateActivePeriodSettings: suspend (editedBalance: Money, endDate: Long, rolloverMode: RolloverMode) -> Boolean = { editedBalance, endDate, rolloverMode ->
        AppContainer.updateActivePeriodSettingsUseCase(editedBalance, endDate, rolloverMode)
    },
    private val createPeriod: suspend (totalAmount: Money, startDate: Long, endDate: Long, rolloverMode: RolloverMode) -> Unit = { totalAmount, startDate, endDate, rolloverMode ->
        AppContainer.createPeriodUseCase(totalAmount, startDate, endDate, rolloverMode)
    },
    private val userPreferencesDataStore: UserPreferences = AppContainer.userPreferencesDataStore,
    private val getString: (Int) -> String = { AppContainer.context.getString(it) },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    initialState: SettingsState = SettingsState()
) : BaseViewModel<SettingsState, SettingsEvent, SettingsEffect>(initialState) {

    init {
        viewModelScope.launch {
            val language = userPreferencesDataStore.getLanguage().first()
            val theme = userPreferencesDataStore.getTheme().first()
            val rolloverModeString = userPreferencesDataStore.getRolloverMode().first()
            val rolloverMode = try {
                RolloverMode.valueOf(rolloverModeString.uppercase())
            } catch (e: IllegalArgumentException) {
                RolloverMode.BURN
            }

            val activePeriod = activePeriodFlow.first()
            val snapshot = budgetSnapshotFlow.first()

            if (activePeriod != null && snapshot != null) {
                updateState {
                    copy(
                        totalAmount = SettingsAmountInputFormatter.formatAmountForInput(snapshot.remainingAmount.toDouble()),
                        startDate = activePeriod.startDate,
                        endDate = activePeriod.endDate,
                        rolloverMode = activePeriod.rolloverMode,
                        language = language,
                        theme = theme
                    )
                }
            } else {
                updateState {
                    copy(
                        language = language,
                        theme = theme,
                        rolloverMode = rolloverMode,
                        startDate = nowMillis()
                    )
                }
            }
            recalculateDailyLimit()
        }
    }

    override fun handleEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.AmountChanged -> {
                updateState { copy(totalAmount = event.amount) }
                recalculateDailyLimit()
            }
            is SettingsEvent.StartDateChanged -> {
                updateState { copy(startDate = event.date) }
                recalculateDailyLimit()
            }
            is SettingsEvent.EndDateChanged -> {
                updateState { copy(endDate = event.date) }
                recalculateDailyLimit()
            }
            is SettingsEvent.SaveClicked -> saveSettings()
            is SettingsEvent.CancelClicked -> sendEffect(SettingsEffect.NavigateBack)
            is SettingsEvent.OpenDatePicker -> updateState { copy(showDatePicker = true) }
            is SettingsEvent.DismissDatePicker -> updateState { copy(showDatePicker = false) }
            is SettingsEvent.OpenRolloverPicker -> updateState { copy(showRolloverPicker = true) }
            is SettingsEvent.SelectRolloverMode -> {
                updateState {
                    copy(rolloverMode = event.mode, showRolloverPicker = false)
                }
                viewModelScope.launch {
                    userPreferencesDataStore.setRolloverMode(event.mode.name)
                }
            }
            is SettingsEvent.DismissRolloverPicker -> updateState { copy(showRolloverPicker = false) }
            is SettingsEvent.ChangeLanguage -> {
                updateState { copy(language = event.lang) }
                viewModelScope.launch {
                    userPreferencesDataStore.setLanguage(event.lang)
                    Locale.setDefault(Locale(event.lang))
                    AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.create(Locale(event.lang))
                    )
                    sendEffect(SettingsEffect.RestartApp)
                }
            }
            is SettingsEvent.ChangeTheme -> {
                updateState { copy(theme = event.theme) }
                viewModelScope.launch {
                    userPreferencesDataStore.setTheme(event.theme)
                    sendEffect(SettingsEffect.RestartApp)
                }
            }
        }
    }

    private fun recalculateDailyLimit() {
        val total = SettingsAmountInputFormatter.parseAmountInput(state.value.totalAmount)
        val end = state.value.endDate
        if (total == null || total <= 0) {
            updateState { copy(calculatedDailyLimit = "") }
            return
        }
        val endDate = BudgetCalculator.millisToLocalDate(end)
        val today = BudgetCalculator.millisToLocalDate(nowMillis())
        if (endDate.isBefore(today)) {
            updateState { copy(calculatedDailyLimit = "") }
            return
        }
        val days = BudgetCalculator.calculateRemainingDays(end, today)
        if (days <= 0) {
            updateState { copy(calculatedDailyLimit = "") }
            return
        }
        val daily = total / days
        updateState { copy(calculatedDailyLimit = daily.formatMoney()) }
    }

    private fun saveSettings() {
        viewModelScope.launch {
            updateState { copy(isLoading = true, error = null) }
            try {
                val totalAmount = SettingsAmountInputFormatter.parseAmountInput(state.value.totalAmount)
                if (totalAmount == null || totalAmount <= 0) {
                    val message = getString(R.string.correct_amount)
                    updateState { copy(isLoading = false, error = message) }
                    sendEffect(SettingsEffect.ShowToast(message))
                    return@launch
                }

                val activePeriodUpdated = updateActivePeriodSettings(
                    totalAmount.toMoney(),
                    state.value.endDate,
                    state.value.rolloverMode
                )

                if (!activePeriodUpdated) {
                    createPeriod(
                        totalAmount.toMoney(),
                        state.value.startDate,
                        state.value.endDate,
                        state.value.rolloverMode
                    )
                }

                userPreferencesDataStore.setLanguage(state.value.language)
                userPreferencesDataStore.setRolloverMode(state.value.rolloverMode.name)

                updateState { copy(isLoading = false) }
                sendEffect(SettingsEffect.NavigateBack)
            } catch (e: IllegalArgumentException) {
                val msg = when {
                    e.message?.contains("Amount must be finite and positive") == true ->
                        getString(R.string.correct_amount)
                    e.message?.contains("End date must be on or after") == true ->
                        getString(R.string.error_saving)
                    else -> getString(R.string.error_saving)
                }
                updateState { copy(isLoading = false, error = msg) }
                sendEffect(SettingsEffect.ShowToast(msg))
            } catch (e: IllegalStateException) {
                updateState { copy(isLoading = false, error = getString(R.string.error_period_expired)) }
                sendEffect(SettingsEffect.ShowToast(getString(R.string.error_period_expired)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateState { copy(isLoading = false, error = getString(R.string.error_saving)) }
                sendEffect(SettingsEffect.ShowToast(getString(R.string.error_saving)))
            }
        }
    }
}
