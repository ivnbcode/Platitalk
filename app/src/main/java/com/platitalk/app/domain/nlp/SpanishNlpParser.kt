package com.platitalk.app.domain.nlp

import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class ParsedTransactionDraft(
    val date: String,
    val time: String,
    val type: TransactionType,
    val description: String,
    val category: String,
    val amount: Long,
    val currency: String = "COP",
    val isRecurring: Boolean = false,
    val recurrenceDayOfMonth: Int? = null,
    val isInternalTransferOrCardPayment: Boolean = false
) {
    fun toTransaction(subscriptionId: Long? = null): Transaction = Transaction(
        date = date,
        time = time,
        type = type,
        description = description,
        category = category,
        amount = amount,
        currency = currency,
        ignored = isInternalTransferOrCardPayment,
        subscriptionId = subscriptionId
    )
}

/**
 * Deterministic 100% offline NLP engine for everyday Colombian/Latin American Spanish.
 * Target latency: < 5 ms.
 */
object SpanishNlpParser {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    private val incomeKeywords = listOf(
        "recibi", "me pagaron", "ingreso", "ingresos", "subsidio", "salario", "sueldo",
        "gane", "me gane", "me consignaron", "consignacion", "nomina", "me transfirieron",
        "me devolvieron", "reembolso", "cobre", "bono", "prima", "me entro", "me entraron",
        "vendi", "venta", "me cayo", "me cayeron", "me cuadre", "me rebusque", "rebusque",
        "me dieron la liga", "me dieron liga", "me pasaron", "me giraron", "me mandaron",
        "me tiraron", "me soltaron", "quincena"
    )

    private val expenseResetKeywords = listOf(
        "gaste", "me gaste", "compre", "pague", "gasto", "egreso", "me costo", "costo", "salio en",
        "me baje de", "me baje", "solte", "me clavaron", "me clavo", "me tumbo", "me tumbaron",
        "puse pa", "puse para", "di de liga", "di liga", "me comi", "me tome", "me bebi",
        "cogi", "me cogi", "eche", "le eche", "abone"
    )

    private val recurrencePatterns = listOf(
        Regex("""(?i)(?<![\p{L}\d])todos\s+los\s+(?:d[ií]as?\s+)?(\d{1,2})(?![\p{L}\d])"""),
        Regex("""(?i)(?<![\p{L}\d])cada\s+mes\s+(?:el\s+(?:d[ií]a\s+)?)?(\d{1,2})(?![\p{L}\d])"""),
        Regex("""(?i)(?<![\p{L}\d])el\s+(?:d[ií]a\s+)?(\d{1,2})\s+de\s+cada\s+mes(?![\p{L}\d])"""),
        Regex("""(?i)(?<![\p{L}\d])mensual(?:mente)?\s+(?:el\s+(?:d[ií]a\s+)?|d[ií]a\s+)(\d{1,2})(?![\p{L}\d])""")
    )

    private val genericMonthlyRegex = Regex("""(?i)(?<![\p{L}\d])(mensual|mensualmente|cada\s+mes|recurrente)(?![\p{L}\d])""")

    private val explicitTimeRegex = Regex("""(?i)(?<![\p{L}\d])a\s+las?\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?(?![\p{L}\d])""")

    private val daysAgoRegex = Regex("""(?i)(?<![\p{L}\d])hace\s+(\d{1,2})\s+d[ií]as?(?![\p{L}\d])""")

    private fun wordRegex(pattern: String): Regex = Regex("""(?i)(?<![\p{L}\d])(?:$pattern)(?![\p{L}\d])""")

    private val fillerPhrases = listOf(
        wordRegex("""me\s+gast[eé]"""),
        wordRegex("""gast[eé]"""),
        wordRegex("""compr[eé]"""),
        wordRegex("""pagu[eé]"""),
        wordRegex("""recib[ií]"""),
        wordRegex("""me\s+pagaron"""),
        wordRegex("""me\s+consignaron"""),
        wordRegex("""me\s+transfirieron"""),
        wordRegex("""me\s+devolvieron"""),
        wordRegex("""me\s+entraron"""),
        wordRegex("""me\s+entr[oó]"""),
        wordRegex("""me\s+cayeron"""),
        wordRegex("""me\s+cay[oó]"""),
        wordRegex("""me\s+cuadr[eé]"""),
        wordRegex("""me\s+pasaron"""),
        wordRegex("""me\s+giraron"""),
        wordRegex("""me\s+mandaron"""),
        wordRegex("""me\s+tiraron"""),
        wordRegex("""me\s+soltaron"""),
        wordRegex("""me\s+gan[eé]"""),
        wordRegex("""me\s+dieron"""),
        wordRegex("""me\s+baj[eé]\s+de"""),
        wordRegex("""me\s+baj[eé]"""),
        wordRegex("""solt[eé]"""),
        wordRegex("""me\s+clavaron"""),
        wordRegex("""me\s+clav[oó]"""),
        wordRegex("""me\s+tumbaron"""),
        wordRegex("""me\s+tumb[oó]"""),
        wordRegex("""me\s+com[ií]"""),
        wordRegex("""me\s+tom[eé]"""),
        wordRegex("""me\s+beb[ií]"""),
        wordRegex("""me\s+cog[ií]"""),
        wordRegex("""cog[ií]"""),
        wordRegex("""le\s+ech[eé]"""),
        wordRegex("""ech[eé]"""),
        wordRegex("""abon[eé]"""),
        wordRegex("""gan[eé]"""),
        wordRegex("""cobr[eé]"""),
        wordRegex("""me\s+cost[oó]"""),
        wordRegex("""cost[oó]"""),
        wordRegex("""se\s+fue"""),
        wordRegex("""puse\s+pa'?"""),
        wordRegex("""puse"""),
        wordRegex("""di"""),
        wordRegex("""tambi[eé]n"""),
        wordRegex("""adem[aá]s"""),
        wordRegex("""luego"""),
        wordRegex("""despu[eé]s"""),
        wordRegex("""por\s+valor\s+de"""),
        wordRegex("""valor\s+de"""),
        wordRegex("""de\s+plata"""),
        wordRegex("""plata"""),
        wordRegex("""platirri"""),
        wordRegex("""billullo"""),
        wordRegex("""biyuyo"""),
        wordRegex("""marmaja"""),
        wordRegex("""pesares"""),
        wordRegex("""pesos"""),
        wordRegex("""cop""")
    )

    private val temporalStripPatterns = listOf(
        wordRegex("""anteayer"""),
        wordRegex("""antier"""),
        wordRegex("""ayer"""),
        wordRegex("""hoy"""),
        wordRegex("""esta\s+ma[ñn]ana"""),
        wordRegex("""en\s+la\s+ma[ñn]ana"""),
        wordRegex("""por\s+la\s+ma[ñn]ana"""),
        wordRegex("""al\s+mediod[ií]a"""),
        wordRegex("""mediod[ií]a"""),
        wordRegex("""medio\s+d[ií]a"""),
        wordRegex("""en\s+la\s+tarde"""),
        wordRegex("""esta\s+tarde"""),
        wordRegex("""por\s+la\s+tarde"""),
        wordRegex("""anoche"""),
        wordRegex("""en\s+la\s+noche"""),
        wordRegex("""esta\s+noche"""),
        wordRegex("""por\s+la\s+noche"""),
        explicitTimeRegex,
        daysAgoRegex
    )

    private val leadingStopWords = setOf(
        "en", "de", "del", "por", "para", "pa", "pa'", "pal", "un", "una", "unos", "unas",
        "el", "la", "los", "las", "al", "a", "y", "con", "mi", "mis"
    )

    private val trailingStopWords = setOf(
        "en", "de", "del", "por", "para", "pa", "pa'", "pal", "a", "con", "y", "el", "la", "un", "una"
    )

    private val emojiRegex = Regex("[\\p{So}\\p{Cn}][\\uFE0E\\uFE0F]?(?:\\u200D[\\p{So}\\p{Cn}][\\uFE0E\\uFE0F]?)*")

    fun parse(
        input: String,
        now: LocalDateTime = LocalDateTime.now(),
        history: List<Transaction> = emptyList(),
        existingCategories: List<String> = emptyList()
    ): List<ParsedTransactionDraft> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Step 1: Extract global fallback date/time from the whole utterance
        val (globalDate, globalTime) = extractDateAndTime(trimmed, now)
        val globalType = detectType(trimmed, defaultType = null)

        // Step 2: Smart segmentation preserving compound Spanish numbers and multi-word descriptions
        val segments = splitIntoSegments(trimmed)

        val drafts = mutableListOf<ParsedTransactionDraft>()
        var inheritedType = globalType ?: TransactionType.GASTO

        for (segment in segments) {
            val amountMatch = MathExpressionEvaluator.extractNaturalMathAmount(segment)
                ?: AmountParser.extractFirst(segment)
                ?: continue

            // Per-segment date/time override if explicitly mentioned in that clause
            val (segDate, segTime) = extractDateAndTime(
                text = segment,
                now = now,
                defaultDate = globalDate,
                defaultTime = globalTime
            )

            // Per-segment recurrence detection
            val (isRecurring, dayOfMonth) = extractRecurrence(segment, segDate)

            // Per-segment type detection (inherits if not explicitly switched)
            val explicitSegType = detectType(segment, defaultType = null)
            val type = explicitSegType ?: inheritedType
            inheritedType = type

            // Detect credit card payoffs & own-account transfers (should not double-count as expenses)
            val isCardPaymentOrOwnTransfer = type == TransactionType.GASTO &&
                isInternalTransferOrCardPayment(segment)

            // Clean description by removing amount span, temporal phrases, recurrence clauses, and fillers
            val cleanDesc = buildCleanDescription(segment, amountMatch)

            // Classify category using history learning + dictionary + inline emojis
            val category = CategoryClassifier.classify(
                rawSegment = segment,
                cleanDescription = cleanDesc,
                type = type,
                isRecurring = isRecurring,
                history = history,
                existingCategories = existingCategories
            )

            val finalDesc = cleanDesc.ifBlank { category }

            drafts += ParsedTransactionDraft(
                date = segDate.format(dateFormatter),
                time = segTime.format(timeFormatter),
                type = type,
                description = finalDesc,
                category = category,
                amount = amountMatch.amount,
                currency = "COP",
                isRecurring = isRecurring,
                recurrenceDayOfMonth = dayOfMonth,
                isInternalTransferOrCardPayment = isCardPaymentOrOwnTransfer
            )
        }

        return drafts
    }

    /**
     * Evaluates N-best alternatives returned by Android SpeechRecognizer (EXTRA_MAX_RESULTS)
     * and picks the transcript that yields the cleanest, most plausible financial parse.
     */
    fun pickBestVoiceTranscript(
        candidates: List<String>,
        now: LocalDateTime = LocalDateTime.now(),
        history: List<Transaction> = emptyList(),
        existingCategories: List<String> = emptyList()
    ): Pair<String, List<ParsedTransactionDraft>> {
        val cleanCandidates = candidates.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanCandidates.isEmpty()) return "" to emptyList()

        var bestTranscript = cleanCandidates.first()
        var bestDrafts = parse(bestTranscript, now, history, existingCategories)
        var bestScore = scoreParse(bestDrafts, rankIndex = 0)

        for (index in 1 until cleanCandidates.size) {
            val candidate = cleanCandidates[index]
            val parsed = parse(candidate, now, history, existingCategories)
            val score = scoreParse(parsed, rankIndex = index)
            if (score > bestScore) {
                bestScore = score
                bestTranscript = candidate
                bestDrafts = parsed
            }
        }

        return bestTranscript to bestDrafts
    }

    private fun scoreParse(drafts: List<ParsedTransactionDraft>, rankIndex: Int): Double {
        if (drafts.isEmpty()) return -10.0 - rankIndex
        var score = 10.0 - (rankIndex * 1.2) // Respect STT top-rank confidence as tie-breaker
        for (draft in drafts) {
            // Reward realistic personal-finance amounts (penalize absurd billion-peso STT glitches)
            if (draft.amount in 100L..500_000_000L) score += 6.0 else score -= 8.0
            if (draft.category != "General" && draft.category != "Ingresos") score += 2.5
            if (draft.description.length >= 3 && !draft.description.all { it.isDigit() }) score += 2.0
        }
        return score
    }

    private fun extractDateAndTime(
        text: String,
        now: LocalDateTime,
        defaultDate: LocalDate = now.toLocalDate(),
        defaultTime: LocalTime = now.toLocalTime()
    ): Pair<LocalDate, LocalTime> {
        val lower = AmountParser.stripAccents(text.lowercase())
        var date = defaultDate
        var time = defaultTime

        // Relative date
        val daysAgoMatch = daysAgoRegex.find(lower)
        when {
            daysAgoMatch != null -> {
                val days = daysAgoMatch.groupValues[1].toLongOrNull() ?: 0L
                date = now.toLocalDate().minusDays(days)
            }
            Regex("\\b(anteayer|antier)\\b").containsMatchIn(lower) -> {
                date = now.toLocalDate().minusDays(2)
            }
            Regex("\\bayer\\b").containsMatchIn(lower) -> {
                date = now.toLocalDate().minusDays(1)
            }
            Regex("\\bhoy\\b").containsMatchIn(lower) -> {
                date = now.toLocalDate()
            }
        }

        // Relative or explicit time
        val explicitTime = explicitTimeRegex.find(lower)
        when {
            explicitTime != null -> {
                var hour = explicitTime.groupValues[1].toIntOrNull() ?: time.hour
                val minute = explicitTime.groupValues[2].toIntOrNull() ?: 0
                val period = explicitTime.groupValues[3].replace(".", "")
                if (period == "pm" && hour in 1..11) hour += 12
                if (period == "am" && hour == 12) hour = 0
                if (hour in 0..23 && minute in 0..59) {
                    time = LocalTime.of(hour, minute)
                }
            }
            Regex("\\b(esta manana|en la manana|por la manana)\\b").containsMatchIn(lower) -> {
                time = LocalTime.of(8, 30)
            }
            Regex("\\b(mediodia|medio dia)\\b").containsMatchIn(lower) -> {
                time = LocalTime.of(12, 30)
            }
            Regex("\\b(en la tarde|esta tarde|por la tarde)\\b").containsMatchIn(lower) -> {
                time = LocalTime.of(15, 30)
            }
            Regex("\\banoche\\b").containsMatchIn(lower) -> {
                // "anoche" refers to last night if no explicit "hoy" was said
                if (!Regex("\\bhoy\\b").containsMatchIn(lower) && !Regex("\\bayer\\b").containsMatchIn(lower)) {
                    date = now.toLocalDate().minusDays(1)
                }
                time = LocalTime.of(20, 15)
            }
            Regex("\\b(en la noche|esta noche|por la noche)\\b").containsMatchIn(lower) -> {
                time = LocalTime.of(20, 15)
            }
        }

        return date to time
    }

    private fun extractRecurrence(text: String, fallbackDate: LocalDate): Pair<Boolean, Int?> {
        for (pattern in recurrencePatterns) {
            val match = pattern.find(text)
            if (match != null) {
                val day = match.groupValues[1].toIntOrNull()
                if (day != null && day in 1..31) return true to day
            }
        }
        if (genericMonthlyRegex.containsMatchIn(text)) {
            return true to fallbackDate.dayOfMonth
        }
        return false to null
    }

    private fun splitIntoSegments(text: String): List<String> {
        // Strong connectors first
        val strongSplitRegex = Regex("""(?i)(?:\s+y\s+tambi[eé]n\s+|\s+tambi[eé]n\s+|\s+adem[aá]s\s+|\s+luego\s+|\s+despu[eé]s\s+|\s*;\s*|\n+)""")
        val initialChunks = text.split(strongSplitRegex).map { it.trim() }.filter { it.isNotEmpty() }

        val result = mutableListOf<String>()
        for (chunk in initialChunks) {
            result += splitByWeakConnectors(chunk)
        }
        return result
    }

    /**
     * Splits a chunk on `,` or ` y ` ONLY when both sides contain a valid amount.
     * This protects compound Spanish numbers ("treinta y cinco mil") AND compound items ("pan y café 8000").
     */
    private fun splitByWeakConnectors(chunk: String): List<String> {
        val amounts = AmountParser.extractAll(chunk)
        if (amounts.size <= 1) return listOf(chunk)

        // Find candidate separators (`,` or ` y ` / ` e `) that fall OUTSIDE any amount span
        val sepRegex = Regex("""(?i)(?:\s*,\s*|\s+[ye]\s+)""")
        val separators = sepRegex.findAll(chunk).filter { sep ->
            amounts.none { amt -> sep.range.first >= amt.startIndex && sep.range.last < amt.endIndex }
        }.toList()

        if (separators.isEmpty()) return listOf(chunk)

        val parts = mutableListOf<String>()
        var sliceStart = 0
        for (sep in separators) {
            val leftCandidate = chunk.substring(sliceStart, sep.range.first).trim()
            val rightCandidate = chunk.substring(sep.range.last + 1).trim()
            if (AmountParser.containsAmount(leftCandidate) && AmountParser.containsAmount(rightCandidate)) {
                parts += leftCandidate
                sliceStart = sep.range.last + 1
            }
        }
        val tail = chunk.substring(sliceStart).trim()
        if (tail.isNotEmpty()) parts += tail

        return if (parts.isEmpty()) listOf(chunk) else parts
    }

    private fun detectType(text: String, defaultType: TransactionType?): TransactionType? {
        val norm = AmountParser.stripAccents(text.lowercase())
        val isIncome = incomeKeywords.any { kw ->
            Regex("(?<![\\p{L}\\d])${Regex.escape(kw)}(?![\\p{L}\\d])").containsMatchIn(norm)
        }
        if (isIncome) return TransactionType.INGRESO

        val isExpense = expenseResetKeywords.any { kw ->
            Regex("(?<![\\p{L}\\d])${Regex.escape(kw)}(?![\\p{L}\\d])").containsMatchIn(norm)
        }
        if (isExpense) return TransactionType.GASTO

        return defaultType
    }

    private fun buildCleanDescription(segment: String, amountMatch: ParsedAmount): String {
        // 1. Remove primary amount span + any extra math modifier spans (descending order to keep indices valid)
        val allSpans = buildList {
            if (amountMatch.startIndex in 0 until amountMatch.endIndex && amountMatch.endIndex <= segment.length) {
                add(amountMatch.startIndex until amountMatch.endIndex)
            }
            amountMatch.extraSpansToStrip.forEach { range ->
                val start = range.first.coerceIn(0, segment.length)
                val endExcl = (range.last + 1).coerceIn(start, segment.length)
                if (start < endExcl) add(start until endExcl)
            }
        }.sortedByDescending { it.first }

        var cleaned = segment
        var lastRemovedStart = Int.MAX_VALUE
        for (span in allSpans) {
            val endExcl = minOf(span.last + 1, lastRemovedStart)
            if (span.first < endExcl) {
                cleaned = cleaned.removeRange(span.first, endExcl)
                lastRemovedStart = span.first
            }
        }

        // 2. Remove recurrence clauses
        for (pattern in recurrencePatterns) {
            cleaned = cleaned.replace(pattern, " ")
        }
        cleaned = cleaned.replace(genericMonthlyRegex, " ")

        // 3. Remove temporal expressions
        for (pattern in temporalStripPatterns) {
            cleaned = cleaned.replace(pattern, " ")
        }

        // 4. Remove filler phrases
        for (pattern in fillerPhrases) {
            cleaned = cleaned.replace(pattern, " ")
        }

        // 5. Remove inline emoji from description (it goes into category)
        cleaned = cleaned.replace(emojiRegex, " ")

        // 6. Clean stray punctuation and whitespace
        cleaned = cleaned
            .replace(Regex("""[.,;:!?$]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        // 7. Trim leading and trailing Spanish stop words
        val words = cleaned.split(" ").filter { it.isNotBlank() }.toMutableList()
        while (words.isNotEmpty() && AmountParser.stripAccents(words.first().lowercase()) in leadingStopWords) {
            words.removeAt(0)
        }
        while (words.isNotEmpty() && AmountParser.stripAccents(words.last().lowercase()) in trailingStopWords) {
            words.removeAt(words.lastIndex)
        }

        val joined = words.joinToString(" ").trim()
        if (joined.isEmpty()) return ""
        return joined.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }
    }

    private val cardPayoffRegex = Regex(
        """(?i)(?<![\p{L}\d])(?:pago|pague|pagar|abono|abone|abonar|cuota)\s+(?:de\s+|a\s+)?(?:la\s+|mi\s+)?(?:tarjeta(?:\s+de\s+credito)?|tc|mastercard|visa|amex|tarjeta\s+nu)(?![\p{L}\d])"""
    )

    private val ownTransferBetweenAccountsRegex = Regex(
        """(?i)(?<![\p{L}\d])(?:pase|pasar|transferi|transferencia|movi|traspaso|traspase)\s+(?:plata\s+|dinero\s+)?(?:de|desde)\s+(?:mi\s+)?(?:nequi|daviplata|bancolombia|nu|lulobank|lulo|davivienda|bbva|bogota|efectivo|ahorros|cuenta)\s+(?:a|para|hacia)\s+(?:mi\s+)?(?:nequi|daviplata|bancolombia|nu|lulobank|lulo|davivienda|bbva|bogota|efectivo|ahorros|cuenta)(?![\p{L}\d])"""
    )

    private val ownTransferToMyAccountRegex = Regex(
        """(?i)(?<![\p{L}\d])(?:(?:pase|transferi|movi|traspase)\s+(?:plata\s+|dinero\s+)?(?:a|para)\s+mi\s+(?:cuenta|nequi|daviplata|bancolombia|nu|bolsillo|ahorros)|(?:transferencia|traspaso)\s+entre\s+(?:mis\s+)?cuentas)(?![\p{L}\d])"""
    )

    internal fun isInternalTransferOrCardPayment(rawSegment: String): Boolean {
        val norm = AmountParser.stripAccents(rawSegment.lowercase()).trim()
        if (norm.isEmpty()) return false
        return cardPayoffRegex.containsMatchIn(norm) ||
            ownTransferBetweenAccountsRegex.containsMatchIn(norm) ||
            ownTransferToMyAccountRegex.containsMatchIn(norm)
    }
}
