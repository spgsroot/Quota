package com.example.quota.data.local.dao

import com.example.quota.data.local.db.QuotaDatabase
import com.example.quota.domain.model.DailySettlement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DailySettlementDao(private val database: QuotaDatabase) {

    internal val _items = MutableStateFlow<List<DailySettlement>>(emptyList())
    val items: Flow<List<DailySettlement>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }

    private val mutex = Mutex()

    suspend fun insert(settlement: DailySettlement): Long {
        database.awaitLoaded()
        return mutex.withLock {
            val current = _items.value.toMutableList()
            val newId = if (settlement.id == 0L) {
                (current.maxOfOrNull { it.id } ?: 0) + 1
            } else settlement.id
            val newSettlement = settlement.copy(id = newId)
            current.removeAll {
                it.periodId == newSettlement.periodId && it.dateEpochDay == newSettlement.dateEpochDay
            }
            current.add(newSettlement)
            _items.value = current
            database.saveDailySettlements(current)
            newId
        }
    }

    suspend fun update(settlement: DailySettlement) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            val index = current.indexOfFirst { it.id == settlement.id }
            if (index != -1) {
                current[index] = settlement
                current.removeAll {
                    it.periodId == settlement.periodId &&
                            it.dateEpochDay == settlement.dateEpochDay &&
                            it.id != settlement.id
                }
                _items.value = current
                database.saveDailySettlements(current)
            }
        }
    }

    suspend fun delete(settlement: DailySettlement) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            if (current.removeIf { it.id == settlement.id }) {
                _items.value = current
                database.saveDailySettlements(current)
            }
        }
    }

    fun getByPeriodId(periodId: Long): Flow<List<DailySettlement>> = flow {
        database.awaitLoaded()
        emitAll(_items.map { list ->
            list.filter { it.periodId == periodId }
                .sortedBy { it.dateEpochDay }
        })
    }

    suspend fun getByPeriodAndDate(periodId: Long, dateEpochDay: Long): DailySettlement? {
        database.awaitLoaded()
        return mutex.withLock {
            _items.value.find { it.periodId == periodId && it.dateEpochDay == dateEpochDay }
        }
    }

    fun getAll(): Flow<List<DailySettlement>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }
}
