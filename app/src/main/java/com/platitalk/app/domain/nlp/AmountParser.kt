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
 * Deterministic offline Spanish monetary amount parser optimized for both typed text
 * and Android SpeechRecognizer (STT) transcripts in Colombian / Latin American Spanish.
 *
 * Handles:
 * - Pure spoken numbers: "un millón quinientos mil", "dos millones trescientos cincuenta mil",
 *   "un millón doscientos" (colloquial 1.200.000), "quince mil quinientos", "un palo y medio"
 * - Mixed digit + word STT output: "1 millón 500 mil", "un millón 500.000", "2 millones 300",
 *   "15 mil 500", "1 millón y medio"
 * - Spaced thousands & STT artifacts: "1 500 000", "500 000", "20 000",
 *   "1 000 500 000" / "1.000.500.000" (common Google STT artifact for "un millón quinientos mil"),
 *   "1000000 500000" / "1.000.000 500.000"
 * - Colloquial shorthand: "15k", "2.5k", "18 lucas", "medio millón", "2 palos", "$16.000"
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

    private val THOUSAND_WORDS = setOf("mil", "luca", "lucas", "k")
    private val MILLION_WORDS = setOf("millon", "millones", "palo", "palos")
    private val SCALE_WORDS = THOUSAND_WORDS + MILLION_WORDS
    private val NUMBER_WORDS = UNITS.keys + TENS.keys + HUNDREDS.keys + SCALE_WORDS + setOf("medio", "media")

    // Common Google SpeechRecognizer artifact when dictating "un millón quinientos mil":
    // STT outputs "1 000 500 000", "1.000.500.000", or "1000 500 000" (literally 1000 + 500000).
    // In personal finance, a 10-digit pattern like "<1..99> 000 <100..999> 000" is unmistakably
    // "<M> millones <H> mil" (e.g. 1 000 500 000 -> 1_500_000, 2 000 300 000 -> 2_300_000).
    private val STT_MILLION_ARTIFACT_REGEX = Regex(
        """(?<![\p{L}\d])(?:\$\s*)?([1-9]\d?)[\s.,]000[\s.,]([1-9]\d{2})[\s.,]000(?![\p{L}\d])"""
    )

    // STT often splits "un millón quinientos mil" into two adjacent formatted numbers:
    // "1.000.000 500.000" or "1000000 500000" or "1 000 000 500 000"
    private val ADJACENT_MILLION_AND_THOUSANDS_REGEX = Regex(
        """(?<![\p{L}\d])(?:\$\s*)?([1-9]\d?)(?:[.,\s]?000){2}\s+([1-9]\d{0,2})(?:[.,\s]?000)(?![\p{L}\d])"""
    )

    // Spaced thousands produced by Spanish STT: "1 500 000", "500 000", "20 000", "12 500"
    private val SPACED_THOUSANDS_REGEX = Regex(
        """(?<![\p{L}\d])(?:\$\s*)?(\d{1,3}(?:\s\d{3})+)(?:\s*(?:pesos|cop))?(?![\p{L}\d])""",
        RegexOption.IGNORE_CASE
    )

    // Numeric + scale attached or spaced: "15k", "2.5k", "15 mil", "1.5 millones", "2 palos"
    private val NUMERIC_MULTIPLIER_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:\$\s*)?(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d{1,2})?)\s*(k|mil|lucas?|millones|mill[oó]n|palos?)(?![\p{L}\d])"""
    )

    // Plain numbers: "$16.000", "16.000", "2.500", "10595", "4500"
    private val PLAIN_CURRENCY_NUMBER_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:\$\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{2,9})(?:\s*(?:pesos|cop))?(?![\p{L}\d])"""
    )

    private val DATE_CONTEXT_BEFORE_REGEX = Regex(
        """(?i)(?:todos\s+los|cada\s+mes\s+el|el\s+d[ií]a|d[ií]a|las|a\s+la|hace)\s*$"""
    )

    private val TIME_CONTEXT_AFTER_REGEX = Regex(
        """(?i)^\s*(?::\d{2}|am|pm|a\.m\.|p\.m\.|de\s+la\s+(?:ma[ñn]ana|tarde|noche)|d[ií]as?|meses?)"""
    )

    private val MIXED_TOKEN_REGEX = Regex(
        """(?:\$\s*)?(?:\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d{1,2})?)(?=[kK](?![\p{L}\d]))|(?:\$\s*)?(?:\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d{1,2})?)|[\p{L}]+"""
    )

    fun extractFirst(text: String): ParsedAmount? = extractAll(text).firstOrNull()

    fun extractAll(text: String): List<ParsedAmount> {
        val candidates = mutableListOf<ParsedAmount>()

        // 0A. Fix Google STT million artifact: "1 000 500 000" / "1.000.500.000" -> 1_500_000
        for (match in STT_MILLION_ARTIFACT_REGEX.findAll(text)) {
            val millions = match.groupValues[1].toLongOrNull() ?: continue
            val thousands = match.groupValues[2].toLongOrNull() ?: continue
            val value = millions * 1_000_000L + thousands * 1_000L
            candidates += ParsedAmount(
                amount = value,
                startIndex = match.range.first,
                endIndex = match.range.last + 1,
                rawText = match.value
            )
        }

        // 0B. Adjacent million + thousands from STT: "1.000.000 500.000" / "1000000 500000" -> 1_500_000
        for (match in ADJACENT_MILLION_AND_THOUSANDS_REGEX.findAll(text)) {
            val millions = match.groupValues[1].toLongOrNull() ?: continue
            val thousands = match.groupValues[2].toLongOrNull() ?: continue
            val candidate = ParsedAmount(
                amount = millions * 1_000_000L + thousands * 1_000L,
                startIndex = match.range.first,
                endIndex = match.range.last + 1,
                rawText = match.value
            )
            if (candidates.none { overlaps(it, candidate) }) {
                candidates += candidate
            }
        }

        // 1. Compound mixed digit/word Spanish amounts:
        //    "un millón quinientos mil", "1 millón 500 mil", "un millón 500.000",
        //    "un millón doscientos", "15 mil 500", "2 millones y medio", "15k", "18 lucas"
        findCompoundAmounts(text).forEach { compound ->
            if (candidates.none { overlaps(it, compound) }) {
                candidates += compound
            }
        }

        // 2. Spaced thousands ("1 500 000", "500 000", "20 000")
        for (match in SPACED_THOUSANDS_REGEX.findAll(text)) {
            val start = match.range.first
            val end = match.range.last + 1
            val temp = ParsedAmount(0L, start, end, match.value)
            if (candidates.any { overlaps(it, temp) }) continue
            val digitsOnly = match.groupValues[1].replace(" ", "")
            val parsed = digitsOnly.toLongOrNull() ?: continue
            if (parsed >= 1_000L) {
                candidates += ParsedAmount(parsed, start, end, match.value)
            }
        }

        // 3. Standalone numeric + multiplier fallback ("2.5k", "1.5 millones") if not already covered
        for (match in NUMERIC_MULTIPLIER_REGEX.findAll(text)) {
            val start = match.range.first
            val end = match.range.last + 1
            val temp = ParsedAmount(0L, start, end, match.value)
            if (candidates.any { overlaps(it, temp) }) continue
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
                candidates += ParsedAmount(value, start, end, match.value)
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
            if (parsed >= 50 || hasCurrencySign) {
                candidates += ParsedAmount(parsed, start, end, match.value)
            }
        }

        return candidates.sortedBy { it.startIndex }
    }

    fun containsAmount(text: String): Boolean = extractAll(text).isNotEmpty()

    private fun parseNumericToken(token: String, hasMultiplier: Boolean): Double? {
        val cleaned = token.replace("$", "").trim()
        // Thousand-grouped format like 2.500 or 16.000 or 1.500.000 or 1,200,000
        if (cleaned.matches(Regex("^\\d{1,3}([.,]\\d{3})+$"))) {
            return cleaned.replace(".", "").replace(",", "").toDoubleOrNull()
        }
        if (hasMultiplier) {
            // e.g. "2.5k" or "1,5 millones"
            return cleaned.replace(",", ".").toDoubleOrNull()
        }
        return cleaned.replace(".", "").replace(",", "").toDoubleOrNull()
    }

    /**
     * Unified mixed digit+word Spanish number recognizer.
     * Collects maximal contiguous spans of Spanish number words and digits/currency numbers
     * (connected by whitespace, "y" for compound tens/halves, or "con" between millions and thousands)
     * so phrases like "1 millón 500 mil", "un millón quinientos mil", "un millón doscientos",
     * "15 mil 500", "2 millones y medio", and "treinta y cinco mil" are parsed as ONE exact number.
     */
    private fun findCompoundAmounts(text: String): List<ParsedAmount> {
        val matches = MIXED_TOKEN_REGEX.findAll(text).toList()
        if (matches.isEmpty()) return emptyList()

        val results = mutableListOf<ParsedAmount>()
        var i = 0
        while (i < matches.size) {
            if (!isCompoundStartToken(matches[i].value)) {
                i++
                continue
            }

            var j = i
            var sawScaleWord = false
            var sawNumericToken = false
            var lastValidIdx = -1

            while (j < matches.size) {
                val raw = matches[j].value
                val norm = stripAccents(raw.lowercase()).trim()

                if (j > i) {
                    val gap = text.substring(matches[j - 1].range.last + 1, matches[j].range.first)
                    if (gap.any { !it.isWhitespace() }) break
                }

                when {
                    isNumericToken(raw) -> {
                        // Avoid swallowing date/time numbers into a word sequence
                        val before = text.substring(0, matches[j].range.first)
                        val after = text.substring(matches[j].range.last + 1)
                        val isDateOrTime = !raw.contains('$') &&
                            (DATE_CONTEXT_BEFORE_REGEX.containsMatchIn(before) ||
                                TIME_CONTEXT_AFTER_REGEX.containsMatchIn(after))
                        if (isDateOrTime && j == i) break
                        if (isDateOrTime && !sawScaleWord) break

                        // If we already saw a standalone large number with no scale word, don't merge
                        // two unrelated plain numbers unless the previous token was a scale word
                        if (j > i && !sawScaleWord && isNumericToken(matches[j - 1].value)) {
                            break
                        }

                        sawNumericToken = true
                        lastValidIdx = j
                        j++
                    }
                    norm in NUMBER_WORDS -> {
                        if (norm in SCALE_WORDS) {
                            sawScaleWord = true
                        }
                        lastValidIdx = j
                        j++
                    }
                    (norm == "y" || norm == "con") && j > i && j + 1 < matches.size -> {
                        val prevNorm = stripAccents(matches[j - 1].value.lowercase())
                        val nextRaw = matches[j + 1].value
                        val nextNorm = stripAccents(nextRaw.lowercase())
                        val isCompoundTen = norm == "y" && prevNorm in TENS && nextNorm in UNITS && UNITS[nextNorm]!! in 1..9
                        val isHalfFraction = norm == "y" && (nextNorm == "medio" || nextNorm == "media") && sawScaleWord
                        val isMillionTail = sawScaleWord && prevNorm in MILLION_WORDS &&
                            (nextNorm in NUMBER_WORDS || isNumericToken(nextRaw))
                        if (isCompoundTen || isHalfFraction || isMillionTail) {
                            j++
                        } else {
                            break
                        }
                    }
                    else -> break
                }
            }

            if (lastValidIdx >= i) {
                val slice = matches.subList(i, lastValidIdx + 1)
                val rawTokens = slice.map { it.value }
                val hasScale = rawTokens.any { stripAccents(it.lowercase()) in SCALE_WORDS }
                val isOnlySinglePlainNumber = slice.size == 1 && sawNumericToken && !hasScale

                if (!isOnlySinglePlainNumber) {
                    val parsedValue = evaluateCompoundTokens(rawTokens)
                    val acceptable = parsedValue != null && parsedValue > 0L && (hasScale || parsedValue >= 100L)
                    if (acceptable) {
                        val start = slice.first().range.first
                        val end = slice.last().range.last + 1
                        results += ParsedAmount(
                            amount = parsedValue!!,
                            startIndex = start,
                            endIndex = end,
                            rawText = text.substring(start, end)
                        )
                        i = lastValidIdx + 1
                        continue
                    }
                }
            }
            i++
        }
        return results
    }

    private fun isCompoundStartToken(raw: String): Boolean {
        if (isNumericToken(raw)) return true
        val norm = stripAccents(raw.lowercase())
        return norm in NUMBER_WORDS && norm != "k"
    }

    private fun isNumericToken(raw: String): Boolean {
        val cleaned = raw.replace("$", "").trim()
        return cleaned.isNotEmpty() && cleaned[0].isDigit()
    }

    /**
     * Evaluates a mixed sequence of Spanish words and numbers into an exact Long amount.
     * Examples:
     * - ["un", "millon", "quinientos", "mil"] -> 1_500_000
     * - ["1", "millon", "500", "mil"] -> 1_500_000
     * - ["un", "millon", "500.000"] -> 1_500_000
     * - ["un", "millon", "doscientos"] -> 1_200_000 (colloquial Colombian omission of trailing "mil")
     * - ["1", "millon", "200"] -> 1_200_000
     * - ["15", "mil", "500"] -> 15_500
     * - ["un", "palo", "y", "medio"] -> 1_500_000
     * - ["1.5", "millones"] -> 1_500_000
     * - ["2.5", "k"] -> 2_500
     */
    internal fun evaluateCompoundTokens(rawTokens: List<String>): Long? {
        if (rawTokens.isEmpty()) return null
        val words = rawTokens.map { stripAccents(it.lowercase()).trim() }

        if (words == listOf("medio", "millon") || words == listOf("medio", "palo")) return 500_000L
        if (words == listOf("mil")) return 1_000L

        var total = 0L
        var currentDouble = 0.0
        var hasCurrent = false
        var lastScale = 0L // 1_000_000L or 1_000L
        var idx = 0

        while (idx < words.size) {
            val raw = rawTokens[idx]
            val w = words[idx]
            when {
                w == "y" || w == "con" -> {
                    val next = words.getOrNull(idx + 1)
                    if (w == "y" && (next == "medio" || next == "media")) {
                        when {
                            lastScale == 1_000_000L || total >= 1_000_000L -> total += 500_000L
                            lastScale == 1_000L || total >= 1_000L -> total += 500L
                        }
                        idx += 2
                        continue
                    }
                }
                w == "medio" || w == "media" -> {
                    val next = words.getOrNull(idx + 1)
                    if (next in MILLION_WORDS) {
                        total += 500_000L
                        lastScale = 1_000_000L
                        idx += 2
                        continue
                    } else if (next in THOUSAND_WORDS) {
                        total += 500L
                        lastScale = 1_000L
                        idx += 2
                        continue
                    }
                }
                isNumericToken(raw) -> {
                    val next = words.getOrNull(idx + 1)
                    val hasFollowingScale = next in SCALE_WORDS
                    val parsed = parseNumericToken(raw, hasMultiplier = hasFollowingScale) ?: return null
                    if (hasFollowingScale) {
                        currentDouble += parsed
                        hasCurrent = true
                    } else if (parsed >= 1_000.0) {
                        // Already scaled number like "500.000" after "un millón"
                        total += parsed.roundToLong()
                        lastScale = if (parsed >= 1_000_000.0) 1_000_000L else 1_000L
                    } else {
                        currentDouble += parsed
                        hasCurrent = true
                    }
                }
                w in HUNDREDS -> {
                    currentDouble += HUNDREDS[w]!!.toDouble()
                    hasCurrent = true
                }
                w in TENS -> {
                    currentDouble += TENS[w]!!.toDouble()
                    hasCurrent = true
                }
                w in UNITS -> {
                    currentDouble += UNITS[w]!!.toDouble()
                    hasCurrent = true
                }
                w in THOUSAND_WORDS -> {
                    val factor = if (!hasCurrent || currentDouble == 0.0) 1.0 else currentDouble
                    total += (factor * 1_000.0).roundToLong()
                    currentDouble = 0.0
                    hasCurrent = false
                    lastScale = 1_000L
                }
                w in MILLION_WORDS -> {
                    val factor = if (!hasCurrent || currentDouble == 0.0) 1.0 else currentDouble
                    total += (factor * 1_000_000.0).roundToLong()
                    currentDouble = 0.0
                    hasCurrent = false
                    lastScale = 1_000_000L
                }
                else -> return null
            }
            idx++
        }

        // Colloquial Spanish shortcut:
        // "un millón quinientos" / "1 millón 200" / "dos palos trescientos" -> tail < 1000 after millions means thousands!
        val tail = currentDouble.roundToLong()
        val finalValue = if (hasCurrent && tail in 1L..999L && lastScale == 1_000_000L) {
            total + tail * 1_000L
        } else {
            total + tail
        }

        return if (finalValue > 0L) finalValue else null
    }

    private fun overlaps(a: ParsedAmount, b: ParsedAmount): Boolean =
        a.startIndex < b.endIndex && b.startIndex < a.endIndex

    internal fun stripAccents(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
}
