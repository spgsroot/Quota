package com.example.quota.presentation.onboarding

import androidx.lifecycle.viewModelScope
import com.example.quota.R
import com.example.quota.di.AppContainer
import com.example.quota.domain.usecase.CreatePeriodUseCase
import com.example.quota.domain.usecase.GetActivePeriodUseCase
import com.example.quota.domain.util.BudgetCalculator
import com.example.quota.presentation.common.BaseViewModel
import com.example.quota.presentation.common.SettingsAmountInputFormatter
import com.example.quota.presentation.common.formatMoney
import com.example.quota.domain.util.toMoney
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val createPeriodUseCase: CreatePeriodUseCase = AppContainer.createPeriodUseCase,
    private val getActivePeriodUseCase: GetActivePeriodUseCase = AppContainer.getActivePeriodUseCase,
    private val setOnboardingCompleted: suspend (Boolean) -> Unit = { AppContainer.userPreferencesDataStore.setOnboardingCompleted(it) },
    private val ensureDefaultAccount: suspend (String, Int) -> Unit = { name, balance ->
        runCatching { AppContainer.ensureDefaultAccountUseCase(name, balance) }
    },
    private val getString: (Int) -> String = { AppContainer.context.getString(it) },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    initialState: OnboardingState = OnboardingState()
) : BaseViewModel<OnboardingState, OnboardingEvent, OnboardingEffect>(initialState) {

    init {
        recalculateDailyLimit()
    }

    override fun handleEvent(event: OnboardingEvent) {
        when (event) {
            is OnboardingEvent.AmountChanged -> {
                updateState { copy(amount = event.amount, error = null) }
                recalculateDailyLimit()
            }
            is OnboardingEvent.EndDateChanged -> {
                updateState { copy(endDate = event.date, error = null) }
                recalculateDailyLimit()
            }
            is OnboardingEvent.OpenDatePicker -> updateState { copy(showDatePicker = true) }
            is OnboardingEvent.DismissDatePicker -> updateState { copy(showDatePicker = false) }
            is OnboardingEvent.Submit -> submit()
        }
    }

    private fun recalculateDailyLimit() {
        val total = SettingsAmountInputFormatter.parseAmountInput(state.value.amount)
        val end = state.value.endDate
        if (total == null || total <= 0) {
            updateState { copy(dailyLimitPreview = "") }
            return
        }
        val endDate = BudgetCalculator.millisToLocalDate(end)
        val today = BudgetCalculator.millisToLocalDate(nowMillis())
        if (endDate.isBefore(today)) {
            updateState { copy(dailyLimitPreview = "") }
            return
        }
        val days = BudgetCalculator.calculateRemainingDays(end, today)
        if (days <= 0) {
            updateState { copy(dailyLimitPreview = "") }
            return
        }
        val daily = total / days
        updateState { copy(dailyLimitPreview = daily.formatMoney()) }
    }

    private fun submit() {
        if (state.value.isLoading) return

        val totalAmount = SettingsAmountInputFormatter.parseAmountInput(state.value.amount)
        val selectedEndDate = state.value.endDate
        if (totalAmount == null || totalAmount <= 0) {
            val message = getString(R.string.correct_amount)
            updateState { copy(error = message) }
            sendEffect(OnboardingEffect.ShowToast(message))
            return
        }

        val todayMillis = nowMillis()
        val today = BudgetCalculator.millisToLocalDate(todayMillis)
        val endDate = BudgetCalculator.millisToLocalDate(selectedEndDate)
        if (endDate.isBefore(today)) {
            val message = getString(R.string.error_invalid_period)
            updateState { copy(error = message) }
            sendEffect(OnboardingEffect.ShowToast(message))
            return
        }

        updateState { copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val activePeriod = getActivePeriodUseCase().first()
                if (activePeriod != null) {
                    markOnboardingCompleted()
                    updateState { copy(isLoading = false) }
                    sendEffect(OnboardingEffect.NavigateToMain)
                    return@launch
                }

                val startingMoney = totalAmount.toMoney()
                createPeriodUseCase(
                    totalAmount = startingMoney,
                    startDate = todayMillis,
                    endDate = selectedEndDate
                )
                runCatching {
                    val defaultName = runCatching { getString(R.string.default_account_name) }
                        .getOrDefault("Main account")
                    ensureDefaultAccount(defaultName, startingMoney)
                }

                markOnboardingCompleted()
                updateState { copy(isLoading = false) }
                sendEffect(OnboardingEffect.NavigateToMain)
            } catch (e: CancellationException) {
                updateState { copy(isLoading = false) }
                throw e
            } catch (e: IllegalArgumentException) {
                val message = when {
                    e.message?.contains("Amount must be finite and positive") == true ->
                        getString(R.string.correct_amount)
                    e.message?.contains("End date must be on or after") == true ->
                        getString(R.string.error_invalid_period)
                    else -> getString(R.string.error_saving)
                }
                updateState { copy(isLoading = false, error = message) }
                sendEffect(OnboardingEffect.ShowToast(message))
            } catch (e: Exception) {
                val message = getString(R.string.error_saving)
                updateState { copy(isLoading = false, error = message) }
                sendEffect(OnboardingEffect.ShowToast(message))
            }
        }
    }

    private suspend fun markOnboardingCompleted() {
        runCatching {
            setOnboardingCompleted(true)
        }
    }
}
