package com.platitalk.app.domain.nlp

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Deterministic 100% offline mathematical expression engine for Platitalk.
 *
 * Powers two seamless features:
 * 1. Natural-language inline math in voice & text input across Latin American Spanish:
 *    - Interleaved concept + trailing op: "20 mil en almuerzos por 2" / "20 mil en almuerzos x 2" -> 40_000
 *    - Spoken numbers & "por ciento": "120 mil de cena entre cuatro", "200 mil en tenis menos el 20 por ciento"
 *    - Shared-bill idioms: "uber 24 mil a medias", "cena 90 mil miti miti", "la mitad de 80 mil en arriendo"
 *    - Quantity × unit price: "3 empanadas a 3500", "2 almuerzos de 18 mil cada uno", "dos cafés de 4 mil c/u"
 *    - Discounts, tips & delivery: "80 mil de cena con 10% de propina", "45 mil en pizza más 5 mil de domicilio"
 * 2. Inline calculator expressions inside amount fields (EditTransactionSheet & AdjustBalanceSheet):
 *    - "120000+450000+85000", "120000÷3", "100000-20%", "50000×2+10%"
 */
object MathExpressionEvaluator {

    private val SPOKEN_NUMBERS = mapOf(
        "un" to 1L, "uno" to 1L, "una" to 1L,
        "dos" to 2L, "tres" to 3L, "cuatro" to 4L, "cinco" to 5L,
        "seis" to 6L, "siete" to 7L, "ocho" to 8L, "nueve" to 9L, "diez" to 10L,
        "once" to 11L, "doce" to 12L, "trece" to 13L, "catorce" to 14L, "quince" to 15L,
        "dieciseis" to 16L, "diecisiete" to 17L, "dieciocho" to 18L, "diecinueve" to 19L,
        "veinte" to 20L, "veinticinco" to 25L, "treinta" to 30L, "treinta y cinco" to 35L,
        "cuarenta" to 40L, "cincuenta" to 50L, "sesenta" to 60L, "setenta" to 70L,
        "ochenta" to 80L, "noventa" to 90L, "cien" to 100L
    )

    private const val SPOKEN_SMALL_QTY_PATTERN =
        """dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce|quince|veinte"""

    private const val SPOKEN_PERCENT_NUM_PATTERN =
        """cinco|diez|quince|veinte|veinticinco|treinta|cuarenta|cincuenta|sesenta|setenta|ochenta|noventa|cien|dos|tres|cuatro|seis|siete|ocho|nueve|doce"""

    private val NON_ITEM_WORDS = setOf(
        "billete", "billetes", "las", "la", "el", "los", "de", "del", "en",
        "mil", "millon", "millones", "palo", "palos", "barra", "barras", "luca", "lucas",
        "dia", "dias", "mes", "meses", "hora", "horas", "vez", "veces", "ciento"
    )

    // Operand token inside contiguous natural-language math (supports digits, spoken numbers, scales, % and "por ciento")
    private const val AMOUNT_ATOM =
        """(?:\$\s*)?(?:(?:\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d+)?)|(?:$SPOKEN_PERCENT_NUM_PATTERN))\s*(?:%|por\s+ciento|mil|k|millones?|mill[oó]n|palos?|palitos?|barras?|barritas?|lucas?|lukas?|mel[oó]n|melones|quinas?|gambas?)?(?![\p{L}\d])"""

    private const val MATH_OP =
        """(?:\s*(?:\+|-|−|\*|×|/|÷)\s*|\s+(?:m[aá]s(?:\s+el)?|menos(?:\s+el)?|por|x|entre|dividido(?:\s+(?:entre|por))?|repartido\s+entre|partido\s+en)\s+)"""

    // Strategy 1: Contiguous chained math expressions (e.g. "45 mil + 12 mil", "20 mil por dos", "200 mil menos el 20 por ciento")
    private val NATURAL_MATH_CHAIN_REGEX = Regex(
        """(?i)(?<![\p{L}\d])($AMOUNT_ATOM(?:$MATH_OP$AMOUNT_ATOM)+)"""
    )

    // Strategy 2: Prefix fraction/multiplier ("la mitad de 80 mil", "el doble de 15 mil", "el triple de 10 barras")
    private val PREFIX_FACTOR_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(la\s+mitad\s+de|el\s+doble\s+de|el\s+triple\s+de)\s+"""
    )

    // Strategy 3a: "3 empanadas a 3500" / "tres empanadas de a 3500" / "4 cervezas a 5 barras cada una"
    private val QUANTITY_A_PRICE_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(\d{1,2}|$SPOKEN_SMALL_QTY_PATTERN)\s+([\p{L}]+(?:\s+(?!de\s+a(?![\p{L}\d]))[\p{L}]+)?)\s+(?:de\s+)?a\s+($AMOUNT_ATOM)(?:\s+(?:cada\s+un[oa]|c/u))?"""
    )

    // Strategy 3b: "2 almuerzos de 18 mil cada uno" / "dos cafés de 4 mil c/u"
    private val QUANTITY_DE_CADA_UNO_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(\d{1,2}|$SPOKEN_SMALL_QTY_PATTERN)\s+([\p{L}]+(?:\s+[\p{L}]+)?)\s+de\s+($AMOUNT_ATOM)\s+(?:cada\s+un[oa]|c/u)(?![\p{L}\d])"""
    )

    // Strategy 4: Trailing modifiers after an interleaved concept (e.g. "20 mil en almuerzos por 2")
    private val TRAILING_DISCOUNT_PCT_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:menos(?:\s+el)?\s+(\d+(?:[.,]\d+)?|$SPOKEN_PERCENT_NUM_PATTERN)\s*(?:%|por\s+ciento)(?:\s+de\s+descuento|\s+off)?|con(?:\s+(?:el|un))?\s+(\d+(?:[.,]\d+)?|$SPOKEN_PERCENT_NUM_PATTERN)\s*(?:%|por\s+ciento)\s*(?:de\s+descuento|off))(?![\p{L}\d])"""
    )

    private val TRAILING_SURCHARGE_PCT_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:m[aá]s(?:\s+el)?\s+(\d+(?:[.,]\d+)?|$SPOKEN_PERCENT_NUM_PATTERN)\s*(?:%|por\s+ciento)(?:\s+de\s+(?:propina|iva|impuesto|recargo|servicio))?|con(?:\s+(?:el|un))?\s+(\d+(?:[.,]\d+)?|$SPOKEN_PERCENT_NUM_PATTERN)\s*(?:%|por\s+ciento)\s+de\s+(?:propina|iva|impuesto|recargo|servicio)|m[aá]s\s+propina\s+del\s+(\d+(?:[.,]\d+)?|$SPOKEN_PERCENT_NUM_PATTERN)\s*(?:%|por\s+ciento))(?![\p{L}\d])"""
    )

    private val TRAILING_FIXED_ADD_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:m[aá]s|\+)\s+($AMOUNT_ATOM)(?:\s+de\s+(?:domicilio|env[ií]o|propina|recargo|servicio))?(?![\p{L}\d])"""
    )

    private val TRAILING_FIXED_SUB_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:menos|−|-|me\s+rebajaron|con\s+descuento\s+de)\s+($AMOUNT_ATOM)(?:\s+de\s+descuento)?(?![\p{L}\d])"""
    )

    private val TRAILING_MULTIPLY_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:por|x|×|\*|veces)\s+(\d{1,2}|$SPOKEN_SMALL_QTY_PATTERN)(?!\s*(?:%|por\s+ciento|mil|k|millones?|mill[oó]n|palos?|barras?|lucas?|lukas?|mel[oó]n|d[ií]as?|meses?|horas?))(?![\p{L}\d])"""
    )

    private val TRAILING_DIVIDE_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:entre|dividido(?:\s+(?:entre|por))?|repartido\s+entre|partido\s+en|/|÷)\s+(\d{1,2}|$SPOKEN_SMALL_QTY_PATTERN)(?:\s+personas)?(?![\p{L}\d])"""
    )

    private val TRAILING_HALF_IDIOM_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(?:a\s+medias|mitad\s+y\s+mitad|mita\s+y\s+mita|miti[\s-]+miti|a\s+la\s+mitad|(?:al\s+)?50\s*[/\s]\s*50)(?![\p{L}\d])"""
    )

    private val OPERATOR_CHARS = setOf('+', '-', '−', '*', '×', 'x', 'X', '/', '÷', '%')

    /**
     * Returns true if [input] contains a math operator (excluding a lone leading minus sign).
     */
    fun hasMathOperator(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return false
        for (i in trimmed.indices) {
            val ch = trimmed[i]
            if (i == 0 && (ch == '-' || ch == '−')) continue
            if (ch in OPERATOR_CHARS) return true
        }
        return false
    }

    /**
     * Evaluates a symbolic financial expression (e.g. "120000+450000", "100000-20%", "84000÷3").
     * Returns null if invalid, empty, or division by zero.
     */
    fun evaluateExpression(input: String): Long? {
        val raw = input.trim()
        if (raw.isEmpty()) return null

        val tokens = tokenizeSymbolic(raw) ?: return null
        if (tokens.isEmpty()) return null

        val result = evalTokens(tokens) ?: return null
        if (!result.isFinite() || abs(result) > 999_999_999_999.0) return null
        return result.roundToLong()
    }

    /**
     * Extracts a natural-language math calculation from a Spanish utterance segment,
     * returning a [ParsedAmount] whose primary span and [ParsedAmount.extraSpansToStrip]
     * remove both the amount and the spoken math modifiers so [SpanishNlpParser] produces
     * a crisp, natural description.
     */
    fun extractNaturalMathAmount(segment: String): ParsedAmount? {
        // Strategy 1: Contiguous math chains ("45 mil + 12 mil", "20 mil por dos", "200 mil menos el 20 por ciento")
        for (match in NATURAL_MATH_CHAIN_REGEX.findAll(segment)) {
            val exprRaw = match.groupValues[1].trim()
            val value = evaluateNaturalChain(exprRaw) ?: continue
            if (value > 0L) {
                return ParsedAmount(
                    amount = value,
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                    rawText = exprRaw
                )
            }
        }

        // Strategy 2: Prefix fraction/multiplier ("la mitad de 80 mil en arriendo", "el doble de 15 mil")
        PREFIX_FACTOR_REGEX.find(segment)?.let { prefixMatch ->
            val afterPrefixStart = prefixMatch.range.last + 1
            val remainder = segment.substring(afterPrefixStart)
            val baseAmt = AmountParser.extractFirst(remainder)
            if (baseAmt != null && baseAmt.startIndex <= 2 && baseAmt.amount > 0L) {
                val factor = when {
                    normalizeAscii(prefixMatch.groupValues[1].lowercase()).contains("mitad") -> 0.5
                    normalizeAscii(prefixMatch.groupValues[1].lowercase()).contains("doble") -> 2.0
                    else -> 3.0
                }
                val total = (baseAmt.amount * factor).roundToLong()
                if (total > 0L) {
                    return ParsedAmount(
                        amount = total,
                        startIndex = prefixMatch.range.first,
                        endIndex = afterPrefixStart + baseAmt.endIndex,
                        rawText = segment.substring(prefixMatch.range.first, afterPrefixStart + baseAmt.endIndex)
                    )
                }
            }
        }

        // Strategy 3: Quantity × unit price ("3 empanadas a 3500", "2 almuerzos de 18 mil cada uno")
        extractQuantityUnitPrice(segment)?.let { return it }

        // Strategy 4: Interleaved concept between base amount and trailing modifier(s)
        // e.g. "20 mil en almuerzos por 2", "120 mil de cena entre cuatro", "uber 24 mil a medias",
        //      "200 mil en tenis con 20 por ciento de descuento", "45 mil en pizza más 5 mil de domicilio"
        extractInterleavedMath(segment)?.let { return it }

        return null
    }

    /**
     * Returns true if [segment] contains a natural-language math operation
     * (useful to show the live `= $resultado` preview pill in HomeScreen).
     */
    fun containsNaturalMath(segment: String): Boolean = extractNaturalMathAmount(segment) != null

    // -------------------------------------------------------------------------
    // Strategy 3: Quantity × unit price
    // -------------------------------------------------------------------------

    private fun extractQuantityUnitPrice(segment: String): ParsedAmount? {
        val candidates = listOf(QUANTITY_DE_CADA_UNO_REGEX, QUANTITY_A_PRICE_REGEX)
        for (regex in candidates) {
            for (match in regex.findAll(segment)) {
                val qtyToken = normalizeAscii(match.groupValues[1].trim().lowercase())
                val itemText = match.groupValues[2].trim()
                val priceToken = match.groupValues[3].trim()

                val qty = qtyToken.toLongOrNull() ?: SPOKEN_NUMBERS[qtyToken] ?: continue
                if (qty !in 2L..99L) continue

                val itemWords = normalizeAscii(itemText.lowercase()).split(Regex("\\s+"))
                if (itemWords.any { it in NON_ITEM_WORDS }) continue

                val (unitPrice, isPct) = parseAtomValue(priceToken) ?: continue
                if (isPct || unitPrice < 100.0) continue

                val total = (qty * unitPrice).roundToLong()
                if (total > 0L) {
                    // Keep "<qty> <item>" in description; strip only "(de) a <price> (cada uno)" or "de <price> cada uno"
                    val itemEndOffset = match.range.first + match.groupValues[1].length + 1 + itemText.length
                    val stripStart = itemEndOffset.coerceIn(match.range.first, match.range.last)
                    return ParsedAmount(
                        amount = total,
                        startIndex = stripStart,
                        endIndex = match.range.last + 1,
                        rawText = segment.substring(stripStart, match.range.last + 1)
                    )
                }
            }
        }
        return null
    }

    // -------------------------------------------------------------------------
    // Strategy 4: Base amount + interleaved concept + trailing math modifier(s)
    // -------------------------------------------------------------------------

    private data class TrailingModifier(
        val rangeInTail: IntRange,
        val apply: (Double) -> Double?
    )

    private fun extractInterleavedMath(segment: String): ParsedAmount? {
        val base = AmountParser.extractFirst(segment) ?: return null
        if (base.amount <= 0L || base.endIndex >= segment.length) return null

        val tail = segment.substring(base.endIndex)
        if (tail.isBlank()) return null

        val modifiers = mutableListOf<TrailingModifier>()
        val claimed = mutableListOf<IntRange>()

        fun overlapsClaimed(r: IntRange): Boolean =
            claimed.any { c -> r.first <= c.last && r.last >= c.first }

        fun claim(r: IntRange, fn: (Double) -> Double?) {
            if (!overlapsClaimed(r)) {
                claimed += r
                modifiers += TrailingModifier(r, fn)
            }
        }

        // 1. Discount % ("menos el 20 por ciento", "con 20% de descuento")
        for (m in TRAILING_DISCOUNT_PCT_REGEX.findAll(tail)) {
            val pctRaw = m.groupValues[1].ifBlank { m.groupValues[2] }
            val pct = parseSmallOrDecimal(pctRaw) ?: continue
            if (pct <= 0.0 || pct >= 100.0) continue
            claim(m.range) { cur -> cur * (1.0 - pct / 100.0) }
        }

        // 2. Surcharge / tip / IVA % ("más 10%", "con 10 por ciento de propina")
        for (m in TRAILING_SURCHARGE_PCT_REGEX.findAll(tail)) {
            val pctRaw = m.groupValues[1].ifBlank { m.groupValues[2] }.ifBlank { m.groupValues[3] }
            val pct = parseSmallOrDecimal(pctRaw) ?: continue
            if (pct <= 0.0 || pct > 100.0) continue
            claim(m.range) { cur -> cur * (1.0 + pct / 100.0) }
        }

        // 3. Fixed add ("más 5 mil de domicilio")
        for (m in TRAILING_FIXED_ADD_REGEX.findAll(tail)) {
            if (overlapsClaimed(m.range)) continue
            val (amt, isPct) = parseAtomValue(m.groupValues[1]) ?: continue
            if (isPct || amt < 100.0) continue
            claim(m.range) { cur -> cur + amt }
        }

        // 4. Fixed subtract ("menos 5 mil de descuento", "me rebajaron 10 mil")
        for (m in TRAILING_FIXED_SUB_REGEX.findAll(tail)) {
            if (overlapsClaimed(m.range)) continue
            val (amt, isPct) = parseAtomValue(m.groupValues[1]) ?: continue
            if (isPct || amt < 100.0) continue
            claim(m.range) { cur -> (cur - amt).takeIf { it > 0.0 } }
        }

        // 5. Multiply ("por 2", "x 2", "por dos")
        for (m in TRAILING_MULTIPLY_REGEX.findAll(tail)) {
            if (overlapsClaimed(m.range)) continue
            val factor = parseSmallOrDecimal(m.groupValues[1]) ?: continue
            if (factor < 2.0 || factor > 99.0) continue
            claim(m.range) { cur -> cur * factor }
        }

        // 6. Divide ("entre 4", "dividido entre 3", "entre cuatro personas")
        for (m in TRAILING_DIVIDE_REGEX.findAll(tail)) {
            if (overlapsClaimed(m.range)) continue
            val divisor = parseSmallOrDecimal(m.groupValues[1]) ?: continue
            if (divisor < 2.0 || divisor > 99.0) continue
            claim(m.range) { cur -> cur / divisor }
        }

        // 7. Half idioms ("a medias", "miti miti", "mitad y mitad", "50/50")
        for (m in TRAILING_HALF_IDIOM_REGEX.findAll(tail)) {
            if (overlapsClaimed(m.range)) continue
            claim(m.range) { cur -> cur / 2.0 }
        }

        if (modifiers.isEmpty()) return null

        // Apply modifiers in left-to-right spoken order (e.g. "120 mil de cena más 10% entre 4")
        modifiers.sortBy { it.rangeInTail.first }
        var current = base.amount.toDouble()
        for (mod in modifiers) {
            current = mod.apply(current) ?: return null
        }

        if (!current.isFinite() || current <= 0.0 || current > 999_999_999_999.0) return null

        val extraSpans = modifiers.map { mod ->
            (base.endIndex + mod.rangeInTail.first)..(base.endIndex + mod.rangeInTail.last)
        }

        return ParsedAmount(
            amount = current.roundToLong(),
            startIndex = base.startIndex,
            endIndex = base.endIndex,
            rawText = base.rawText,
            extraSpansToStrip = extraSpans
        )
    }

    private fun parseSmallOrDecimal(raw: String): Double? {
        val clean = normalizeAscii(raw.trim().lowercase())
        if (clean.isEmpty()) return null
        SPOKEN_NUMBERS[clean]?.let { return it.toDouble() }
        return parseSmartNumber(clean)
    }

    // -------------------------------------------------------------------------
    // Strategy 1 helper: Contiguous natural-language chain parser
    // -------------------------------------------------------------------------

    private val SPLIT_OP_REGEX = Regex(
        """(?i)(\s*(?:\+|-|−|\*|×|/|÷)\s*|\s+(?:m[aá]s(?:\s+el)?|menos(?:\s+el)?|por|x|entre|dividido(?:\s+(?:entre|por))?|repartido\s+entre|partido\s+en)\s+)"""
    )

    private fun evaluateNaturalChain(expr: String): Long? {
        // Guard against date-like patterns such as "2026-12-23"
        if (expr.matches(Regex("""^\d{4}-\d{1,2}-\d{1,2}$"""))) return null

        val tokens = mutableListOf<Token>()
        var cursor = 0
        val matches = SPLIT_OP_REGEX.findAll(expr).toList()
        if (matches.isEmpty()) return null

        for (opMatch in matches) {
            val atomText = expr.substring(cursor, opMatch.range.first).trim()
            val (num, isPercent) = parseAtomValue(atomText) ?: return null
            tokens += Token.Num(num, isPercent)

            val opChar = normalizeOp(opMatch.value) ?: return null
            tokens += Token.Op(opChar)
            cursor = opMatch.range.last + 1
        }

        val lastAtom = expr.substring(cursor).trim()
        val (lastNum, lastIsPercent) = parseAtomValue(lastAtom) ?: return null
        tokens += Token.Num(lastNum, lastIsPercent)

        val result = evalTokens(tokens) ?: return null
        if (!result.isFinite() || result <= 0.0 || result > 999_999_999_999.0) return null
        return result.roundToLong()
    }

    private fun normalizeOp(raw: String): Char? {
        val clean = normalizeAscii(raw.trim().lowercase())
        return when {
            clean == "+" || clean == "mas" || clean == "mas el" -> '+'
            clean == "-" || clean == "−" || clean == "menos" || clean == "menos el" -> '-'
            clean == "*" || clean == "×" || clean == "x" || clean == "por" -> '*'
            clean == "/" || clean == "÷" || clean == "entre" ||
                clean.startsWith("dividido") || clean.startsWith("repartido") || clean.startsWith("partido") -> '/'
            else -> null
        }
    }

    /**
     * Parses a single monetary/numeric atom such as "$45.000", "45 mil", "15k", "10 barras",
     * "20%", "20 por ciento", "diez por ciento", "dos", "3".
     * Returns Pair(numericValue, isPercent).
     */
    private fun parseAtomValue(raw: String): Pair<Double, Boolean>? {
        val trimmed = raw.trim().removePrefix("$").trim()
        if (trimmed.isEmpty()) return null

        val norm = normalizeAscii(trimmed.lowercase())

        // Percent with "%" or "por ciento"
        if (norm.endsWith("%")) {
            val numStr = norm.dropLast(1).trim()
            val value = SPOKEN_NUMBERS[numStr]?.toDouble() ?: parseSmartNumber(numStr) ?: return null
            return value to true
        }
        if (norm.endsWith("por ciento")) {
            val numStr = norm.removeSuffix("por ciento").trim()
            val value = SPOKEN_NUMBERS[numStr]?.toDouble() ?: parseSmartNumber(numStr) ?: return null
            return value to true
        }

        // Pure spoken small number ("dos", "cuatro", "diez")
        SPOKEN_NUMBERS[norm]?.let { return it.toDouble() to false }

        // Spoken number + scale ("diez mil", "dos palos", "cinco barras")
        val spokenScaleMatch = Regex("""^([a-z]+)\s+(mil|k|millon|millones|palo|palos|palito|palitos|barra|barras|barrita|barritas|luca|lucas|luka|lukas|melon|melones|quina|quinas|gamba|gambas)$""").matchEntire(norm)
        if (spokenScaleMatch != null) {
            val base = SPOKEN_NUMBERS[spokenScaleMatch.groupValues[1]]?.toDouble() ?: return null
            val mult = resolveMultiplier(spokenScaleMatch.groupValues[2]) ?: return null
            return (base * mult) to false
        }

        // Numeric + optional scale
        val m = Regex("""^(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d+)?)\s*([a-z]*)$""").matchEntire(norm)
            ?: return null
        val base = parseSmartNumber(m.groupValues[1]) ?: return null
        val mult = resolveMultiplier(m.groupValues[2]) ?: return null
        return (base * mult) to false
    }

    private fun resolveMultiplier(unit: String): Double? = when (unit) {
        "" -> 1.0
        "mil", "k", "barra", "barras", "barrita", "barritas",
        "luca", "lucas", "luka", "lukas", "luquita", "luquitas" -> 1_000.0
        "millon", "millones", "palo", "palos", "palito", "palitos", "melon", "melones" -> 1_000_000.0
        "quina", "quinas" -> 500.0
        "gamba", "gambas" -> 100.0
        else -> null
    }

    /**
     * Parses Colombian/Latin American formatted numbers:
     * - "15.000" or "1.500.000" -> 15000.0 / 1500000.0 (thousand separators)
     * - "2.5" or "2,5" -> 2.5 (decimal)
     */
    private fun parseSmartNumber(raw: String): Double? {
        val s = raw.trim()
        if (s.isEmpty()) return null

        if (Regex("""^\d{1,3}(\.\d{3})+$""").matches(s)) {
            return s.replace(".", "").toDoubleOrNull()
        }
        if (Regex("""^\d{1,3}(,\d{3})+$""").matches(s)) {
            return s.replace(",", "").toDoubleOrNull()
        }
        return s.replace(",", ".").toDoubleOrNull()
    }

    // -------------------------------------------------------------------------
    // Symbolic tokenizer & recursive-descent evaluator with financial % semantics
    // -------------------------------------------------------------------------

    private sealed interface Token {
        data class Num(val value: Double, val isPercent: Boolean = false) : Token
        data class Op(val ch: Char) : Token
        data object LParen : Token
        data object RParen : Token
    }

    private fun tokenizeSymbolic(raw: String): List<Token>? {
        val tokens = mutableListOf<Token>()
        var i = 0
        val n = raw.length

        while (i < n) {
            val ch = raw[i]
            when {
                ch.isWhitespace() || ch == '$' -> i++
                ch.isDigit() -> {
                    val start = i
                    while (i < n && (raw[i].isDigit() || raw[i] == '.' || raw[i] == ',')) {
                        i++
                    }
                    val numStr = raw.substring(start, i)
                    val value = parseSmartNumber(numStr) ?: return null
                    val isPct = if (i < n && raw[i] == '%') {
                        i++
                        true
                    } else {
                        false
                    }
                    tokens += Token.Num(value, isPct)
                }
                ch == '+' -> {
                    tokens += Token.Op('+')
                    i++
                }
                ch == '-' || ch == '−' -> {
                    tokens += Token.Op('-')
                    i++
                }
                ch == '*' || ch == '×' || ch == 'x' || ch == 'X' -> {
                    tokens += Token.Op('*')
                    i++
                }
                ch == '/' || ch == '÷' -> {
                    tokens += Token.Op('/')
                    i++
                }
                ch == '(' -> {
                    tokens += Token.LParen
                    i++
                }
                ch == ')' -> {
                    tokens += Token.RParen
                    i++
                }
                else -> return null
            }
        }
        return tokens
    }

    private fun evalTokens(tokens: List<Token>): Double? {
        var pos = 0

        fun peek(): Token? = tokens.getOrNull(pos)
        fun consume(): Token = tokens[pos++]

        lateinit var parseExpr: () -> Double?
        lateinit var parseTerm: () -> Double?
        lateinit var parseFactor: () -> Pair<Double, Boolean>?

        parseFactor = {
            when (val t = peek()) {
                is Token.Op -> {
                    if (t.ch == '+' || t.ch == '-') {
                        consume()
                        val inner = parseFactor()
                        inner?.let { (v, pct) -> (if (t.ch == '-') -v else v) to pct }
                    } else {
                        null
                    }
                }
                is Token.Num -> {
                    consume()
                    t.value to t.isPercent
                }
                is Token.LParen -> {
                    consume()
                    val inner = parseExpr()
                    if (inner == null || peek() != Token.RParen) {
                        null
                    } else {
                        consume()
                        inner to false
                    }
                }
                else -> null
            }
        }

        parseTerm = {
            val first = parseFactor()
            if (first == null) {
                null
            } else {
                var acc = if (first.second) first.first / 100.0 else first.first
                var ok = true
                while (ok) {
                    val op = peek() as? Token.Op
                    if (op != null && (op.ch == '*' || op.ch == '/')) {
                        consume()
                        val rhs = parseFactor()
                        if (rhs == null) {
                            ok = false
                        } else {
                            val rhsVal = if (rhs.second) rhs.first / 100.0 else rhs.first
                            if (op.ch == '*') {
                                acc *= rhsVal
                            } else {
                                if (rhsVal == 0.0) {
                                    ok = false
                                } else {
                                    acc /= rhsVal
                                }
                            }
                        }
                    } else {
                        break
                    }
                }
                if (ok) acc else null
            }
        }

        parseExpr = {
            val firstTerm = parseTerm()
            if (firstTerm == null) {
                null
            } else {
                var acc: Double = firstTerm
                var ok = true
                while (ok) {
                    val op = peek() as? Token.Op
                    if (op != null && (op.ch == '+' || op.ch == '-')) {
                        consume()
                        val savedPos = pos
                        val nextFactor = parseFactor()
                        if (nextFactor != null && nextFactor.second &&
                            (peek() as? Token.Op)?.ch !in setOf('*', '/')
                        ) {
                            val pctDelta = acc * (nextFactor.first / 100.0)
                            acc = if (op.ch == '+') acc + pctDelta else acc - pctDelta
                        } else {
                            pos = savedPos
                            val rhs = parseTerm()
                            if (rhs == null) {
                                ok = false
                            } else {
                                acc = if (op.ch == '+') acc + rhs else acc - rhs
                            }
                        }
                    } else {
                        break
                    }
                }
                if (ok) acc else null
            }
        }

        val value = parseExpr() ?: return null
        if (pos != tokens.size) return null
        return value
    }

    private fun normalizeAscii(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}
