package com.example.quota.data.local.dao

import com.example.quota.data.local.db.QuotaDatabase
import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AccountDao(private val database: QuotaDatabase) {

    internal val _items = MutableStateFlow<List<Account>>(emptyList())
    val items: Flow<List<Account>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }

    private val mutex = Mutex()

    suspend fun insert(account: Account): Long {
        database.awaitLoaded()
        return mutex.withLock {
            val current = _items.value.toMutableList()
            val newId = if (account.id == 0L || current.any { it.id == account.id }) {
                (current.maxOfOrNull { it.id } ?: 0L) + 1L
            } else account.id
            val shouldBeDefault = account.isDefault || current.isEmpty()
            val normalized = if (shouldBeDefault) {
                current.map { it.copy(isDefault = false) }.toMutableList()
            } else {
                current
            }
            val newAccount = account.copy(id = newId, isDefault = shouldBeDefault)
            normalized.add(newAccount)
            database.saveAccounts(normalized)
            _items.value = normalized
            newId
        }
    }

    suspend fun update(account: Account) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            val index = current.indexOfFirst { it.id == account.id }
            if (index != -1) {
                val updated = if (account.isDefault) {
                    current.map {
                        if (it.id == account.id) account else it.copy(isDefault = false)
                    }.toMutableList()
                } else {
                    current[index] = account
                    if (current.none { it.isDefault } && current.isNotEmpty()) {
                        current[0] = current[0].copy(isDefault = true)
                    }
                    current
                }
                database.saveAccounts(updated)
                _items.value = updated
            }
        }
    }

    suspend fun delete(account: Account) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            if (current.removeIf { it.id == account.id }) {
                if (current.isNotEmpty() && current.none { it.isDefault }) {
                    current[0] = current[0].copy(isDefault = true)
                }
                database.saveAccounts(current)
                _items.value = current
            }
        }
    }

    suspend fun getById(id: Long): Account? {
        database.awaitLoaded()
        return mutex.withLock {
            _items.value.find { it.id == id }
        }
    }

    fun getAllAccounts(): Flow<List<Account>> = flow {
        database.awaitLoaded()
        emitAll(_items)
    }

    suspend fun adjustBalance(accountId: Long, delta: Money) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            val index = current.indexOfFirst { it.id == accountId }
            require(index != -1) { "Account not found" }
            val account = current[index]
            current[index] = account.copy(balance = account.balance + delta)
            database.saveAccounts(current)
            _items.value = current
        }
    }

    suspend fun transfer(fromAccountId: Long, toAccountId: Long, amount: Money) {
        database.awaitLoaded()
        mutex.withLock {
            val current = _items.value.toMutableList()
            val fromIndex = current.indexOfFirst { it.id == fromAccountId }
            val toIndex = current.indexOfFirst { it.id == toAccountId }
            require(fromIndex != -1 && toIndex != -1) { "Account not found" }
            current[fromIndex] = current[fromIndex].copy(balance = current[fromIndex].balance - amount)
            current[toIndex] = current[toIndex].copy(balance = current[toIndex].balance + amount)
            database.saveAccounts(current)
            _items.value = current
        }
    }
}
