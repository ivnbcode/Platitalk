package com.platitalk.app.data.local

import com.platitalk.app.data.repository.TransactionRepositoryImpl
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatitalkDaoAndRepositoryTest {

    private class InMemoryTransactionDao : TransactionDao {
        private val state = MutableStateFlow<List<TransactionEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAll(): Flow<List<TransactionEntity>> = state.map { list ->
            list.sortedWith(compareByDescending<TransactionEntity> { it.date }.thenByDescending { it.time }.thenByDescending { it.id })
        }

        override suspend fun getAllSnapshot(): List<TransactionEntity> = observeAll().first()

        override fun observeDistinctCategories(): Flow<List<String>> = state.map { list ->
            list.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
        }

        override suspend fun getById(id: Long): TransactionEntity? = state.value.firstOrNull { it.id == id }

        override suspend fun countByDate(date: String): Int = state.value.count { it.date == date }

        override suspend fun countDuplicate(date: String, time: String, amount: Long, description: String): Int =
            state.value.count {
                it.date == date &&
                    it.time == time &&
                    it.amount == amount &&
                    it.description.trim().equals(description.trim(), ignoreCase = true)
            }

        override suspend fun insert(entity: TransactionEntity): Long {
            val id = if (entity.id == 0L) nextId++ else entity.id
            val updated = state.value.filterNot { it.id == id } + entity.copy(id = id)
            state.value = updated
            return id
        }

        override suspend fun insertAll(entities: List<TransactionEntity>): List<Long> =
            entities.map { insert(it) }

        override suspend fun update(entity: TransactionEntity) {
            state.value = state.value.map { if (it.id == entity.id) entity else it }
        }

        override suspend fun delete(entity: TransactionEntity) {
            state.value = state.value.filterNot { it.id == entity.id }
        }

        override suspend fun deleteById(id: Long) {
            state.value = state.value.filterNot { it.id == id }
        }

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    @Test
    fun `type converters round-trip TransactionType and default safely`() {
        val converter = PlatitalkTypeConverters()
        assertEquals("GASTO", converter.fromTransactionType(TransactionType.GASTO))
        assertEquals("INGRESO", converter.fromTransactionType(TransactionType.INGRESO))
        assertEquals(TransactionType.INGRESO, converter.toTransactionType("INGRESO"))
        assertEquals(TransactionType.GASTO, converter.toTransactionType("UNKNOWN"))
    }

    @Test
    fun `entity mappers preserve all Transaction and Subscription fields including emojis`() {
        val tx = Transaction(
            id = 42,
            date = "2026-12-12",
            time = "12:56",
            type = TransactionType.GASTO,
            description = "Pan",
            category = "🍞",
            amount = 4500,
            currency = "COP",
            ignored = true,
            subscriptionId = 7
        )
        assertEquals(tx, tx.toEntity().toDomain())

        val sub = Subscription(
            id = 7,
            description = "Suscripción de torbox",
            category = "Suscripciones",
            amount = 10595,
            currency = "COP",
            dayOfMonth = 12,
            billingTime = "09:52",
            lastRegisteredMonth = "2026-12",
            active = true
        )
        assertEquals(sub, sub.toEntity().toDomain())
    }

    @Test
    fun `transaction repository orders reactive flow, deduplicates, and counts by date`() = runTest {
        val dao = InMemoryTransactionDao()
        val repo = TransactionRepositoryImpl(dao)

        repo.insert(
            Transaction(
                date = "2026-12-12",
                time = "09:52",
                type = TransactionType.GASTO,
                description = "Suscripción de torbox",
                category = "Suscripciones",
                amount = 10595
            )
        )
        repo.insert(
            Transaction(
                date = "2026-12-13",
                time = "12:00",
                type = TransactionType.GASTO,
                description = "Gasolina",
                category = "Transporte",
                amount = 16000
            )
        )

        val all = repo.observeAll().first()
        assertEquals(2, all.size)
        assertEquals("Gasolina", all[0].description)
        assertEquals("Suscripción de torbox", all[1].description)

        assertEquals(1, repo.countByDate("2026-12-13"))
        assertTrue(repo.existsDuplicate("2026-12-13", "12:00", 16000, "gasolina"))
        assertFalse(repo.existsDuplicate("2026-12-13", "12:00", 16000, "Almuerzo"))
        assertEquals(listOf("Suscripciones", "Transporte"), repo.observeDistinctCategories().first())
    }
}
