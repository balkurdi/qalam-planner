package com.qalam.booxplanner.data

import android.content.Context
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.EraserButtonAction
import com.qalam.booxplanner.model.PaperTemplate
import com.qalam.booxplanner.model.TimeFormatMode
import com.qalam.booxplanner.model.WeekStartDay

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val lang = runCatching {
            AppLanguage.valueOf(prefs.getString(KEY_LANGUAGE, AppLanguage.EN.name) ?: AppLanguage.EN.name)
        }.getOrDefault(AppLanguage.EN)

        val weekStart = runCatching {
            WeekStartDay.valueOf(prefs.getString(KEY_WEEK_START, WeekStartDay.SUNDAY.name) ?: WeekStartDay.SUNDAY.name)
        }.getOrDefault(WeekStartDay.SUNDAY)

        val defaultTpl = runCatching {
            PaperTemplate.valueOf(
                prefs.getString(KEY_DEFAULT_TEMPLATE, PaperTemplate.ARABIC_RULED.name)
                    ?: PaperTemplate.ARABIC_RULED.name
            )
        }.getOrDefault(PaperTemplate.ARABIC_RULED)

        val timeFormat = runCatching {
            TimeFormatMode.valueOf(prefs.getString(KEY_TIME_FORMAT, TimeFormatMode.HOUR_12.name) ?: TimeFormatMode.HOUR_12.name)
        }.getOrDefault(TimeFormatMode.HOUR_12)

        val eraserBtn = runCatching {
            EraserButtonAction.valueOf(
                prefs.getString(KEY_ERASER_BUTTON_ACTION, EraserButtonAction.REGULAR.name)
                    ?: EraserButtonAction.REGULAR.name
            )
        }.getOrDefault(EraserButtonAction.REGULAR)

        val calIdRaw = prefs.getLong(KEY_CALENDAR_ID, -1L)
        val savedUpdateUrl = prefs.getString(KEY_UPDATE_FEED_URL, DEFAULT_UPDATE_FEED_URL)?.trim().orEmpty()
        val effectiveUpdateUrl = if (
            savedUpdateUrl.isBlank() ||
            savedUpdateUrl.contains("/USERNAME/", ignoreCase = true) ||
            savedUpdateUrl == "https://api.github.com/repos/balkurdi/qalam-planner/releases/latest"
        ) {
            DEFAULT_UPDATE_FEED_URL
        } else {
            savedUpdateUrl
        }
        return AppSettings(
            language = lang,
            hijriOffsetDays = prefs.getInt(KEY_HIJRI_OFFSET, 0).coerceIn(-2, 2),
            weekStartDay = weekStart,
            stylusOnly = prefs.getBoolean(KEY_STYLUS_ONLY, false),
            defaultTemplate = defaultTpl,
            geminiApiKey = prefs.getString(KEY_GEMINI_API_KEY, "") ?: "",
            geminiModel = prefs.getString(KEY_GEMINI_MODEL, DEFAULT_GEMINI_MODEL)
                ?.ifBlank { DEFAULT_GEMINI_MODEL } ?: DEFAULT_GEMINI_MODEL,
            autoSyncCalendar = prefs.getBoolean(KEY_AUTO_SYNC_CALENDAR, false),
            selectedCalendarId = if (calIdRaw >= 0L) calIdRaw else null,
            selectedCalendarName = prefs.getString(KEY_CALENDAR_NAME, null),
            updateFeedUrl = effectiveUpdateUrl,
            hideBottomSystemNavBar = prefs.getBoolean(KEY_HIDE_BOTTOM_NAV, true),
            externalNotesTreeUri = prefs.getString(KEY_EXTERNAL_NOTES_URI, "") ?: "",
            externalNotesFolderName = prefs.getString(KEY_EXTERNAL_NOTES_FOLDER_NAME, "") ?: "",
            dayNotesSyncZipUri = prefs.getString(KEY_DAYNOTES_ZIP_URI, "") ?: "",
            dayNotesSyncZipName = prefs.getString(KEY_DAYNOTES_ZIP_NAME, "") ?: "",
            timeFormat = timeFormat,
            pressureSensitivity = prefs.getFloat(KEY_PRESSURE_SENSITIVITY, 1.0f).coerceIn(0.5f, 1.6f),
            autoReturnToPenAfterErase = prefs.getBoolean(KEY_AUTO_RETURN_PEN, false),
            eraserButtonAction = eraserBtn,
            scribbleToEraseEnabled = prefs.getBoolean(KEY_SCRIBBLE_ERASE, true),
            showDeviceCalendarEvents = prefs.getBoolean(KEY_SHOW_DEVICE_CALENDAR, true),
            morningPlanDateIso = prefs.getString(KEY_MORNING_PLAN_DATE, "") ?: "",
            morningPlanText = prefs.getString(KEY_MORNING_PLAN_TEXT, "") ?: ""
        )
    }

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_LANGUAGE, settings.language.name)
            .putInt(KEY_HIJRI_OFFSET, settings.hijriOffsetDays.coerceIn(-2, 2))
            .putString(KEY_WEEK_START, settings.weekStartDay.name)
            .putBoolean(KEY_STYLUS_ONLY, settings.stylusOnly)
            .putString(KEY_DEFAULT_TEMPLATE, settings.defaultTemplate.name)
            .putString(KEY_GEMINI_API_KEY, settings.geminiApiKey.trim())
            .putString(KEY_GEMINI_MODEL, settings.geminiModel.trim().ifBlank { DEFAULT_GEMINI_MODEL })
            .putBoolean(KEY_AUTO_SYNC_CALENDAR, settings.autoSyncCalendar)
            .putLong(KEY_CALENDAR_ID, settings.selectedCalendarId ?: -1L)
            .putString(KEY_CALENDAR_NAME, settings.selectedCalendarName)
            .putString(KEY_UPDATE_FEED_URL, settings.updateFeedUrl.trim().ifBlank { DEFAULT_UPDATE_FEED_URL })
            .putBoolean(KEY_HIDE_BOTTOM_NAV, settings.hideBottomSystemNavBar)
            .putString(KEY_EXTERNAL_NOTES_URI, settings.externalNotesTreeUri.trim())
            .putString(KEY_EXTERNAL_NOTES_FOLDER_NAME, settings.externalNotesFolderName.trim())
            .putString(KEY_DAYNOTES_ZIP_URI, settings.dayNotesSyncZipUri.trim())
            .putString(KEY_DAYNOTES_ZIP_NAME, settings.dayNotesSyncZipName.trim())
            .putString(KEY_TIME_FORMAT, settings.timeFormat.name)
            .putFloat(KEY_PRESSURE_SENSITIVITY, settings.pressureSensitivity.coerceIn(0.5f, 1.6f))
            .putBoolean(KEY_AUTO_RETURN_PEN, settings.autoReturnToPenAfterErase)
            .putString(KEY_ERASER_BUTTON_ACTION, settings.eraserButtonAction.name)
            .putBoolean(KEY_SCRIBBLE_ERASE, settings.scribbleToEraseEnabled)
            .putBoolean(KEY_SHOW_DEVICE_CALENDAR, settings.showDeviceCalendarEvents)
            .putString(KEY_MORNING_PLAN_DATE, settings.morningPlanDateIso)
            .putString(KEY_MORNING_PLAN_TEXT, settings.morningPlanText)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "qalam_planner_settings"
        const val DEFAULT_GEMINI_MODEL = "gemini-3.8-flash"
        const val DEFAULT_UPDATE_FEED_URL = "https://raw.githubusercontent.com/balkurdi/qalam-planner/updates/update.json"

        private const val KEY_LANGUAGE = "language"
        private const val KEY_HIJRI_OFFSET = "hijri_offset_days"
        private const val KEY_WEEK_START = "week_start_day"
        private const val KEY_STYLUS_ONLY = "stylus_only"
        private const val KEY_DEFAULT_TEMPLATE = "default_template"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_AUTO_SYNC_CALENDAR = "auto_sync_calendar"
        private const val KEY_CALENDAR_ID = "selected_calendar_id"
        private const val KEY_CALENDAR_NAME = "selected_calendar_name"
        private const val KEY_UPDATE_FEED_URL = "update_feed_url"
        private const val KEY_HIDE_BOTTOM_NAV = "hide_bottom_system_nav_bar"
        private const val KEY_EXTERNAL_NOTES_URI = "external_notes_tree_uri"
        private const val KEY_EXTERNAL_NOTES_FOLDER_NAME = "external_notes_folder_name"
        private const val KEY_DAYNOTES_ZIP_URI = "daynotes_sync_zip_uri"
        private const val KEY_DAYNOTES_ZIP_NAME = "daynotes_sync_zip_name"
        private const val KEY_TIME_FORMAT = "time_format_mode"
        private const val KEY_PRESSURE_SENSITIVITY = "pressure_sensitivity"
        private const val KEY_AUTO_RETURN_PEN = "auto_return_pen_after_erase"
        private const val KEY_ERASER_BUTTON_ACTION = "eraser_button_action"
        private const val KEY_SCRIBBLE_ERASE = "scribble_to_erase_enabled"
        private const val KEY_SHOW_DEVICE_CALENDAR = "show_device_calendar_events"
        private const val KEY_MORNING_PLAN_DATE = "morning_plan_date_iso"
        private const val KEY_MORNING_PLAN_TEXT = "morning_plan_text"
    }
}
