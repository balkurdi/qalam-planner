package com.qalam.booxplanner.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.DeviceCalendarInfo
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.TimeZone

/**
 * Syncs appointments with Android/BOOX CalendarContract with clean runtime permission checks.
 */
object DeviceCalendarSync {

    fun hasCalendarPermissions(context: Context): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        val write = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        return read && write
    }

    fun listWritableCalendars(context: Context): List<DeviceCalendarInfo> {
        if (!hasCalendarPermissions(context)) return emptyList()
        val list = mutableListOf<DeviceCalendarInfo>()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
        )
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val selectionArgs = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())

        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Calendars.IS_PRIMARY} DESC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val display = cursor.getString(1) ?: "Calendar #$id"
                    val account = cursor.getString(2) ?: ""
                    list.add(DeviceCalendarInfo(id = id, displayName = display, accountName = account))
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        }
        return list
    }

    /**
     * Inserts or updates [appointment] in the Android/BOOX device calendar and returns the resulting eventId.
     */
    fun syncAppointment(
        context: Context,
        appointment: Appointment,
        preferredCalendarId: Long?
    ): Result<Long> = runCatching {
        if (!hasCalendarPermissions(context)) {
            throw SecurityException("Calendar permission not granted.")
        }

        val calendars = listWritableCalendars(context)
        val targetCalendarId = preferredCalendarId
            ?.takeIf { id -> calendars.any { it.id == id } }
            ?: calendars.firstOrNull()?.id
            ?: throw IllegalStateException("No writable Android/BOOX calendar found on this device.")

        val date = LocalDate.parse(appointment.dateIso)
        val isAllDay = appointment.startTime.isNullOrBlank()
        val zone = ZoneId.systemDefault()

        val startMillis: Long
        val endMillis: Long
        if (isAllDay) {
            val utcZone = ZoneId.of("UTC")
            startMillis = date.atStartOfDay(utcZone).toInstant().toEpochMilli()
            endMillis = date.plusDays(1).atStartOfDay(utcZone).toInstant().toEpochMilli()
        } else {
            val startTime = parseTimeOrDefault(appointment.startTime, LocalTime.of(9, 0))
            val endTime = if (!appointment.endTime.isNullOrBlank()) {
                parseTimeOrDefault(appointment.endTime, startTime.plusHours(1))
            } else {
                startTime.plusHours(1)
            }
            val startDt = LocalDateTime.of(date, startTime)
            val endDt = if (endTime.isAfter(startTime)) {
                LocalDateTime.of(date, endTime)
            } else {
                startDt.plusHours(1)
            }
            startMillis = startDt.atZone(zone).toInstant().toEpochMilli()
            endMillis = endDt.atZone(zone).toInstant().toEpochMilli()
        }

        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, targetCalendarId)
            put(CalendarContract.Events.TITLE, appointment.title)
            put(CalendarContract.Events.DESCRIPTION, appointment.notes ?: "")
            put(CalendarContract.Events.EVENT_LOCATION, appointment.location ?: "")
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
            put(CalendarContract.Events.ALL_DAY, if (isAllDay) 1 else 0)
            put(CalendarContract.Events.EVENT_TIMEZONE, if (isAllDay) "UTC" else TimeZone.getDefault().id)
        }

        val existingId = appointment.calendarEventId
        val eventId: Long = if (existingId != null && existingId > 0L) {
            val updateUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
            val updated = context.contentResolver.update(updateUri, values, null, null)
            if (updated > 0) {
                existingId
            } else {
                insertEvent(context, values)
            }
        } else {
            insertEvent(context, values)
        }

        // Attach reminder if configured
        appointment.reminderMinutesBefore?.let { mins ->
            val remValues = ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, eventId)
                put(CalendarContract.Reminders.MINUTES, mins)
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            runCatching {
                context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, remValues)
            }
        }

        eventId
    }

    private fun insertEvent(context: Context, values: ContentValues): Long {
        val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            ?: throw IllegalStateException("Failed to insert event into device calendar.")
        return uri.lastPathSegment?.toLongOrNull()
            ?: throw IllegalStateException("Invalid calendar event URI returned.")
    }

    private fun parseTimeOrDefault(str: String?, fallback: LocalTime): LocalTime {
        if (str.isNullOrBlank()) return fallback
        return try {
            val p = str.split(":")
            LocalTime.of(p[0].toInt(), p[1].toInt())
        } catch (_: Exception) {
            fallback
        }
    }
}
