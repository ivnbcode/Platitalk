package com.platitalk.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {

    @Query("SELECT * FROM subscriptions ORDER BY dayOfMonth ASC, description ASC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY dayOfMonth ASC, description ASC")
    suspend fun getAllSnapshot(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE active = 1 ORDER BY dayOfMonth ASC")
    suspend fun getActiveSubscriptions(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SubscriptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SubscriptionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SubscriptionEntity>): List<Long>

    @Update
    suspend fun update(entity: SubscriptionEntity)

    @Query("UPDATE subscriptions SET lastRegisteredMonth = :month WHERE id = :id")
    suspend fun updateLastRegisteredMonth(id: Long, month: String)

    @Delete
    suspend fun delete(entity: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM subscriptions")
    suspend fun deleteAll()
}
