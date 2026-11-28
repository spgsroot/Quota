package com.example.quota.data.repository

import com.example.quota.data.local.dao.AccountDao
import com.example.quota.domain.model.Account
import com.example.quota.domain.model.Money
import com.example.quota.domain.repository.AccountRepository
import kotlinx.coroutines.flow.Flow

class AccountRepositoryImpl(
    private val accountDao: AccountDao
) : AccountRepository {
    override suspend fun createAccount(account: Account): Long = accountDao.insert(account)

    override suspend fun updateAccount(account: Account) {
        accountDao.update(account)
    }

    override suspend fun deleteAccount(id: Long) {
        val existing = accountDao.getById(id)
        if (existing != null) {
            accountDao.delete(existing)
        }
    }

    override suspend fun getAccountById(id: Long): Account? = accountDao.getById(id)

    override fun getAllAccounts(): Flow<List<Account>> = accountDao.getAllAccounts()

    override suspend fun adjustBalance(accountId: Long, delta: Money) {
        accountDao.adjustBalance(accountId, delta)
    }

    override suspend fun transferBetweenAccounts(fromAccountId: Long, toAccountId: Long, amount: Money) {
        accountDao.transfer(fromAccountId, toAccountId, amount)
    }
}
