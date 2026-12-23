package com.platitalk.app.domain.model

import java.time.YearMonth

enum class ChartPeriod(val label: String) {
    MONTH("Mes"),
    ALL("Todo"),
    THREE_DAYS("3 días"),
    TODAY("Hoy")
}

enum class ChartFocus(val label: String) {
    EXPENSES("Gastos"),
    INCOME("Ingresos")
}

data class CategoryBreakdown(
    val category: String,
    val totalAmount: Long,
    val percentage: Float,
    val transactions: List<Transaction>
)

data class DailyComparison(
    val date: String, // YYYY-MM-DD
    val label: String, // e.g., "12 dic"
    val income: Long,
    val expense: Long
)

data class FlowPoint(
    val date: String,
    val label: String,
    val netChange: Long,
    val cumulativeBalance: Long
)

data class MonthlySummary(
    val yearMonth: YearMonth,
    val label: String, // e.g., "Diciembre 2026"
    val income: Long,
    val expense: Long,
    val net: Long
)

data class ChartStats(
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val periodBalance: Long = 0L,
    val dailyAverage: Long = 0L,
    val largestTransaction: Transaction? = null,
    val topCategory: CategoryBreakdown? = null,
    val categoryBreakdowns: List<CategoryBreakdown> = emptyList(),
    val dailyComparisons: List<DailyComparison> = emptyList(),
    val flowPoints: List<FlowPoint> = emptyList(),
    val monthlySummaries: List<MonthlySummary> = emptyList(),
    val topExpenses: List<Transaction> = emptyList()
)
