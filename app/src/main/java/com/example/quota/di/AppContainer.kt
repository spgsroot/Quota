package com.example.quota.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.quota.data.local.datastore.UserPreferences
import com.example.quota.data.local.datastore.UserPreferencesDataStore
import com.example.quota.data.local.db.QuotaDatabase
import com.example.quota.data.repository.AccountRepositoryImpl
import com.example.quota.data.repository.DailySettlementRepositoryImpl
import com.example.quota.data.repository.GoalRepositoryImpl
import com.example.quota.data.repository.PeriodRepositoryImpl
import com.example.quota.data.repository.RegularPaymentRepositoryImpl
import com.example.quota.data.repository.TransactionRepositoryImpl
import com.example.quota.domain.usecase.AddTransactionUseCase
import com.example.quota.domain.usecase.ApplyDaySettlementUseCase
import com.example.quota.domain.usecase.BudgetMutationGuard
import com.example.quota.domain.usecase.BuildLlmExportUseCase
import com.example.quota.domain.usecase.CalculateDailyLimitUseCase
import com.example.quota.domain.usecase.ChargeRegularPaymentUseCase
import com.example.quota.domain.usecase.CreatePeriodUseCase
import com.example.quota.domain.usecase.EnsureDefaultAccountUseCase
import com.example.quota.domain.usecase.GetActivePeriodUseCase
import com.example.quota.domain.usecase.GetBudgetSnapshotUseCase
import com.example.quota.domain.usecase.GetDailySettlementsForPeriodUseCase
import com.example.quota.domain.usecase.GetGoalsUseCase
import com.example.quota.domain.usecase.GetAiInsightsUseCase
import com.example.quota.domain.usecase.GetPendingDaySettlementUseCase
import com.example.quota.domain.usecase.GetTransactionsUseCase
import com.example.quota.domain.usecase.SaveDailySettlementUseCase
import com.example.quota.domain.usecase.TransferBetweenAccountsUseCase
import com.example.quota.domain.usecase.TransferToGoalUseCase
import com.example.quota.domain.usecase.UpdateActivePeriodSettingsUseCase
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "quota_prefs")

object AppContainer {

    lateinit var dataStore: DataStore<Preferences>
        private set

    lateinit var context: Context
        private set

    val json: Json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    val database: QuotaDatabase by lazy {
        QuotaDatabase(dataStore, json)
    }

    val periodDao by lazy { database.periodDao }
    val transactionDao by lazy { database.transactionDao }
    val goalDao by lazy { database.goalDao }
    val regularPaymentDao by lazy { database.regularPaymentDao }
    val dailySettlementDao by lazy { database.dailySettlementDao }
    val accountDao by lazy { database.accountDao }

    val periodRepository by lazy { PeriodRepositoryImpl(periodDao) }
    val transactionRepository by lazy { TransactionRepositoryImpl(transactionDao) }
    val goalRepository by lazy { GoalRepositoryImpl(goalDao) }
    val regularPaymentRepository by lazy { RegularPaymentRepositoryImpl(regularPaymentDao) }
    val dailySettlementRepository by lazy { DailySettlementRepositoryImpl(dailySettlementDao) }
    val accountRepository by lazy { AccountRepositoryImpl(accountDao) }

    val userPreferencesDataStore: UserPreferences by lazy { UserPreferencesDataStore(dataStore) }

    val budgetMutationGuard by lazy { BudgetMutationGuard() }

    val getBudgetSnapshotUseCase by lazy {
        GetBudgetSnapshotUseCase(
            periodRepository,
            transactionRepository,
            regularPaymentRepository,
            dailySettlementRepository,
            accountRepository
        )
    }

    val calculateDailyLimitUseCase by lazy {
        CalculateDailyLimitUseCase(getBudgetSnapshotUseCase)
    }
    val addTransactionUseCase by lazy {
        AddTransactionUseCase(
            transactionRepository,
            periodRepository,
            regularPaymentRepository,
            dailySettlementRepository,
            budgetMutationGuard,
            accountRepository
        )
    }
    val getActivePeriodUseCase by lazy {
        GetActivePeriodUseCase(periodRepository)
    }
    val getTransactionsUseCase by lazy {
        GetTransactionsUseCase(transactionRepository)
    }
    val getGoalsUseCase by lazy {
        GetGoalsUseCase(goalRepository)
    }
    val transferToGoalUseCase by lazy {
        TransferToGoalUseCase(
            goalRepository,
            transactionRepository,
            periodRepository,
            regularPaymentRepository,
            dailySettlementRepository,
            budgetMutationGuard,
            accountRepository
        )
    }
    val createPeriodUseCase by lazy {
        CreatePeriodUseCase(periodRepository, budgetMutationGuard, accountRepository)
    }
    val updateActivePeriodSettingsUseCase by lazy {
        UpdateActivePeriodSettingsUseCase(
            periodRepository,
            transactionRepository,
            regularPaymentRepository,
            budgetMutationGuard,
            accountRepository,
            dailySettlementRepository
        )
    }
    val getAiInsightsUseCase by lazy {
        GetAiInsightsUseCase()
    }
    val saveDailySettlementUseCase by lazy {
        SaveDailySettlementUseCase(dailySettlementRepository)
    }
    val getDailySettlementsForPeriodUseCase by lazy {
        GetDailySettlementsForPeriodUseCase(dailySettlementRepository)
    }
    val getPendingDaySettlementUseCase by lazy {
        GetPendingDaySettlementUseCase(
            periodRepository,
            transactionRepository,
            regularPaymentRepository,
            dailySettlementRepository,
            accountRepository
        )
    }
    val applyDaySettlementUseCase by lazy {
        ApplyDaySettlementUseCase(
            dailySettlementRepository,
            periodRepository,
            transactionRepository,
            regularPaymentRepository,
            budgetMutationGuard,
            accountRepository
        )
    }
    val ensureDefaultAccountUseCase by lazy {
        EnsureDefaultAccountUseCase(accountRepository, budgetMutationGuard)
    }
    val transferBetweenAccountsUseCase by lazy {
        TransferBetweenAccountsUseCase(
            accountRepository,
            budgetMutationGuard,
            periodRepository,
            transactionRepository
        )
    }
    val chargeRegularPaymentUseCase by lazy {
        ChargeRegularPaymentUseCase(periodRepository, addTransactionUseCase, accountRepository)
    }
    val buildLlmExportUseCase by lazy {
        BuildLlmExportUseCase(
            periodRepository = periodRepository,
            transactionRepository = transactionRepository,
            accountRepository = accountRepository,
            regularPaymentRepository = regularPaymentRepository,
            goalRepository = goalRepository,
            getBudgetSnapshotUseCase = getBudgetSnapshotUseCase
        )
    }

    fun init(ctx: Context) {
        context = ctx.applicationContext
        dataStore = ctx.dataStore
    }
}
