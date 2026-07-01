package com.example.quota.data.local.dao

import com.example.quota.data.local.db.QuotaDatabase
import com.example.quota.domain.model.Money
import com.example.quota.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TransactionDao(private val database: QuotaDatabase) {

    internal val _items = MutableStateFlow<List<Transaction>>(emptyList())
    val items: Flow<List<Transaction>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }

    private val mutex = Mutex()

    suspend fun insert(transaction: Transaction): Long {
        database.awaitLoaded()
        return mutex.withLock {
            val current = _items.value.toMutableList()
            val newId = if (transaction.id == 0L) {
                (current.maxOfOrNull { it.id } ?: 0) + 1
            } else transaction.id
            val newTransaction = transaction.copy(id = newId)
            current.add(newTransaction)
            _items.value = current
            database.saveTransactions(current)
            newId
        }
    }

    suspend fun update(transaction: Transaction) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            val index = current.indexOfFirst { it.id == transaction.id }
            if (index != -1) {
                current[index] = transaction
                _items.value = current
                database.saveTransactions(current)
            }
        }
    }

    suspend fun delete(transaction: Transaction) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            if (current.removeIf { it.id == transaction.id }) {
                _items.value = current
                database.saveTransactions(current)
            }
        }
    }

    suspend fun getById(id: Long): Transaction? {
        database.awaitLoaded()
        return mutex.withLock {
            _items.value.find { it.id == id }
        }
    }

    fun getByPeriodId(periodId: Long): Flow<List<Transaction>> = flow {
        database.awaitLoaded()
        emitAll(_items.map { list -> list.filter { it.periodId == periodId } })
    }

    fun getAllTransactions(): Flow<List<Transaction>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }

    fun getTransactionsByPeriodIdSorted(periodId: Long): Flow<List<Transaction>> = flow {
        database.awaitLoaded()
        emitAll(_items.map { list ->
            list.filter { it.periodId == periodId }
                .sortedByDescending { it.timestamp }
        })
    }

    suspend fun getSumByPeriodIdAndType(periodId: Long, type: String): Money {
        database.awaitLoaded()
        return mutex.withLock {
            _items.value
                .filter { it.periodId == periodId && it.type.name == type }
                .sumOf { it.amount.toLong() }
                .toInt()
        }
    }
}
