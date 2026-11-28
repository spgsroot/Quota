package com.example.quota.domain.repository

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

interface AccountRepository {
    suspend fun createAccount(account: Account): Long
    suspend fun updateAccount(account: Account)
    suspend fun deleteAccount(id: Long)
    suspend fun getAccountById(id: Long): Account?
    fun getAllAccounts(): Flow<List<Account>>
    suspend fun adjustBalance(accountId: Long, delta: Money)
    suspend fun transferBetweenAccounts(fromAccountId: Long, toAccountId: Long, amount: Money)
}

suspend fun AccountRepository.getDefaultAccount(): Account? =
    getAllAccounts().first().firstOrNull { it.isDefault }
