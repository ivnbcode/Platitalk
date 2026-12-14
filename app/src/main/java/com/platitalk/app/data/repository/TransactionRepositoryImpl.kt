package com.platitalk.app.data.repository

import com.platitalk.app.data.local.TransactionDao
import com.platitalk.app.data.local.toDomain
import com.platitalk.app.data.local.toEntity
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val dao: TransactionDao
) : TransactionRepository {

    override fun observeAll(): Flow<List<Transaction>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeDistinctCategories(): Flow<List<String>> =
        dao.observeDistinctCategories()

    override suspend fun getAllSnapshot(): List<Transaction> =
        dao.getAllSnapshot().map { it.toDomain() }

    override suspend fun getById(id: Long): Transaction? =
        dao.getById(id)?.toDomain()

    override suspend fun countByDate(date: String): Int =
        dao.countByDate(date)

    override suspend fun existsDuplicate(
        date: String,
        time: String,
        amount: Long,
        description: String
    ): Boolean = dao.countDuplicate(date, time, amount, description) > 0

    override suspend fun insert(transaction: Transaction): Long =
        dao.insert(transaction.toEntity())

    override suspend fun insertAll(transactions: List<Transaction>): List<Long> =
        dao.insertAll(transactions.map { it.toEntity() })

    override suspend fun update(transaction: Transaction) =
        dao.update(transaction.toEntity())

    override suspend fun delete(transaction: Transaction) =
        dao.delete(transaction.toEntity())

    override suspend fun deleteById(id: Long) =
        dao.deleteById(id)
}
