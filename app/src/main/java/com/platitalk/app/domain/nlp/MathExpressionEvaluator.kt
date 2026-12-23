package com.platitalk.app.domain.nlp

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Deterministic 100% offline mathematical expression engine for Platitalk.
 *
 * Powers two seamless features:
 * 1. Natural-language inline math in voice & text input:
 *    - "mercado 45 mil + 12 mil" -> 57_000
 *    - "cena 120 mil entre 4" / "pizza 84000 / 3" -> 30_000 / 28_000
 *    - "almuerzo 15000 x 2" / "3 empanadas a 3500" -> 30_000 / 10_500
 *    - "tenis 200 mil - 20%" / "cena 80 mil + 10%" -> 160_000 / 88_000
 * 2. Inline calculator expressions inside amount fields (EditTransactionSheet & AdjustBalanceSheet):
 *    - "120000+450000+85000", "120000÷3", "100000-20%", "50000×2+10%"
 */
object MathExpressionEvaluator {

    private val SMALL_SPOKEN_QTY = mapOf(
        "dos" to 2L, "tres" to 3L, "cuatro" to 4L, "cinco" to 5L,
        "seis" to 6L, "siete" to 7L, "ocho" to 8L, "nueve" to 9L, "diez" to 10L,
        "doce" to 12L
    )

    private val NON_ITEM_WORDS = setOf(
        "billete", "billetes", "las", "la", "el", "los", "de", "del", "en",
        "mil", "millon", "millones", "palo", "palos", "barra", "barras", "luca", "lucas",
        "dia", "dias", "mes", "meses", "hora", "horas", "vez", "veces"
    )

    // Operand token inside natural-language math: "$120.000", "45 mil", "15k", "10 barras", "medio palo", "20%", "3"
    private const val AMOUNT_ATOM =
        """(?:\$\s*)?(?:\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d+)?)\s*(?:%|mil|k|millones?|mill[oó]n|palos?|palitos?|barras?|barritas?|lucas?|lukas?|mel[oó]n|melones|quinas?|gambas?)?(?![\p{L}\d])"""

    private const val MATH_OP =
        """(?:\s*(?:\+|-|−|\*|×|/|÷)\s*|\s+(?:m[aá]s|menos|por|x|entre|dividido(?:\s+(?:entre|por))?)\s+)"""

    // Matches chained math expressions with at least 1 operator: e.g. "45 mil + 12 mil", "120 mil entre 4", "200 mil - 20%"
    private val NATURAL_MATH_CHAIN_REGEX = Regex(
        """(?i)(?<![\p{L}\d])($AMOUNT_ATOM(?:$MATH_OP$AMOUNT_ATOM)+)""",
    )

    // Matches "3 empanadas a 3500" / "dos cafés a 4 mil" / "4 cervezas a $5.000"
    private val QUANTITY_UNIT_PRICE_REGEX = Regex(
        """(?i)(?<![\p{L}\d])(\d{1,2}|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|doce)\s+([\p{L}]+(?:\s+[\p{L}]+)?)\s+a\s+($AMOUNT_ATOM)"""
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
     * returning a [ParsedAmount] whose span covers the mathematical expression so
     * [SpanishNlpParser] cleans the description naturally.
     */
    fun extractNaturalMathAmount(segment: String): ParsedAmount? {
        // 1. Explicit math chains: "45 mil + 12 mil", "120 mil entre 4", "200 mil - 20%", "15000 x 2"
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

        // 2. Quantity × unit price: "3 empanadas a 3500", "dos cafés a 4 mil"
        for (match in QUANTITY_UNIT_PRICE_REGEX.findAll(segment)) {
            val qtyToken = normalizeAscii(match.groupValues[1].trim().lowercase())
            val itemText = match.groupValues[2].trim()
            val priceToken = match.groupValues[3].trim()

            val qty = qtyToken.toLongOrNull() ?: SMALL_SPOKEN_QTY[qtyToken] ?: continue
            if (qty !in 2L..99L) continue

            // Guard against non-item phrases like "dos billetes de 50" or "a las 3"
            val itemWords = normalizeAscii(itemText.lowercase()).split(Regex("\\s+"))
            if (itemWords.any { it in NON_ITEM_WORDS }) continue

            val unitPrice = parseAtomValue(priceToken)?.first ?: continue
            // Avoid matching tiny numbers like dates/hours unless scaled
            if (unitPrice < 100.0) continue

            val total = (qty * unitPrice).roundToLong()
            if (total > 0L) {
                // Only strip "a <price>" from the description so "3 empanadas" remains clean!
                val aPriceIndex = segment.indexOf(
                    string = "a ",
                    startIndex = match.range.first + match.groupValues[1].length + itemText.length,
                    ignoreCase = true
                )
                val stripStart = if (aPriceIndex >= match.range.first) aPriceIndex else match.range.first
                return ParsedAmount(
                    amount = total,
                    startIndex = stripStart,
                    endIndex = match.range.last + 1,
                    rawText = segment.substring(stripStart, match.range.last + 1)
                )
            }
        }

        return null
    }

    /**
     * Returns true if [segment] contains a natural-language math operation
     * (useful to show the live `= $resultado` preview pill in HomeScreen).
     */
    fun containsNaturalMath(segment: String): Boolean = extractNaturalMathAmount(segment) != null

    // -------------------------------------------------------------------------
    // Natural-language chain parser ("45 mil + 12 mil", "200 mil - 20%", "120 mil entre 4")
    // -------------------------------------------------------------------------

    private val SPLIT_OP_REGEX = Regex(
        """(?i)(\s*(?:\+|-|−|\*|×|/|÷)\s*|\s+(?:m[aá]s|menos|por|x|entre|dividido(?:\s+(?:entre|por))?)\s+)"""
    )

    private fun evaluateNaturalChain(expr: String): Long? {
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

        // Guard against date-like patterns such as "2026-12-23" (3-part subtraction with year 1900..2100)
        if (expr.matches(Regex("""^\d{4}-\d{1,2}-\d{1,2}$"""))) return null

        val result = evalTokens(tokens) ?: return null
        if (!result.isFinite() || result <= 0.0 || result > 999_999_999_999.0) return null
        return result.roundToLong()
    }

    private fun normalizeOp(raw: String): Char? {
        val clean = normalizeAscii(raw.trim().lowercase())
        return when {
            clean == "+" || clean == "mas" -> '+'
            clean == "-" || clean == "−" || clean == "menos" -> '-'
            clean == "*" || clean == "×" || clean == "x" || clean == "por" -> '*'
            clean == "/" || clean == "÷" || clean == "entre" || clean.startsWith("dividido") -> '/'
            else -> null
        }
    }

    /**
     * Parses a single monetary/numeric atom such as "$45.000", "45 mil", "15k", "10 barras", "20%", "3".
     * Returns Pair(numericValue, isPercent).
     */
    private fun parseAtomValue(raw: String): Pair<Double, Boolean>? {
        val trimmed = raw.trim().removePrefix("$").trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.endsWith("%")) {
            val numStr = trimmed.dropLast(1).trim()
            val value = parseSmartNumber(numStr) ?: return null
            return value to true
        }

        val norm = normalizeAscii(trimmed.lowercase())
        val m = Regex("""^(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d+)?)\s*([a-z]*)$""").matchEntire(norm)
            ?: return null
        val base = parseSmartNumber(m.groupValues[1]) ?: return null
        val unit = m.groupValues[2]

        val multiplier = when (unit) {
            "" -> 1.0
            "mil", "k", "barra", "barras", "barrita", "barritas",
            "luca", "lucas", "luka", "lukas", "luquita", "luquitas" -> 1_000.0
            "millon", "millones", "palo", "palos", "palito", "palitos", "melon", "melones" -> 1_000_000.0
            "quina", "quinas" -> 500.0
            "gamba", "gambas" -> 100.0
            else -> return null
        }
        return (base * multiplier) to false
    }

    /**
     * Parses Colombian/Latin American formatted numbers:
     * - "15.000" or "1.500.000" -> 15000.0 / 1500000.0 (thousand separators)
     * - "2.5" or "2,5" -> 2.5 (decimal)
     */
    private fun parseSmartNumber(raw: String): Double? {
        val s = raw.trim()
        if (s.isEmpty()) return null

        // Pattern like 15.000 or 1.500.000 (dots separating exact 3-digit groups)
        if (Regex("""^\d{1,3}(\.\d{3})+$""").matches(s)) {
            return s.replace(".", "").toDoubleOrNull()
        }
        // Pattern like 15,000 or 1,500,000
        if (Regex("""^\d{1,3}(,\d{3})+$""").matches(s)) {
            return s.replace(",", "").toDoubleOrNull()
        }
        // Standard decimal with '.' or ','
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
                        val inner = parseFactor() ?: null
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
                        // Peek if the RHS is a single percentage term (e.g. "100000 - 20%" or "80000 + 10%")
                        val savedPos = pos
                        val nextFactor = parseFactor()
                        val isStandalonePercent = nextFactor != null && nextFactor.second &&
                            (peek() as? Token.Op)?.ch !in setOf('*', '/')

                        if (isStandalonePercent && nextFactor != null) {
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
