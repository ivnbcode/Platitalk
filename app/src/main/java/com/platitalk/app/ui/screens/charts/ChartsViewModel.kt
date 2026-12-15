package com.platitalk.app.ui.screens.charts

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.platitalk.app.domain.model.CategoryBreakdown
import com.platitalk.app.domain.model.ChartFocus
import com.platitalk.app.domain.model.ChartPeriod
import com.platitalk.app.domain.model.ChartStats
import com.platitalk.app.domain.model.DailyComparison
import com.platitalk.app.domain.model.FlowPoint
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.repository.TransactionRepository
import com.platitalk.app.ui.theme.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

@Immutable
data class ChartsUiState(
    val period: ChartPeriod = ChartPeriod.ALL,
    val focus: ChartFocus = ChartFocus.EXPENSES,
    val stats: ChartStats = ChartStats(),
    val selectedCategory: String? = null,
    val selectedDayDate: String? = null,
    val selectedFlowDate: String? = null
)

@HiltViewModel
class ChartsViewModel @Inject constructor(
    transactionRepository: TransactionRepository
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(ChartPeriod.ALL)
    private val selectedFocus = MutableStateFlow(ChartFocus.EXPENSES)
    private val selectedCategory = MutableStateFlow<String?>(null)
    private val selectedDayDate = MutableStateFlow<String?>(null)
    private val selectedFlowDate = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ChartsUiState> = combine(
        transactionRepository.observeAll(),
        selectedPeriod,
        selectedFocus,
        selectedCategory,
        selectedDayDate,
        selectedFlowDate
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<Transaction>
        val period = values[1] as ChartPeriod
        val focus = values[2] as ChartFocus
        val cat = values[3] as String?
        val day = values[4] as String?
        val flowDay = values[5] as String?

        val stats = computeStats(all, period, focus)

        // Ensure selections remain valid when filters change
        val validCategory = cat?.takeIf { c -> stats.categoryBreakdowns.any { it.category == c } }
        val validDay = day?.takeIf { d -> stats.dailyComparisons.any { it.date == d } }
            ?: stats.dailyComparisons.lastOrNull()?.date
        val validFlowDay = flowDay?.takeIf { d -> stats.flowPoints.any { it.date == d } }
            ?: stats.flowPoints.lastOrNull()?.date

        ChartsUiState(
            period = period,
            focus = focus,
            stats = stats,
            selectedCategory = validCategory,
            selectedDayDate = validDay,
            selectedFlowDate = validFlowDay
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChartsUiState()
    )

    fun onPeriodSelected(period: ChartPeriod) {
        selectedPeriod.value = period
        selectedCategory.value = null
        selectedDayDate.value = null
        selectedFlowDate.value = null
    }

    fun onFocusSelected(focus: ChartFocus) {
        selectedFocus.value = focus
        selectedCategory.value = null
    }

    fun onCategorySelected(category: String?) {
        selectedCategory.value = if (selectedCategory.value == category) null else category
    }

    fun onDaySelected(date: String) {
        selectedDayDate.value = date
    }

    fun onFlowPointSelected(date: String) {
        selectedFlowDate.value = date
    }

    companion object {
        fun computeStats(
            allTransactions: List<Transaction>,
            period: ChartPeriod,
            focus: ChartFocus,
            today: LocalDate = LocalDate.now()
        ): ChartStats {
            // Strictly exclude ignored transactions from all analytics
            val active = allTransactions.filter { !it.ignored }

            val periodFiltered = active.filter { tx ->
                val txDate = runCatching { LocalDate.parse(tx.date) }.getOrNull() ?: return@filter false
                when (period) {
                    ChartPeriod.ALL -> true
                    ChartPeriod.THREE_DAYS -> !txDate.isBefore(today.minusDays(2)) && !txDate.isAfter(today)
                    ChartPeriod.TODAY -> txDate == today
                }
            }

            if (periodFiltered.isEmpty()) return ChartStats()

            val expenses = periodFiltered.filter { it.type == TransactionType.GASTO }
            val incomes = periodFiltered.filter { it.type == TransactionType.INGRESO }

            val totalExpense = expenses.sumOf { it.amount }
            val totalIncome = incomes.sumOf { it.amount }
            val periodBalance = totalIncome - totalExpense

            // Focus-dependent subset for KPIs & Donut
            val focusTransactions = when (focus) {
                ChartFocus.EXPENSES -> expenses
                ChartFocus.INCOME -> incomes
                ChartFocus.FLOW -> periodFiltered
            }

            val distinctDaysCount = focusTransactions.map { it.date }.distinct().size.coerceAtLeast(1)
            val dailyAverage = when (focus) {
                ChartFocus.EXPENSES -> totalExpense / distinctDaysCount
                ChartFocus.INCOME -> totalIncome / distinctDaysCount
                ChartFocus.FLOW -> periodBalance / distinctDaysCount
            }

            val largestTransaction = focusTransactions.maxByOrNull { it.amount }

            val donutSource = when (focus) {
                ChartFocus.INCOME -> incomes
                else -> expenses
            }
            val donutTotal = donutSource.sumOf { it.amount }.coerceAtLeast(1L)

            val categoryBreakdowns = donutSource
                .groupBy { it.category.ifBlank { "General" } }
                .entries
                .map { (cat, list) ->
                    val sum = list.sumOf { it.amount }
                    CategoryBreakdown(
                        category = cat,
                        totalAmount = sum,
                        percentage = (sum.toFloat() / donutTotal.toFloat()) * 100f,
                        transactions = list.sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.time })
                    )
                }
                .sortedByDescending { it.totalAmount }

            // Daily grouped comparison (sorted chronologically)
            val byDate = periodFiltered.groupBy { it.date }.toSortedMap()
            val dailyComparisons = byDate.map { (date, list) ->
                val dayIncome = list.filter { it.type == TransactionType.INGRESO }.sumOf { it.amount }
                val dayExpense = list.filter { it.type == TransactionType.GASTO }.sumOf { it.amount }
                DailyComparison(
                    date = date,
                    label = Formatters.formatShortDayLabel(date),
                    income = dayIncome,
                    expense = dayExpense
                )
            }

            // Cumulative flow points
            var runningBalance = 0L
            val flowPoints = dailyComparisons.map { day ->
                val net = day.income - day.expense
                runningBalance += net
                FlowPoint(
                    date = day.date,
                    label = day.label,
                    netChange = net,
                    cumulativeBalance = runningBalance
                )
            }

            val topExpenses = expenses
                .sortedByDescending { it.amount }
                .take(5)

            return ChartStats(
                totalIncome = totalIncome,
                totalExpense = totalExpense,
                periodBalance = periodBalance,
                dailyAverage = dailyAverage,
                largestTransaction = largestTransaction,
                topCategory = categoryBreakdowns.firstOrNull(),
                categoryBreakdowns = categoryBreakdowns,
                dailyComparisons = dailyComparisons,
                flowPoints = flowPoints,
                topExpenses = topExpenses
            )
        }
    }
}
