package com.platitalk.app.domain.model

import androidx.compose.runtime.Immutable
import com.platitalk.app.domain.nlp.AmountParser
import java.time.YearMonth

/**
 * Six macro-categories used exclusively inside the Progressive Budget view so users never
 * suffer from 13-bar budget fatigue while keeping rich automatic NLP categorization underneath.
 */
enum class BudgetMacroCategory(
    val key: String,
    val label: String,
    val subtitle: String,
    val isDiscretionary: Boolean = false
) {
    VIVIENDA_FIJOS(
        key = "VIVIENDA_FIJOS",
        label = "Vivienda y Fijos",
        subtitle = "Arriendo, servicios, hogar y suscripciones"
    ),
    COMIDA_MERCADO(
        key = "COMIDA_MERCADO",
        label = "Comida y Mercado",
        subtitle = "Mercado, restaurantes y alimentación diaria"
    ),
    TRANSPORTE(
        key = "TRANSPORTE",
        label = "Transporte",
        subtitle = "Pasajes, gasolina, apps y movilidad"
    ),
    GUSTOS_OCIO(
        key = "GUSTOS_OCIO",
        label = "Gustos y Ocio",
        subtitle = "Salidas, ropa, tecnología y regalos",
        isDiscretionary = true
    ),
    SALUD_EDUCACION(
        key = "SALUD_EDUCACION",
        label = "Salud y Educación",
        subtitle = "Salud, farmacia, gimnasio y formación"
    ),
    DEUDAS_VARIOS(
        key = "DEUDAS_VARIOS",
        label = "Deudas y Varios",
        subtitle = "Cuotas, finanzas y otros gastos"
    );

    companion object {
        const val UNREGISTERED_EXPENSE_CATEGORY = "Sin registrar"
        const val BALANCE_ADJUSTMENT_INCOME_CATEGORY = "Ajuste de saldo"

        fun isAdjustmentCategory(rawCategory: String): Boolean {
            val norm = AmountParser.stripAccents(rawCategory.trim().lowercase())
            return norm == "sin registrar" ||
                norm == "gastos sin registrar" ||
                norm == "ajuste de saldo" ||
                norm == "ajuste"
        }

        fun fromKey(key: String): BudgetMacroCategory? =
            entries.firstOrNull { it.key == key }

        fun fromRawCategory(rawCategory: String): BudgetMacroCategory {
            val trimmed = rawCategory.trim()
            if (trimmed == "🍞" || trimmed == "🍔" || trimmed == "☕" || trimmed == "🍕") {
                return COMIDA_MERCADO
            }
            val norm = AmountParser.stripAccents(trimmed.lowercase())
            return when (norm) {
                "servicios", "hogar", "suscripciones", "arriendo", "vivienda" -> VIVIENDA_FIJOS
                "comida", "mercado", "alimentacion", "restaurantes", "panaderia" -> COMIDA_MERCADO
                "transporte", "movilidad", "gasolina" -> TRANSPORTE
                "entretenimiento", "ropa", "tecnologia", "regalos", "ocio", "gustos" -> GUSTOS_OCIO
                "salud", "educacion", "gimnasio", "gym" -> SALUD_EDUCACION
                else -> DEUDAS_VARIOS
            }
        }
    }
}

object BudgetOverrideKeys {
    const val GLOBAL_LIMIT = "__GLOBAL__"
    const val SAVINGS_GOAL = "__SAVINGS_GOAL__"
}

enum class BudgetConfidenceTier(
    val level: Int,
    val label: String,
    val minScore: Int,
    val headline: String
) {
    LOCKED(
        level = 0,
        label = "Aprendiendo",
        minScore = 0,
        headline = "Conociendo tus hábitos financieros"
    ),
    CALIBRATING(
        level = 1,
        label = "En calibración",
        minScore = 35,
        headline = "Primer presupuesto basado en tu primer mes"
    ),
    IN_FOCUS(
        level = 2,
        label = "En foco",
        minScore = 60,
        headline = "Ya distinguimos tus gastos fijos de los variables"
    ),
    PRECISE(
        level = 3,
        label = "Preciso",
        minScore = 80,
        headline = "Calibrado con mediana histórica y picos filtrados"
    ),
    MASTER(
        level = 4,
        label = "Maestro",
        minScore = 93,
        headline = "Nivel máximo de confianza: Platitalk conoce tu ritmo real"
    );

    companion object {
        fun fromLevel(level: Int): BudgetConfidenceTier =
            entries.firstOrNull { it.level == level } ?: LOCKED

        fun fromScore(score: Int, unlocked: Boolean): BudgetConfidenceTier {
            if (!unlocked) return LOCKED
            return when {
                score >= MASTER.minScore -> MASTER
                score >= PRECISE.minScore -> PRECISE
                score >= IN_FOCUS.minScore -> IN_FOCUS
                else -> CALIBRATING
            }
        }
    }
}

enum class BudgetStatus {
    ON_TRACK,
    WARNING,
    EXCEEDED
}

enum class BudgetCoachTone(val label: String) {
    CON_CARACTER("Con carácter"),
    SUAVE("Suave")
}

enum class BudgetCoachMood {
    CELEBRATION,
    PRAISE,
    WARNING,
    SCOLD,
    NEUTRAL
}

@Immutable
data class BudgetCoachMessage(
    val title: String,
    val body: String,
    val mood: BudgetCoachMood
)

@Immutable
data class BudgetConfidenceReport(
    val unlocked: Boolean = false,
    val score: Int = 0,
    val tier: BudgetConfidenceTier = BudgetConfidenceTier.LOCKED,
    val completedActiveMonths: Int = 0,
    val activeDaysLast30: Int = 0,
    val historySpanDays: Int = 0,
    val hasIncomeData: Boolean = false,
    val hasFixedExpenses: Boolean = false,
    val nextTier: BudgetConfidenceTier? = BudgetConfidenceTier.CALIBRATING,
    val motivationHint: String = ""
)

@Immutable
data class CategoryBudget(
    val macroCategory: BudgetMacroCategory,
    val spentAmount: Long,
    val suggestedLimit: Long,
    val effectiveLimit: Long,
    val isCustomOverride: Boolean,
    val fixedExpensesFloor: Long,
    val progressRatio: Float,
    val status: BudgetStatus,
    val remainingAmount: Long
)

@Immutable
data class AvailableToSpend(
    val effectiveIncomeBase: Long = 0L,
    val actualMonthIncome: Long = 0L,
    val isProjectedIncome: Boolean = false,
    val spentSoFar: Long = 0L,
    val pendingFixedExpenses: Long = 0L,
    val savingsGoal: Long = 0L,
    val availableTotal: Long = 0L,
    val availablePerWeek: Long = 0L,
    val availablePerDay: Long = 0L,
    val remainingDaysInMonth: Int = 1
)

@Immutable
data class MonthlyBudgetSnapshot(
    val yearMonth: YearMonth = YearMonth.now(),
    val confidence: BudgetConfidenceReport = BudgetConfidenceReport(),
    val availableToSpend: AvailableToSpend = AvailableToSpend(),
    val totalSpent: Long = 0L,
    val totalBudgetLimit: Long = 0L,
    val isGlobalCustomOverride: Boolean = false,
    val globalProgressRatio: Float = 0f,
    val expectedMonthPace: Float = 0f,
    val globalStatus: BudgetStatus = BudgetStatus.ON_TRACK,
    val categories: List<CategoryBudget> = emptyList(),
    val coachMessage: BudgetCoachMessage = BudgetCoachMessage("", "", BudgetCoachMood.NEUTRAL),
    val streakMonthsMet: Int = 0,
    val pendingFixedSubscriptions: List<Subscription> = emptyList()
)

data class PreviousMonthVerdict(
    val yearMonth: YearMonth,
    val spentAmount: Long,
    val budgetLimit: Long,
    val metGoal: Boolean,
    val deltaAmount: Long,
    val streakMonthsMet: Int
)

data class BudgetPreferencesState(
    val unlocked: Boolean = false,
    val unlockCelebrated: Boolean = false,
    val highestTierNotified: Int = 0,
    val coachTone: BudgetCoachTone = BudgetCoachTone.CON_CARACTER,
    val notificationsEnabled: Boolean = true,
    val notifiedEventsMonth: String = "",
    val notifiedEvents: Set<String> = emptySet(),
    val lastVerdictMonth: String = ""
)

sealed interface BudgetAlertEvent {
    data class SurpriseUnlocked(val snapshot: MonthlyBudgetSnapshot) : BudgetAlertEvent
    data class ConfidenceLevelUp(val newTier: BudgetConfidenceTier, val score: Int) : BudgetAlertEvent
    data class CategoryThresholdReached(
        val macroCategory: BudgetMacroCategory,
        val percent: Int,
        val exceededBy: Long,
        val isExceeded: Boolean
    ) : BudgetAlertEvent
    data class GlobalThresholdReached(
        val percent: Int,
        val exceededBy: Long,
        val isExceeded: Boolean
    ) : BudgetAlertEvent
    data class MonthClosedVerdict(val verdict: PreviousMonthVerdict) : BudgetAlertEvent
    data class UpcomingFixedExpense(
        val subscription: Subscription,
        val daysUntilDue: Int,
        val budgetUnlocked: Boolean
    ) : BudgetAlertEvent
}
