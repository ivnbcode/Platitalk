package com.platitalk.app.domain.nlp

import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SpanishNlpParserTest {

    private val fixedNow = LocalDateTime.of(2026, 12, 13, 14, 20)

    @Test
    fun `parses multi-item everyday expense sentence into two transactions`() {
        val result = SpanishNlpParser.parse(
            "hoy me gasté 2000 en transporte y un almuerzo de 15 mil",
            now = fixedNow
        )

        assertEquals(2, result.size)

        assertEquals(2000L, result[0].amount)
        assertEquals(TransactionType.GASTO, result[0].type)
        assertEquals("Transporte", result[0].category)
        assertEquals("2026-12-13", result[0].date)

        assertEquals(15_000L, result[1].amount)
        assertEquals(TransactionType.GASTO, result[1].type)
        assertEquals("Comida", result[1].category)
        assertEquals("Almuerzo", result[1].description)
    }

    @Test
    fun `parses subscription recurrence with todos los 12`() {
        val result = SpanishNlpParser.parse(
            "suscripción de torbox de 10595 todos los 12",
            now = fixedNow
        )

        assertEquals(1, result.size)
        val draft = result.first()
        assertEquals(10_595L, draft.amount)
        assertEquals(TransactionType.GASTO, draft.type)
        assertEquals("Suscripciones", draft.category)
        assertTrue(draft.isRecurring)
        assertEquals(12, draft.recurrenceDayOfMonth)
        assertTrue(draft.description.lowercase().contains("torbox"))
    }

    @Test
    fun `parses k suffix amounts including decimal`() {
        val result = SpanishNlpParser.parse("café 4.5k y uber 15k", now = fixedNow)
        assertEquals(2, result.size)
        assertEquals(4_500L, result[0].amount)
        assertEquals(15_000L, result[1].amount)
        assertEquals("Transporte", result[1].category)
    }

    @Test
    fun `parses Colombian lucas and palos amounts`() {
        val r1 = SpanishNlpParser.parse("almuerzo 18 lucas", now = fixedNow)
        assertEquals(1, r1.size)
        assertEquals(18_000L, r1[0].amount)

        val r2 = SpanishNlpParser.parse("arriendo 1 palo", now = fixedNow)
        assertEquals(1, r2.size)
        assertEquals(1_000_000L, r2[0].amount)

        val r3 = SpanishNlpParser.parse("recibí medio millón de bono", now = fixedNow)
        assertEquals(1, r3.size)
        assertEquals(500_000L, r3[0].amount)
        assertEquals(TransactionType.INGRESO, r3[0].type)
    }

    @Test
    fun `parses thousand-separated amounts like 2 dot 500 and 16 dot 000`() {
        val result = SpanishNlpParser.parse("gasolina 16.000 y tinto 2.500", now = fixedNow)
        assertEquals(2, result.size)
        assertEquals(16_000L, result[0].amount)
        assertEquals("Transporte", result[0].category)
        assertEquals(2_500L, result[1].amount)
    }

    @Test
    fun `parses spoken Spanish numbers including compound tens`() {
        val r1 = SpanishNlpParser.parse("compré empanadas por dos mil", now = fixedNow)
        assertEquals(2_000L, r1.first().amount)

        val r2 = SpanishNlpParser.parse("mercado treinta y cinco mil", now = fixedNow)
        assertEquals(1, r2.size)
        assertEquals(35_000L, r2.first().amount)
        assertEquals("Mercado", r2.first().category)

        val r3 = SpanishNlpParser.parse("almuerzo quince mil", now = fixedNow)
        assertEquals(15_000L, r3.first().amount)

        val r4 = SpanishNlpParser.parse("pan tres mil quinientos", now = fixedNow)
        assertEquals(3_500L, r4.first().amount)
    }

    @Test
    fun `parses ayer and antier relative dates`() {
        val rAyer = SpanishNlpParser.parse("ayer pagué gasolina 16000", now = fixedNow)
        assertEquals("2026-12-12", rAyer.first().date)

        val rAntier = SpanishNlpParser.parse("antier compré cine 22 mil", now = fixedNow)
        assertEquals("2026-12-11", rAntier.first().date)
        assertEquals("Entretenimiento", rAntier.first().category)
    }

    @Test
    fun `parses relative times esta manana, mediodia, en la tarde, anoche`() {
        val morning = SpanishNlpParser.parse("esta mañana café 4000", now = fixedNow)
        assertEquals("08:30", morning.first().time)
        assertEquals("2026-12-13", morning.first().date)

        val noon = SpanishNlpParser.parse("al mediodía almuerzo 14 mil", now = fixedNow)
        assertEquals("12:30", noon.first().time)

        val afternoon = SpanishNlpParser.parse("en la tarde bus 3500", now = fixedNow)
        assertEquals("15:30", afternoon.first().time)

        val lastNight = SpanishNlpParser.parse("anoche pizza 32 mil", now = fixedNow)
        assertEquals("20:15", lastNight.first().time)
        assertEquals("2026-12-12", lastNight.first().date)
    }

    @Test
    fun `detects income phrases accurately`() {
        val r1 = SpanishNlpParser.parse("recibí subsidio caja de compensación 117000", now = fixedNow)
        assertEquals(1, r1.size)
        assertEquals(TransactionType.INGRESO, r1[0].type)
        assertEquals(117_000L, r1[0].amount)
        assertEquals("Subsidios", r1[0].category)

        val r2 = SpanishNlpParser.parse("me pagaron salario 2 palos", now = fixedNow)
        assertEquals(TransactionType.INGRESO, r2[0].type)
        assertEquals(2_000_000L, r2[0].amount)
        assertEquals("Salario", r2[0].category)

        val r3 = SpanishNlpParser.parse("me consignaron 85 mil", now = fixedNow)
        assertEquals(TransactionType.INGRESO, r3[0].type)
        assertEquals(85_000L, r3[0].amount)
    }

    @Test
    fun `handles mixed income and expense in same utterance`() {
        val result = SpanishNlpParser.parse(
            "recibí 100 mil de venta y también gasté 12 mil en almuerzo",
            now = fixedNow
        )
        assertEquals(2, result.size)
        assertEquals(TransactionType.INGRESO, result[0].type)
        assertEquals(100_000L, result[0].amount)
        assertEquals(TransactionType.GASTO, result[1].type)
        assertEquals(12_000L, result[1].amount)
    }

    @Test
    fun `does not split compound item description with single amount`() {
        val result = SpanishNlpParser.parse("pan y café 8000", now = fixedNow)
        assertEquals(1, result.size)
        assertEquals(8_000L, result[0].amount)
        assertEquals("Pan y café", result[0].description)
    }

    @Test
    fun `learns emoji category from Room history`() {
        val history = listOf(
            Transaction(
                id = 1,
                date = "2026-12-12",
                time = "12:56",
                type = TransactionType.GASTO,
                description = "Pan",
                category = "🍞",
                amount = 4500
            )
        )
        val result = SpanishNlpParser.parse(
            "compré pan 4500",
            now = fixedNow,
            history = history,
            existingCategories = listOf("🍞", "Transporte")
        )
        assertEquals(1, result.size)
        assertEquals("🍞", result[0].category)
        assertEquals("Pan", result[0].description)
    }

    @Test
    fun `uses inline emoji as category directly`() {
        val result = SpanishNlpParser.parse("pan 🍞 4500", now = fixedNow)
        assertEquals(1, result.size)
        assertEquals("🍞", result[0].category)
        assertEquals("Pan", result[0].description)
        assertEquals(4500L, result[0].amount)
    }

    @Test
    fun `detects cada mes recurrence pattern`() {
        val result = SpanishNlpParser.parse("spotify 17900 cada mes el 5", now = fixedNow)
        assertEquals(1, result.size)
        assertTrue(result[0].isRecurring)
        assertEquals(5, result[0].recurrenceDayOfMonth)
        assertEquals("Suscripciones", result[0].category)
    }

    @Test
    fun `detects generic mensual recurrence defaulting to current day`() {
        val result = SpanishNlpParser.parse("internet mensual 85 mil", now = fixedNow)
        assertEquals(1, result.size)
        assertTrue(result[0].isRecurring)
        assertEquals(13, result[0].recurrenceDayOfMonth)
        assertEquals(85_000L, result[0].amount)
    }

    @Test
    fun `returns empty list when no amount is found`() {
        val result = SpanishNlpParser.parse("hoy caminé por el parque", now = fixedNow)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `splits comma separated multi-item entries`() {
        val result = SpanishNlpParser.parse("café 4000, bus 3500, almuerzo 16000", now = fixedNow)
        assertEquals(3, result.size)
        assertEquals(4000L, result[0].amount)
        assertEquals(3500L, result[1].amount)
        assertEquals(16000L, result[2].amount)
    }

    @Test
    fun `parses non-recurring expense with isRecurring false`() {
        val result = SpanishNlpParser.parse("droguería 24500", now = fixedNow)
        assertEquals(1, result.size)
        assertFalse(result[0].isRecurring)
        assertEquals("Salud", result[0].category)
    }

    @Test
    fun `parses un millon quinientos mil in all spoken, mixed, and Google STT artifact forms`() {
        val cases = listOf(
            "recibí salario un millón quinientos mil",
            "recibí salario 1 millón 500 mil",
            "recibí salario un millón 500 mil",
            "recibí salario un millón 500.000",
            "recibí salario 1 000 500 000",
            "recibí salario 1.000.500.000",
            "recibí salario 1.000.000 500.000",
            "recibí salario 1000000 500000",
            "recibí salario 1 500 000",
            "recibí salario un palo y medio"
        )
        for (phrase in cases) {
            val result = SpanishNlpParser.parse(phrase, now = fixedNow)
            assertEquals("Expected 1 item for: $phrase", 1, result.size)
            assertEquals("Wrong amount for: $phrase", 1_500_000L, result[0].amount)
            assertEquals("Wrong type for: $phrase", TransactionType.INGRESO, result[0].type)
            assertEquals("Wrong category for: $phrase", "Salario", result[0].category)
        }
    }

    @Test
    fun `parses colloquial Colombian million tails and complex compound amounts`() {
        val r1 = SpanishNlpParser.parse("arriendo un millón doscientos", now = fixedNow)
        assertEquals(1, r1.size)
        assertEquals(1_200_000L, r1[0].amount)
        assertEquals("Servicios", r1[0].category)

        val r2 = SpanishNlpParser.parse("arriendo 1 millón 200", now = fixedNow)
        assertEquals(1, r2.size)
        assertEquals(1_200_000L, r2[0].amount)

        val r3 = SpanishNlpParser.parse("pago dos millones trescientos cincuenta mil", now = fixedNow)
        assertEquals(1, r3.size)
        assertEquals(2_350_000L, r3[0].amount)

        val r4 = SpanishNlpParser.parse("almuerzo 15 mil 500", now = fixedNow)
        assertEquals(1, r4.size)
        assertEquals(15_500L, r4[0].amount)

        val r5 = SpanishNlpParser.parse("mercado 500 000", now = fixedNow)
        assertEquals(1, r5.size)
        assertEquals(500_000L, r5[0].amount)
        assertEquals("Mercado", r5[0].category)
    }

    @Test
    fun `classifies Spanish plurals, Colombian terms, and STT phonetic typos`() {
        assertEquals("Comida", SpanishNlpParser.parse("salchichas rancheras 20 mil", now = fixedNow).first().category)
        assertEquals("Comida", SpanishNlpParser.parse("empanadas 6000", now = fixedNow).first().category)
        assertEquals("Hogar", SpanishNlpParser.parse("detergente líquido 18 mil", now = fixedNow).first().category)
        assertEquals("Salud", SpanishNlpParser.parse("medicamentos 45 mil", now = fixedNow).first().category)
        assertEquals("Transporte", SpanishNlpParser.parse("gasolinera 30 mil", now = fixedNow).first().category)
        assertEquals("Mercado", SpanishNlpParser.parse("compras en d1 42 mil", now = fixedNow).first().category)
        assertEquals("Tecnología", SpanishNlpParser.parse("audífonos 85 mil", now = fixedNow).first().category)
        // Fuzzy typo tolerance for SpeechRecognizer phonetic slips
        assertEquals("Salud", SpanishNlpParser.parse("farmasia 25 mil", now = fixedNow).first().category)
        assertEquals("Hogar", SpanishNlpParser.parse("deterjente 12 mil", now = fixedNow).first().category)
    }

    @Test
    fun `weighted history learning prefers majority user category over outlier`() {
        val history = listOf(
            Transaction(id = 5, date = "2026-12-13", time = "10:00", type = TransactionType.GASTO, description = "Pan", category = "🍞", amount = 4500),
            Transaction(id = 4, date = "2026-12-12", time = "10:00", type = TransactionType.GASTO, description = "Pan", category = "🍞", amount = 4500),
            Transaction(id = 3, date = "2026-12-11", time = "10:00", type = TransactionType.GASTO, description = "Pan", category = "🍞", amount = 4000),
            Transaction(id = 2, date = "2026-12-10", time = "10:00", type = TransactionType.GASTO, description = "Pan", category = "Comida", amount = 3500)
        )
        val result = SpanishNlpParser.parse("panes 5000", now = fixedNow, history = history, existingCategories = listOf("🍞", "Comida"))
        assertEquals(1, result.size)
        assertEquals("🍞", result[0].category)
    }

    @Test
    fun `pickBestVoiceTranscript selects cleanest N-best hypothesis`() {
        val (bestText, drafts) = SpanishNlpParser.pickBestVoiceTranscript(
            candidates = listOf(
                "arriendo un millón",
                "arriendo 1.500.000"
            ),
            now = fixedNow
        )
        assertEquals(1, drafts.size)
        assertTrue(bestText.contains("arriendo"))
        assertTrue(drafts.first().amount >= 1_000_000L)
    }
}
