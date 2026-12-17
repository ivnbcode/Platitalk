package com.platitalk.app.domain.repository

import kotlinx.coroutines.flow.Flow

interface BudgetRepository {
    fun observeOverrides(): Flow<Map<String, Long>>
    suspend fun getOverridesSnapshot(): Map<String, Long>
    suspend fun setOverride(categoryKey: String, amount: Long)
    suspend fun clearOverride(categoryKey: String)
    suspend fun clearAllOverrides()
}
