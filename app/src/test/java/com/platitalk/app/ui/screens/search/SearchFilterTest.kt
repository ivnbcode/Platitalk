package com.platitalk.app.ui.screens.search

import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionFilter
import com.platitalk.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchFilterTest {

    private val sample = listOf(
        Transaction(id = 1, date = "2026-12-14", time = "21:24", type = TransactionType.GASTO, description = "Salchicha ranchera", category = "Comida", amount = 20_000),
        Transaction(id = 2, date = "2026-12-13", time = "12:00", type = TransactionType.GASTO, description = "Gasolina", category = "Transporte", amount = 16_000),
        Transaction(id = 3, date = "2026-12-12", time = "14:39", type = TransactionType.INGRESO, description = "Subsidio caja de compensación", category = "Subsidios", amount = 117_000),
        Transaction(id = 4, date = "2026-12-12", time = "12:56", type = TransactionType.GASTO, description = "Pan", category = "🍞", amount = 4_500),
        Transaction(id = 5, date = "2026-12-11", time = "09:00", type = TransactionType.GASTO, description = "Transferencia interna", category = "Transferencias", amount = 50_000, ignored = true)
    )

    @Test
    fun `matches accent-insensitive description and multi-token queries`() {
        val byAccent = SearchViewModel.filterTransactions(sample, "compensacion", TransactionFilter.ALL, null)
        assertEquals(1, byAccent.size)
        assertEquals(3L, byAccent.first().id)

        val multi = SearchViewModel.filterTransactions(sample, "salchicha 20000", TransactionFilter.ALL, null)
        assertEquals(1, multi.size)
        assertEquals(1L, multi.first().id)
    }

    @Test
    fun `matches formatted amount, emoji category, and date`() {
        val byAmount = SearchViewModel.filterTransactions(sample, "16.000", TransactionFilter.ALL, null)
        assertEquals(1, byAmount.size)
        assertEquals(2L, byAmount.first().id)

        val byEmoji = SearchViewModel.filterTransactions(sample, "🍞", TransactionFilter.ALL, null)
        assertEquals(1, byEmoji.size)
        assertEquals(4L, byEmoji.first().id)

        val byDate = SearchViewModel.filterTransactions(sample, "2026-12-12", TransactionFilter.ALL, null)
        assertEquals(2, byDate.size)
    }

    @Test
    fun `respects type filter, category chip, and ignored filter`() {
        val onlyIncome = SearchViewModel.filterTransactions(sample, "", TransactionFilter.INCOME, null)
        assertEquals(1, onlyIncome.size)
        assertEquals(3L, onlyIncome.first().id)

        val byCategoryChip = SearchViewModel.filterTransactions(sample, "", TransactionFilter.ALL, "Comida")
        assertEquals(1, byCategoryChip.size)
        assertEquals(1L, byCategoryChip.first().id)

        val onlyIgnored = SearchViewModel.filterTransactions(sample, "transferencia", TransactionFilter.IGNORED, null)
        assertEquals(1, onlyIgnored.size)
        assertEquals(5L, onlyIgnored.first().id)
    }
}
