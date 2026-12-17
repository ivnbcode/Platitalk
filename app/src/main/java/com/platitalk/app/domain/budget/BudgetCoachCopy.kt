package com.platitalk.app.domain.budget

import com.platitalk.app.domain.model.BudgetCoachMessage
import com.platitalk.app.domain.model.BudgetCoachMood
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.BudgetConfidenceTier
import com.platitalk.app.domain.model.BudgetMacroCategory
import com.platitalk.app.domain.model.BudgetStatus
import com.platitalk.app.domain.model.PreviousMonthVerdict
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.ui.theme.Formatters
import java.time.YearMonth
import kotlin.math.abs

/**
 * Deterministic, friendly Colombian/Latin American Spanish copy bank for the Financial Coach,
 * achievement notifications, and guilt-free habit alerts.
 */
object BudgetCoachCopy {

    fun unlockNotification(tone: BudgetCoachTone): Pair<String, String> =
        when (tone) {
            BudgetCoachTone.CON_CARACTER ->
                "🏆 ¡Logro desbloqueado! Presupuesto Inteligente" to
                    "Llevas 1 mes juicioso registrando tu plata. Te tenemos una sorpresa: ya armamos tu primer presupuesto."
            BudgetCoachTone.SUAVE ->
                "🏆 ¡Logro desbloqueado! Tu primer presupuesto" to
                    "Completaste tu primer mes registrando tus finanzas. Ya tienes un presupuesto adaptado a tu ritmo."
        }

    fun levelUpNotification(tier: BudgetConfidenceTier, score: Int): Pair<String, String> =
        when (tier) {
            BudgetConfidenceTier.IN_FOCUS ->
                "🎯 Subiste a Nivel En foco ($score%)" to
                    "Ya distinguimos tus gastos fijos de los variables. Un mes más de constancia y llegas a Preciso."
            BudgetConfidenceTier.PRECISE ->
                "✨ ¡Nivel Preciso alcanzado ($score%)!" to
                    "Tu presupuesto ahora filtra compras extraordinarias usando tu mediana real. ¡Qué constancia!"
            BudgetConfidenceTier.MASTER ->
                "👑 ¡Nivel Maestro desbloqueado ($score%)!" to
                    "Alcanzaste la máxima confianza en Platitalk. Tu presupuesto ya conoce tu ritmo financiero al detalle."
            else ->
                "✨ Subió la confianza de tu presupuesto ($score%)" to
                    "Sigue registrando con constancia para afinar aún más tus metas."
        }

    fun upcomingFixedExpenseNotification(
        subscription: Subscription,
        daysUntilDue: Int,
        budgetUnlocked: Boolean
    ): Pair<String, String> {
        val whenLabel = when (daysUntilDue) {
            0 -> "Hoy"
            1 -> "Mañana"
            else -> "En $daysUntilDue días"
        }
        val formatted = Formatters.formatAmount(subscription.amount)
        // Strict zero-spoiler rule: never mention "disponible real" or budget before unlock!
        return if (!budgetUnlocked) {
            "Gasto fijo próximo · ${subscription.description}" to
                "$whenLabel se registra automáticamente ${subscription.description} ($formatted)."
        } else {
            "📅 Cobro próximo · ${subscription.description}" to
                "$whenLabel se cobra ${subscription.description} ($formatted). Tranquilo, ya está reservado en tu disponible real."
        }
    }

    fun categoryThresholdAlert(
        macro: BudgetMacroCategory,
        percent: Int,
        exceededBy: Long,
        isExceeded: Boolean,
        tone: BudgetCoachTone
    ): Pair<String, String> {
        return if (isExceeded) {
            val over = Formatters.formatAmount(exceededBy)
            when (tone) {
                BudgetCoachTone.CON_CARACTER ->
                    "😅 ¡Ey! Te pasaste en ${macro.label}" to
                        "Superaste tu meta de ${macro.label} por $over. ¿En serio tocaba? Vamos a compensarlo el resto del mes."
                BudgetCoachTone.SUAVE ->
                    "Meta superada en ${macro.label}" to
                        "Te pasaste por $over en ${macro.label}. Puedes ajustar el ritmo en las próximas semanas."
            }
        } else {
            when (tone) {
                BudgetCoachTone.CON_CARACTER ->
                    "👀 Ojo pues con ${macro.label}" to
                        "Ya llevas el $percent% de tu presupuesto de ${macro.label}. Mejor bajarle un poquito el ritmo."
                BudgetCoachTone.SUAVE ->
                    "Aviso en ${macro.label} ($percent%)" to
                        "Ya consumiste el $percent% del tope de ${macro.label} este mes."
            }
        }
    }

    fun globalThresholdAlert(
        percent: Int,
        exceededBy: Long,
        isExceeded: Boolean,
        tone: BudgetCoachTone
    ): Pair<String, String> {
        return if (isExceeded) {
            val over = Formatters.formatAmount(exceededBy)
            when (tone) {
                BudgetCoachTone.CON_CARACTER ->
                    "😬 ¡Uy no, nos descuadramos!" to
                        "Superaste tu presupuesto total del mes por $over. Toca apretar un poquito el cinturón."
                BudgetCoachTone.SUAVE ->
                    "Presupuesto del mes superado" to
                        "Tus gastos superaron el tope mensual por $over. Revisa tu disponible para cerrar bien el mes."
            }
        } else {
            when (tone) {
                BudgetCoachTone.CON_CARACTER ->
                    "👀 Frena un poquito el ritmo" to
                        "Ya llevas el $percent% de todo tu presupuesto mensual. Cuida tu disponible semanal."
                BudgetCoachTone.SUAVE ->
                    "Llevas el $percent% de tu presupuesto" to
                        "Te queda poco margen este mes. Revisa tu disponible semanal para llegar tranquilo."
            }
        }
    }

    fun previousMonthVerdictCopy(
        verdict: PreviousMonthVerdict,
        tone: BudgetCoachTone
    ): Pair<String, String> {
        val monthName = Formatters.formatMonthLabel(verdict.yearMonth)
        val delta = Formatters.formatAmount(abs(verdict.deltaAmount))
        return if (verdict.metGoal) {
            val streakPart = if (verdict.streakMonthsMet >= 2) {
                " ¡Llevas ${verdict.streakMonthsMet} meses seguidos cumpliendo!"
            } else {
                ""
            }
            when (tone) {
                BudgetCoachTone.CON_CARACTER ->
                    "🎉 ¡Qué juicio en $monthName!" to
                        "Cerraste $monthName por debajo de tu meta y cuidaste $delta.$streakPart Así se hace 👏"
                BudgetCoachTone.SUAVE ->
                    "🎉 ¡Cumpliste tu meta de $monthName!" to
                        "Terminaste el mes $delta por debajo de tu presupuesto.$streakPart"
            }
        } else {
            when (tone) {
                BudgetCoachTone.CON_CARACTER ->
                    "🫣 En $monthName se nos fue la mano" to
                        "Cerraste $monthName $delta por encima de tu meta. Tranqui, hoy arranca mes nuevo: revancha financiera."
                BudgetCoachTone.SUAVE ->
                    "Resumen de $monthName" to
                        "Cerraste $delta por encima de tu presupuesto. Este mes es una nueva oportunidad para equilibrarlo."
            }
        }
    }

    fun liveCoachMessage(
        yearMonth: YearMonth,
        globalStatus: BudgetStatus,
        globalProgressRatio: Float,
        expectedMonthPace: Float,
        totalSpent: Long,
        totalLimit: Long,
        worstCategory: Pair<BudgetMacroCategory, Long>?,
        streakMonthsMet: Int,
        tone: BudgetCoachTone
    ): BudgetCoachMessage {
        val pct = (globalProgressRatio * 100f).toInt().coerceAtLeast(0)
        val seed = yearMonth.year * 12 + yearMonth.monthValue

        return when {
            globalStatus == BudgetStatus.EXCEEDED -> {
                val over = Formatters.formatAmount((totalSpent - totalLimit).coerceAtLeast(0L))
                val variantsChar = listOf(
                    "¡Ey, nos descuadramos por $over! 😅 Toca modo ahorro el resto del mes para no sufrir.",
                    "Alerta roja en la billetera: vas $over arriba de tu meta 😬 Baja el ritmo en gustos esta semana."
                )
                val variantsSoft = listOf(
                    "Superaste tu meta mensual por $over. Prioriza solo lo esencial en lo que queda del mes.",
                    "Llevas $over por encima de tu tope. Puedes ajustar tus gastos variables para cerrar mejor."
                )
                BudgetCoachMessage(
                    title = if (tone == BudgetCoachTone.CON_CARACTER) "Toca apretar el cinturón" else "Meta mensual superada",
                    body = if (tone == BudgetCoachTone.CON_CARACTER) {
                        variantsChar[seed % variantsChar.size]
                    } else {
                        variantsSoft[seed % variantsSoft.size]
                    },
                    mood = BudgetCoachMood.SCOLD
                )
            }

            worstCategory != null -> {
                val (macro, overAmount) = worstCategory
                val over = Formatters.formatAmount(overAmount)
                BudgetCoachMessage(
                    title = if (tone == BudgetCoachTone.CON_CARACTER) {
                        "Ojo con ${macro.label}"
                    } else {
                        "Tope superado en ${macro.label}"
                    },
                    body = if (tone == BudgetCoachTone.CON_CARACTER) {
                        "Vas bien en el global ($pct%), pero te pasaste en ${macro.label} por $over 👀 Compénsalo en otra categoría."
                    } else {
                        "Tu balance general sigue en pie ($pct%), pero ${macro.label} superó su tope por $over."
                    },
                    mood = BudgetCoachMood.WARNING
                )
            }

            globalStatus == BudgetStatus.WARNING || (globalProgressRatio - expectedMonthPace > 0.22f && pct >= 45) -> {
                BudgetCoachMessage(
                    title = if (tone == BudgetCoachTone.CON_CARACTER) "Ojo con el acelerador" else "Ritmo de gasto alto",
                    body = if (tone == BudgetCoachTone.CON_CARACTER) {
                        "Llevas el $pct% del presupuesto y el mes apenas va por el ${(expectedMonthPace * 100).toInt()}% 👀 Bájale un cambio."
                    } else {
                        "Has usado el $pct% del presupuesto (mes al ${(expectedMonthPace * 100).toInt()}%). Vigila tu disponible semanal."
                    },
                    mood = BudgetCoachMood.WARNING
                )
            }

            streakMonthsMet >= 2 && pct <= (expectedMonthPace * 100).toInt() + 5 -> {
                BudgetCoachMessage(
                    title = "¡Racha de $streakMonthsMet meses! 🔥",
                    body = if (tone == BudgetCoachTone.CON_CARACTER) {
                        "Qué nivel: llevas $streakMonthsMet meses cumpliendo y este mes vas al $pct%. Tu yo del futuro te aplaude 👏"
                    } else {
                        "Llevas $streakMonthsMet meses consecutivos dentro de tu presupuesto y este mes vas al $pct%."
                    },
                    mood = BudgetCoachMood.CELEBRATION
                )
            }

            expectedMonthPace >= 0.45f && globalProgressRatio <= expectedMonthPace -> {
                BudgetCoachMessage(
                    title = if (tone == BudgetCoachTone.CON_CARACTER) "¡Qué juicio el tuyo!" else "Excelente ritmo",
                    body = if (tone == BudgetCoachTone.CON_CARACTER) {
                        "Llevas solo el $pct% de tu presupuesto a esta altura del mes. Así se cuida la platica 👏"
                    } else {
                        "Vas muy bien: has consumido el $pct% de tu presupuesto, por debajo del ritmo esperado."
                    },
                    mood = BudgetCoachMood.PRAISE
                )
            }

            else -> {
                BudgetCoachMessage(
                    title = "Vas por buen camino",
                    body = if (tone == BudgetCoachTone.CON_CARACTER) {
                        "Llevas el $pct% de tu meta mensual. Sigue usando tu disponible semanal como brújula ✨"
                    } else {
                        "Has utilizado el $pct% de tu presupuesto del mes. Mantén el ritmo constante."
                    },
                    mood = BudgetCoachMood.NEUTRAL
                )
            }
        }
    }
}
