package com.platitalk.app.domain.repository

import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

interface SubscriptionRepository {
    fun observeAll(): Flow<List<Subscription>>
    suspend fun getAllSnapshot(): List<Subscription>
    suspend fun getActiveSubscriptions(): List<Subscription>
    suspend fun getById(id: Long): Subscription?
    suspend fun insert(subscription: Subscription): Long
    suspend fun update(subscription: Subscription)
    suspend fun delete(subscription: Subscription)
    suspend fun deleteById(id: Long)
    suspend fun registerSubscriptionTransactionAtomically(
        subscriptionId: Long,
        registeredMonth: String,
        transaction: Transaction
    ): Long
}
