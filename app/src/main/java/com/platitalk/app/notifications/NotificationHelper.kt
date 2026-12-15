package com.platitalk.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.platitalk.app.R
import com.platitalk.app.ui.MainActivity
import com.platitalk.app.ui.theme.Formatters
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val CHANNEL_REMINDERS = "platitalk_reminders"
        const val CHANNEL_SUBSCRIPTIONS = "platitalk_subscriptions"
        const val CHANNEL_UPDATES = "platitalk_updates"
        const val NOTIFICATION_ID_REMINDER = 4101
        const val NOTIFICATION_ID_SUBSCRIPTION_BASE = 4200
        const val NOTIFICATION_ID_UPDATE = 4301
        const val KEY_QUICK_REPLY_TEXT = "key_quick_reply_text"
        const val EXTRA_OPEN_VOICE = "extra_open_voice"
        const val EXTRA_OPEN_UPDATE = "extra_open_update"
    }

    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Recordatorios diarios",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Recordatorios locales con dictado y respuesta rápida"
        }

        val subChannel = NotificationChannel(
            CHANNEL_SUBSCRIPTIONS,
            "Suscripciones automáticas",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Confirmaciones de suscripciones mensuales registradas"
        }

        val updateChannel = NotificationChannel(
            CHANNEL_UPDATES,
            "Actualizaciones de Platitalk",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos cuando haya una nueva versión disponible para descargar"
        }

        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(subChannel)
        manager.createNotificationChannel(updateChannel)
    }

    fun showDailyReminderNotification(quickReplyEnabled: Boolean) {
        if (!canPostNotifications()) return
        ensureChannels()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 1: Dictar -> opens VoiceBottomSheet directly
        val dictateIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_VOICE, true)
        }
        val dictatePendingIntent = PendingIntent.getActivity(
            context,
            101,
            dictateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 3: Posponer 1h
        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SNOOZE_1H
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            103,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("¿Algún gasto o ingreso hoy?")
            .setContentText("Regístralo con tu voz o escribe directo desde aquí.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Dictar", dictatePendingIntent)

        // Action 2: Respuesta rápida (RemoteInput)
        if (quickReplyEnabled) {
            val remoteInput = RemoteInput.Builder(KEY_QUICK_REPLY_TEXT)
                .setLabel("Ej: café 4000 y bus 3500")
                .build()

            val replyIntent = Intent(context, QuickReplyReceiver::class.java).apply {
                action = QuickReplyReceiver.ACTION_QUICK_REPLY
            }
            val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val replyPendingIntent = PendingIntent.getBroadcast(
                context,
                102,
                replyIntent,
                replyFlags
            )

            val quickReplyAction = NotificationCompat.Action.Builder(
                0,
                "Respuesta rápida",
                replyPendingIntent
            )
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(false)
                .build()

            builder.addAction(quickReplyAction)
        }

        builder.addAction(0, "Posponer 1h", snoozePendingIntent)

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_REMINDER, builder.build())
    }

    fun showQuickReplyConfirmation(title: String, message: String) {
        if (!canPostNotifications()) return
        ensureChannels()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            104,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_REMINDER, notification)
    }

    fun showSubscriptionRegisteredNotification(description: String, amount: Long) {
        if (!canPostNotifications()) return
        ensureChannels()

        val text = "Suscripción registrada: $description (${Formatters.formatSignedExpense(amount)})"
        val notification = NotificationCompat.Builder(context, CHANNEL_SUBSCRIPTIONS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Platitalk · Suscripción mensual")
            .setContentText(text)
            .setAutoCancel(true)
            .build()

        val id = NOTIFICATION_ID_SUBSCRIPTION_BASE + (description.hashCode() and 0xFF)
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun showUpdateAvailableNotification(versionName: String, changelog: String) {
        if (!canPostNotifications()) return
        ensureChannels()

        val openUpdateIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UPDATE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            105,
            openUpdateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Nueva versión disponible: Platitalk v$versionName")
            .setContentText(changelog)
            .setStyle(NotificationCompat.BigTextStyle().bigText(changelog))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_UPDATE, notification)
    }

    fun dismissReminderNotification() {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_REMINDER)
    }

    private fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
