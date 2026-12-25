package com.qalam.booxplanner

import com.qalam.booxplanner.data.GlobalSearchEngine
import com.qalam.booxplanner.ink.InkGestureDetector
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.DailyNote
import com.qalam.booxplanner.model.MeetingRecord
import com.qalam.booxplanner.model.SearchResultKind
import com.qalam.booxplanner.model.StrokePoint
import com.qalam.booxplanner.model.TimeFormatMode
import com.qalam.booxplanner.model.formatTimeDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V17FeaturesTest {

    @Test
    fun scribbleToEraseDetectsZigzagAndIgnoresStraightLine() {
        val scribble = listOf(
            StrokePoint(0f, 0f),
            StrokePoint(60f, 6f),
            StrokePoint(4f, 12f),
            StrokePoint(62f, 18f),
            StrokePoint(2f, 24f),
            StrokePoint(64f, 30f),
            StrokePoint(6f, 36f),
            StrokePoint(60f, 42f),
            StrokePoint(8f, 48f),
            StrokePoint(58f, 52f)
        )
        assertTrue(InkGestureDetector.isScribbleErase(scribble, density = 1f))

        val straightLine = (0..12).map { i -> StrokePoint(i * 15f, 10f) }
        assertFalse(InkGestureDetector.isScribbleErase(straightLine, density = 1f))
    }

    @Test
    fun quickTaskSignalDetectsCheckmarkAndSlash() {
        val checkmark = listOf(
            StrokePoint(10f, 18f),
            StrokePoint(16f, 26f),
            StrokePoint(20f, 32f),
            StrokePoint(28f, 20f),
            StrokePoint(38f, 8f)
        )
        assertEquals(
            InkGestureDetector.QuickTaskSignal.CHECK_DONE,
            InkGestureDetector.detectQuickTaskSignal(checkmark, density = 1f)
        )

        val slash = listOf(
            StrokePoint(10f, 40f),
            StrokePoint(20f, 30f),
            StrokePoint(30f, 20f),
            StrokePoint(40f, 10f)
        )
        assertEquals(
            InkGestureDetector.QuickTaskSignal.SLASH_CARRY_TOMORROW,
            InkGestureDetector.detectQuickTaskSignal(slash, density = 1f)
        )
    }

    @Test
    fun globalSearchNormalizesArabicAndFindsAcrossAllSources() {
        val notes = listOf(DailyNote("2026-12-25", "مراجعة إجتماع الإدارة اليوم في عمّان"))
        val appts = listOf(Appointment(title = "مقابلة احمد", dateIso = "2026-12-26", startTime = "14:30"))
        val meetings = listOf(MeetingRecord(id = 7L, dateIso = "2026-12-24", title = "تخطيط الربع الأول", summary = "اتفاق على خطة الادارة"))
        val dayNotes = mapOf("2026-12-20" to "متابعة مشروع الاداره")

        val res = GlobalSearchEngine.search(
            query = "الإدارة",
            dailyNotes = notes,
            appointments = appts,
            meetings = meetings,
            dayNotesTextByDate = dayNotes
        )
        assertEquals(3, res.size)
        assertTrue(res.any { it.kind == SearchResultKind.NOTE && it.dateIso == "2026-12-25" })
        assertTrue(res.any { it.kind == SearchResultKind.MEETING && it.meetingId == 7L })
        assertTrue(res.any { it.kind == SearchResultKind.DAYNOTES && it.dateIso == "2026-12-20" })

        val ahmed = GlobalSearchEngine.search(
            query = "أحمد",
            dailyNotes = notes,
            appointments = appts,
            meetings = meetings
        )
        assertEquals(1, ahmed.size)
        assertEquals(SearchResultKind.APPOINTMENT, ahmed.first().kind)
    }

    @Test
    fun timeFormatterSupports12HourAnd24HourModes() {
        assertEquals("2:30 م", formatTimeDisplay("14:30", TimeFormatMode.HOUR_12, AppLanguage.AR))
        assertEquals("9:05 ص", formatTimeDisplay("09:05", TimeFormatMode.HOUR_12, AppLanguage.AR))
        assertEquals("14:30", formatTimeDisplay("14:30", TimeFormatMode.HOUR_24, AppLanguage.AR))
        assertEquals("2:30 PM", formatTimeDisplay("14:30", TimeFormatMode.HOUR_12, AppLanguage.EN))
        assertEquals("12:00 AM", formatTimeDisplay("00:00", TimeFormatMode.HOUR_12, AppLanguage.EN))
    }
}
