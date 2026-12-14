package com.platitalk.app.domain.usecase

import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.repository.SubscriptionRepository
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class RegisteredSubscriptionResult(
    val subscription: Subscription,
    val transaction: Transaction
)

/**
 * Processes active recurring monthly subscriptions 100% offline.
 * Handles short months (28/29/30 days) via effectiveDay = minOf(dayOfMonth, lengthOfMonth())
 * and prevents duplicates atomically using lastRegisteredMonth = "YYYY-MM".
 */
class ProcessSubscriptionsUseCase @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository
) {
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    suspend operator fun invoke(today: LocalDate = LocalDate.now()): List<RegisteredSubscriptionResult> {
        val currentYearMonth = YearMonth.from(today)
        val currentMonthKey = currentYearMonth.format(monthFormatter)
        val activeSubscriptions = subscriptionRepository.getActiveSubscriptions()

        val newlyRegistered = mutableListOf<RegisteredSubscriptionResult>()

        for (sub in activeSubscriptions) {
            if (!sub.active) continue
            if (sub.lastRegisteredMonth == currentMonthKey) continue

            val effectiveDay = minOf(sub.dayOfMonth.coerceIn(1, 31), currentYearMonth.lengthOfMonth())
            if (today.dayOfMonth < effectiveDay) continue

            val paddedDay = effectiveDay.toString().padStart(2, '0')
            val txDate = "$currentMonthKey-$paddedDay"

            val transaction = Transaction(
                date = txDate,
                time = sub.billingTime,
                type = TransactionType.GASTO,
                description = sub.description,
                category = sub.category.ifBlank { "Suscripciones" },
                amount = sub.amount,
                currency = sub.currency,
                ignored = false,
                subscriptionId = sub.id
            )

            val insertedId = subscriptionRepository.registerSubscriptionTransactionAtomically(
                subscriptionId = sub.id,
                registeredMonth = currentMonthKey,
                transaction = transaction
            )

            if (insertedId > 0L) {
                newlyRegistered += RegisteredSubscriptionResult(
                    subscription = sub.copy(lastRegisteredMonth = currentMonthKey),
                    transaction = transaction.copy(id = insertedId)
                )
            }
        }

        return newlyRegistered
    }
}
