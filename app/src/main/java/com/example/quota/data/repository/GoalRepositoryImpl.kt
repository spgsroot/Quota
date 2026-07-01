package com.example.quota.data.repository

import com.example.quota.data.local.dao.GoalDao
import com.example.quota.domain.model.Goal
import com.example.quota.domain.repository.GoalRepository
import kotlinx.coroutines.flow.Flow

class GoalRepositoryImpl(
    private val goalDao: GoalDao
) : GoalRepository {
    override suspend fun createGoal(goal: Goal): Long {
        return goalDao.insert(goal)
    }

    override suspend fun updateGoal(goal: Goal) {
        goalDao.update(goal)
    }

    override suspend fun deleteGoal(id: Long) {
        val entity = goalDao.getById(id)
        if (entity != null) {
            goalDao.delete(entity)
        }
    }

    override fun getGoals(): Flow<List<Goal>> {
        return goalDao.getAllGoals()
    }

    override suspend fun getGoalById(id: Long): Goal? {
        return goalDao.getById(id)
    }
}
