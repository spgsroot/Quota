package com.example.quota.domain.usecase

import com.example.quota.domain.model.Goal
import com.example.quota.domain.repository.GoalRepository
import kotlinx.coroutines.flow.Flow

class GetGoalsUseCase(
    private val goalRepository: GoalRepository
) {
    operator fun invoke(): Flow<List<Goal>> {
        return goalRepository.getGoals()
    }
}
