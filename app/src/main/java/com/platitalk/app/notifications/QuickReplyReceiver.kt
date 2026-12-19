package com.platitalk.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.nlp.SpanishNlpParser
import com.platitalk.app.domain.repository.SubscriptionRepository
import com.platitalk.app.domain.repository.TransactionRepository
import com.platitalk.app.domain.usecase.EvaluateBudgetEventsUseCase
import com.platitalk.app.security.SecurityPreferences
import com.platitalk.app.ui.theme.Formatters
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@AndroidEntryPoint
class QuickReplyReceiver : BroadcastReceiver() {

    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var subscriptionRepository: SubscriptionRepository
    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject lateinit var evaluateBudgetEventsUseCase: EvaluateBudgetEventsUseCase
    @Inject lateinit var securityPreferences: SecurityPreferences

    companion object {
        const val ACTION_QUICK_REPLY = "com.platitalk.app.ACTION_QUICK_REPLY"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != null && intent.action != ACTION_QUICK_REPLY) return
        val replyText = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(NotificationHelper.KEY_QUICK_REPLY_TEXT)
            ?.toString()
            ?.trim()
            ?.take(300)
            ?: return

        if (replyText.isEmpty()) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val security = securityPreferences.getSnapshot()
                if (security.appLockEnabled && !security.allowQuickReplyWhenLocked) {
                    notificationHelper.showQuickReplyConfirmation(
                        title = "Platitalk está bloqueada",
                        message = "Abre la app y verifica tu identidad para registrar movimientos.",
                        hideAmounts = false
                    )
                    return@launch
                }

                val history = transactionRepository.getAllSnapshot()
                val categories = history.map { it.category }.distinct()
                val drafts = SpanishNlpParser.parse(
                    input = replyText,
                    history = history,
                    existingCategories = categories
                )

                if (drafts.isEmpty()) {
                    notificationHelper.showQuickReplyConfirmation(
                        title = "No se detectó un monto",
                        message = "Intenta escribir ej: «café 4000 y bus 3500».",
                        hideAmounts = false
                    )
                    return@launch
                }

                val summaryParts = mutableListOf<String>()
                for (draft in drafts) {
                    var subId: Long? = null
                    if (draft.isRecurring && draft.type == TransactionType.GASTO) {
                        val day = draft.recurrenceDayOfMonth
                            ?: runCatching { LocalDate.parse(draft.date).dayOfMonth }.getOrDefault(LocalDate.now().dayOfMonth)
                        val monthKey = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"))
                        subId = subscriptionRepository.insert(
                            Subscription(
                                description = draft.description,
                                category = draft.category.ifBlank { "Suscripciones" },
                                amount = draft.amount,
                                currency = draft.currency,
                                dayOfMonth = day.coerceIn(1, 31),
                                billingTime = draft.time,
                                lastRegisteredMonth = monthKey,
                                active = true
                            )
                        )
                    }
                    transactionRepository.insert(draft.toTransaction(subscriptionId = subId))
                    val formatted = if (draft.type == TransactionType.INGRESO) {
                        Formatters.formatSignedIncome(draft.amount)
                    } else {
                        Formatters.formatSignedExpense(draft.amount)
                    }
                    summaryParts += "${draft.description} ($formatted)"
                }

                notificationHelper.showQuickReplyConfirmation(
                    title = if (drafts.size == 1) "Movimiento registrado" else "${drafts.size} movimientos registrados",
                    message = summaryParts.joinToString(" · "),
                    hideAmounts = security.hideAmountsInNotifications
                )

                runCatching {
                    evaluateBudgetEventsUseCase(emitSystemNotifications = true)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
