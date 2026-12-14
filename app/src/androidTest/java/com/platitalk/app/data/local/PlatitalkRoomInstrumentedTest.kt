package com.platitalk.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.platitalk.app.data.repository.SubscriptionRepositoryImpl
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PlatitalkRoomInstrumentedTest {

    private lateinit var db: PlatitalkDatabase
    private lateinit var txDao: TransactionDao
    private lateinit var subDao: SubscriptionDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PlatitalkDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        txDao = db.transactionDao()
        subDao = db.subscriptionDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun transactionAndSubscriptionDaosWorkAtomically() = runTest {
        val subId = subDao.insert(
            SubscriptionEntity(
                description = "Torbox",
                category = "Suscripciones",
                amount = 10595,
                dayOfMonth = 12,
                billingTime = "09:00",
                active = true
            )
        )
        val repo = SubscriptionRepositoryImpl(db, subDao, txDao)
        val tx = Transaction(
            date = "2026-12-12",
            time = "09:00",
            type = TransactionType.GASTO,
            description = "Torbox",
            category = "Suscripciones",
            amount = 10595,
            subscriptionId = subId
        )

        val inserted = repo.registerSubscriptionTransactionAtomically(subId, "2026-12", tx)
        assertTrue(inserted > 0L)
        assertEquals(-1L, repo.registerSubscriptionTransactionAtomically(subId, "2026-12", tx))
        assertEquals(1, txDao.observeAll().first().size)
    }
}
