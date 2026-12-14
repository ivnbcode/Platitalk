package com.platitalk.app.ui.screens.charts

import com.platitalk.app.domain.model.ChartFocus
import com.platitalk.app.domain.model.ChartPeriod
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ChartsStatsTest {

    private val today = LocalDate.of(2026, 12, 13)

    private val sampleTransactions = listOf(
        Transaction(id = 1, date = "2026-12-13", time = "12:00", type = TransactionType.GASTO, description = "Gasolina", category = "Transporte", amount = 16_000),
        Transaction(id = 2, date = "2026-12-12", time = "14:39", type = TransactionType.INGRESO, description = "Subsidio", category = "Subsidios", amount = 117_000),
        Transaction(id = 3, date = "2026-12-12", time = "09:52", type = TransactionType.GASTO, description = "Torbox", category = "Suscripciones", amount = 10_595),
        Transaction(id = 4, date = "2026-12-12", time = "12:56", type = TransactionType.GASTO, description = "Pan", category = "🍞", amount = 4_500),
        Transaction(id = 5, date = "2026-12-01", time = "10:00", type = TransactionType.GASTO, description = "Ignorado", category = "Otros", amount = 500_000, ignored = true),
        Transaction(id = 6, date = "2026-12-05", time = "10:00", type = TransactionType.GASTO, description = "Mercado", category = "Mercado", amount = 45_000)
    )

    @Test
    fun `excludes ignored transactions from all chart totals and top expenses`() {
        val stats = ChartsViewModel.computeStats(
            allTransactions = sampleTransactions,
            period = ChartPeriod.ALL,
            focus = ChartFocus.EXPENSES,
            today = today
        )

        assertEquals(76_095L, stats.totalExpense)
        assertEquals(117_000L, stats.totalIncome)
        assertEquals(40_905L, stats.periodBalance)
        assertEquals("Mercado", stats.topExpenses.first().description)
        assertEquals("Mercado", stats.topCategory?.category)
    }

    @Test
    fun `filters by THREE_DAYS and TODAY accurately`() {
        val threeDays = ChartsViewModel.computeStats(
            allTransactions = sampleTransactions,
            period = ChartPeriod.THREE_DAYS,
            focus = ChartFocus.EXPENSES,
            today = today
        )
        assertEquals(31_095L, threeDays.totalExpense)
        assertEquals(117_000L, threeDays.totalIncome)

        val onlyToday = ChartsViewModel.computeStats(
            allTransactions = sampleTransactions,
            period = ChartPeriod.TODAY,
            focus = ChartFocus.EXPENSES,
            today = today
        )
        assertEquals(16_000L, onlyToday.totalExpense)
        assertEquals(0L, onlyToday.totalIncome)
        assertEquals(-16_000L, onlyToday.periodBalance)
    }

    @Test
    fun `computes cumulative flow points chronologically`() {
        val stats = ChartsViewModel.computeStats(
            allTransactions = sampleTransactions,
            period = ChartPeriod.ALL,
            focus = ChartFocus.FLOW,
            today = today
        )
        assertEquals(3, stats.flowPoints.size)
        assertEquals("2026-12-05", stats.flowPoints[0].date)
        assertEquals(-45_000L, stats.flowPoints[0].cumulativeBalance)
        assertEquals("2026-12-12", stats.flowPoints[1].date)
        assertEquals(56_905L, stats.flowPoints[1].cumulativeBalance)
        assertEquals("2026-12-13", stats.flowPoints[2].date)
        assertEquals(40_905L, stats.flowPoints[2].cumulativeBalance)
    }
}
