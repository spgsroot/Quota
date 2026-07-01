package com.example.quota.data.local.dao

import com.example.quota.data.local.db.QuotaDatabase
import com.example.quota.domain.model.Period
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PeriodDao(private val database: QuotaDatabase) {

    internal val _items = MutableStateFlow<List<Period>>(emptyList())
    val items: Flow<List<Period>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }

    private val mutex = Mutex()

    suspend fun insert(period: Period): Long {
        database.awaitLoaded()
        return mutex.withLock {
            val current = _items.value.toMutableList()
            val newId = if (period.id == 0L) {
                (current.maxOfOrNull { it.id } ?: 0) + 1
            } else period.id
            val newPeriod = period.copy(id = newId)
            current.add(newPeriod)
            _items.value = current
            database.savePeriods(current)
            newId
        }
    }

    suspend fun update(period: Period) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            val index = current.indexOfFirst { it.id == period.id }
            if (index != -1) {
                current[index] = period
                _items.value = current
                database.savePeriods(current)
            }
        }
    }

    fun getActivePeriod(): Flow<Period?> = flow {
        database.awaitLoaded()
        emitAll(_items.map { list -> list.find { it.isActive } })
    }

    fun getAllPeriods(): Flow<List<Period>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }

    suspend fun getById(id: Long): Period? {
        database.awaitLoaded()
        return mutex.withLock {
            _items.value.find { it.id == id }
        }
    }
}
