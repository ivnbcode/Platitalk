package com.platitalk.app.domain.usecase

import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.repository.SubscriptionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProcessSubscriptionsUseCaseTest {

    private class FakeSubscriptionRepository(
        initial: List<Subscription> = emptyList()
    ) : SubscriptionRepository {
        val subs = initial.toMutableList()
        val insertedTransactions = mutableListOf<Transaction>()
        private var nextTxId = 1L

        override fun observeAll(): Flow<List<Subscription>> = MutableStateFlow(subs.toList())
        override suspend fun getAllSnapshot(): List<Subscription> = subs.toList()
        override suspend fun getActiveSubscriptions(): List<Subscription> = subs.filter { it.active }
        override suspend fun getById(id: Long): Subscription? = subs.firstOrNull { it.id == id }
        override suspend fun insert(subscription: Subscription): Long {
            val id = (subs.maxOfOrNull { it.id } ?: 0L) + 1L
            subs += subscription.copy(id = id)
            return id
        }
        override suspend fun update(subscription: Subscription) {
            val idx = subs.indexOfFirst { it.id == subscription.id }
            if (idx >= 0) subs[idx] = subscription
        }
        override suspend fun delete(subscription: Subscription) {
            subs.removeIf { it.id == subscription.id }
        }
        override suspend fun deleteById(id: Long) {
            subs.removeIf { it.id == id }
        }
        override suspend fun registerSubscriptionTransactionAtomically(
            subscriptionId: Long,
            registeredMonth: String,
            transaction: Transaction
        ): Long {
            val idx = subs.indexOfFirst { it.id == subscriptionId }
            if (idx < 0) return -1L
            val sub = subs[idx]
            if (!sub.active || sub.lastRegisteredMonth == registeredMonth) return -1L
            val id = nextTxId++
            insertedTransactions += transaction.copy(id = id)
            subs[idx] = sub.copy(lastRegisteredMonth = registeredMonth)
            return id
        }
    }

    @Test
    fun `registers due subscription on billing day and prevents duplicate in same month`() = runTest {
        val repo = FakeSubscriptionRepository(
            listOf(
                Subscription(
                    id = 1,
                    description = "Suscripción de torbox",
                    amount = 10_595,
                    dayOfMonth = 12,
                    billingTime = "09:52"
                )
            )
        )
        val useCase = ProcessSubscriptionsUseCase(repo)

        val firstRun = useCase(today = LocalDate.of(2026, 12, 12))
        assertEquals(1, firstRun.size)
        assertEquals("2026-12-12", firstRun[0].transaction.date)
        assertEquals("09:52", firstRun[0].transaction.time)
        assertEquals(TransactionType.GASTO, firstRun[0].transaction.type)
        assertEquals(10_595L, firstRun[0].transaction.amount)
        assertEquals("2026-12", repo.getById(1)?.lastRegisteredMonth)

        // Running again on Dec 15 must NOT create a duplicate
        val secondRun = useCase(today = LocalDate.of(2026, 12, 15))
        assertTrue(secondRun.isEmpty())
        assertEquals(1, repo.insertedTransactions.size)
    }

    @Test
    fun `clamps day 31 to February 28 in non-leap year 2026`() = runTest {
        val repo = FakeSubscriptionRepository(
            listOf(
                Subscription(id = 1, description = "Gimnasio", amount = 90_000, dayOfMonth = 31)
            )
        )
        val useCase = ProcessSubscriptionsUseCase(repo)

        // Feb 27 is not due yet
        assertTrue(useCase(today = LocalDate.of(2026, 2, 27)).isEmpty())

        // Feb 28 triggers effectiveDay = 28
        val due = useCase(today = LocalDate.of(2026, 2, 28))
        assertEquals(1, due.size)
        assertEquals("2026-02-28", due[0].transaction.date)
        assertEquals("2026-02", repo.getById(1)?.lastRegisteredMonth)
    }

    @Test
    fun `clamps day 31 to February 29 in leap year 2028`() = runTest {
        val repo = FakeSubscriptionRepository(
            listOf(
                Subscription(id = 1, description = "Cloud", amount = 15_000, dayOfMonth = 31)
            )
        )
        val useCase = ProcessSubscriptionsUseCase(repo)

        assertTrue(useCase(today = LocalDate.of(2028, 2, 28)).isEmpty())

        val due = useCase(today = LocalDate.of(2028, 2, 29))
        assertEquals(1, due.size)
        assertEquals("2028-02-29", due[0].transaction.date)
    }

    @Test
    fun `clamps day 31 to April 30`() = runTest {
        val repo = FakeSubscriptionRepository(
            listOf(
                Subscription(id = 1, description = "Internet", amount = 80_000, dayOfMonth = 31)
            )
        )
        val useCase = ProcessSubscriptionsUseCase(repo)

        val due = useCase(today = LocalDate.of(2026, 4, 30))
        assertEquals(1, due.size)
        assertEquals("2026-04-30", due[0].transaction.date)
    }

    @Test
    fun `does not register before billing day`() = runTest {
        val repo = FakeSubscriptionRepository(
            listOf(
                Subscription(id = 1, description = "Spotify", amount = 17_900, dayOfMonth = 20)
            )
        )
        val useCase = ProcessSubscriptionsUseCase(repo)

        val result = useCase(today = LocalDate.of(2026, 12, 19))
        assertTrue(result.isEmpty())
    }

    @Test
    fun `skips paused subscriptions`() = runTest {
        val repo = FakeSubscriptionRepository(
            listOf(
                Subscription(id = 1, description = "Netflix", amount = 28_000, dayOfMonth = 1, active = false)
            )
        )
        val useCase = ProcessSubscriptionsUseCase(repo)

        val result = useCase(today = LocalDate.of(2026, 12, 15))
        assertTrue(result.isEmpty())
    }

    @Test
    fun `registers again automatically in the following month`() = runTest {
        val repo = FakeSubscriptionRepository(
            listOf(
                Subscription(
                    id = 1,
                    description = "Torbox",
                    amount = 10_595,
                    dayOfMonth = 12,
                    lastRegisteredMonth = "2026-11"
                )
            )
        )
        val useCase = ProcessSubscriptionsUseCase(repo)

        val dec = useCase(today = LocalDate.of(2026, 12, 14))
        assertEquals(1, dec.size)
        assertEquals("2026-12-12", dec[0].transaction.date)

        val jan = useCase(today = LocalDate.of(2027, 1, 12))
        assertEquals(1, jan.size)
        assertEquals("2027-01-12", jan[0].transaction.date)
        assertEquals(2, repo.insertedTransactions.size)
    }
}
