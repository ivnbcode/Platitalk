package com.platitalk.app.data.backup

import com.platitalk.app.domain.model.AppThemeMode
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.BudgetPreferencesState
import com.platitalk.app.domain.model.GlassIntensity
import com.platitalk.app.domain.model.ReminderConfig
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.charset.StandardCharsets

class BackupEngineTest {

    private fun samplePayload(): BackupPayload = BackupPayload(
        transactions = listOf(
            Transaction(
                id = 10L,
                date = "2026-12-13",
                time = "12:00",
                type = TransactionType.GASTO,
                description = "Panadería \"La Esquina\" 🍞",
                category = "🍞",
                amount = 16000L,
                currency = "COP",
                ignored = false,
                subscriptionId = null,
                createdAt = 1700000001000L
            ),
            Transaction(
                id = 11L,
                date = "2026-12-12",
                time = "09:00",
                type = TransactionType.GASTO,
                description = "Suscripción Torbox",
                category = "Suscripciones",
                amount = 10595L,
                currency = "COP",
                ignored = true,
                subscriptionId = 5L,
                createdAt = 1700000002000L
            )
        ),
        subscriptions = listOf(
            Subscription(
                id = 5L,
                description = "Suscripción Torbox",
                category = "Suscripciones",
                amount = 10595L,
                currency = "COP",
                dayOfMonth = 12,
                billingTime = "09:00",
                lastRegisteredMonth = "2026-12",
                active = true,
                createdAt = 1700000000000L
            )
        ),
        budgetOverrides = listOf(
            BackupBudgetOverride(
                categoryKey = "comida",
                customLimitAmount = 450000L,
                updatedAt = 1700000003000L
            )
        ),
        preferences = UserPreferences(
            themeMode = AppThemeMode.GRAFITO,
            glassIntensity = GlassIntensity.SUTIL,
            reduceTransparency = true,
            hapticsEnabled = false,
            reminderConfig = ReminderConfig(
                enabled = true,
                times = listOf("08:30", "20:00"),
                daysOfWeek = setOf(1, 2, 3, 4, 5),
                smartModeOnlyIfNoEntriesToday = false,
                quickReplyEnabled = true
            ),
            budget = BudgetPreferencesState(
                unlocked = true,
                unlockCelebrated = true,
                highestTierNotified = 2,
                coachTone = BudgetCoachTone.SUAVE,
                notificationsEnabled = true,
                notifiedEventsMonth = "2026-12",
                notifiedEvents = setOf("cat_comida_80"),
                lastVerdictMonth = "2026-11"
            )
        )
    )

    @Test
    fun `encrypted backup round-trip preserves all entities, relations, emojis, and preferences`() {
        val original = samplePayload()
        val password = "mi-clave-segura-2026".toCharArray()

        val bytes = BackupSerializer.encode(
            payload = original,
            appVersionName = "1.7.0",
            appVersionCode = 15,
            dbSchemaVersion = 2,
            createdAtEpochMs = 1766160000000L,
            password = password,
            pbkdf2Iterations = BackupCrypto.MIN_PBKDF2_ITERATIONS
        )

        val inspected = BackupSerializer.inspect(bytes)
        assertTrue(inspected is BackupInspection.NeedsPassword)
        val needsPassword = inspected as BackupInspection.NeedsPassword
        assertTrue(needsPassword.header.encrypted)
        assertEquals("1.7.0", needsPassword.header.appVersionName)

        val decrypted = BackupSerializer.decrypt(bytes, "mi-clave-segura-2026".toCharArray())
        assertEquals(original.transactions, decrypted.payload.transactions)
        assertEquals(original.subscriptions, decrypted.payload.subscriptions)
        assertEquals(original.budgetOverrides, decrypted.payload.budgetOverrides)
        assertEquals(original.preferences, decrypted.payload.preferences)
    }

    @Test
    fun `wrong password or tampered ciphertext fails cleanly with WrongPassword`() {
        val bytes = BackupSerializer.encode(
            payload = samplePayload(),
            appVersionName = "1.7.0",
            appVersionCode = 15,
            dbSchemaVersion = 2,
            password = "clave-correcta".toCharArray(),
            pbkdf2Iterations = BackupCrypto.MIN_PBKDF2_ITERATIONS
        )

        try {
            BackupSerializer.decrypt(bytes, "clave-incorrecta".toCharArray())
            fail("Expected BackupException.WrongPassword")
        } catch (_: BackupException.WrongPassword) {
            // expected
        }

        // Flip a byte in the ciphertext
        val tampered = bytes.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
        try {
            BackupSerializer.decrypt(tampered, "clave-correcta".toCharArray())
            fail("Expected BackupException.WrongPassword on tampered ciphertext")
        } catch (_: BackupException.WrongPassword) {
            // expected
        }
    }

    @Test
    fun `unencrypted backup verifies SHA-256 and detects tampering`() {
        val original = samplePayload()
        val bytes = BackupSerializer.encode(
            payload = original,
            appVersionName = "1.7.0",
            appVersionCode = 15,
            dbSchemaVersion = 2,
            password = null
        )

        val inspected = BackupSerializer.inspect(bytes)
        assertTrue(inspected is BackupInspection.Ready)
        val ready = inspected as BackupInspection.Ready
        assertFalse(ready.header.encrypted)
        assertEquals(original.transactions.size, ready.payload.transactions.size)
        assertEquals(original.subscriptions.size, ready.payload.subscriptions.size)
        assertNotNull(ready.payload.preferences)

        val corrupted = bytes.copyOf()
        corrupted[corrupted.lastIndex] = (corrupted[corrupted.lastIndex].toInt() xor 0x0F).toByte()
        try {
            BackupSerializer.inspect(corrupted)
            fail("Expected CorruptedData when SHA-256 fails")
        } catch (_: BackupException.CorruptedData) {
            // expected
        }
    }

    @Test
    fun `rejects invalid magic bytes and unsupported future version`() {
        try {
            BackupSerializer.inspect("NOT_A_BACKUP".toByteArray(StandardCharsets.UTF_8))
            fail("Expected InvalidFormat")
        } catch (_: BackupException.InvalidFormat) {
            // expected
        }

        val futureHeader = byteArrayOf('P'.code.toByte(), 'T'.code.toByte(), 'K'.code.toByte(), 'B'.code.toByte(), 99, 0, 0, 0, 0, 2, '{'.code.toByte(), '}'.code.toByte())
        try {
            BackupSerializer.inspect(futureHeader)
            fail("Expected UnsupportedVersion")
        } catch (_: BackupException.UnsupportedVersion) {
            // expected
        }
    }

    @Test
    fun `planMerge deduplicates transactions and subscriptions and remaps subscriptionIds`() {
        val existingSub = Subscription(id = 1L, description = "Internet", amount = 80000L, dayOfMonth = 5)
        val existingTx = Transaction(
            id = 100L,
            date = "2026-12-05",
            time = "09:00",
            type = TransactionType.GASTO,
            description = "Internet",
            category = "Servicios",
            amount = 80000L,
            subscriptionId = 1L
        )

        val incomingSubs = listOf(
            Subscription(id = 50L, description = "Internet", amount = 80000L, dayOfMonth = 5), // duplicate of existing id=1
            Subscription(id = 51L, description = "Gimnasio", amount = 95000L, dayOfMonth = 15) // new
        )
        val incomingTxs = listOf(
            Transaction(
                id = 200L,
                date = "2026-12-05",
                time = "09:00",
                type = TransactionType.GASTO,
                description = "Internet",
                category = "Servicios",
                amount = 80000L,
                subscriptionId = 50L
            ), // duplicate
            Transaction(
                id = 201L,
                date = "2026-11-05",
                time = "09:00",
                type = TransactionType.GASTO,
                description = "Internet",
                category = "Servicios",
                amount = 80000L,
                subscriptionId = 50L
            ), // new tx linked to existing sub 1
            Transaction(
                id = 202L,
                date = "2026-12-15",
                time = "09:00",
                type = TransactionType.GASTO,
                description = "Gimnasio",
                category = "Salud",
                amount = 95000L,
                subscriptionId = 51L
            ) // new tx linked to newly inserted sub at index 0
        )

        val plan = BackupManager.planMerge(
            existingTransactions = listOf(existingTx),
            existingSubscriptions = listOf(existingSub),
            incomingTransactions = incomingTxs,
            incomingSubscriptions = incomingSubs
        )

        assertEquals(1, plan.subscriptionsToInsert.size)
        assertEquals("Gimnasio", plan.subscriptionsToInsert[0].description)
        assertEquals(1, plan.subscriptionsSkipped)
        assertEquals(1L, plan.oldSubIdToExistingId[50L])
        assertEquals(0, plan.oldSubIdToNewIndex[51L])
        assertEquals(2, plan.transactionsToInsert.size)
        assertEquals(1, plan.transactionsSkipped)
    }
}
