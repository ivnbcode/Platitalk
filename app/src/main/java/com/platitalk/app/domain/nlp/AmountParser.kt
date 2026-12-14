package com.platitalk.app.domain.nlp

import java.text.Normalizer
import kotlin.math.roundToLong

data class ParsedAmount(
    val amount: Long,
    val startIndex: Int,
    val endIndex: Int,
    val rawText: String
)

/**
 * Deterministic offline Spanish monetary amount parser.
 * Supports:
 * - Colloquial Colombian/LatAm expressions: "15 mil", "15k", "15 lucas", "2.5k", "medio millón", "1 palo", "2 palos"
 * - Formatted numbers: "$16.000", "16.000", "2.500", "10595", "10,595"
 * - Spoken Spanish numbers: "quince mil", "dos mil quinientos", "treinta y cinco mil", "ciento veinte mil", "un millón"
 */
object AmountParser {

    private val UNITS = mapOf(
        "cero" to 0L,
        "un" to 1L, "uno" to 1L, "una" to 1L,
        "dos" to 2L, "tres" to 3L, "cuatro" to 4L, "cinco" to 5L,
        "seis" to 6L, "siete" to 7L, "ocho" to 8L, "nueve" to 9L,
        "diez" to 10L, "once" to 11L, "doce" to 12L, "trece" to 13L,
        "catorce" to 14L, "quince" to 15L,
        "dieciseis" to 16L, "diecisiete" to 17L, "dieciocho" to 18L, "diecinueve" to 19L,
        "veinte" to 20L,
        "veintiun" to 21L, "veintiuno" to 21L, "veintiuna" to 21L,
        "veintidos" to 22L, "veintitres" to 23L, "veinticuatro" to 24L,
        "veinticinco" to 25L, "veintiseis" to 26L, "veintisiete" to 27L,
        "veintiocho" to 28L, "veintinueve" to 29L
    )

    private val TENS = mapOf(
        "treinta" to 30L, "cuarenta" to 40L, "cincuenta" to 50L,
        "sesenta" to 60L, "setenta" to 70L, "ochenta" to 80L, "noventa" to 90L
    )

    private val HUNDREDS = mapOf(
        "cien" to 100L, "ciento" to 100L,
        "doscientos" to 200L, "doscientas" to 200L,
        "trescientos" to 300L, "trescientas" to 300L,
        "cuatrocientos" to 400L, "cuatrocientas" to 400L,
        "quinientos" to 500L, "quinientas" to 500L,
        "seiscientos" to 600L, "seiscientas" to 600L,
        "setecientos" to 700L, "setecientas" to 700L,
        "ochocientos" to 800L, "ochocientas" to 800L,
        "novecientos" to 900L, "novecientas" to 900L
    )

    private val NUMBER_WORDS = UNITS.keys + TENS.keys + HUNDREDS.keys + setOf(
        "mil", "millon", "millones", "luca", "lucas", "palo", "palos", "medio", "media", "k"
    )

    private val COLLOQUIAL_FIXED_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(medio\s+mill[oó]n|medio\s+palo|una\s+luca|un\s+palo|un\s+mill[oó]n)(?![\p{L}\d])"""
    )

    private val NUMERIC_MULTIPLIER_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:\$\s*)?(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d{1,2})?)\s*(k|mil|lucas?|millones|mill[oó]n|palos?)(?![\p{L}\d])"""
    )

    private val PLAIN_CURRENCY_NUMBER_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:\$\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{2,9})(?:\s*(?:pesos|cop))?(?![\p{L}\d])"""
    )

    private val DATE_CONTEXT_BEFORE_REGEX = Regex(
        """(?i)(?:todos\s+los|cada\s+mes\s+el|el\s+d[ií]a|d[ií]a|las|a\s+la|hace)\s*$"""
    )

    private val TIME_CONTEXT_AFTER_REGEX = Regex(
        """(?i)^\s*(?::\d{2}|am|pm|a\.m\.|p\.m\.|de\s+la\s+(?:ma[ñn]ana|tarde|noche)|d[ií]as?|meses?)"""
    )

    fun extractFirst(text: String): ParsedAmount? = extractAll(text).firstOrNull()

    fun extractAll(text: String): List<ParsedAmount> {
        val candidates = mutableListOf<ParsedAmount>()

        // 1. Numeric + multiplier ("15 mil", "15k", "2.5k", "15 lucas", "1.5 millones", "2 palos")
        for (match in NUMERIC_MULTIPLIER_REGEX.findAll(text)) {
            val numberStr = match.groupValues[1]
            val unit = stripAccents(match.groupValues[2].lowercase())
            val multiplier = when (unit) {
                "k", "mil", "luca", "lucas" -> 1_000.0
                "millon", "millones", "palo", "palos" -> 1_000_000.0
                else -> 1.0
            }
            val parsedDouble = parseNumericToken(numberStr, hasMultiplier = true) ?: continue
            val value = (parsedDouble * multiplier).roundToLong()
            if (value > 0) {
                candidates += ParsedAmount(
                    amount = value,
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    rawText = match.value
                )
            }
        }

        // 2. Spoken Spanish number sequences ("quince mil", "dos mil quinientos", "medio millón", "treinta y cinco mil")
        findSpokenAmounts(text).forEach { spoken ->
            if (candidates.none { overlaps(it, spoken) }) {
                candidates += spoken
            }
        }

        // 3. Fixed colloquial expressions ("medio millón", "un palo", "una luca") if not already captured
        for (match in COLLOQUIAL_FIXED_REGEX.findAll(text)) {
            val normalized = stripAccents(match.groupValues[1].lowercase()).replace(Regex("\\s+"), " ")
            val value = when (normalized) {
                "medio millon", "medio palo" -> 500_000L
                "un millon", "un palo" -> 1_000_000L
                "una luca" -> 1_000L
                else -> 0L
            }
            val candidate = ParsedAmount(value, match.range.first, match.range.last + 1, match.value)
            if (value > 0 && candidates.none { overlaps(it, candidate) }) {
                candidates += candidate
            }
        }

        // 4. Plain numbers ("2000", "2.500", "$16.000", "10595", "4500")
        for (match in PLAIN_CURRENCY_NUMBER_REGEX.findAll(text)) {
            val start = match.range.first
            val end = match.range.last + 1
            val temp = ParsedAmount(0L, start, end, match.value)
            if (candidates.any { overlaps(it, temp) }) continue

            val before = text.substring(0, start)
            val after = text.substring(end)
            val rawNum = match.groupValues[1]
            val hasCurrencySign = match.value.contains('$') ||
                match.value.lowercase().contains("peso") ||
                match.value.lowercase().contains("cop")

            // Skip dates/times/days like "todos los 12", "a las 14:30", "hace 3 días"
            if (!hasCurrencySign) {
                if (DATE_CONTEXT_BEFORE_REGEX.containsMatchIn(before)) continue
                if (TIME_CONTEXT_AFTER_REGEX.containsMatchIn(after)) continue
                if (start > 0 && (text[start - 1] == ':' || text[start - 1] == '-' || text[start - 1] == '/')) continue
                if (end < text.length && (text[end] == ':' || text[end] == '-' || text[end] == '/')) continue
            }

            val parsed = parseNumericToken(rawNum, hasMultiplier = false)?.roundToLong() ?: continue
            // Avoid mistaking single/tiny numbers like day "12" unless prefixed with $ or >= 50
            if (parsed >= 50 || hasCurrencySign) {
                candidates += ParsedAmount(parsed, start, end, match.value)
            }
        }

        return candidates.sortedBy { it.startIndex }
    }

    fun containsAmount(text: String): Boolean = extractAll(text).isNotEmpty()

    private fun parseNumericToken(token: String, hasMultiplier: Boolean): Double? {
        val cleaned = token.trim()
        // Thousand-grouped format like 2.500 or 16.000 or 1,200,000
        if (cleaned.matches(Regex("^\\d{1,3}([.,]\\d{3})+$"))) {
            return cleaned.replace(".", "").replace(",", "").toDoubleOrNull()
        }
        if (hasMultiplier) {
            // e.g. "2.5k" or "1,5 millones"
            return cleaned.replace(",", ".").toDoubleOrNull()
        }
        return cleaned.replace(".", "").replace(",", "").toDoubleOrNull()
    }

    private fun findSpokenAmounts(text: String): List<ParsedAmount> {
        val wordRegex = Regex("""[\p{L}]+""")
        val tokens = wordRegex.findAll(text).toList()
        if (tokens.isEmpty()) return emptyList()

        val results = mutableListOf<ParsedAmount>()
        var i = 0
        while (i < tokens.size) {
            val norm = stripAccents(tokens[i].value.lowercase())
            if (norm !in NUMBER_WORDS) {
                i++
                continue
            }

            // Collect maximal span of Spanish number words (allowing "y" between tens & units or "y medio")
            var j = i
            var sawMultiplier = false
            var lastValidIdx = -1
            while (j < tokens.size) {
                val w = stripAccents(tokens[j].value.lowercase())
                // Ensure only whitespace separates consecutive words
                if (j > i) {
                    val gap = text.substring(tokens[j - 1].range.last + 1, tokens[j].range.first)
                    if (gap.any { !it.isWhitespace() }) break
                }
                if (w in NUMBER_WORDS) {
                    if (w in setOf("mil", "millon", "millones", "luca", "lucas", "palo", "palos")) {
                        sawMultiplier = true
                    }
                    lastValidIdx = j
                    j++
                } else if (w == "y" && j + 1 < tokens.size) {
                    val nextW = stripAccents(tokens[j + 1].value.lowercase())
                    val prevW = stripAccents(tokens[j - 1].value.lowercase())
                    val isCompoundTen = prevW in TENS && nextW in UNITS && UNITS[nextW]!! in 1..9
                    val isHalfFraction = (nextW == "medio" || nextW == "media") && sawMultiplier
                    if (isCompoundTen || isHalfFraction) {
                        j++
                    } else {
                        break
                    }
                } else {
                    break
                }
            }

            if (lastValidIdx >= i) {
                val slice = tokens.subList(i, lastValidIdx + 1)
                val words = slice.map { stripAccents(it.value.lowercase()) }
                val hasStrongMoneyIndicator = words.any {
                    it in setOf("mil", "millon", "millones", "luca", "lucas", "palo", "palos")
                }
                val parsedValue = parseSpokenWords(words)
                // Only treat spoken words as money if there's a multiplier ("dos mil", "quince lucas", "un millón")
                // OR the spoken number is >= 100 ("quinientos", "doscientos")
                if (parsedValue != null && parsedValue > 0 && (hasStrongMoneyIndicator || parsedValue >= 100L)) {
                    val start = slice.first().range.first
                    val end = slice.last().range.last + 1
                    results += ParsedAmount(
                        amount = parsedValue,
                        startIndex = start,
                        endIndex = end,
                        rawText = text.substring(start, end)
                    )
                    i = lastValidIdx + 1
                    continue
                }
            }
            i++
        }
        return results
    }

    private fun parseSpokenWords(words: List<String>): Long? {
        if (words.isEmpty()) return null
        if (words == listOf("medio", "millon") || words == listOf("medio", "palo")) return 500_000L
        if (words == listOf("mil")) return 1_000L

        var total = 0L
        var current = 0L
        var idx = 0

        while (idx < words.size) {
            val w = words[idx]
            when {
                w == "y" -> {
                    // Check "un millón y medio" / "dos palos y medio"
                    if (idx + 1 < words.size && (words[idx + 1] == "medio" || words[idx + 1] == "media")) {
                        if (total >= 1_000_000L) {
                            total += 500_000L
                        } else if (total >= 1_000L) {
                            total += 500L
                        }
                        idx += 2
                        continue
                    }
                }
                w == "medio" || w == "media" -> {
                    val next = words.getOrNull(idx + 1)
                    if (next == "millon" || next == "palo") {
                        total += 500_000L
                        idx += 2
                        continue
                    } else if (next == "mil") {
                        total += 500L
                        idx += 2
                        continue
                    }
                }
                w in HUNDREDS -> current += HUNDREDS[w]!!
                w in TENS -> current += TENS[w]!!
                w in UNITS -> current += UNITS[w]!!
                w == "mil" || w == "luca" || w == "lucas" -> {
                    val factor = if (current == 0L) 1L else current
                    total += factor * 1_000L
                    current = 0L
                }
                w == "millon" || w == "millones" || w == "palo" || w == "palos" -> {
                    val factor = if (current == 0L) 1L else current
                    total += factor * 1_000_000L
                    current = 0L
                }
                else -> return null
            }
            idx++
        }

        val finalValue = total + current
        return if (finalValue > 0) finalValue else null
    }

    private fun overlaps(a: ParsedAmount, b: ParsedAmount): Boolean =
        a.startIndex < b.endIndex && b.startIndex < a.endIndex

    internal fun stripAccents(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
}
