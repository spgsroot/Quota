package com.example.quota.data.local.dao

import com.example.quota.data.local.db.QuotaDatabase
import com.example.quota.domain.model.RegularPayment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RegularPaymentDao(private val database: QuotaDatabase) {

    internal val _items = MutableStateFlow<List<RegularPayment>>(emptyList())
    val items: Flow<List<RegularPayment>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }

    private val mutex = Mutex()

    suspend fun insert(payment: RegularPayment): Long {
        database.awaitLoaded()
        return mutex.withLock {
            val current = _items.value.toMutableList()
            val newId = if (payment.id == 0L) {
                (current.maxOfOrNull { it.id } ?: 0) + 1
            } else payment.id
            val newPayment = payment.copy(id = newId)
            current.add(newPayment)
            _items.value = current
            database.saveRegularPayments(current)
            newId
        }
    }

    suspend fun update(payment: RegularPayment) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            val index = current.indexOfFirst { it.id == payment.id }
            if (index != -1) {
                current[index] = payment
                _items.value = current
                database.saveRegularPayments(current)
            }
        }
    }

    suspend fun delete(payment: RegularPayment) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            if (current.removeIf { it.id == payment.id }) {
                _items.value = current
                database.saveRegularPayments(current)
            }
        }
    }

    suspend fun getById(id: Long): RegularPayment? {
        database.awaitLoaded()
        return mutex.withLock {
            _items.value.find { it.id == id }
        }
    }

    fun getAllActive(): Flow<List<RegularPayment>> = flow {
        database.awaitLoaded()
        emitAll(_items.map { list -> list.filter { it.isActive }.sortedByDescending { it.startDate } })
    }

    fun getAll(): Flow<List<RegularPayment>> = flow {
        database.awaitLoaded()
        emitAll(_items.map { list -> list.sortedByDescending { it.startDate } })
    }
}
