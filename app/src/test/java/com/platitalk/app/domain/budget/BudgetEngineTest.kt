package com.platitalk.app.domain.budget

import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.BudgetConfidenceTier
import com.platitalk.app.domain.model.BudgetMacroCategory
import com.platitalk.app.domain.model.BudgetOverrideKeys
import com.platitalk.app.domain.model.BudgetStatus
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BudgetEngineTest {

    private fun tx(
        date: String,
        amount: Long,
        category: String = "Comida",
        type: TransactionType = TransactionType.GASTO,
        ignored: Boolean = false
    ) = Transaction(
        date = date,
        time = "12:00",
        type = type,
        description = category,
        category = category,
        amount = amount,
        ignored = ignored
    )

    @Test
    fun remainsLockedBefore30DaysOrInsufficientActiveDays() {
        val today = LocalDate.of(2026, 5, 20)
        // Only 15 days span
        val shortHistory = (1..15).map { d ->
            tx(date = "2026-05-${d.toString().padStart(2, '0')}", amount = 15_000L)
        }
        val shortReport = BudgetEngine.evaluateConfidence(shortHistory, emptyList(), today = today)
        assertFalse(shortReport.unlocked)
        assertEquals(BudgetConfidenceTier.LOCKED, shortReport.tier)

        // 40 days span, but only 3 transactions (lazy/empty history)
        val sparseHistory = listOf(
            tx(date = "2026-04-05", amount = 20_000L),
            tx(date = "2026-04-20", amount = 20_000L),
            tx(date = "2026-05-15", amount = 20_000L)
        )
        val sparseReport = BudgetEngine.evaluateConfidence(sparseHistory, emptyList(), today = today)
        assertFalse(sparseReport.unlocked)
    }

    @Test
    fun unlocksAfterFirstFullMonthWithConsistentActivity() {
        val today = LocalDate.of(2026, 5, 10)
        val aprilTxs = (1..14).map { d ->
            tx(date = "2026-04-${(d * 2).toString().padStart(2, '0')}", amount = 20_000L, category = "Comida")
        } + tx(date = "2026-04-01", amount = 2_500_000L, category = "Salario", type = TransactionType.INGRESO)

        val report = BudgetEngine.evaluateConfidence(aprilTxs, emptyList(), today = today)
        assertTrue(report.unlocked)
        assertTrue(report.score >= BudgetConfidenceTier.CALIBRATING.minScore)
        assertEquals(BudgetConfidenceTier.CALIBRATING, report.tier)
    }

    @Test
    fun confidenceReachesMasterWithSixConsistentMonthsAndCoverage() {
        val today = LocalDate.of(2026, 7, 20)
        val txs = mutableListOf<Transaction>()
        for (month in 1..6) {
            val ym = "2026-${month.toString().padStart(2, '0')}"
            txs += tx(date = "$ym-01", amount = 3_000_000L, category = "Salario", type = TransactionType.INGRESO)
            for (day in 1..18) {
                txs += tx(date = "$ym-${day.toString().padStart(2, '0')}", amount = 25_000L, category = "Comida")
            }
        }
        // Active days in current month too
        for (day in 1..19) {
            txs += tx(date = "2026-07-${day.toString().padStart(2, '0')}", amount = 25_000L, category = "Comida")
        }
        val subs = listOf(
            Subscription(id = 1L, description = "Internet", category = "Servicios", amount = 100_000L, dayOfMonth = 25, active = true)
        )

        val report = BudgetEngine.evaluateConfidence(txs, subs, today = today)
        assertTrue(report.unlocked)
        assertEquals(BudgetConfidenceTier.MASTER, report.tier)
        assertTrue("Expected score >= 93, got ${report.score}", report.score >= 93)
    }

    @Test
    fun medianFiltersOutExtremeOutlierAtThreePlusMonths() {
        val today = LocalDate.of(2026, 5, 10)
        // 3 completed months for Gustos y Ocio:
        // Feb: 100k, Mar: 100k, Apr: 1,500k (one-off TV purchase outlier!)
        // Median should stay at 100k, NOT ~566k average!
        val txs = listOf(
            tx("2026-02-05", 100_000L, "Entretenimiento"),
            tx("2026-03-05", 100_000L, "Entretenimiento"),
            tx("2026-04-05", 1_500_000L, "Tecnología"),
            tx("2026-02-01", 3_000_000L, "Salario", TransactionType.INGRESO),
            tx("2026-03-01", 3_000_000L, "Salario", TransactionType.INGRESO),
            tx("2026-04-01", 3_000_000L, "Salario", TransactionType.INGRESO),
            tx("2026-05-02", 50_000L, "Entretenimiento")
        )

        val snapshot = BudgetEngine.computeMonthlySnapshot(
            allTransactions = txs,
            subscriptions = emptyList(),
            today = today,
            alreadyUnlocked = true
        )
        val gustos = snapshot.categories.first { it.macroCategory == BudgetMacroCategory.GUSTOS_OCIO }
        assertEquals(100_000L, gustos.suggestedLimit)
    }

    @Test
    fun activeSubscriptionsActAsFloorAndDeductPendingFromAvailableToSpend() {
        val today = LocalDate.of(2026, 5, 10)
        val txs = listOf(
            tx("2026-04-01", 2_000_000L, "Salario", TransactionType.INGRESO),
            tx("2026-04-10", 200_000L, "Servicios"),
            tx("2026-05-01", 2_000_000L, "Salario", TransactionType.INGRESO),
            tx("2026-05-05", 300_000L, "Comida"),
            // Unregistered adjustment must NOT create a category limit in Deudas y Varios
            tx("2026-04-15", 150_000L, BudgetMacroCategory.UNREGISTERED_EXPENSE_CATEGORY)
        )
        val subs = listOf(
            Subscription(
                id = 1L,
                description = "Arriendo",
                category = "Servicios",
                amount = 800_000L,
                dayOfMonth = 20, // pending!
                lastRegisteredMonth = "2026-04",
                active = true
            )
        )

        val snapshot = BudgetEngine.computeMonthlySnapshot(
            allTransactions = txs,
            subscriptions = subs,
            customOverrides = mapOf(BudgetOverrideKeys.SAVINGS_GOAL to 200_000L),
            today = today,
            alreadyUnlocked = true
        )

        val vivienda = snapshot.categories.first { it.macroCategory == BudgetMacroCategory.VIVIENDA_FIJOS }
        assertEquals(800_000L, vivienda.suggestedLimit)
        assertEquals(800_000L, vivienda.fixedExpensesFloor)

        // Available = 2,000,000 income - 300,000 spent - 800,000 pending fixed - 200,000 savings = 700,000
        assertEquals(700_000L, snapshot.availableToSpend.availableTotal)
        assertEquals(800_000L, snapshot.availableToSpend.pendingFixedExpenses)
        assertEquals(200_000L, snapshot.availableToSpend.savingsGoal)
        assertTrue(snapshot.availableToSpend.availablePerWeek in 200_000L..250_000L)
    }

    @Test
    fun detectsWarningAndExceededStatusesAndUpcomingFixedBills() {
        val today = LocalDate.of(2026, 5, 10)
        val txs = listOf(
            tx("2026-04-05", 200_000L, "Comida"),
            tx("2026-05-05", 240_000L, "Comida")
        )
        val subs = listOf(
            Subscription(id = 10L, description = "Internet", category = "Servicios", amount = 90_000L, dayOfMonth = 11, active = true),
            Subscription(id = 11L, description = "Netflix", category = "Suscripciones", amount = 30_000L, dayOfMonth = 25, active = true)
        )

        val snapshot = BudgetEngine.computeMonthlySnapshot(
            allTransactions = txs,
            subscriptions = subs,
            coachTone = BudgetCoachTone.CON_CARACTER,
            today = today,
            alreadyUnlocked = true
        )
        val comida = snapshot.categories.first { it.macroCategory == BudgetMacroCategory.COMIDA_MERCADO }
        assertEquals(BudgetStatus.EXCEEDED, comida.status)

        val upcoming = BudgetEngine.findUpcomingFixedExpenses(subs, today = today, lookAheadDays = 2)
        assertEquals(1, upcoming.size)
        assertEquals("Internet", upcoming.first().first.description)
        assertEquals(1, upcoming.first().second)
    }
}
