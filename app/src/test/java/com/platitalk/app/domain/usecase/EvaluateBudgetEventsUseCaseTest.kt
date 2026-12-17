package com.platitalk.app.domain.usecase

import com.platitalk.app.domain.budget.BudgetCoachCopy
import com.platitalk.app.domain.model.BudgetAlertEvent
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.BudgetMacroCategory
import com.platitalk.app.domain.model.BudgetPreferencesState
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EvaluateBudgetEventsUseCaseTest {

    private fun tx(date: String, amount: Long, category: String = "Comida", type: TransactionType = TransactionType.GASTO) =
        Transaction(date = date, time = "12:00", type = type, description = category, category = category, amount = amount)

    @Test
    fun emitsZeroBudgetEventsBeforeUnlockAndUsesNeutralUpcomingBillCopy() {
        val today = LocalDate.of(2026, 5, 10)
        val shortHistory = listOf(tx("2026-05-05", 50_000L, "Comida"))
        val subs = listOf(Subscription(id = 1L, description = "Arriendo", category = "Servicios", amount = 900_000L, dayOfMonth = 11, active = true))

        val plan = EvaluateBudgetEventsUseCase.evaluatePure(
            transactions = shortHistory,
            subscriptions = subs,
            overrides = emptyMap(),
            prefs = BudgetPreferencesState(unlocked = false),
            today = today,
            includeUpcomingFixedBills = true
        )

        assertFalse(plan.newlyUnlocked)
        assertEquals(1, plan.events.size)
        val billEvent = plan.events.first() as BudgetAlertEvent.UpcomingFixedExpense
        assertFalse(billEvent.budgetUnlocked)
        val (_, body) = BudgetCoachCopy.upcomingFixedExpenseNotification(billEvent.subscription, billEvent.daysUntilDue, budgetUnlocked = false)
        assertFalse("Pre-unlock copy must never spoil budget/disponible real", body.contains("disponible real", ignoreCase = true))
    }

    @Test
    fun emitsSurpriseUnlockOnceWithoutFloodingThresholdAlerts() {
        val today = LocalDate.of(2026, 5, 10)
        val txs = (1..12).map { d ->
            tx("2026-04-${(d * 2).toString().padStart(2, '0')}", 20_000L, "Comida")
        } + tx("2026-05-05", 400_000L, "Comida")

        val plan = EvaluateBudgetEventsUseCase.evaluatePure(
            transactions = txs,
            subscriptions = emptyList(),
            overrides = emptyMap(),
            prefs = BudgetPreferencesState(unlocked = false),
            today = today,
            includeUpcomingFixedBills = false
        )

        assertTrue(plan.newlyUnlocked)
        assertEquals(1, plan.events.size)
        assertTrue(plan.events.first() is BudgetAlertEvent.SurpriseUnlocked)
    }

    @Test
    fun deduplicatesCategoryAndGlobalAlertsWithinSameMonth() {
        val today = LocalDate.of(2026, 5, 12)
        val txs = listOf(
            tx("2026-04-05", 200_000L, "Comida"),
            tx("2026-05-10", 250_000L, "Comida")
        )

        val firstPlan = EvaluateBudgetEventsUseCase.evaluatePure(
            transactions = txs,
            subscriptions = emptyList(),
            overrides = emptyMap(),
            prefs = BudgetPreferencesState(unlocked = true, highestTierNotified = 4),
            today = today,
            includeUpcomingFixedBills = false
        )
        assertTrue(firstPlan.events.any { it is BudgetAlertEvent.CategoryThresholdReached && it.isExceeded })
        assertTrue(firstPlan.events.any { it is BudgetAlertEvent.GlobalThresholdReached && it.isExceeded })

        // Re-running in the same month with recorded event keys emits ZERO duplicate alerts
        val secondPlan = EvaluateBudgetEventsUseCase.evaluatePure(
            transactions = txs,
            subscriptions = emptyList(),
            overrides = emptyMap(),
            prefs = BudgetPreferencesState(
                unlocked = true,
                highestTierNotified = 4,
                notifiedEventsMonth = "2026-05",
                notifiedEvents = firstPlan.newNotifiedEventKeys
            ),
            today = today,
            includeUpcomingFixedBills = false
        )
        assertTrue(secondPlan.events.isEmpty())
    }

    @Test
    fun emitsPreviousMonthVerdictOnceAtStartOfNewMonth() {
        val today = LocalDate.of(2026, 5, 2)
        val txs = listOf(
            tx("2026-03-10", 500_000L, "Comida"),
            tx("2026-04-10", 420_000L, "Comida") // beat 500k budget -> metGoal = true!
        )

        val plan = EvaluateBudgetEventsUseCase.evaluatePure(
            transactions = txs,
            subscriptions = emptyList(),
            overrides = emptyMap(),
            prefs = BudgetPreferencesState(unlocked = true, highestTierNotified = 4, coachTone = BudgetCoachTone.CON_CARACTER),
            today = today,
            includeUpcomingFixedBills = false
        )

        val verdictEvent = plan.events.filterIsInstance<BudgetAlertEvent.MonthClosedVerdict>().firstOrNull()
        assertTrue(verdictEvent != null)
        assertTrue(verdictEvent!!.verdict.metGoal)
        assertEquals("2026-04", plan.newVerdictMonthKey)
        assertEquals(BudgetMacroCategory.COMIDA_MERCADO, BudgetMacroCategory.fromRawCategory("Comida"))
    }
}
