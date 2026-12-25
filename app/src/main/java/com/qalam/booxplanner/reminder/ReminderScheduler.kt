package com.qalam.booxplanner.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.qalam.booxplanner.model.Appointment
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {

    const val CHANNEL_ID = "qalam_reminders"
    const val EXTRA_APPT_ID = "extra_appt_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_DATE_ISO = "extra_date_iso"
    const val EXTRA_TIME = "extra_time"
    const val EXTRA_LOCATION = "extra_location"

    fun ensureNotificationChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Qalam Planner Reminders / تذكيرات مفكرة قلم",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Appointment and task reminders from Qalam Planner"
            enableVibration(true)
        }
        nm.createNotificationChannel(channel)
    }

    fun schedule(context: Context, appt: Appointment) {
        cancel(context, appt.id)
        val minutesBefore = appt.reminderMinutesBefore ?: return
        if (appt.isCompleted || appt.id <= 0L) return

        val triggerMs = computeTriggerTimeMillis(appt.dateIso, appt.startTime, minutesBefore) ?: return
        if (triggerMs <= System.currentTimeMillis()) return

        ensureNotificationChannel(context)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildPendingIntent(context, appt)

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
    }

    fun cancel(context: Context, apptId: Long) {
        if (apptId <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeFor(apptId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun rescheduleAll(context: Context, appointments: List<Appointment>) {
        ensureNotificationChannel(context)
        val now = System.currentTimeMillis()
        for (appt in appointments) {
            val mins = appt.reminderMinutesBefore ?: continue
            if (appt.isCompleted) continue
            val trigger = computeTriggerTimeMillis(appt.dateIso, appt.startTime, mins) ?: continue
            if (trigger > now) {
                schedule(context, appt)
            }
        }
    }

    fun computeTriggerTimeMillis(dateIso: String, startTime: String?, minutesBefore: Int): Long? {
        return try {
            val date = LocalDate.parse(dateIso)
            val time = if (!startTime.isNullOrBlank()) {
                val parts = startTime.split(":")
                LocalTime.of(parts[0].toInt(), parts[1].toInt())
            } else {
                LocalTime.of(9, 0)
            }
            val dt = LocalDateTime.of(date, time).minusMinutes(minutesBefore.toLong())
            dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    private fun buildPendingIntent(context: Context, appt: Appointment): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_APPT_ID, appt.id)
            putExtra(EXTRA_TITLE, appt.title)
            putExtra(EXTRA_DATE_ISO, appt.dateIso)
            putExtra(EXTRA_TIME, appt.startTime ?: "")
            putExtra(EXTRA_LOCATION, appt.location ?: "")
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeFor(appt.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestCodeFor(apptId: Long): Int = (apptId % Int.MAX_VALUE).toInt()
}
