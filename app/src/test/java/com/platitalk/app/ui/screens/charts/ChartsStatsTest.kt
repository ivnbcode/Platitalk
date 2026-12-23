package com.platitalk.app.ui.screens.charts

import com.platitalk.app.domain.model.ChartFocus
import com.platitalk.app.domain.model.ChartPeriod
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ChartsStatsTest {

    private val today = LocalDate.of(2026, 12, 13)

    private val sampleTransactions = listOf(
        Transaction(id = 1, date = "2026-12-13", time = "12:00", type = TransactionType.GASTO, description = "Gasolina", category = "Transporte", amount = 16_000),
        Transaction(id = 2, date = "2026-12-12", time = "14:39", type = TransactionType.INGRESO, description = "Subsidio", category = "Subsidios", amount = 117_000),
        Transaction(id = 3, date = "2026-12-12", time = "09:52", type = TransactionType.GASTO, description = "Torbox", category = "Suscripciones", amount = 10_595),
        Transaction(id = 4, date = "2026-12-12", time = "12:56", type = TransactionType.GASTO, description = "Pan", category = "🍞", amount = 4_500),
        Transaction(id = 5, date = "2026-12-01", time = "10:00", type = TransactionType.GASTO, description = "Ignorado", category = "Otros", amount = 500_000, ignored = true),
        Transaction(id = 6, date = "2026-12-05", time = "10:00", type = TransactionType.GASTO, description = "Mercado", category = "Mercado", amount = 45_000),
        Transaction(id = 7, date = "2026-11-20", time = "18:00", type = TransactionType.INGRESO, description = "Pago nómina", category = "Salario", amount = 800_000),
        Transaction(id = 8, date = "2026-11-22", time = "11:00", type = TransactionType.GASTO, description = "Arriendo", category = "Hogar", amount = 500_000)
    )

    @Test
    fun `excludes ignored transactions from all chart totals and top expenses`() {
        val stats = ChartsViewModel.computeStats(
            allTransactions = sampleTransactions,
            period = ChartPeriod.ALL,
            focus = ChartFocus.EXPENSES,
            today = today
        )

        assertEquals(576_095L, stats.totalExpense)
        assertEquals(917_000L, stats.totalIncome)
        assertEquals(340_905L, stats.periodBalance)
        assertEquals("Arriendo", stats.topExpenses.first().description)
        assertEquals("Hogar", stats.topCategory?.category)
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
    fun `filters by MONTH and computes monthly summaries descending`() {
        val decStats = ChartsViewModel.computeStats(
            allTransactions = sampleTransactions,
            period = ChartPeriod.MONTH,
            focus = ChartFocus.EXPENSES,
            today = today,
            selectedMonth = YearMonth.of(2026, 12)
        )
        assertEquals(76_095L, decStats.totalExpense)
        assertEquals(117_000L, decStats.totalIncome)
        assertEquals(40_905L, decStats.periodBalance)
        assertEquals("Mercado", decStats.topCategory?.category)

        assertEquals(3, decStats.flowPoints.size)
        assertEquals("2026-12-05", decStats.flowPoints[0].date)
        assertEquals(-45_000L, decStats.flowPoints[0].cumulativeBalance)
        assertEquals("2026-12-12", decStats.flowPoints[1].date)
        assertEquals(56_905L, decStats.flowPoints[1].cumulativeBalance)
        assertEquals("2026-12-13", decStats.flowPoints[2].date)
        assertEquals(40_905L, decStats.flowPoints[2].cumulativeBalance)

        assertEquals(2, decStats.monthlySummaries.size)
        assertEquals(YearMonth.of(2026, 12), decStats.monthlySummaries[0].yearMonth)
        assertEquals(40_905L, decStats.monthlySummaries[0].net)
        assertEquals(YearMonth.of(2026, 11), decStats.monthlySummaries[1].yearMonth)
        assertEquals(300_000L, decStats.monthlySummaries[1].net)

        val novStats = ChartsViewModel.computeStats(
            allTransactions = sampleTransactions,
            period = ChartPeriod.MONTH,
            focus = ChartFocus.INCOME,
            today = today,
            selectedMonth = YearMonth.of(2026, 11)
        )
        assertEquals(800_000L, novStats.totalIncome)
        assertEquals(500_000L, novStats.totalExpense)
        assertEquals(300_000L, novStats.periodBalance)
        assertEquals("Salario", novStats.topCategory?.category)
    }
}
