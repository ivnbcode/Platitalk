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

        val cadaUno = SpanishNlpParser.parse("2 almuerzos de 18 mil cada uno", now)
        assertEquals(1, cadaUno.size)
        assertEquals(36_000L, cadaUno.first().amount)
        assertTrue(cadaUno.first().description.contains("almuerzos", ignoreCase = true))

        val deA = SpanishNlpParser.parse("4 cervezas de a 5 barras c/u", now)
        assertEquals(1, deA.size)
        assertEquals(20_000L, deA.first().amount)
    }

    @Test
    fun `parses interleaved concept between amount and spoken math modifiers`() {
        // Exact user bug report: "20 mil en almuerzos por 2" & STT variant "20 mil en almuerzos x 2"
        val lunchPor = SpanishNlpParser.parse("20 mil en almuerzos por 2", now)
        assertEquals(1, lunchPor.size)
        assertEquals(40_000L, lunchPor.first().amount)
        assertEquals("Almuerzos", lunchPor.first().description)

        val lunchX = SpanishNlpParser.parse("20 mil en almuerzos x 2", now)
        assertEquals(1, lunchX.size)
        assertEquals(40_000L, lunchX.first().amount)
        assertEquals("Almuerzos", lunchX.first().description)

        val lunchSpoken = SpanishNlpParser.parse("20 mil en almuerzos por dos", now)
        assertEquals(1, lunchSpoken.size)
        assertEquals(40_000L, lunchSpoken.first().amount)
        assertEquals("Almuerzos", lunchSpoken.first().description)

        val dinnerSplit = SpanishNlpParser.parse("120 mil de cena entre cuatro", now)
        assertEquals(1, dinnerSplit.size)
        assertEquals(30_000L, dinnerSplit.first().amount)
        assertEquals("Cena", dinnerSplit.first().description)

        val discountVoice = SpanishNlpParser.parse("200 mil en tenis con 20 por ciento de descuento", now)
        assertEquals(1, discountVoice.size)
        assertEquals(160_000L, discountVoice.first().amount)
        assertEquals("Tenis", discountVoice.first().description)

        val tipVoice = SpanishNlpParser.parse("80 mil de cena con 10 por ciento de propina", now)
        assertEquals(1, tipVoice.size)
        assertEquals(88_000L, tipVoice.first().amount)
        assertEquals("Cena", tipVoice.first().description)

        val delivery = SpanishNlpParser.parse("45 mil en pizza más 5 mil de domicilio", now)
        assertEquals(1, delivery.size)
        assertEquals(50_000L, delivery.first().amount)
        assertEquals("Pizza", delivery.first().description)

        // Chained tip + split: 120.000 + 10% = 132.000 / 4 = 33.000
        val tipAndSplit = SpanishNlpParser.parse("120 mil de cena más 10% de propina entre 4", now)
        assertEquals(1, tipAndSplit.size)
        assertEquals(33_000L, tipAndSplit.first().amount)
        assertEquals("Cena", tipAndSplit.first().description)
    }

    @Test
    fun `parses Latin American shared-bill and fraction idioms`() {
        val aMedias = SpanishNlpParser.parse("uber 24 mil a medias", now)
        assertEquals(1, aMedias.size)
        assertEquals(12_000L, aMedias.first().amount)
        assertEquals("Uber", aMedias.first().description)

        val mitiMiti = SpanishNlpParser.parse("cena 90 mil miti miti", now)
        assertEquals(1, mitiMiti.size)
        assertEquals(45_000L, mitiMiti.first().amount)
        assertEquals("Cena", mitiMiti.first().description)

        val laMitad = SpanishNlpParser.parse("la mitad de 80 mil en arriendo", now)
        assertEquals(1, laMitad.size)
        assertEquals(40_000L, laMitad.first().amount)
        assertEquals("Arriendo", laMitad.first().description)

        val elDoble = SpanishNlpParser.parse("el doble de 15 mil en almuerzo", now)
        assertEquals(1, elDoble.size)
        assertEquals(30_000L, elDoble.first().amount)
        assertEquals("Almuerzo", elDoble.first().description)
    }

    @Test
    fun `does not confuse dates, price prepositions, multi-items, or colloquial bills with math`() {
        assertNull(MathExpressionEvaluator.extractNaturalMathAmount("2026-12-24"))

        val bill = SpanishNlpParser.parse("un billete de 50 en gasolina", now)
        assertEquals(1, bill.size)
        assertEquals(50_000L, bill.first().amount)

        val pricePor = SpanishNlpParser.parse("camisa por 50 mil", now)
        assertEquals(1, pricePor.size)
        assertEquals(50_000L, pricePor.first().amount)

        val twoItems = SpanishNlpParser.parse("almuerzo 15 mil y café 4 mil", now)
        assertEquals(2, twoItems.size)
        assertEquals(15_000L, twoItems[0].amount)
        assertEquals(4_000L, twoItems[1].amount)
    }
}
