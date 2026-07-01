package com.example.quota.data.local.dao

import com.example.quota.data.local.db.QuotaDatabase
import com.example.quota.domain.model.Goal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class GoalDao(private val database: QuotaDatabase) {

    internal val _items = MutableStateFlow<List<Goal>>(emptyList())
    val items: Flow<List<Goal>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }

    private val mutex = Mutex()

    suspend fun insert(goal: Goal): Long {
        database.awaitLoaded()
        return mutex.withLock {
            val current = _items.value.toMutableList()
            val newId = if (goal.id == 0L) {
                (current.maxOfOrNull { it.id } ?: 0) + 1
            } else goal.id
            val newGoal = goal.copy(id = newId)
            current.add(newGoal)
            _items.value = current
            database.saveGoals(current)
            newId
        }
    }

    suspend fun update(goal: Goal) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            val index = current.indexOfFirst { it.id == goal.id }
            if (index != -1) {
                current[index] = goal
                _items.value = current
                database.saveGoals(current)
            }
        }
    }

    suspend fun delete(goal: Goal) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            if (current.removeIf { it.id == goal.id }) {
                _items.value = current
                database.saveGoals(current)
            }
        }
    }

    suspend fun getById(id: Long): Goal? {
        database.awaitLoaded()
        return mutex.withLock {
            _items.value.find { it.id == id }
        }
    }

    fun getAllGoals(): Flow<List<Goal>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }
}
