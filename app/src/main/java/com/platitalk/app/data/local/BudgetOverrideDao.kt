package com.platitalk.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetOverrideDao {

    @Query("SELECT * FROM budget_overrides ORDER BY category_key ASC")
    fun observeAll(): Flow<List<BudgetOverrideEntity>>

    @Query("SELECT * FROM budget_overrides ORDER BY category_key ASC")
    suspend fun getAllSnapshot(): List<BudgetOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BudgetOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<BudgetOverrideEntity>)

    @Query("DELETE FROM budget_overrides WHERE category_key = :categoryKey")
    suspend fun deleteByKey(categoryKey: String)

    @Query("DELETE FROM budget_overrides")
    suspend fun deleteAll()
}
