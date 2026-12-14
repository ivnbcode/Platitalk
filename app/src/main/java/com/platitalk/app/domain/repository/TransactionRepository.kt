package com.platitalk.app.domain.repository

import com.platitalk.app.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    fun observeAll(): Flow<List<Transaction>>
    fun observeDistinctCategories(): Flow<List<String>>
    suspend fun getAllSnapshot(): List<Transaction>
    suspend fun getById(id: Long): Transaction?
    suspend fun countByDate(date: String): Int
    suspend fun existsDuplicate(date: String, time: String, amount: Long, description: String): Boolean
    suspend fun insert(transaction: Transaction): Long
    suspend fun insertAll(transactions: List<Transaction>): List<Long>
    suspend fun update(transaction: Transaction)
    suspend fun delete(transaction: Transaction)
    suspend fun deleteById(id: Long)
}
