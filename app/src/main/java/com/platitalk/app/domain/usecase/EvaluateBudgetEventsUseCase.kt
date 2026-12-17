package com.platitalk.app.domain.usecase

import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.domain.budget.BudgetCoachCopy
import com.platitalk.app.domain.budget.BudgetEngine
import com.platitalk.app.domain.model.BudgetAlertEvent
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.BudgetPreferencesState
import com.platitalk.app.domain.model.MonthlyBudgetSnapshot
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.repository.BudgetRepository
import com.platitalk.app.domain.repository.SubscriptionRepository
import com.platitalk.app.domain.repository.TransactionRepository
import com.platitalk.app.notifications.NotificationHelper
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

data class BudgetEvaluationOutcome(
    val snapshot: MonthlyBudgetSnapshot,
    val events: List<BudgetAlertEvent>,
    val newlyUnlocked: Boolean,
    val immediateBannerMessage: String?
)

/**
 * Evaluates progressive budget milestones, surprise unlock, confidence level-ups,
 * real-time threshold alerts (80%/100%), previous-month verdict, and upcoming fixed expenses
 * while enforcing strict anti-spam deduplication per month and zero spoilers before unlock.
 */
@Singleton
class EvaluateBudgetEventsUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val budgetRepository: BudgetRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val notificationHelper: NotificationHelper
) {
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    suspend operator fun invoke(
        today: LocalDate = LocalDate.now(),
        emitSystemNotifications: Boolean = true,
        includeUpcomingFixedBills: Boolean = false
    ): BudgetEvaluationOutcome {
        val transactions = transactionRepository.getAllSnapshot()
        val subscriptions = subscriptionRepository.getActiveSubscriptions()
        val overrides = budgetRepository.getOverridesSnapshot()
        val prefs = preferencesDataStore.getSnapshot().budget

        val plan = evaluatePure(
            transactions = transactions,
            subscriptions = subscriptions,
            overrides = overrides,
            prefs = prefs,
            today = today,
            includeUpcomingFixedBills = includeUpcomingFixedBills
        )

        // Persist newly triggered milestones so they never repeat
        if (plan.newlyUnlocked) {
            preferencesDataStore.markBudgetUnlocked(plan.snapshot.confidence.tier.level)
        }
        plan.newHighestTierLevel?.let { level ->
            preferencesDataStore.updateBudgetHighestTierNotified(level)
        }
        if (plan.newNotifiedEventKeys.isNotEmpty()) {
            val currentMonthKey = YearMonth.from(today).format(monthFormatter)
            preferencesDataStore.recordBudgetNotifiedEvents(currentMonthKey, plan.newNotifiedEventKeys)
        }
        plan.newVerdictMonthKey?.let { verdictMonthKey ->
            preferencesDataStore.markBudgetVerdictMonth(verdictMonthKey)
        }

        // Dispatch notifications according to user preferences & zero-spoiler rules
        if (emitSystemNotifications) {
            dispatchNotifications(
                events = plan.events,
                tone = prefs.coachTone,
                budgetAlertsEnabled = prefs.notificationsEnabled
            )
        }

        val immediateBanner = buildImmediateBanner(plan.events, prefs.coachTone)

        return BudgetEvaluationOutcome(
            snapshot = plan.snapshot,
            events = plan.events,
            newlyUnlocked = plan.newlyUnlocked,
            immediateBannerMessage = immediateBanner
        )
    }

    private fun dispatchNotifications(
        events: List<BudgetAlertEvent>,
        tone: BudgetCoachTone,
        budgetAlertsEnabled: Boolean
    ) {
        for (event in events) {
            when (event) {
                is BudgetAlertEvent.SurpriseUnlocked -> {
                    val (title, body) = BudgetCoachCopy.unlockNotification(tone)
                    notificationHelper.showBudgetUnlockedAchievementNotification(title, body)
                }

                is BudgetAlertEvent.ConfidenceLevelUp -> {
                    if (!budgetAlertsEnabled) continue
                    val (title, body) = BudgetCoachCopy.levelUpNotification(event.newTier, event.score)
                    notificationHelper.showBudgetLevelUpNotification(title, body, event.newTier.level)
                }

                is BudgetAlertEvent.CategoryThresholdReached -> {
                    if (!budgetAlertsEnabled) continue
                    val (title, body) = BudgetCoachCopy.categoryThresholdAlert(
                        macro = event.macroCategory,
                        percent = event.percent,
                        exceededBy = event.exceededBy,
                        isExceeded = event.isExceeded,
                        tone = tone
                    )
                    notificationHelper.showBudgetCoachNotification(
                        title = title,
                        message = body,
                        tagKey = "cat_${event.macroCategory.key}_${if (event.isExceeded) 100 else 80}"
                    )
                }

                is BudgetAlertEvent.GlobalThresholdReached -> {
                    if (!budgetAlertsEnabled) continue
                    val (title, body) = BudgetCoachCopy.globalThresholdAlert(
                        percent = event.percent,
                        exceededBy = event.exceededBy,
                        isExceeded = event.isExceeded,
                        tone = tone
                    )
                    notificationHelper.showBudgetCoachNotification(
                        title = title,
                        message = body,
                        tagKey = "global_${if (event.isExceeded) 100 else 80}"
                    )
                }

                is BudgetAlertEvent.MonthClosedVerdict -> {
                    if (!budgetAlertsEnabled) continue
                    val (title, body) = BudgetCoachCopy.previousMonthVerdictCopy(event.verdict, tone)
                    notificationHelper.showBudgetCoachNotification(
                        title = title,
                        message = body,
                        tagKey = "verdict_${event.verdict.yearMonth}"
                    )
                }

                is BudgetAlertEvent.UpcomingFixedExpense -> {
                    val (title, body) = BudgetCoachCopy.upcomingFixedExpenseNotification(
                        subscription = event.subscription,
                        daysUntilDue = event.daysUntilDue,
                        budgetUnlocked = event.budgetUnlocked
                    )
                    notificationHelper.showUpcomingFixedExpenseNotification(
                        subscriptionId = event.subscription.id,
                        title = title,
                        message = body,
                        budgetUnlocked = event.budgetUnlocked
                    )
                }
            }
        }
    }

    private fun buildImmediateBanner(
        events: List<BudgetAlertEvent>,
        tone: BudgetCoachTone
    ): String? {
        // Priority: scold > warning > level-up
        val globalOver = events.filterIsInstance<BudgetAlertEvent.GlobalThresholdReached>()
            .firstOrNull { it.isExceeded }
        if (globalOver != null) {
            return BudgetCoachCopy.globalThresholdAlert(
                globalOver.percent,
                globalOver.exceededBy,
                true,
                tone
            ).second
        }

        val catOver = events.filterIsInstance<BudgetAlertEvent.CategoryThresholdReached>()
            .firstOrNull { it.isExceeded }
        if (catOver != null) {
            return BudgetCoachCopy.categoryThresholdAlert(
                catOver.macroCategory,
                catOver.percent,
                catOver.exceededBy,
                true,
                tone
            ).second
        }

        val catWarn = events.filterIsInstance<BudgetAlertEvent.CategoryThresholdReached>()
            .firstOrNull { !it.isExceeded }
        if (catWarn != null) {
            return BudgetCoachCopy.categoryThresholdAlert(
                catWarn.macroCategory,
                catWarn.percent,
                0L,
                false,
                tone
            ).second
        }

        val globalWarn = events.filterIsInstance<BudgetAlertEvent.GlobalThresholdReached>()
            .firstOrNull { !it.isExceeded }
        if (globalWarn != null) {
            return BudgetCoachCopy.globalThresholdAlert(
                globalWarn.percent,
                0L,
                false,
                tone
            ).second
        }

        val levelUp = events.filterIsInstance<BudgetAlertEvent.ConfidenceLevelUp>().firstOrNull()
        if (levelUp != null) {
            return BudgetCoachCopy.levelUpNotification(levelUp.newTier, levelUp.score).first
        }

        return null
    }

    internal data class PureEvaluationPlan(
        val snapshot: MonthlyBudgetSnapshot,
        val events: List<BudgetAlertEvent>,
        val newlyUnlocked: Boolean,
        val newHighestTierLevel: Int?,
        val newNotifiedEventKeys: Set<String>,
        val newVerdictMonthKey: String?
    )

    companion object {
        private val companionMonthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

        internal fun evaluatePure(
            transactions: List<Transaction>,
            subscriptions: List<Subscription>,
            overrides: Map<String, Long>,
            prefs: BudgetPreferencesState,
            today: LocalDate,
            includeUpcomingFixedBills: Boolean
        ): PureEvaluationPlan {
            val currentMonth = YearMonth.from(today)
            val currentMonthKey = currentMonth.format(companionMonthFormatter)
            val alreadySentThisMonth = if (prefs.notifiedEventsMonth == currentMonthKey) {
                prefs.notifiedEvents
            } else {
                emptySet()
            }

            val snapshot = BudgetEngine.computeMonthlySnapshot(
                allTransactions = transactions,
                subscriptions = subscriptions,
                customOverrides = overrides,
                coachTone = prefs.coachTone,
                today = today,
                alreadyUnlocked = prefs.unlocked
            )

            val events = mutableListOf<BudgetAlertEvent>()
            val newKeys = mutableSetOf<String>()
            var newlyUnlocked = false
            var newHighestTier: Int? = null
            var newVerdictMonthKey: String? = null

            val effectiveUnlocked = prefs.unlocked || snapshot.confidence.unlocked

            // 1. Upcoming fixed expenses (24-48h before due date).
            // Works cleanly both before unlock (neutral wording) and after unlock.
            if (includeUpcomingFixedBills) {
                val upcoming = BudgetEngine.findUpcomingFixedExpenses(
                    subscriptions = subscriptions,
                    today = today,
                    lookAheadDays = 2
                )
                for ((sub, daysUntil) in upcoming) {
                    val key = "upcoming_sub:${sub.id}"
                    if (key !in alreadySentThisMonth) {
                        newKeys += key
                        events += BudgetAlertEvent.UpcomingFixedExpense(
                            subscription = sub,
                            daysUntilDue = daysUntil,
                            budgetUnlocked = effectiveUnlocked
                        )
                    }
                }
            }

            // Before budget unlocks: ZERO budget/coach events are ever emitted.
            if (!effectiveUnlocked) {
                return PureEvaluationPlan(
                    snapshot = snapshot,
                    events = events,
                    newlyUnlocked = false,
                    newHighestTierLevel = null,
                    newNotifiedEventKeys = newKeys,
                    newVerdictMonthKey = null
                )
            }

            // 2. Surprise unlock achievement (one-time)
            if (!prefs.unlocked && snapshot.confidence.unlocked) {
                newlyUnlocked = true
                newHighestTier = snapshot.confidence.tier.level
                events += BudgetAlertEvent.SurpriseUnlocked(snapshot)
                // Do not flood the user with threshold scolds on the exact surprise unlock moment
                return PureEvaluationPlan(
                    snapshot = snapshot,
                    events = events,
                    newlyUnlocked = true,
                    newHighestTierLevel = newHighestTier,
                    newNotifiedEventKeys = newKeys,
                    newVerdictMonthKey = null
                )
            }

            // 3. Confidence tier level-up (motivation to reach Master 100%)
            if (snapshot.confidence.tier.level > prefs.highestTierNotified) {
                newHighestTier = snapshot.confidence.tier.level
                events += BudgetAlertEvent.ConfidenceLevelUp(
                    newTier = snapshot.confidence.tier,
                    score = snapshot.confidence.score
                )
            }

            // 4. Previous month verdict (first 7 days of the new month, once per closed month)
            val prevMonthKey = currentMonth.minusMonths(1).format(companionMonthFormatter)
            if (today.dayOfMonth <= 7 && prefs.lastVerdictMonth != prevMonthKey) {
                val verdict = BudgetEngine.evaluatePreviousMonthVerdict(
                    allTransactions = transactions,
                    subscriptions = subscriptions,
                    customOverrides = overrides,
                    today = today
                )
                if (verdict != null) {
                    newVerdictMonthKey = prevMonthKey
                    events += BudgetAlertEvent.MonthClosedVerdict(verdict)
                }
            }

            // 5. Real-time category thresholds (80% warning & 100% scold, max 1 per milestone/month)
            for (cat in snapshot.categories) {
                if (cat.effectiveLimit <= 0L || cat.spentAmount <= 0L) continue
                val pct = (cat.progressRatio * 100f).toInt()
                val key100 = "cat:${cat.macroCategory.key}:100"
                val key80 = "cat:${cat.macroCategory.key}:80"

                when {
                    cat.progressRatio >= 1.0f && key100 !in alreadySentThisMonth -> {
                        newKeys += key100
                        newKeys += key80 // don't also send 80% later
                        events += BudgetAlertEvent.CategoryThresholdReached(
                            macroCategory = cat.macroCategory,
                            percent = pct,
                            exceededBy = (cat.spentAmount - cat.effectiveLimit).coerceAtLeast(0L),
                            isExceeded = true
                        )
                    }

                    cat.progressRatio >= 0.80f &&
                        cat.progressRatio < 1.0f &&
                        key80 !in alreadySentThisMonth &&
                        key100 !in alreadySentThisMonth -> {
                        newKeys += key80
                        events += BudgetAlertEvent.CategoryThresholdReached(
                            macroCategory = cat.macroCategory,
                            percent = pct,
                            exceededBy = 0L,
                            isExceeded = false
                        )
                    }
                }
            }

            // 6. Real-time global monthly threshold (80% & 100%)
            if (snapshot.totalBudgetLimit > 0L && snapshot.totalSpent > 0L) {
                val pct = (snapshot.globalProgressRatio * 100f).toInt()
                val key100 = "global:100"
                val key80 = "global:80"
                when {
                    snapshot.globalProgressRatio >= 1.0f && key100 !in alreadySentThisMonth -> {
                        newKeys += key100
                        newKeys += key80
                        events += BudgetAlertEvent.GlobalThresholdReached(
                            percent = pct,
                            exceededBy = (snapshot.totalSpent - snapshot.totalBudgetLimit).coerceAtLeast(0L),
                            isExceeded = true
                        )
                    }

                    snapshot.globalProgressRatio >= 0.80f &&
                        snapshot.globalProgressRatio < 1.0f &&
                        key80 !in alreadySentThisMonth &&
                        key100 !in alreadySentThisMonth -> {
                        newKeys += key80
                        events += BudgetAlertEvent.GlobalThresholdReached(
                            percent = pct,
                            exceededBy = 0L,
                            isExceeded = false
                        )
                    }
                }
            }

            return PureEvaluationPlan(
                snapshot = snapshot,
                events = events,
                newlyUnlocked = newlyUnlocked,
                newHighestTierLevel = newHighestTier,
                newNotifiedEventKeys = newKeys,
                newVerdictMonthKey = newVerdictMonthKey
            )
        }
    }
}
