package com.qalam.booxplanner.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

enum class AppLanguage {
    EN,
    AR;

    fun toggled(): AppLanguage = if (this == EN) AR else EN
}

enum class WeekStartDay(val dayOfWeek: DayOfWeek) {
    SUNDAY(DayOfWeek.SUNDAY),
    SATURDAY(DayOfWeek.SATURDAY),
    MONDAY(DayOfWeek.MONDAY)
}

enum class PaperTemplate {
    LINED,
    ARABIC_RULED,
    GRID,
    DOTTED,
    CORNELL,
    BLANK
}

enum class PenTool {
    PEN,
    QALAM,
    HIGHLIGHTER,
    ERASER
}

enum class EraserMode {
    REGULAR,    // Erases touched segments/points cleanly (splits strokes)
    STROKE,     // Erases whole touched stroke
    SELECTION   // Draw a lasso loop around an area to erase everything inside
}

enum class EraserWidthPreset(val widthDp: Float) {
    SMALL(10f),
    MEDIUM(20f),
    LARGE(36f)
}

enum class StrokeWidthPreset(val penDp: Float, val qalamDp: Float, val highlighterDp: Float) {
    EXTRA_FINE(penDp = 1.2f, qalamDp = 3.0f, highlighterDp = 10f),
    FINE(penDp = 1.8f, qalamDp = 4.2f, highlighterDp = 14f),
    MEDIUM(penDp = 2.8f, qalamDp = 6.5f, highlighterDp = 18f),
    THICK(penDp = 4.2f, qalamDp = 9.0f, highlighterDp = 24f),
    EXTRA_THICK(penDp = 6.0f, qalamDp = 12.0f, highlighterDp = 32f)
}

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 0.5f,
    val tilt: Float = 0f,
    val timestamp: Long = 0L
)

data class InkStroke(
    val id: String = UUID.randomUUID().toString(),
    val tool: PenTool,
    val colorInt: Int,
    val widthDp: Float,
    val points: List<StrokePoint>
)

data class HandwritingPage(
    val id: Long = 0L,
    val dateIso: String,
    val pageIndex: Int = 0,
    val template: PaperTemplate = PaperTemplate.ARABIC_RULED,
    val strokes: List<InkStroke> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class DailyNote(
    val dateIso: String,
    val textContent: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class Appointment(
    val id: Long = 0L,
    val title: String,
    val dateIso: String,
    val startTime: String? = null, // HH:mm
    val endTime: String? = null,   // HH:mm
    val location: String? = null,
    val notes: String? = null,
    val isTask: Boolean = false,
    val isCompleted: Boolean = false,
    val reminderMinutesBefore: Int? = null,
    val calendarEventId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class SpeakerSegment(
    val speakerId: String,
    val timestamp: String,
    val text: String
)

data class MeetingRecord(
    val id: Long = 0L,
    val dateIso: String,
    val title: String,
    val audioPath: String? = null,
    val durationSeconds: Int = 0,
    val transcriptSegments: List<SpeakerSegment> = emptyList(),
    val speakerNames: Map<String, String> = emptyMap(),
    val summary: String = "",
    val keyPoints: List<String> = emptyList(),
    val decisions: List<String> = emptyList(),
    val actionItems: List<String> = emptyList(),
    val extractedItems: List<ExtractedItem> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ExtractedItem(
    val title: String,
    val dateIso: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val location: String? = null,
    val notes: String? = null,
    val isTask: Boolean = false,
    val selected: Boolean = true
)

data class OcrResult(
    val text: String,
    val extractedItems: List<ExtractedItem>
)

data class MeetingAiResult(
    val titleSuggestion: String,
    val segments: List<SpeakerSegment>,
    val summary: String,
    val keyPoints: List<String>,
    val decisions: List<String>,
    val actionItems: List<String>,
    val extractedItems: List<ExtractedItem>
)

data class DayActivitySummary(
    val dateIso: String,
    val hasInk: Boolean = false,
    val hasNotes: Boolean = false,
    val appointmentCount: Int = 0,
    val meetingCount: Int = 0
)

data class DeviceCalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String
)

enum class TimeFormatMode {
    HOUR_12,
    HOUR_24
}

enum class EraserButtonAction {
    REGULAR,
    STROKE,
    SELECTION,
    HIGHLIGHTER
}

enum class LassoMode {
    ERASE,
    CREATE_EVENT,
    CREATE_TASK
}

data class TaskCheckbox(
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String,
    val x: Float,
    val y: Float,
    val checked: Boolean = false,
    val moved: Boolean = false,
    val priority: Int = 0,
    val dueDateIso: String = "",
    val isSubtask: Boolean = false,
    val label: String = ""
)

data class PersonProfile(
    val name: String,
    val role: String = "",
    val notes: String = "",
    val followUps: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class NoteLink(
    val id: Long = 0L,
    val sourceDateIso: String,
    val targetDateIso: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class ExternalCalendarEvent(
    val id: Long,
    val calendarName: String,
    val accountName: String,
    val title: String,
    val dateIso: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val location: String? = null,
    val notes: String? = null,
    val isAllDay: Boolean = false
) {
    val isOutlook: Boolean
        get() = accountName.contains("outlook", ignoreCase = true) ||
            accountName.contains("hotmail", ignoreCase = true) ||
            accountName.contains("microsoft", ignoreCase = true) ||
            accountName.contains("office365", ignoreCase = true) ||
            calendarName.contains("outlook", ignoreCase = true)
}

enum class SearchResultKind {
    NOTE,
    APPOINTMENT,
    MEETING,
    DAYNOTES
}

data class GlobalSearchResult(
    val kind: SearchResultKind,
    val title: String,
    val snippet: String,
    val dateIso: String,
    val meetingId: Long? = null
)

data class AppSettings(
    val language: AppLanguage = AppLanguage.EN,
    val hijriOffsetDays: Int = 0,
    val weekStartDay: WeekStartDay = WeekStartDay.SUNDAY,
    val stylusOnly: Boolean = false,
    val defaultTemplate: PaperTemplate = PaperTemplate.ARABIC_RULED,
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-3.8-flash",
    val autoSyncCalendar: Boolean = false,
    val selectedCalendarId: Long? = null,
    val selectedCalendarName: String? = null,
    val updateFeedUrl: String = "https://raw.githubusercontent.com/balkurdi/qalam-planner/updates/update.json",
    val hideBottomSystemNavBar: Boolean = true,
    val externalNotesTreeUri: String = "",
    val externalNotesFolderName: String = "",
    val dayNotesSyncZipUri: String = "",
    val dayNotesSyncZipName: String = "",
    val timeFormat: TimeFormatMode = TimeFormatMode.HOUR_12,
    val pressureSensitivity: Float = 1.0f,
    val autoReturnToPenAfterErase: Boolean = false,
    val eraserButtonAction: EraserButtonAction = EraserButtonAction.REGULAR,
    val scribbleToEraseEnabled: Boolean = true,
    val showDeviceCalendarEvents: Boolean = true,
    val morningPlanDateIso: String = "",
    val morningPlanText: String = ""
)

fun formatTimeDisplay(timeHhMm: String?, mode: TimeFormatMode, lang: AppLanguage): String {
    if (timeHhMm.isNullOrBlank()) return ""
    val parts = timeHhMm.trim().split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: return timeHhMm
    val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return if (mode == TimeFormatMode.HOUR_24) {
        String.format("%02d:%02d", hour.coerceIn(0, 23), min.coerceIn(0, 59))
    } else {
        val isPm = hour >= 12
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val suffix = if (lang == AppLanguage.AR) {
            if (isPm) "م" else "ص"
        } else {
            if (isPm) "PM" else "AM"
        }
        String.format("%d:%02d %s", h12, min.coerceIn(0, 59), suffix)
    }
}

enum class HolidayCategory {
    NATIONAL,
    RELIGIOUS
}

data class JordanHoliday(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val category: HolidayCategory,
    val date: LocalDate,
    val isOfficialHoliday: Boolean = true,
    val hijriLabelEn: String? = null,
    val hijriLabelAr: String? = null
) {
    fun localizedName(lang: AppLanguage): String = if (lang == AppLanguage.AR) nameAr else nameEn
    fun localizedHijriLabel(lang: AppLanguage): String? = if (lang == AppLanguage.AR) hijriLabelAr else hijriLabelEn
}

enum class MainDestination {
    DAY,
    WEEK,
    MONTH,
    YEAR,
    HOLIDAYS,
    AGENDA,
    PEOPLE,
    SEARCH,
    MEETINGS,
    SETTINGS
}
