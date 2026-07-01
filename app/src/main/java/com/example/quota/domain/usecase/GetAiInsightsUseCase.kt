package com.example.quota.domain.usecase

import com.example.quota.domain.model.Transaction

class GetAiInsightsUseCase {
    suspend operator fun invoke(transactions: List<Transaction>): String {
        // TODO: integrate with AI API proxy for real analysis
        return "AI analysis will be available soon"
    }
}
