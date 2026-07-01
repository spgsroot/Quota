package com.example.quota.domain.repository

import com.example.quota.domain.model.Goal
import kotlinx.coroutines.flow.Flow

interface GoalRepository {
    suspend fun createGoal(goal: Goal): Long
    suspend fun updateGoal(goal: Goal)
    suspend fun deleteGoal(id: Long)
    fun getGoals(): Flow<List<Goal>>
    suspend fun getGoalById(id: Long): Goal?
}
