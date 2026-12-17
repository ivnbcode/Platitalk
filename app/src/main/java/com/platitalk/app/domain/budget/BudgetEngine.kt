package com.platitalk.app.domain.budget

import com.platitalk.app.domain.model.AvailableToSpend
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.BudgetConfidenceReport
import com.platitalk.app.domain.model.BudgetConfidenceTier
import com.platitalk.app.domain.model.BudgetMacroCategory
import com.platitalk.app.domain.model.BudgetOverrideKeys
import com.platitalk.app.domain.model.BudgetStatus
import com.platitalk.app.domain.model.CategoryBudget
import com.platitalk.app.domain.model.MonthlyBudgetSnapshot
import com.platitalk.app.domain.model.PreviousMonthVerdict
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Pure, deterministic 100% offline progressive budget engine.
 * - Unlocks only after >= 1 full month of real activity (no spoilers before unlock).
 * - Computes a 0..100 confidence score with 4 progressive tiers.
 * - Groups expenses into 6 clean macro-categories using median filtering (3+ months) and
 *   active subscription floors.
 * - Computes real Available-to-Spend (monthly / weekly / daily) subtracting pending fixed bills
 *   and optional savings goal.
 */
object BudgetEngine {

    private const val MIN_HISTORY_SPAN_DAYS = 30
    private const val MIN_PREV_MONTH_SPAN_DAYS = 28
    private const val MIN_DISTINCT_ACTIVE_DAYS_UNLOCK = 10
    private const val MIN_ACTIVE_TRANSACTIONS_UNLOCK = 12
    private const val MIN_DAYS_FOR_ACTIVE_MONTH = 8
    private const val MIN_TX_FOR_ACTIVE_MONTH = 10
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    fun evaluateConfidence(
        allTransactions: List<Transaction>,
        subscriptions: List<Subscription>,
        today: LocalDate = LocalDate.now(),
        alreadyUnlocked: Boolean = false
    ): BudgetConfidenceReport {
        val active = allTransactions.filter { !it.ignored }
        val dated = active.mapNotNull { tx ->
            runCatching { LocalDate.parse(tx.date) }.getOrNull()?.let { date -> date to tx }
        }

        if (dated.isEmpty()) {
            return BudgetConfidenceReport(
                unlocked = alreadyUnlocked,
                score = if (alreadyUnlocked) 35 else 0,
                tier = BudgetConfidenceTier.fromScore(if (alreadyUnlocked) 35 else 0, alreadyUnlocked),
                nextTier = if (alreadyUnlocked) BudgetConfidenceTier.IN_FOCUS else BudgetConfidenceTier.CALIBRATING,
                motivationHint = "Registra tus movimientos diarios para calibrar tu presupuesto."
            )
        }

        val earliestDate = dated.minOf { it.first }
        val historySpanDays = ChronoUnit.DAYS.between(earliestDate, today).toInt().coerceAtLeast(0)
        val totalDistinctDays = dated.map { it.first }.distinct().size
        val currentMonth = YearMonth.from(today)
        val earliestMonth = YearMonth.from(earliestDate)

        val meetsTimeGate = historySpanDays >= MIN_HISTORY_SPAN_DAYS ||
            (earliestMonth.isBefore(currentMonth) && historySpanDays >= MIN_PREV_MONTH_SPAN_DAYS)
        val meetsActivityGate = totalDistinctDays >= MIN_DISTINCT_ACTIVE_DAYS_UNLOCK ||
            dated.size >= MIN_ACTIVE_TRANSACTIONS_UNLOCK

        val unlocked = alreadyUnlocked || (meetsTimeGate && meetsActivityGate)

        // Count months with meaningful activity
        val byMonth = dated.groupBy { YearMonth.from(it.first) }
        val rawActiveMonths = byMonth.count { (_, entries) ->
            val distinctDays = entries.map { it.first }.distinct().size
            distinctDays >= MIN_DAYS_FOR_ACTIVE_MONTH || entries.size >= MIN_TX_FOR_ACTIVE_MONTH
        }
        val completedActiveMonths = if (unlocked) rawActiveMonths.coerceAtLeast(1) else rawActiveMonths

        // Consistency over trailing 30 days
        val windowStart = today.minusDays(29)
        val activeDaysLast30 = dated
            .asSequence()
            .filter { (d, _) -> !d.isBefore(windowStart) && !d.isAfter(today) }
            .map { it.first }
            .distinct()
            .count()

        // Coverage signals
        val ninetyDaysAgo = today.minusDays(90)
        val hasIncomeData = dated.any { (d, tx) ->
            !d.isBefore(ninetyDaysAgo) && tx.type == TransactionType.INGRESO
        }
        val sixtyDaysAgo = today.minusDays(60)
        val hasFixedExpenses = subscriptions.any { it.active } || dated.any { (d, tx) ->
            !d.isBefore(sixtyDaysAgo) &&
                tx.type == TransactionType.GASTO &&
                BudgetMacroCategory.fromRawCategory(tx.category) == BudgetMacroCategory.VIVIENDA_FIJOS
        }

        val depthPts = when {
            completedActiveMonths <= 0 -> 0
            completedActiveMonths == 1 -> 30
            completedActiveMonths == 2 -> 45
            completedActiveMonths == 3 -> 55
            completedActiveMonths == 4 -> 59
            completedActiveMonths == 5 -> 62
            else -> 65
        }
        val consistencyPts = ((activeDaysLast30.coerceAtMost(18) / 18.0) * 25.0).roundToInt()
        val coveragePts = (if (hasIncomeData) 5 else 0) + (if (hasFixedExpenses) 5 else 0)

        val rawScore = (depthPts + consistencyPts + coveragePts).coerceIn(0, 100)
        val score = if (unlocked) rawScore.coerceAtLeast(BudgetConfidenceTier.CALIBRATING.minScore) else rawScore
        val tier = BudgetConfidenceTier.fromScore(score, unlocked)

        val nextTier = when (tier) {
            BudgetConfidenceTier.LOCKED -> BudgetConfidenceTier.CALIBRATING
            BudgetConfidenceTier.CALIBRATING -> BudgetConfidenceTier.IN_FOCUS
            BudgetConfidenceTier.IN_FOCUS -> BudgetConfidenceTier.PRECISE
            BudgetConfidenceTier.PRECISE -> BudgetConfidenceTier.MASTER
            BudgetConfidenceTier.MASTER -> null
        }

        val motivationHint = buildMotivationHint(
            tier = tier,
            completedActiveMonths = completedActiveMonths,
            activeDaysLast30 = activeDaysLast30,
            hasIncomeData = hasIncomeData,
            hasFixedExpenses = hasFixedExpenses
        )

        return BudgetConfidenceReport(
            unlocked = unlocked,
            score = score,
            tier = tier,
            completedActiveMonths = completedActiveMonths,
            activeDaysLast30 = activeDaysLast30,
            historySpanDays = historySpanDays,
            hasIncomeData = hasIncomeData,
            hasFixedExpenses = hasFixedExpenses,
            nextTier = nextTier,
            motivationHint = motivationHint
        )
    }

    fun computeMonthlySnapshot(
        allTransactions: List<Transaction>,
        subscriptions: List<Subscription>,
        customOverrides: Map<String, Long> = emptyMap(),
        coachTone: BudgetCoachTone = BudgetCoachTone.CON_CARACTER,
        today: LocalDate = LocalDate.now(),
        alreadyUnlocked: Boolean = false
    ): MonthlyBudgetSnapshot {
        val currentMonth = YearMonth.from(today)
        val confidence = evaluateConfidence(
            allTransactions = allTransactions,
            subscriptions = subscriptions,
            today = today,
            alreadyUnlocked = alreadyUnlocked
        )

        val active = allTransactions.filter { !it.ignored }
        val dated = active.mapNotNull { tx ->
            runCatching { LocalDate.parse(tx.date) }.getOrNull()?.let { d -> d to tx }
        }

        val currentMonthTx = dated
            .filter { (d, _) -> YearMonth.from(d) == currentMonth }
            .map { it.second }

        val currentMonthExpenses = currentMonthTx.filter { it.type == TransactionType.GASTO }
        val currentMonthIncome = currentMonthTx
            .filter { it.type == TransactionType.INGRESO }
            .sumOf { it.amount }
        val totalSpentThisMonth = currentMonthExpenses.sumOf { it.amount }

        // Reference history: up to 6 completed months strictly before currentMonth
        val completedMonthsByYm = dated
            .filter { (d, _) -> YearMonth.from(d).isBefore(currentMonth) }
            .groupBy { YearMonth.from(it.first) }
            .entries
            .sortedByDescending { it.key }
            .take(6)

        val expectedMonthlyIncome = computeExpectedMonthlyIncome(
            completedMonths = completedMonthsByYm,
            allDated = dated,
            today = today
        )

        val activeSubs = subscriptions.filter { it.active }
        val currentMonthKey = currentMonth.format(monthFormatter)
        val pendingFixedSubs = activeSubs.filter { sub ->
            sub.lastRegisteredMonth != currentMonthKey &&
                minOf(sub.dayOfMonth.coerceIn(1, 31), currentMonth.lengthOfMonth()) >= today.dayOfMonth
        }
        val pendingFixedAmount = pendingFixedSubs.sumOf { it.amount }

        // Active subscriptions floor grouped by macro-category
        val subsFloorByMacro = activeSubs
            .groupBy { BudgetMacroCategory.fromRawCategory(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        // Spent this month per macro-category (excluding balance adjustment rows from category bars)
        val spentByMacro = currentMonthExpenses
            .filterNot { BudgetMacroCategory.isAdjustmentCategory(it.category) }
            .groupBy { BudgetMacroCategory.fromRawCategory(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        // Suggested limits per macro-category
        val suggestedByMacro = computeSuggestedCategoryLimits(
            completedMonths = completedMonthsByYm,
            allDated = dated,
            today = today,
            subsFloorByMacro = subsFloorByMacro,
            expectedMonthlyIncome = expectedMonthlyIncome
        )

        val expectedMonthPace = (today.dayOfMonth.toFloat() / currentMonth.lengthOfMonth().toFloat())
            .coerceIn(0.03f, 1f)

        val categoryBudgets = BudgetMacroCategory.entries.mapNotNull { macro ->
            val spent = spentByMacro[macro] ?: 0L
            val suggested = suggestedByMacro[macro] ?: 0L
            val custom = customOverrides[macro.key]
            val effective = (custom ?: suggested).coerceAtLeast(0L)
            val floor = subsFloorByMacro[macro] ?: 0L

            if (spent == 0L && effective == 0L && floor == 0L) {
                return@mapNotNull null
            }

            val ratio = if (effective > 0L) spent.toFloat() / effective.toFloat() else if (spent > 0L) 1.5f else 0f
            val status = classifyStatus(ratio, expectedMonthPace)

            CategoryBudget(
                macroCategory = macro,
                spentAmount = spent,
                suggestedLimit = suggested,
                effectiveLimit = effective,
                isCustomOverride = custom != null,
                fixedExpensesFloor = floor,
                progressRatio = ratio,
                status = status,
                remainingAmount = effective - spent
            )
        }.sortedByDescending { it.effectiveLimit.coerceAtLeast(it.spentAmount) }

        val sumCategoryLimits = categoryBudgets.sumOf { it.effectiveLimit }
        val customGlobal = customOverrides[BudgetOverrideKeys.GLOBAL_LIMIT]
        val totalBudgetLimit = (customGlobal ?: sumCategoryLimits).coerceAtLeast(0L)
        val globalRatio = if (totalBudgetLimit > 0L) {
            totalSpentThisMonth.toFloat() / totalBudgetLimit.toFloat()
        } else {
            0f
        }
        val globalStatus = classifyStatus(globalRatio, expectedMonthPace)

        // Available-to-Spend ("Disponible real"):
        // Ingresos - Gastos registrados - Fijos pendientes del mes - Meta de ahorro
        val savingsGoal = (customOverrides[BudgetOverrideKeys.SAVINGS_GOAL] ?: 0L).coerceAtLeast(0L)
        val isProjectedIncome = currentMonthIncome <= 0L && expectedMonthlyIncome > 0L
        val effectiveIncomeBase = when {
            currentMonthIncome > 0L -> currentMonthIncome
            expectedMonthlyIncome > 0L -> expectedMonthlyIncome
            else -> totalBudgetLimit
        }
        val availableTotal = effectiveIncomeBase - totalSpentThisMonth - pendingFixedAmount - savingsGoal
        val remainingDays = (currentMonth.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
        val remainingWeeks = (remainingDays / 7.0).coerceAtLeast(1.0)
        val availablePerWeek = (availableTotal / remainingWeeks).roundToLong()
        val availablePerDay = (availableTotal.toDouble() / remainingDays.toDouble()).roundToLong()

        val availableToSpend = AvailableToSpend(
            effectiveIncomeBase = effectiveIncomeBase,
            actualMonthIncome = currentMonthIncome,
            isProjectedIncome = isProjectedIncome,
            spentSoFar = totalSpentThisMonth,
            pendingFixedExpenses = pendingFixedAmount,
            savingsGoal = savingsGoal,
            availableTotal = availableTotal,
            availablePerWeek = availablePerWeek,
            availablePerDay = availablePerDay,
            remainingDaysInMonth = remainingDays
        )

        val streak = computeStreakMonthsMet(
            allDated = dated,
            subscriptions = activeSubs,
            customGlobalLimit = customGlobal,
            currentMonth = currentMonth
        )

        val worstExceededCategory = categoryBudgets
            .filter { it.status == BudgetStatus.EXCEEDED && it.effectiveLimit > 0L }
            .maxByOrNull { it.spentAmount - it.effectiveLimit }
            ?.let { it.macroCategory to (it.spentAmount - it.effectiveLimit) }

        val coachMessage = BudgetCoachCopy.liveCoachMessage(
            yearMonth = currentMonth,
            globalStatus = globalStatus,
            globalProgressRatio = globalRatio,
            expectedMonthPace = expectedMonthPace,
            totalSpent = totalSpentThisMonth,
            totalLimit = totalBudgetLimit,
            worstCategory = worstExceededCategory,
            streakMonthsMet = streak,
            tone = coachTone
        )

        return MonthlyBudgetSnapshot(
            yearMonth = currentMonth,
            confidence = confidence,
            availableToSpend = availableToSpend,
            totalSpent = totalSpentThisMonth,
            totalBudgetLimit = totalBudgetLimit,
            isGlobalCustomOverride = customGlobal != null,
            globalProgressRatio = globalRatio,
            expectedMonthPace = expectedMonthPace,
            globalStatus = globalStatus,
            categories = categoryBudgets,
            coachMessage = coachMessage,
            streakMonthsMet = streak,
            pendingFixedSubscriptions = pendingFixedSubs
        )
    }

    fun evaluatePreviousMonthVerdict(
        allTransactions: List<Transaction>,
        subscriptions: List<Subscription>,
        customOverrides: Map<String, Long> = emptyMap(),
        today: LocalDate = LocalDate.now()
    ): PreviousMonthVerdict? {
        val currentMonth = YearMonth.from(today)
        val prevMonth = currentMonth.minusMonths(1)
        val active = allTransactions.filter { !it.ignored }
        val dated = active.mapNotNull { tx ->
            runCatching { LocalDate.parse(tx.date) }.getOrNull()?.let { d -> d to tx }
        }

        val prevExpenses = dated
            .filter { (d, tx) -> YearMonth.from(d) == prevMonth && tx.type == TransactionType.GASTO }
            .sumOf { it.second.amount }
        if (prevExpenses <= 0L) return null

        // Reference months strictly before prevMonth to judge prevMonth fairly
        val historyBeforePrev = dated
            .filter { (d, _) -> YearMonth.from(d).isBefore(prevMonth) }
            .groupBy { YearMonth.from(it.first) }
            .entries
            .sortedByDescending { it.key }
            .take(6)

        if (historyBeforePrev.isEmpty()) return null

        val activeSubs = subscriptions.filter { it.active }
        val subsFloor = activeSubs
            .groupBy { BudgetMacroCategory.fromRawCategory(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val prevIncome = computeExpectedMonthlyIncome(
            completedMonths = historyBeforePrev,
            allDated = dated.filter { (d, _) -> YearMonth.from(d).isBefore(prevMonth) },
            today = prevMonth.atEndOfMonth()
        )
        val suggested = computeSuggestedCategoryLimits(
            completedMonths = historyBeforePrev,
            allDated = dated.filter { (d, _) -> YearMonth.from(d).isBefore(prevMonth) },
            today = prevMonth.atEndOfMonth(),
            subsFloorByMacro = subsFloor,
            expectedMonthlyIncome = prevIncome
        )

        val effectiveLimit = customOverrides[BudgetOverrideKeys.GLOBAL_LIMIT]
            ?: suggested.entries.sumOf { (macro, lim) -> customOverrides[macro.key] ?: lim }
        if (effectiveLimit <= 0L) return null

        val delta = effectiveLimit - prevExpenses
        val metGoal = prevExpenses <= effectiveLimit
        val streak = computeStreakMonthsMet(
            allDated = dated,
            subscriptions = activeSubs,
            customGlobalLimit = customOverrides[BudgetOverrideKeys.GLOBAL_LIMIT],
            currentMonth = currentMonth
        )

        return PreviousMonthVerdict(
            yearMonth = prevMonth,
            spentAmount = prevExpenses,
            budgetLimit = effectiveLimit,
            metGoal = metGoal,
            deltaAmount = delta,
            streakMonthsMet = streak
        )
    }

    /**
     * Finds active fixed expenses/subscriptions due within the next [lookAheadDays] (default 2 days)
     * that have not been registered yet for the current month.
     */
    fun findUpcomingFixedExpenses(
        subscriptions: List<Subscription>,
        today: LocalDate = LocalDate.now(),
        lookAheadDays: Int = 2
    ): List<Pair<Subscription, Int>> {
        val currentMonth = YearMonth.from(today)
        val currentMonthKey = currentMonth.format(monthFormatter)
        val results = mutableListOf<Pair<Subscription, Int>>()

        for (sub in subscriptions) {
            if (!sub.active) continue
            if (sub.lastRegisteredMonth == currentMonthKey) continue

            val effectiveDay = minOf(sub.dayOfMonth.coerceIn(1, 31), currentMonth.lengthOfMonth())
            val dueDate = currentMonth.atDay(effectiveDay)
            val daysUntil = ChronoUnit.DAYS.between(today, dueDate).toInt()
            if (daysUntil in 1..lookAheadDays) {
                results += sub to daysUntil
            }
        }
        return results.sortedBy { it.second }
    }

    private fun computeSuggestedCategoryLimits(
        completedMonths: List<Map.Entry<YearMonth, List<Pair<LocalDate, Transaction>>>>,
        allDated: List<Pair<LocalDate, Transaction>>,
        today: LocalDate,
        subsFloorByMacro: Map<BudgetMacroCategory, Long>,
        expectedMonthlyIncome: Long
    ): Map<BudgetMacroCategory, Long> {
        val rawLimits = mutableMapOf<BudgetMacroCategory, Long>()

        if (completedMonths.isNotEmpty()) {
            for (macro in BudgetMacroCategory.entries) {
                val monthlyValues = completedMonths.map { (_, entries) ->
                    entries
                        .asSequence()
                        .map { it.second }
                        .filter { it.type == TransactionType.GASTO }
                        .filterNot { BudgetMacroCategory.isAdjustmentCategory(it.category) }
                        .filter { BudgetMacroCategory.fromRawCategory(it.category) == macro }
                        .sumOf { it.amount }
                }

                val baseEstimate = when {
                    monthlyValues.all { it == 0L } -> 0L
                    monthlyValues.size == 1 -> monthlyValues[0]
                    monthlyValues.size == 2 -> (monthlyValues[0] * 0.6 + monthlyValues[1] * 0.4).roundToLong()
                    else -> medianLong(monthlyValues)
                }

                val floor = subsFloorByMacro[macro] ?: 0L
                val combined = maxOf(baseEstimate, floor)
                rawLimits[macro] = roundBudgetAmount(combined)
            }
        } else {
            // Fallback when user has 30 days spanning partial dates without a full calendar month yet
            val windowStart = today.minusDays(30)
            val trailingExpenses = allDated
                .asSequence()
                .filter { (d, tx) ->
                    !d.isBefore(windowStart) &&
                        !d.isAfter(today) &&
                        tx.type == TransactionType.GASTO &&
                        !BudgetMacroCategory.isAdjustmentCategory(tx.category)
                }
                .map { it.second }
                .toList()

            for (macro in BudgetMacroCategory.entries) {
                val sum = trailingExpenses
                    .filter { BudgetMacroCategory.fromRawCategory(it.category) == macro }
                    .sumOf { it.amount }
                val floor = subsFloorByMacro[macro] ?: 0L
                rawLimits[macro] = roundBudgetAmount(maxOf(sum, floor))
            }
        }

        // Gentle balance protection: if total suggested exceeds expected income, trim discretionary first
        val totalSuggested = rawLimits.values.sum()
        if (expectedMonthlyIncome > 0L && totalSuggested > expectedMonthlyIncome) {
            val excess = totalSuggested - expectedMonthlyIncome
            val discretionaryLimit = rawLimits[BudgetMacroCategory.GUSTOS_OCIO] ?: 0L
            val discretionaryFloor = subsFloorByMacro[BudgetMacroCategory.GUSTOS_OCIO] ?: 0L
            val maxTrim = ((discretionaryLimit - discretionaryFloor).coerceAtLeast(0L) * 0.35).roundToLong()
            val actualTrim = minOf(excess, maxTrim)
            if (actualTrim > 0L) {
                rawLimits[BudgetMacroCategory.GUSTOS_OCIO] = roundBudgetAmount(discretionaryLimit - actualTrim)
            }
        }

        return rawLimits
    }

    private fun computeExpectedMonthlyIncome(
        completedMonths: List<Map.Entry<YearMonth, List<Pair<LocalDate, Transaction>>>>,
        allDated: List<Pair<LocalDate, Transaction>>,
        today: LocalDate
    ): Long {
        val monthlyIncomes = completedMonths.map { (_, entries) ->
            entries
                .asSequence()
                .map { it.second }
                .filter { it.type == TransactionType.INGRESO }
                .filterNot { BudgetMacroCategory.isAdjustmentCategory(it.category) }
                .sumOf { it.amount }
        }.filter { it > 0L }

        if (monthlyIncomes.isNotEmpty()) {
            return when (monthlyIncomes.size) {
                1 -> monthlyIncomes[0]
                2 -> (monthlyIncomes[0] * 0.6 + monthlyIncomes[1] * 0.4).roundToLong()
                else -> medianLong(monthlyIncomes)
            }
        }

        val windowStart = today.minusDays(30)
        return allDated
            .asSequence()
            .filter { (d, tx) ->
                !d.isBefore(windowStart) &&
                    !d.isAfter(today) &&
                    tx.type == TransactionType.INGRESO &&
                    !BudgetMacroCategory.isAdjustmentCategory(tx.category)
            }
            .sumOf { it.second.amount }
    }

    private fun computeStreakMonthsMet(
        allDated: List<Pair<LocalDate, Transaction>>,
        subscriptions: List<Subscription>,
        customGlobalLimit: Long?,
        currentMonth: YearMonth
    ): Int {
        val byMonth = allDated
            .filter { (d, _) -> YearMonth.from(d).isBefore(currentMonth) }
            .groupBy { YearMonth.from(it.first) }
        if (byMonth.size < 2) return 0

        val subsFloor = subscriptions
            .groupBy { BudgetMacroCategory.fromRawCategory(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        var streak = 0
        var cursor = currentMonth.minusMonths(1)
        repeat(12) {
            val monthEntries = byMonth[cursor] ?: return streak
            val spent = monthEntries
                .filter { it.second.type == TransactionType.GASTO }
                .sumOf { it.second.amount }
            if (spent <= 0L) return streak

            val priorMonths = byMonth.entries
                .filter { it.key.isBefore(cursor) }
                .sortedByDescending { it.key }
                .take(6)
            if (priorMonths.isEmpty()) return streak

            val limit = customGlobalLimit ?: computeSuggestedCategoryLimits(
                completedMonths = priorMonths,
                allDated = allDated.filter { (d, _) -> YearMonth.from(d).isBefore(cursor) },
                today = cursor.atEndOfMonth(),
                subsFloorByMacro = subsFloor,
                expectedMonthlyIncome = 0L
            ).values.sum()

            if (limit > 0L && spent <= limit) {
                streak++
                cursor = cursor.minusMonths(1)
            } else {
                return streak
            }
        }
        return streak
    }

    private fun classifyStatus(progressRatio: Float, expectedMonthPace: Float): BudgetStatus =
        when {
            progressRatio >= 1.0f -> BudgetStatus.EXCEEDED
            progressRatio >= 0.80f -> BudgetStatus.WARNING
            progressRatio >= 0.55f && (progressRatio - expectedMonthPace) >= 0.25f -> BudgetStatus.WARNING
            else -> BudgetStatus.ON_TRACK
        }

    private fun buildMotivationHint(
        tier: BudgetConfidenceTier,
        completedActiveMonths: Int,
        activeDaysLast30: Int,
        hasIncomeData: Boolean,
        hasFixedExpenses: Boolean
    ): String {
        if (tier == BudgetConfidenceTier.MASTER) {
            return "¡Alcanzaste el nivel máximo! Mantén tu ritmo de registro para conservar tu precisión al 100%."
        }
        if (!hasIncomeData) {
            return "Registra tus ingresos del mes para sumar +5% de confianza y calcular tu disponible real exacto."
        }
        if (!hasFixedExpenses) {
            return "Agrega un gasto fijo o suscripción mensual para sumar +5% de confianza y reservarlo automáticamente."
        }
        return when (tier) {
            BudgetConfidenceTier.CALIBRATING -> {
                val daysNeeded = (18 - activeDaysLast30).coerceAtLeast(0)
                if (completedActiveMonths < 2) {
                    "Registra tu segundo mes con constancia para subir a Nivel En foco (60%)."
                } else {
                    "Registra $daysNeeded días más este mes para subir a Nivel En foco."
                }
            }
            BudgetConfidenceTier.IN_FOCUS -> {
                val monthsLeft = (3 - completedActiveMonths).coerceAtLeast(1)
                "Estás a $monthsLeft ${if (monthsLeft == 1) "mes" else "meses"} constante de Nivel Preciso (mediana con picos filtrados)."
            }
            BudgetConfidenceTier.PRECISE -> {
                val monthsLeft = (6 - completedActiveMonths).coerceAtLeast(1)
                "Te faltan $monthsLeft ${if (monthsLeft == 1) "mes" else "meses"} de constancia para alcanzar Nivel Maestro."
            }
            else -> "Sigue registrando tus movimientos diarios para mejorar la precisión."
        }
    }

    internal fun medianLong(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            ((sorted[mid - 1] + sorted[mid]) / 2.0).roundToLong()
        }
    }

    private fun roundBudgetAmount(amount: Long): Long {
        if (amount <= 0L) return 0L
        return when {
            amount >= 10_000L -> (ceil(amount / 1_000.0) * 1_000L).toLong()
            amount >= 1_000L -> (ceil(amount / 500.0) * 500L).toLong()
            else -> amount
        }
    }
}
