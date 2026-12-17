package com.platitalk.app.data.repository

import com.platitalk.app.data.local.BudgetOverrideDao
import com.platitalk.app.data.local.BudgetOverrideEntity
import com.platitalk.app.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepositoryImpl @Inject constructor(
    private val dao: BudgetOverrideDao
) : BudgetRepository {

    override fun observeOverrides(): Flow<Map<String, Long>> =
        dao.observeAll().map { list -> list.associate { it.categoryKey to it.customLimitAmount } }

    override suspend fun getOverridesSnapshot(): Map<String, Long> =
        dao.getAllSnapshot().associate { it.categoryKey to it.customLimitAmount }

    override suspend fun setOverride(categoryKey: String, amount: Long) {
        dao.upsert(
            BudgetOverrideEntity(
                categoryKey = categoryKey,
                customLimitAmount = amount.coerceAtLeast(0L),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun clearOverride(categoryKey: String) {
        dao.deleteByKey(categoryKey)
    }

    override suspend fun clearAllOverrides() {
        dao.deleteAll()
    }
}
