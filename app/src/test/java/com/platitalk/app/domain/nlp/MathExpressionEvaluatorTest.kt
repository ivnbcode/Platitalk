package com.platitalk.app.domain.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class MathExpressionEvaluatorTest {

    private val now = LocalDateTime.of(2026, 12, 23, 14, 30)

    @Test
    fun `evaluates symbolic arithmetic with precedence and parentheses`() {
        assertEquals(57_500L, MathExpressionEvaluator.evaluateExpression("45000+12500"))
        assertEquals(655_000L, MathExpressionEvaluator.evaluateExpression("120.000 + 450.000 + 85.000"))
        assertEquals(28_000L, MathExpressionEvaluator.evaluateExpression("84000÷3"))
        assertEquals(30_000L, MathExpressionEvaluator.evaluateExpression("15000×2"))
        assertEquals(50_000L, MathExpressionEvaluator.evaluateExpression("10000 + 20000 * 2"))
        assertEquals(60_000L, MathExpressionEvaluator.evaluateExpression("(10000 + 20000) * 2"))
        assertEquals(-15_000L, MathExpressionEvaluator.evaluateExpression("20000 - 35000"))
        assertNull(MathExpressionEvaluator.evaluateExpression("50000 / 0"))
        assertNull(MathExpressionEvaluator.evaluateExpression(""))
    }

    @Test
    fun `evaluates financial percentage discounts and surcharges`() {
        assertEquals(80_000L, MathExpressionEvaluator.evaluateExpression("100000 - 20%"))
        assertEquals(88_000L, MathExpressionEvaluator.evaluateExpression("80000 + 10%"))
        assertEquals(15_000L, MathExpressionEvaluator.evaluateExpression("100000 * 15%"))
        assertTrue(MathExpressionEvaluator.hasMathOperator("100000-20%"))
        assertFalse(MathExpressionEvaluator.hasMathOperator("-50000"))
        assertFalse(MathExpressionEvaluator.hasMathOperator("50000"))
    }

    @Test
    fun `parses natural language math in SpanishNlpParser`() {
        val sum = SpanishNlpParser.parse("mercado 45 mil + 12 mil", now)
        assertEquals(1, sum.size)
        assertEquals(57_000L, sum.first().amount)
        assertEquals("Mercado", sum.first().category)

        val split = SpanishNlpParser.parse("cena 120 mil entre 4", now)
        assertEquals(1, split.size)
        assertEquals(30_000L, split.first().amount)

        val slashDiv = SpanishNlpParser.parse("pizza 84000 / 3", now)
        assertEquals(1, slashDiv.size)
        assertEquals(28_000L, slashDiv.first().amount)

        val mult = SpanishNlpParser.parse("almuerzo 15000 x 2", now)
        assertEquals(1, mult.size)
        assertEquals(30_000L, mult.first().amount)

        val discount = SpanishNlpParser.parse("tenis 200 mil - 20%", now)
        assertEquals(1, discount.size)
        assertEquals(160_000L, discount.first().amount)

        val tip = SpanishNlpParser.parse("cena 80 mil más 10%", now)
        assertEquals(1, tip.size)
        assertEquals(88_000L, tip.first().amount)
    }

    @Test
    fun `parses quantity times unit price naturally`() {
        val empanadas = SpanishNlpParser.parse("3 empanadas a 3500", now)
        assertEquals(1, empanadas.size)
        assertEquals(10_500L, empanadas.first().amount)
        assertTrue(empanadas.first().description.contains("empanadas", ignoreCase = true))

        val cafes = SpanishNlpParser.parse("dos cafés a 4 mil", now)
        assertEquals(1, cafes.size)
        assertEquals(8_000L, cafes.first().amount)
    }

    @Test
    fun `does not confuse dates or colloquial bills with math expressions`() {
        assertNull(MathExpressionEvaluator.extractNaturalMathAmount("2026-12-23"))
        val bill = SpanishNlpParser.parse("un billete de 50 en gasolina", now)
        assertEquals(1, bill.size)
        assertEquals(50_000L, bill.first().amount)
    }
}
