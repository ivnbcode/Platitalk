package com.platitalk.app.domain.nlp

import java.text.Normalizer
import kotlin.math.roundToLong

data class ParsedAmount(
    val amount: Long,
    val startIndex: Int,
    val endIndex: Int,
    val rawText: String,
    val extraSpansToStrip: List<IntRange> = emptyList()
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

    private val CURRENCY_SLANG_THOUSAND_WORDS = setOf(
        "barra", "barras", "barrita", "barritas",
        "luca", "lucas", "luka", "lukas", "luquita", "luquitas"
    )
    private val THOUSAND_WORDS = setOf("mil", "k") + CURRENCY_SLANG_THOUSAND_WORDS
    private val MELON_WORDS = setOf("melon", "melones")
    private val MILLION_WORDS = setOf("millon", "millones", "palo", "palos", "palito", "palitos") + MELON_WORDS
    private val QUINA_WORDS = setOf("quina", "quinas")
    private val GAMBA_WORDS = setOf("gamba", "gambas")
    private val SLANG_NOUN_SCALES = CURRENCY_SLANG_THOUSAND_WORDS +
        setOf("palo", "palos", "palito", "palitos") + MELON_WORDS + QUINA_WORDS + GAMBA_WORDS
    private val SCALE_WORDS = THOUSAND_WORDS + MILLION_WORDS + QUINA_WORDS + GAMBA_WORDS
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

    // Named Colombian banknotes: "un billete de 50", "dos billetes de 20", "billete de 100 mil"
    private val NAMED_BILL_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:(un|uno|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|\d{1,2})\s+)?billetes?\s+de\s+(2|5|10|20|50|100|2\.?000|5\.?000|10\.?000|20\.?000|50\.?000|100\.?000)(?:\s*mil)?(?![\p{L}\d])"""
    )

    // "un cincuentón" / "dos cincuentones" -> 50.000 / 100.000
    private val CINCUENTON_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:(un|uno|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|\d{1,2})\s+)?cincuent[oó]n(?:es)?(?![\p{L}\d])"""
    )

    // Physical objects containing "barra" or "palo" that must NEVER be read as money slang
    private val PHYSICAL_BARRA_AFTER_REGEX = Regex(
        """(?i)^\s+de\s+(?:jab[oó]n|chocolate|cereal|pan|mantequilla|queso|granola|prote[ií]na|hielo|azufre|oro|hierro|acero|luz|sonido|labios|cera)(?![\p{L}\d])"""
    )
    private val PHYSICAL_PALO_AFTER_REGEX = Regex(
        """(?i)^\s+de\s+(?:escoba|trapero|madera|queso|yuca|pan|golf|selfie|agua|lluvia)(?![\p{L}\d])"""
    )

    // Clause separator detector used to disambiguate "un melón 6000" (same clause -> fruit)
    // from "me pagaron un melón y gasté 10 barras" (different clauses -> 1.000.000 + 10.000)
    private val CLAUSE_BOUNDARY_REGEX = Regex(
        """(?i)(?:[,;\n]|\s+(?:y|e|tambi[eé]n|adem[aá]s|luego|despu[eé]s)\s+)"""
    )

    // Spaced thousands produced by Spanish STT: "1 500 000", "500 000", "20 000", "12 500"
    private val SPACED_THOUSANDS_REGEX = Regex(
        """(?<![\p{L}\d])(?:\$\s*)?(\d{1,3}(?:\s\d{3})+)(?:\s*(?:pesos|cop|barras?|barritas?|lucas?|lukas?))?(?![\p{L}\d])""",
        RegexOption.IGNORE_CASE
    )

    // Numeric + scale attached or spaced: "15k", "2.5k", "15 mil", "10 barras", "1.5 millones", "2 palos"
    private val NUMERIC_MULTIPLIER_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:\$\s*)?(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d{1,2})?)\s*(k|mil|barras?|barritas?|lucas?|lukas?|luquitas?|millones|mill[oó]n|palos?|palitos?|quinas?|gambas?)(?![\p{L}\d])"""
    )

    // Plain numbers: "$16.000", "16.000", "2.500", "10595", "4500", "5000 barras"
    private val PLAIN_CURRENCY_NUMBER_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:\$\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{2,9})(?:\s*(?:pesos|cop|barras?|barritas?|lucas?|lukas?))?(?![\p{L}\d])"""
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
        val melonCandidateIndices = mutableSetOf<Int>()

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

        // 0C. Named Colombian banknotes: "un billete de 50", "dos billetes de 20", "un cincuentón"
        for (match in NAMED_BILL_REGEX.findAll(text)) {
            val countWord = stripAccents(match.groupValues[1].lowercase().trim())
            val count = when {
                countWord.isEmpty() -> 1L
                countWord in UNITS -> UNITS[countWord]!!
                else -> countWord.toLongOrNull() ?: 1L
            }
            val rawDenom = match.groupValues[2].replace(".", "").toLongOrNull() ?: continue
            val denom = if (rawDenom <= 100L) rawDenom * 1_000L else rawDenom
            val candidate = ParsedAmount(
                amount = count * denom,
                startIndex = match.range.first,
                endIndex = match.range.last + 1,
                rawText = match.value
            )
            if (candidates.none { overlaps(it, candidate) }) {
                candidates += candidate
            }
        }

        for (match in CINCUENTON_REGEX.findAll(text)) {
            val countWord = stripAccents(match.groupValues[1].lowercase().trim())
            val count = when {
                countWord.isEmpty() -> 1L
                countWord in UNITS -> UNITS[countWord]!!
                else -> countWord.toLongOrNull() ?: 1L
            }
            val candidate = ParsedAmount(
                amount = count * 50_000L,
                startIndex = match.range.first,
                endIndex = match.range.last + 1,
                rawText = match.value
            )
            if (candidates.none { overlaps(it, candidate) }) {
                candidates += candidate
            }
        }

        // 1. Compound mixed digit/word Spanish amounts (including costeño slang):
        //    "un millón quinientos mil", "10 barras", "media barra", "2 barras y media",
        //    "medio palo", "palo y medio", "un palo doscientos", "una quina", "5 gambas"
        findCompoundAmounts(text).forEach { (compound, isMelonSlang) ->
            if (candidates.none { overlaps(it, compound) }) {
                val addedIndex = candidates.size
                candidates += compound
                if (isMelonSlang) melonCandidateIndices += addedIndex
            }
        }

        // 2. Spaced thousands ("1 500 000", "500 000", "20 000", "5 000 barras")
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

        // 3. Standalone numeric + multiplier fallback ("2.5k", "1.5 millones", "10 barras")
        for (match in NUMERIC_MULTIPLIER_REGEX.findAll(text)) {
            val start = match.range.first
            val end = match.range.last + 1
            val temp = ParsedAmount(0L, start, end, match.value)
            if (candidates.any { overlaps(it, temp) }) continue
            val numberStr = match.groupValues[1]
            val unit = stripAccents(match.groupValues[2].lowercase())
            val after = text.substring(end)
            if (isPhysicalObjectPhrase(unit, after)) continue

            val parsedDouble = parseNumericToken(numberStr, hasMultiplier = true) ?: continue
            val multiplier = when {
                unit in CURRENCY_SLANG_THOUSAND_WORDS -> if (parsedDouble >= 1_000.0) 1.0 else 1_000.0
                unit == "k" || unit == "mil" -> 1_000.0
                unit in MILLION_WORDS -> 1_000_000.0
                unit in QUINA_WORDS -> 500.0
                unit in GAMBA_WORDS -> 100.0
                else -> 1.0
            }
            val value = (parsedDouble * multiplier).roundToLong()
            if (value > 0) {
                candidates += ParsedAmount(value, start, end, match.value)
            }
        }

        // 4. Plain numbers ("2000", "2.500", "$16.000", "10595", "4500", "5000 barras")
        for (match in PLAIN_CURRENCY_NUMBER_REGEX.findAll(text)) {
            val start = match.range.first
            val end = match.range.last + 1
            val temp = ParsedAmount(0L, start, end, match.value)
            if (candidates.any { overlaps(it, temp) }) continue

            val before = text.substring(0, start)
            val after = text.substring(end)
            val rawNum = match.groupValues[1]
            val lowerMatch = match.value.lowercase()
            val hasCurrencySign = match.value.contains('$') ||
                lowerMatch.contains("peso") ||
                lowerMatch.contains("cop") ||
                lowerMatch.contains("barra") ||
                lowerMatch.contains("luca") ||
                lowerMatch.contains("luka")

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

        // 5. Fruit disambiguation for "melón": if another explicit non-melón amount exists
        //    in the SAME clause (e.g. "compré un melón 6000" or "un melón en 6 mil"),
        //    drop the melón-million interpretation so the fruit & real price are preserved.
        val filtered = if (melonCandidateIndices.isEmpty()) {
            candidates
        } else {
            candidates.filterIndexed { idx, cand ->
                if (idx !in melonCandidateIndices) {
                    true
                } else {
                    val hasSameClauseExplicitAmount = candidates.indices.any { otherIdx ->
                        if (otherIdx == idx || otherIdx in melonCandidateIndices) {
                            false
                        } else {
                            val other = candidates[otherIdx]
                            val betweenStart = minOf(cand.endIndex, other.endIndex)
                            val betweenEnd = maxOf(cand.startIndex, other.startIndex)
                            if (betweenStart > betweenEnd) {
                                true
                            } else {
                                !CLAUSE_BOUNDARY_REGEX.containsMatchIn(text.substring(betweenStart, betweenEnd))
                            }
                        }
                    }
                    !hasSameClauseExplicitAmount
                }
            }
        }

        return filtered.sortedBy { it.startIndex }
    }

    fun containsAmount(text: String): Boolean = extractAll(text).isNotEmpty()

    private fun isPhysicalObjectPhrase(normWord: String, textAfterWord: String): Boolean = when {
        normWord in setOf("barra", "barras", "barrita", "barritas") ->
            PHYSICAL_BARRA_AFTER_REGEX.containsMatchIn(textAfterWord)
        normWord in setOf("palo", "palos", "palito", "palitos") ->
            PHYSICAL_PALO_AFTER_REGEX.containsMatchIn(textAfterWord)
        else -> false
    }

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
     * so phrases like "1 millón 500 mil", "un millón quinientos mil", "10 barras", "media barra",
     * "2 barras y media", "palo y medio", "un palo doscientos", "una quina", and "5 gambas"
     * are parsed as ONE exact number.
     */
    private fun findCompoundAmounts(text: String): List<Pair<ParsedAmount, Boolean>> {
        val matches = MIXED_TOKEN_REGEX.findAll(text).toList()
        if (matches.isEmpty()) return emptyList()

        val results = mutableListOf<Pair<ParsedAmount, Boolean>>()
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

                        // Never swallow a plain price like "6000" into "un melón" (fruit disambiguation!)
                        if (j > i) {
                            val prevNorm = stripAccents(matches[j - 1].value.lowercase())
                            val parsedNum = parseNumericToken(raw, hasMultiplier = false)
                            if (prevNorm in MELON_WORDS && parsedNum != null && parsedNum >= 1_000.0) {
                                break
                            }
                        }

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
                        // Guard physical objects like "barra de jabón", "barra de chocolate", "palo de escoba"
                        val afterToken = text.substring(matches[j].range.last + 1)
                        if (isPhysicalObjectPhrase(norm, afterToken)) {
                            break
                        }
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
                            prevNorm !in MELON_WORDS &&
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
                val normTokens = rawTokens.map { stripAccents(it.lowercase()).trim() }
                val hasScale = normTokens.any { it in SCALE_WORDS }
                val isOnlySinglePlainNumber = slice.size == 1 && sawNumericToken && !hasScale
                val isBareSlangNoun = slice.size == 1 && normTokens.first() in SLANG_NOUN_SCALES
                val isBareMelonWithoutQuantity = normTokens.first() in MELON_WORDS

                if (!isOnlySinglePlainNumber && !isBareSlangNoun && !isBareMelonWithoutQuantity) {
                    val parsedValue = evaluateCompoundTokens(rawTokens)
                    val acceptable = parsedValue != null && parsedValue > 0L && (hasScale || parsedValue >= 100L)
                    if (acceptable) {
                        val start = slice.first().range.first
                        val end = slice.last().range.last + 1
                        val usesMelon = normTokens.any { it in MELON_WORDS }
                        results += ParsedAmount(
                            amount = parsedValue!!,
                            startIndex = start,
                            endIndex = end,
                            rawText = text.substring(start, end)
                        ) to usesMelon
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
     * Supports standard Spanish + Colombian/costeño slang ("10 barras", "media barra",
     * "2 barras y media", "2 mil barras", "medio palo", "palo y medio", "un palo doscientos",
     * "una quina", "5 gambas", "un melón", etc.).
     */
    internal fun evaluateCompoundTokens(rawTokens: List<String>): Long? {
        if (rawTokens.isEmpty()) return null
        val words = rawTokens.map { stripAccents(it.lowercase()).trim() }

        if (words.size == 2 && (words[0] == "medio" || words[0] == "media")) {
            if (words[1] in MILLION_WORDS) return 500_000L
            if (words[1] in THOUSAND_WORDS) return 500L
        }
        if (words == listOf("mil")) return 1_000L

        var total = 0L
        var currentDouble = 0.0
        var hasCurrent = false
        var lastScale = 0L // 1_000_000L, 1_000L, 500L, 100L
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
                w in CURRENCY_SLANG_THOUSAND_WORDS -> {
                    // Contextual dual-use rule for "barras" / "lucas":
                    // - "10 barras" / "dos barritas" (< 1000, not preceded by "mil") -> × 1.000
                    // - "2 mil barras" / "5.000 barras" (already >= 1.000) -> currency label (× 1)
                    when {
                        !hasCurrent && total >= 1_000L -> {
                            // Already scaled (e.g., "10 mil barras") -> no extra multiplication
                        }
                        hasCurrent && currentDouble >= 1_000.0 -> {
                            total += currentDouble.roundToLong()
                            currentDouble = 0.0
                            hasCurrent = false
                            lastScale = 1_000L
                        }
                        else -> {
                            val factor = if (!hasCurrent || currentDouble == 0.0) 1.0 else currentDouble
                            total += (factor * 1_000.0).roundToLong()
                            currentDouble = 0.0
                            hasCurrent = false
                            lastScale = 1_000L
                        }
                    }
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
                w in QUINA_WORDS -> {
                    val factor = if (!hasCurrent || currentDouble == 0.0) 1.0 else currentDouble
                    total += (factor * 500.0).roundToLong()
                    currentDouble = 0.0
                    hasCurrent = false
                    lastScale = 500L
                }
                w in GAMBA_WORDS -> {
                    val factor = if (!hasCurrent || currentDouble == 0.0) 1.0 else currentDouble
                    total += (factor * 100.0).roundToLong()
                    currentDouble = 0.0
                    hasCurrent = false
                    lastScale = 100L
                }
                else -> return null
            }
            idx++
        }

        // Colloquial Spanish shortcut:
        // "un millón quinientos" / "1 millón 200" / "un palo doscientos" -> tail < 1000 after millions means thousands!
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
