package com.platitalk.app.ui.theme

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val spanishLocale = Locale("es", "CO")
    private val amountFormat = DecimalFormat("#,###", DecimalFormatSymbols(spanishLocale).apply {
        groupingSeparator = '.'
    })
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", spanishLocale)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", spanishLocale)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", spanishLocale)

    fun formatAmount(amount: Long, showPlus: Boolean = false): String {
        val sign = when {
            amount < 0 -> "-"
            amount > 0 && showPlus -> "+"
            else -> ""
        }
        return "$sign\$${amountFormat.format(abs(amount))}"
    }

    fun formatSignedExpense(amount: Long): String = "-\$${amountFormat.format(abs(amount))}"
    fun formatSignedIncome(amount: Long): String = "+\$${amountFormat.format(abs(amount))}"

    fun formatCompactAmount(amount: Long): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_000_000L -> "${sign}${"%.1f".format(Locale.US, absVal / 1_000_000.0)}M"
            absVal >= 1_000L -> "${sign}${absVal / 1_000}k"
            else -> "${sign}$absVal"
        }
    }

    fun formatDateHeader(isoDate: String, today: LocalDate = LocalDate.now()): String {
        val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return isoDate
        return when (date) {
            today -> "Hoy · ${date.format(shortDateFormatter)}"
            today.minusDays(1) -> "Ayer · ${date.format(shortDateFormatter)}"
            else -> if (date.year == today.year) {
                date.format(shortDateFormatter)
            } else {
                date.format(fullDateFormatter)
            }
        }
    }

    fun formatShortDayLabel(isoDate: String): String {
        val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return isoDate
        return date.format(shortDateFormatter)
    }

    fun formatMonthLabel(yearMonth: YearMonth): String {
        val raw = yearMonth.format(monthYearFormatter)
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(spanishLocale) else it.toString() }
    }
}
