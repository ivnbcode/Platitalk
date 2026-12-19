package com.platitalk.app.data.repository

import androidx.room.withTransaction
import com.platitalk.app.data.local.PlatitalkDatabase
import com.platitalk.app.data.local.SubscriptionDao
import com.platitalk.app.data.local.TransactionDao
import com.platitalk.app.data.local.toDomain
import com.platitalk.app.data.local.toEntity
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.repository.SubscriptionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubscriptionRepositoryImpl @Inject constructor(
    private val database: PlatitalkDatabase,
    private val subscriptionDao: SubscriptionDao,
    private val transactionDao: TransactionDao
) : SubscriptionRepository {

    override fun observeAll(): Flow<List<Subscription>> =
        subscriptionDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getAllSnapshot(): List<Subscription> =
        subscriptionDao.getAllSnapshot().map { it.toDomain() }

    override suspend fun getActiveSubscriptions(): List<Subscription> =
        subscriptionDao.getActiveSubscriptions().map { it.toDomain() }

    override suspend fun getById(id: Long): Subscription? =
        subscriptionDao.getById(id)?.toDomain()

    override suspend fun insert(subscription: Subscription): Long =
        subscriptionDao.insert(subscription.toEntity())

    override suspend fun update(subscription: Subscription) =
        subscriptionDao.update(subscription.toEntity())

    override suspend fun delete(subscription: Subscription) =
        subscriptionDao.delete(subscription.toEntity())

    override suspend fun deleteById(id: Long) =
        subscriptionDao.deleteById(id)

    override suspend fun registerSubscriptionTransactionAtomically(
        subscriptionId: Long,
        registeredMonth: String,
        transaction: Transaction
    ): Long = database.withTransaction {
        val current = subscriptionDao.getById(subscriptionId)
            ?: return@withTransaction -1L
        if (current.lastRegisteredMonth == registeredMonth || !current.active) {
            return@withTransaction -1L
        }
        val insertedId = transactionDao.insert(transaction.toEntity())
        subscriptionDao.updateLastRegisteredMonth(subscriptionId, registeredMonth)
        insertedId
    }
}
