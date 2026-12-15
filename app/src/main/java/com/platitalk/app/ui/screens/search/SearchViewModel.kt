package com.platitalk.app.ui.screens.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionFilter
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.nlp.AmountParser
import com.platitalk.app.domain.repository.TransactionRepository
import com.platitalk.app.ui.screens.home.DayTransactionGroup
import com.platitalk.app.ui.theme.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@Immutable
data class SearchUiState(
    val query: String = "",
    val filter: TransactionFilter = TransactionFilter.ALL,
    val selectedCategory: String? = null,
    val categories: List<String> = emptyList(),
    val groupedResults: List<DayTransactionGroup> = emptyList(),
    val matchCount: Int = 0,
    val matchedNetTotal: Long = 0L,
    val matchedIncomeTotal: Long = 0L,
    val matchedExpenseTotal: Long = 0L
) {
    val hasActiveCriteria: Boolean
        get() = query.isNotBlank() || selectedCategory != null || filter != TransactionFilter.ALL
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    transactionRepository: TransactionRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(TransactionFilter.ALL)
    private val selectedCategoryFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SearchUiState> = combine(
        transactionRepository.observeAll(),
        transactionRepository.observeDistinctCategories(),
        queryFlow,
        filterFlow,
        selectedCategoryFlow
    ) { all, categories, query, filter, selectedCategory ->
        val validCategory = selectedCategory?.takeIf { it in categories }
        val matched = filterTransactions(
            all = all,
            query = query,
            filter = filter,
            selectedCategory = validCategory
        )

        val incomeTotal = matched
            .filter { it.type == TransactionType.INGRESO }
            .sumOf { it.amount }
        val expenseTotal = matched
            .filter { it.type == TransactionType.GASTO }
            .sumOf { it.amount }

        val groups = matched
            .groupBy { it.date }
            .entries
            .sortedByDescending { it.key }
            .map { (date, list) ->
                val dayNet = list.sumOf { tx ->
                    if (tx.type == TransactionType.INGRESO) tx.amount else -tx.amount
                }
                DayTransactionGroup(date = date, transactions = list, dayNet = dayNet)
            }

        SearchUiState(
            query = query,
            filter = filter,
            selectedCategory = validCategory,
            categories = categories,
            groupedResults = groups,
            matchCount = matched.size,
            matchedNetTotal = incomeTotal - expenseTotal,
            matchedIncomeTotal = incomeTotal,
            matchedExpenseTotal = expenseTotal
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState()
    )

    fun onQueryChanged(value: String) {
        queryFlow.value = value
    }

    fun onFilterSelected(filter: TransactionFilter) {
        filterFlow.value = filter
    }

    fun onCategoryToggled(category: String?) {
        selectedCategoryFlow.value = if (selectedCategoryFlow.value == category) null else category
    }

    fun clearAll() {
        queryFlow.value = ""
        filterFlow.value = TransactionFilter.ALL
        selectedCategoryFlow.value = null
    }

    companion object {
        fun filterTransactions(
            all: List<Transaction>,
            query: String,
            filter: TransactionFilter,
            selectedCategory: String?
        ): List<Transaction> {
            val byType = when (filter) {
                TransactionFilter.ALL -> all.filter { !it.ignored }
                TransactionFilter.EXPENSES -> all.filter { !it.ignored && it.type == TransactionType.GASTO }
                TransactionFilter.INCOME -> all.filter { !it.ignored && it.type == TransactionType.INGRESO }
                TransactionFilter.IGNORED -> all.filter { it.ignored }
            }

            val byCategory = if (selectedCategory.isNullOrBlank()) {
                byType
            } else {
                byType.filter { it.category.equals(selectedCategory, ignoreCase = true) }
            }

            val normalizedQuery = AmountParser.stripAccents(query.trim().lowercase())
            if (normalizedQuery.isEmpty()) return byCategory

            val tokens = normalizedQuery.split(Regex("\\s+")).filter { it.isNotEmpty() }

            return byCategory.filter { tx ->
                val haystack = buildString {
                    append(AmountParser.stripAccents(tx.description.lowercase())).append(' ')
                    append(AmountParser.stripAccents(tx.category.lowercase())).append(' ')
                    append(tx.category.lowercase()).append(' ')
                    append(tx.date).append(' ')
                    append(AmountParser.stripAccents(Formatters.formatShortDayLabel(tx.date).lowercase())).append(' ')
                    append(tx.time).append(' ')
                    append(tx.amount.toString()).append(' ')
                    append(Formatters.formatAmount(tx.amount).lowercase()).append(' ')
                    append(tx.type.csvLabel.lowercase())
                }
                tokens.all { token ->
                    val cleanedNumeric = token.replace(".", "").replace(",", "").replace("$", "")
                    haystack.contains(token) ||
                        (cleanedNumeric.length >= 2 && cleanedNumeric.all { it.isDigit() } && tx.amount.toString().contains(cleanedNumeric))
                }
            }
        }
    }
}
