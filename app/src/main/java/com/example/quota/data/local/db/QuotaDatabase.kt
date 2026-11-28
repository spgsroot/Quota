package com.example.quota.data.local.db

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.quota.data.local.dao.AccountDao
import com.example.quota.data.local.dao.DailySettlementDao
import com.example.quota.data.local.dao.GoalDao
import com.example.quota.data.local.dao.PeriodDao
import com.example.quota.data.local.dao.RegularPaymentDao
import com.example.quota.data.local.dao.TransactionDao
import com.example.quota.data.local.db.legacy.LegacyGoal
import com.example.quota.data.local.db.legacy.LegacyPeriod
import com.example.quota.data.local.db.legacy.LegacyRegularPayment
import com.example.quota.data.local.db.legacy.LegacyTransaction
import com.example.quota.data.local.db.legacy.toDomain
import com.example.quota.domain.model.Account
import com.example.quota.domain.model.DailySettlement
import com.example.quota.domain.model.Goal
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.Transaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class QuotaDatabase(
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    val periodDao = PeriodDao(this)
    val transactionDao = TransactionDao(this)
    val goalDao = GoalDao(this)
    val regularPaymentDao = RegularPaymentDao(this)
    val dailySettlementDao = DailySettlementDao(this)
    val accountDao = AccountDao(this)

    private val _loaded = CompletableDeferred<Unit>()

    companion object {
        private const val TAG = "QuotaDatabase"
        val PERIODS_KEY = stringPreferencesKey("periods_json")
        val TRANSACTIONS_KEY = stringPreferencesKey("transactions_json")
        val GOALS_KEY = stringPreferencesKey("goals_json")
        val REGULAR_PAYMENTS_KEY = stringPreferencesKey("regular_payments_json")
        val DAILY_SETTLEMENTS_KEY = stringPreferencesKey("daily_settlements_json")
        val ACCOUNTS_KEY = stringPreferencesKey("accounts_json")
        val MONEY_SCHEMA_VERSION = intPreferencesKey("money_schema_version")
    }

    init {
        coroutineScope.launch {
            try {
                loadAll()
            } catch (e: CancellationException) {
                if (!_loaded.isCompleted) {
                    _loaded.completeExceptionally(e)
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Database load failed", e)
            } finally {
                if (!_loaded.isCompleted) {
                    _loaded.complete(Unit)
                }
            }
        }
    }

    suspend fun awaitLoaded() = _loaded.await()

    private suspend fun loadAll() {
        val prefs = dataStore.data.first()

        val schemaVersion = prefs[MONEY_SCHEMA_VERSION] ?: 0
        if (schemaVersion < 2) {
            migrateToMoneySchema(prefs)
        }

        prefs[PERIODS_KEY]?.let { jsonStr ->
            try {
                val list = json.decodeFromString(ListSerializer(Period.serializer()), jsonStr)
                periodDao._items.value = list
            } catch (e: SerializationException) {
                Log.w(TAG, "Failed to decode periods JSON; falling back to empty list", e)
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error decoding periods JSON; falling back to empty list", e)
            }
        }

        prefs[TRANSACTIONS_KEY]?.let { jsonStr ->
            try {
                val list = json.decodeFromString(ListSerializer(Transaction.serializer()), jsonStr)
                transactionDao._items.value = list
            } catch (e: SerializationException) {
                Log.w(TAG, "Failed to decode transactions JSON; falling back to empty list", e)
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error decoding transactions JSON; falling back to empty list", e)
            }
        }

        prefs[GOALS_KEY]?.let { jsonStr ->
            try {
                val list = json.decodeFromString(ListSerializer(Goal.serializer()), jsonStr)
                goalDao._items.value = list
            } catch (e: SerializationException) {
                Log.w(TAG, "Failed to decode goals JSON; falling back to empty list", e)
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error decoding goals JSON; falling back to empty list", e)
            }
        }

        prefs[REGULAR_PAYMENTS_KEY]?.let { jsonStr ->
            try {
                val list = json.decodeFromString(ListSerializer(RegularPayment.serializer()), jsonStr)
                regularPaymentDao._items.value = list
            } catch (e: SerializationException) {
                Log.w(TAG, "Failed to decode regular payments JSON; falling back to empty list", e)
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error decoding regular payments JSON; falling back to empty list", e)
            }
        }

        prefs[DAILY_SETTLEMENTS_KEY]?.let { jsonStr ->
            try {
                val list = json.decodeFromString(ListSerializer(DailySettlement.serializer()), jsonStr)
                dailySettlementDao._items.value = list
            } catch (e: SerializationException) {
                Log.w(TAG, "Failed to decode daily settlements JSON; falling back to empty list", e)
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error decoding daily settlements JSON; falling back to empty list", e)
            }
        }

        prefs[ACCOUNTS_KEY]?.let { jsonStr ->
            try {
                val list = json.decodeFromString(ListSerializer(Account.serializer()), jsonStr)
                accountDao._items.value = list
            } catch (e: SerializationException) {
                Log.w(TAG, "Failed to decode accounts JSON; falling back to empty list", e)
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error decoding accounts JSON; falling back to empty list", e)
            }
        }
    }

    private suspend fun migrateToMoneySchema(prefs: Preferences) {
        val periods = prefs[PERIODS_KEY]?.let { parseLegacyPeriods(it) } ?: emptyList()
        val transactions = prefs[TRANSACTIONS_KEY]?.let { parseLegacyTransactions(it) } ?: emptyList()
        val goals = prefs[GOALS_KEY]?.let { parseLegacyGoals(it) } ?: emptyList()
        val regularPayments = prefs[REGULAR_PAYMENTS_KEY]?.let { parseLegacyRegularPayments(it) } ?: emptyList()

        periodDao._items.value = periods
        transactionDao._items.value = transactions
        goalDao._items.value = goals
        regularPaymentDao._items.value = regularPayments

        savePeriods(periods)
        saveTransactions(transactions)
        saveGoals(goals)
        saveRegularPayments(regularPayments)
        dataStore.edit { it[MONEY_SCHEMA_VERSION] = 2 }
    }

    private fun parseLegacyPeriods(jsonStr: String): List<Period> =
        parseLegacyList(jsonStr, LegacyPeriod.serializer()) { it.toDomain() }

    private fun parseLegacyTransactions(jsonStr: String): List<Transaction> =
        parseLegacyList(jsonStr, LegacyTransaction.serializer()) { it.toDomain() }

    private fun parseLegacyGoals(jsonStr: String): List<Goal> =
        parseLegacyList(jsonStr, LegacyGoal.serializer()) { it.toDomain() }

    private fun parseLegacyRegularPayments(jsonStr: String): List<RegularPayment> =
        parseLegacyList(jsonStr, LegacyRegularPayment.serializer()) { it.toDomain() }

    private fun <T, R> parseLegacyList(
        jsonStr: String,
        serializer: kotlinx.serialization.KSerializer<T>,
        transform: (T) -> R
    ): List<R> {
        return try {
            json.decodeFromString(ListSerializer(serializer), jsonStr).map(transform)
        } catch (e: SerializationException) {
            Log.w(TAG, "Failed to decode legacy JSON; falling back to empty list", e)
            emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected error decoding legacy JSON; falling back to empty list", e)
            emptyList()
        }
    }

    internal suspend fun savePeriods(list: List<Period>) {
        dataStore.edit { prefs ->
            prefs[PERIODS_KEY] = json.encodeToString(ListSerializer(Period.serializer()), list)
        }
    }

    internal suspend fun saveTransactions(list: List<Transaction>) {
        dataStore.edit { prefs ->
            prefs[TRANSACTIONS_KEY] = json.encodeToString(ListSerializer(Transaction.serializer()), list)
        }
    }

    internal suspend fun saveGoals(list: List<Goal>) {
        dataStore.edit { prefs ->
            prefs[GOALS_KEY] = json.encodeToString(ListSerializer(Goal.serializer()), list)
        }
    }

    internal suspend fun saveRegularPayments(list: List<RegularPayment>) {
        dataStore.edit { prefs ->
            prefs[REGULAR_PAYMENTS_KEY] = json.encodeToString(ListSerializer(RegularPayment.serializer()), list)
        }
    }

    internal suspend fun saveDailySettlements(list: List<DailySettlement>) {
        dataStore.edit { prefs ->
            prefs[DAILY_SETTLEMENTS_KEY] = json.encodeToString(ListSerializer(DailySettlement.serializer()), list)
        }
    }

    internal suspend fun saveAccounts(list: List<Account>) {
        dataStore.edit { prefs ->
            prefs[ACCOUNTS_KEY] = json.encodeToString(ListSerializer(Account.serializer()), list)
        }
    }
}
