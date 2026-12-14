package com.platitalk.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.platitalk.app.domain.model.ReminderConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    companion object {
        private const val REQUEST_CODE_BASE = 5000
        private const val REQUEST_CODE_SNOOZE = 5999
        private const val MAX_SLOTS = 24
    }

    fun rescheduleAll(config: ReminderConfig) {
        cancelAllScheduledSlots()
        if (!config.enabled || config.times.isEmpty() || config.daysOfWeek.isEmpty()) return

        config.times.take(MAX_SLOTS).forEachIndexed { index, hhmm ->
            val parts = hhmm.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull() ?: return@forEachIndexed
            val minute = parts.getOrNull(1)?.toIntOrNull() ?: return@forEachIndexed
            val triggerMillis = nextTriggerMillis(hour, minute, config.daysOfWeek) ?: return@forEachIndexed

            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_DAILY_REMINDER
                putExtra(ReminderReceiver.EXTRA_SLOT_TIME, hhmm)
                putExtra(ReminderReceiver.EXTRA_IS_SNOOZE, false)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + index,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleAlarm(triggerMillis, pi)
        }
    }

    fun scheduleSnoozeOneHour() {
        val triggerMillis = System.currentTimeMillis() + 60L * 60L * 1000L
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_DAILY_REMINDER
            putExtra(ReminderReceiver.EXTRA_IS_SNOOZE, true)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SNOOZE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarm(triggerMillis, pi)
    }

    fun cancelAllScheduledSlots() {
        for (index in 0 until MAX_SLOTS) {
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_DAILY_REMINDER
            }
            val pi = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BASE + index,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun scheduleAlarm(triggerMillis: Long, pendingIntent: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        }
    }

    internal fun nextTriggerMillis(
        hour: Int,
        minute: Int,
        daysOfWeek: Set<Int>,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (daysOfWeek.isEmpty()) return null
        for (dayOffset in 0L..7L) {
            val candidateDate = now.toLocalDate().plusDays(dayOffset)
            val dowValue: Int = candidateDate.dayOfWeek.value // 1=Mon .. 7=Sun
            if (dowValue !in daysOfWeek) continue
            val candidate = candidateDate.atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            if (candidate.isAfter(now.plusSeconds(5))) {
                return candidate.atZone(zoneId).toInstant().toEpochMilli()
            }
        }
        // Fallback: same day next week
        val fallbackDay = DayOfWeek.of(daysOfWeek.first().coerceIn(1, 7))
        var candidateDate = now.toLocalDate().plusDays(1)
        while (candidateDate.dayOfWeek != fallbackDay) {
            candidateDate = candidateDate.plusDays(1)
        }
        return candidateDate.atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }
}
