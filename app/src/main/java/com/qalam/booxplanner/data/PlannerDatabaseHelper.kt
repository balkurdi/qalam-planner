package com.qalam.booxplanner.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.DailyNote
import com.qalam.booxplanner.model.DayActivitySummary
import com.qalam.booxplanner.model.ExtractedItem
import com.qalam.booxplanner.model.HandwritingPage
import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.MeetingRecord
import com.qalam.booxplanner.model.PaperTemplate
import com.qalam.booxplanner.model.SpeakerSegment
import org.json.JSONArray
import org.json.JSONObject

class PlannerDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE handwriting_pages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date_iso TEXT NOT NULL,
                page_index INTEGER NOT NULL,
                template TEXT NOT NULL,
                strokes_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                UNIQUE(date_iso, page_index)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_pages_date ON handwriting_pages(date_iso)")

        db.execSQL(
            """
            CREATE TABLE daily_notes (
                date_iso TEXT PRIMARY KEY,
                text_content TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE appointments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                date_iso TEXT NOT NULL,
                start_time TEXT,
                end_time TEXT,
                location TEXT,
                notes TEXT,
                is_task INTEGER NOT NULL DEFAULT 0,
                is_completed INTEGER NOT NULL DEFAULT 0,
                reminder_minutes_before INTEGER,
                calendar_event_id INTEGER,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_appt_date ON appointments(date_iso)")

        db.execSQL(
            """
            CREATE TABLE meetings (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date_iso TEXT NOT NULL,
                title TEXT NOT NULL,
                audio_path TEXT,
                duration_seconds INTEGER NOT NULL DEFAULT 0,
                transcript_json TEXT NOT NULL,
                speaker_names_json TEXT NOT NULL,
                summary TEXT NOT NULL,
                key_points_json TEXT NOT NULL,
                decisions_json TEXT NOT NULL,
                action_items_json TEXT NOT NULL,
                extracted_json TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_meetings_date ON meetings(date_iso)")
        createV2Tables(db)
    }

    private fun createV2Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS note_links (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source_date_iso TEXT NOT NULL,
                target_date_iso TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_links_source ON note_links(source_date_iso)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS person_profiles (
                name TEXT PRIMARY KEY,
                role TEXT NOT NULL DEFAULT '',
                notes TEXT NOT NULL DEFAULT '',
                follow_ups_json TEXT NOT NULL DEFAULT '[]',
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS task_boxes (
                id TEXT PRIMARY KEY,
                date_iso TEXT NOT NULL,
                x REAL NOT NULL,
                y REAL NOT NULL,
                checked INTEGER NOT NULL DEFAULT 0,
                moved INTEGER NOT NULL DEFAULT 0,
                priority INTEGER NOT NULL DEFAULT 0,
                due_iso TEXT NOT NULL DEFAULT '',
                is_sub INTEGER NOT NULL DEFAULT 0,
                label TEXT NOT NULL DEFAULT '',
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_task_boxes_date ON task_boxes(date_iso)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createV2Tables(db)
        }
    }

    // --- Handwriting Pages ---

    fun getPagesForDate(dateIso: String, defaultTemplate: PaperTemplate): List<HandwritingPage> {
        val db = readableDatabase
        val list = mutableListOf<HandwritingPage>()
        db.rawQuery(
            "SELECT id, date_iso, page_index, template, strokes_json, updated_at FROM handwriting_pages WHERE date_iso = ? ORDER BY page_index ASC",
            arrayOf(dateIso)
        ).use { c ->
            while (c.moveToNext()) {
                val tpl = runCatching { PaperTemplate.valueOf(c.getString(3)) }.getOrDefault(defaultTemplate)
                list.add(
                    HandwritingPage(
                        id = c.getLong(0),
                        dateIso = c.getString(1),
                        pageIndex = c.getInt(2),
                        template = tpl,
                        strokes = StrokeSerializer.deserialize(c.getString(4)),
                        updatedAt = c.getLong(5)
                    )
                )
            }
        }
        if (list.isEmpty()) {
            val created = insertPage(dateIso, 0, defaultTemplate)
            list.add(created)
        }
        return list
    }

    fun insertPage(dateIso: String, pageIndex: Int, template: PaperTemplate): HandwritingPage {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("date_iso", dateIso)
            put("page_index", pageIndex)
            put("template", template.name)
            put("strokes_json", "[]")
            put("updated_at", now)
        }
        val id = writableDatabase.insertWithOnConflict(
            "handwriting_pages",
            null,
            cv,
            SQLiteDatabase.CONFLICT_REPLACE
        )
        return HandwritingPage(
            id = id,
            dateIso = dateIso,
            pageIndex = pageIndex,
            template = template,
            strokes = emptyList(),
            updatedAt = now
        )
    }

    fun savePageStrokesAndTemplate(
        dateIso: String,
        pageIndex: Int,
        template: PaperTemplate,
        strokes: List<InkStroke>
    ) {
        savePageWithExactTimestamp(dateIso, pageIndex, template, strokes, System.currentTimeMillis())
    }

    fun savePageWithExactTimestamp(
        dateIso: String,
        pageIndex: Int,
        template: PaperTemplate,
        strokes: List<InkStroke>,
        updatedAtMs: Long
    ) {
        val json = StrokeSerializer.serialize(strokes)
        val cv = ContentValues().apply {
            put("date_iso", dateIso)
            put("page_index", pageIndex)
            put("template", template.name)
            put("strokes_json", json)
            put("updated_at", updatedAtMs)
        }
        val updated = writableDatabase.update(
            "handwriting_pages",
            cv,
            "date_iso = ? AND page_index = ?",
            arrayOf(dateIso, pageIndex.toString())
        )
        if (updated == 0) {
            writableDatabase.insertWithOnConflict(
                "handwriting_pages",
                null,
                cv,
                SQLiteDatabase.CONFLICT_REPLACE
            )
        }
    }

    fun getAllNonEmptyPagesByDate(defaultTemplate: PaperTemplate): Map<String, List<HandwritingPage>> {
        val out = linkedMapOf<String, MutableList<HandwritingPage>>()
        readableDatabase.rawQuery(
            """
            SELECT id, date_iso, page_index, template, strokes_json, updated_at
            FROM handwriting_pages
            WHERE strokes_json IS NOT NULL AND length(strokes_json) > 2
            ORDER BY date_iso ASC, page_index ASC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                val strokes = StrokeSerializer.deserialize(c.getString(4))
                if (strokes.isEmpty()) continue
                val dateIso = c.getString(1)
                val tpl = runCatching { PaperTemplate.valueOf(c.getString(3)) }.getOrDefault(defaultTemplate)
                out.getOrPut(dateIso) { mutableListOf() }.add(
                    HandwritingPage(
                        id = c.getLong(0),
                        dateIso = dateIso,
                        pageIndex = c.getInt(2),
                        template = tpl,
                        strokes = strokes,
                        updatedAt = c.getLong(5)
                    )
                )
            }
        }
        return out
    }

    fun deletePage(dateIso: String, pageIndex: Int) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(
                "handwriting_pages",
                "date_iso = ? AND page_index = ?",
                arrayOf(dateIso, pageIndex.toString())
            )
            // Re-index remaining pages sequentially 0..N-1
            val remainingIds = mutableListOf<Long>()
            db.rawQuery(
                "SELECT id FROM handwriting_pages WHERE date_iso = ? ORDER BY page_index ASC",
                arrayOf(dateIso)
            ).use { c ->
                while (c.moveToNext()) remainingIds.add(c.getLong(0))
            }
            remainingIds.forEachIndexed { idx, id ->
                val cv = ContentValues().apply { put("page_index", idx) }
                db.update("handwriting_pages", cv, "id = ?", arrayOf(id.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // --- Daily Notes ---

    fun getDailyNote(dateIso: String): DailyNote {
        readableDatabase.rawQuery(
            "SELECT text_content, updated_at FROM daily_notes WHERE date_iso = ?",
            arrayOf(dateIso)
        ).use { c ->
            if (c.moveToFirst()) {
                return DailyNote(
                    dateIso = dateIso,
                    textContent = c.getString(0),
                    updatedAt = c.getLong(1)
                )
            }
        }
        return DailyNote(dateIso = dateIso, textContent = "")
    }

    fun getAllNonEmptyDailyNotes(): Map<String, DailyNote> {
        val out = linkedMapOf<String, DailyNote>()
        readableDatabase.rawQuery(
            "SELECT date_iso, text_content, updated_at FROM daily_notes WHERE trim(text_content) != ''",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val d = c.getString(0)
                out[d] = DailyNote(dateIso = d, textContent = c.getString(1), updatedAt = c.getLong(2))
            }
        }
        return out
    }

    fun saveDailyNote(dateIso: String, textContent: String) {
        saveDailyNoteWithExactTimestamp(dateIso, textContent, System.currentTimeMillis())
    }

    fun saveDailyNoteWithExactTimestamp(dateIso: String, textContent: String, updatedAtMs: Long) {
        val cv = ContentValues().apply {
            put("date_iso", dateIso)
            put("text_content", textContent)
            put("updated_at", updatedAtMs)
        }
        writableDatabase.insertWithOnConflict(
            "daily_notes",
            null,
            cv,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    // --- Appointments ---

    fun getAppointmentsForDate(dateIso: String): List<Appointment> {
        val list = mutableListOf<Appointment>()
        readableDatabase.rawQuery(
            """
            SELECT id, title, date_iso, start_time, end_time, location, notes,
                   is_task, is_completed, reminder_minutes_before, calendar_event_id, created_at
            FROM appointments
            WHERE date_iso = ?
            ORDER BY is_completed ASC, COALESCE(start_time, '99:99') ASC, id ASC
            """.trimIndent(),
            arrayOf(dateIso)
        ).use { c ->
            while (c.moveToNext()) list.add(cursorToAppointment(c))
        }
        return list
    }

    fun getAllAppointments(): List<Appointment> {
        val list = mutableListOf<Appointment>()
        readableDatabase.rawQuery(
            """
            SELECT id, title, date_iso, start_time, end_time, location, notes,
                   is_task, is_completed, reminder_minutes_before, calendar_event_id, created_at
            FROM appointments
            ORDER BY date_iso ASC, COALESCE(start_time, '99:99') ASC, id ASC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) list.add(cursorToAppointment(c))
        }
        return list
    }

    fun getAppointmentById(id: Long): Appointment? {
        readableDatabase.rawQuery(
            """
            SELECT id, title, date_iso, start_time, end_time, location, notes,
                   is_task, is_completed, reminder_minutes_before, calendar_event_id, created_at
            FROM appointments
            WHERE id = ?
            """.trimIndent(),
            arrayOf(id.toString())
        ).use { c ->
            if (c.moveToFirst()) return cursorToAppointment(c)
        }
        return null
    }

    fun upsertAppointment(appt: Appointment): Appointment {
        val cv = ContentValues().apply {
            put("title", appt.title)
            put("date_iso", appt.dateIso)
            put("start_time", appt.startTime)
            put("end_time", appt.endTime)
            put("location", appt.location)
            put("notes", appt.notes)
            put("is_task", if (appt.isTask) 1 else 0)
            put("is_completed", if (appt.isCompleted) 1 else 0)
            if (appt.reminderMinutesBefore != null) {
                put("reminder_minutes_before", appt.reminderMinutesBefore)
            } else {
                putNull("reminder_minutes_before")
            }
            if (appt.calendarEventId != null) {
                put("calendar_event_id", appt.calendarEventId)
            } else {
                putNull("calendar_event_id")
            }
            put("created_at", appt.createdAt)
        }
        return if (appt.id > 0L) {
            writableDatabase.update("appointments", cv, "id = ?", arrayOf(appt.id.toString()))
            appt
        } else {
            val newId = writableDatabase.insert("appointments", null, cv)
            appt.copy(id = newId)
        }
    }

    fun deleteAppointment(id: Long) {
        writableDatabase.delete("appointments", "id = ?", arrayOf(id.toString()))
    }

    private fun cursorToAppointment(c: android.database.Cursor): Appointment {
        return Appointment(
            id = c.getLong(0),
            title = c.getString(1),
            dateIso = c.getString(2),
            startTime = if (c.isNull(3)) null else c.getString(3),
            endTime = if (c.isNull(4)) null else c.getString(4),
            location = if (c.isNull(5)) null else c.getString(5),
            notes = if (c.isNull(6)) null else c.getString(6),
            isTask = c.getInt(7) == 1,
            isCompleted = c.getInt(8) == 1,
            reminderMinutesBefore = if (c.isNull(9)) null else c.getInt(9),
            calendarEventId = if (c.isNull(10)) null else c.getLong(10),
            createdAt = c.getLong(11)
        )
    }

    // --- Meetings ---

    fun getAllMeetings(): List<MeetingRecord> {
        val list = mutableListOf<MeetingRecord>()
        readableDatabase.rawQuery(
            """
            SELECT id, date_iso, title, audio_path, duration_seconds, transcript_json,
                   speaker_names_json, summary, key_points_json, decisions_json,
                   action_items_json, extracted_json, created_at, updated_at
            FROM meetings
            ORDER BY created_at DESC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) list.add(cursorToMeeting(c))
        }
        return list
    }

    fun upsertMeeting(meeting: MeetingRecord): MeetingRecord {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("date_iso", meeting.dateIso)
            put("title", meeting.title)
            put("audio_path", meeting.audioPath)
            put("duration_seconds", meeting.durationSeconds)
            put("transcript_json", serializeSegments(meeting.transcriptSegments))
            put("speaker_names_json", serializeMap(meeting.speakerNames))
            put("summary", meeting.summary)
            put("key_points_json", serializeStringList(meeting.keyPoints))
            put("decisions_json", serializeStringList(meeting.decisions))
            put("action_items_json", serializeStringList(meeting.actionItems))
            put("extracted_json", serializeExtractedItems(meeting.extractedItems))
            put("created_at", meeting.createdAt)
            put("updated_at", now)
        }
        return if (meeting.id > 0L) {
            writableDatabase.update("meetings", cv, "id = ?", arrayOf(meeting.id.toString()))
            meeting.copy(updatedAt = now)
        } else {
            val newId = writableDatabase.insert("meetings", null, cv)
            meeting.copy(id = newId, updatedAt = now)
        }
    }

    fun deleteMeeting(id: Long) {
        writableDatabase.delete("meetings", "id = ?", arrayOf(id.toString()))
    }

    private fun cursorToMeeting(c: android.database.Cursor): MeetingRecord {
        return MeetingRecord(
            id = c.getLong(0),
            dateIso = c.getString(1),
            title = c.getString(2),
            audioPath = if (c.isNull(3)) null else c.getString(3),
            durationSeconds = c.getInt(4),
            transcriptSegments = deserializeSegments(c.getString(5)),
            speakerNames = deserializeMap(c.getString(6)),
            summary = c.getString(7),
            keyPoints = deserializeStringList(c.getString(8)),
            decisions = deserializeStringList(c.getString(9)),
            actionItems = deserializeStringList(c.getString(10)),
            extractedItems = deserializeExtractedItems(c.getString(11)),
            createdAt = c.getLong(12),
            updatedAt = c.getLong(13)
        )
    }

    // --- Activity Summary across a Date Range (for Month/Week/Year indicators) ---

    fun getActivityRange(startIso: String, endIso: String): Map<String, DayActivitySummary> {
        val map = mutableMapOf<String, DayActivitySummary>()
        val db = readableDatabase

        db.rawQuery(
            "SELECT date_iso FROM handwriting_pages WHERE date_iso >= ? AND date_iso <= ? AND strokes_json != '[]' AND length(strokes_json) > 4",
            arrayOf(startIso, endIso)
        ).use { c ->
            while (c.moveToNext()) {
                val d = c.getString(0)
                val cur = map[d] ?: DayActivitySummary(d)
                map[d] = cur.copy(hasInk = true)
            }
        }

        db.rawQuery(
            "SELECT date_iso FROM daily_notes WHERE date_iso >= ? AND date_iso <= ? AND length(trim(text_content)) > 0",
            arrayOf(startIso, endIso)
        ).use { c ->
            while (c.moveToNext()) {
                val d = c.getString(0)
                val cur = map[d] ?: DayActivitySummary(d)
                map[d] = cur.copy(hasNotes = true)
            }
        }

        db.rawQuery(
            "SELECT date_iso, COUNT(*) FROM appointments WHERE date_iso >= ? AND date_iso <= ? GROUP BY date_iso",
            arrayOf(startIso, endIso)
        ).use { c ->
            while (c.moveToNext()) {
                val d = c.getString(0)
                val cnt = c.getInt(1)
                val cur = map[d] ?: DayActivitySummary(d)
                map[d] = cur.copy(appointmentCount = cnt)
            }
        }

        db.rawQuery(
            "SELECT date_iso, COUNT(*) FROM meetings WHERE date_iso >= ? AND date_iso <= ? GROUP BY date_iso",
            arrayOf(startIso, endIso)
        ).use { c ->
            while (c.moveToNext()) {
                val d = c.getString(0)
                val cnt = c.getInt(1)
                val cur = map[d] ?: DayActivitySummary(d)
                map[d] = cur.copy(meetingCount = cnt)
            }
        }

        return map
    }

    // --- Linked Notes (v2) ---

    fun getLinksForDate(dateIso: String): List<com.qalam.booxplanner.model.NoteLink> {
        val list = mutableListOf<com.qalam.booxplanner.model.NoteLink>()
        readableDatabase.rawQuery(
            """
            SELECT id, source_date_iso, target_date_iso, note, created_at
            FROM note_links
            WHERE source_date_iso = ? OR target_date_iso = ?
            ORDER BY created_at DESC
            """.trimIndent(),
            arrayOf(dateIso, dateIso)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    com.qalam.booxplanner.model.NoteLink(
                        id = c.getLong(0),
                        sourceDateIso = c.getString(1),
                        targetDateIso = c.getString(2),
                        note = c.getString(3),
                        createdAt = c.getLong(4)
                    )
                )
            }
        }
        return list
    }

    fun addNoteLink(sourceDateIso: String, targetDateIso: String, note: String = "") {
        if (sourceDateIso == targetDateIso) return
        val cv = ContentValues().apply {
            put("source_date_iso", sourceDateIso)
            put("target_date_iso", targetDateIso)
            put("note", note.trim())
            put("created_at", System.currentTimeMillis())
        }
        writableDatabase.insert("note_links", null, cv)
    }

    fun deleteNoteLink(id: Long) {
        writableDatabase.delete("note_links", "id = ?", arrayOf(id.toString()))
    }

    // --- People & Follow-ups (v2) ---

    fun getAllPeople(): List<com.qalam.booxplanner.model.PersonProfile> {
        val list = mutableListOf<com.qalam.booxplanner.model.PersonProfile>()
        readableDatabase.rawQuery(
            "SELECT name, role, notes, follow_ups_json, updated_at FROM person_profiles ORDER BY name COLLATE NOCASE ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    com.qalam.booxplanner.model.PersonProfile(
                        name = c.getString(0),
                        role = c.getString(1),
                        notes = c.getString(2),
                        followUps = deserializeStringList(c.getString(3)),
                        updatedAt = c.getLong(4)
                    )
                )
            }
        }
        return list
    }

    fun upsertPerson(person: com.qalam.booxplanner.model.PersonProfile) {
        val cleanName = person.name.trim()
        if (cleanName.isEmpty()) return
        val cv = ContentValues().apply {
            put("name", cleanName)
            put("role", person.role.trim())
            put("notes", person.notes)
            put("follow_ups_json", serializeStringList(person.followUps))
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            "person_profiles",
            null,
            cv,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deletePerson(name: String) {
        writableDatabase.delete("person_profiles", "name = ?", arrayOf(name))
    }

    // --- Task Checkboxes inside Page (v2, compatible with DayNotes `boxes`) ---

    fun getTaskBoxesForDate(dateIso: String): List<com.qalam.booxplanner.model.TaskCheckbox> {
        val list = mutableListOf<com.qalam.booxplanner.model.TaskCheckbox>()
        readableDatabase.rawQuery(
            """
            SELECT id, date_iso, x, y, checked, moved, priority, due_iso, is_sub, label
            FROM task_boxes
            WHERE date_iso = ?
            ORDER BY y ASC, x ASC
            """.trimIndent(),
            arrayOf(dateIso)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    com.qalam.booxplanner.model.TaskCheckbox(
                        id = c.getString(0),
                        dateIso = c.getString(1),
                        x = c.getFloat(2),
                        y = c.getFloat(3),
                        checked = c.getInt(4) == 1,
                        moved = c.getInt(5) == 1,
                        priority = c.getInt(6),
                        dueDateIso = c.getString(7),
                        isSubtask = c.getInt(8) == 1,
                        label = c.getString(9)
                    )
                )
            }
        }
        return list
    }

    fun getAllOpenTaskBoxesBefore(dateIso: String): List<com.qalam.booxplanner.model.TaskCheckbox> {
        val list = mutableListOf<com.qalam.booxplanner.model.TaskCheckbox>()
        readableDatabase.rawQuery(
            """
            SELECT id, date_iso, x, y, checked, moved, priority, due_iso, is_sub, label
            FROM task_boxes
            WHERE date_iso < ? AND checked = 0 AND moved = 0
            ORDER BY date_iso DESC, y ASC
            """.trimIndent(),
            arrayOf(dateIso)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    com.qalam.booxplanner.model.TaskCheckbox(
                        id = c.getString(0),
                        dateIso = c.getString(1),
                        x = c.getFloat(2),
                        y = c.getFloat(3),
                        checked = false,
                        moved = false,
                        priority = c.getInt(6),
                        dueDateIso = c.getString(7),
                        isSubtask = c.getInt(8) == 1,
                        label = c.getString(9)
                    )
                )
            }
        }
        return list
    }

    fun upsertTaskBox(box: com.qalam.booxplanner.model.TaskCheckbox) {
        val cv = ContentValues().apply {
            put("id", box.id)
            put("date_iso", box.dateIso)
            put("x", box.x)
            put("y", box.y)
            put("checked", if (box.checked) 1 else 0)
            put("moved", if (box.moved) 1 else 0)
            put("priority", box.priority)
            put("due_iso", box.dueDateIso)
            put("is_sub", if (box.isSubtask) 1 else 0)
            put("label", box.label)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("task_boxes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteTaskBox(id: String) {
        writableDatabase.delete("task_boxes", "id = ?", arrayOf(id))
    }

    companion object {
        private const val DB_NAME = "qalam_planner.db"
        private const val DB_VERSION = 2

        private fun serializeStringList(list: List<String>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            return arr.toString()
        }

        private fun deserializeStringList(json: String?): List<String> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeMap(map: Map<String, String>): String {
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            return obj.toString()
        }

        private fun deserializeMap(json: String?): Map<String, String> {
            if (json.isNullOrBlank()) return emptyMap()
            return try {
                val obj = JSONObject(json)
                val result = linkedMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    result[k] = obj.optString(k, k)
                }
                result
            } catch (_: Exception) {
                emptyMap()
            }
        }

        private fun serializeSegments(segments: List<SpeakerSegment>): String {
            val arr = JSONArray()
            for (s in segments) {
                val obj = JSONObject()
                obj.put("speaker_id", s.speakerId)
                obj.put("timestamp", s.timestamp)
                obj.put("text", s.text)
                arr.put(obj)
            }
            return arr.toString()
        }

        private fun deserializeSegments(json: String?): List<SpeakerSegment> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    SpeakerSegment(
                        speakerId = o.optString("speaker_id", "Speaker 1"),
                        timestamp = o.optString("timestamp", "00:00"),
                        text = o.optString("text", "")
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeExtractedItems(items: List<ExtractedItem>): String {
            val arr = JSONArray()
            for (item in items) {
                val obj = JSONObject()
                obj.put("title", item.title)
                obj.put("date_iso", item.dateIso)
                if (item.startTime != null) obj.put("start_time", item.startTime)
                if (item.endTime != null) obj.put("end_time", item.endTime)
                if (item.location != null) obj.put("location", item.location)
                if (item.notes != null) obj.put("notes", item.notes)
                obj.put("is_task", item.isTask)
                arr.put(obj)
            }
            return arr.toString()
        }

        private fun deserializeExtractedItems(json: String?): List<ExtractedItem> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val title = o.optString("title", "").trim()
                    if (title.isEmpty()) return@mapNotNull null
                    ExtractedItem(
                        title = title,
                        dateIso = o.optString("date_iso", ""),
                        startTime = o.optString("start_time", "").ifBlank { null },
                        endTime = o.optString("end_time", "").ifBlank { null },
                        location = o.optString("location", "").ifBlank { null },
                        notes = o.optString("notes", "").ifBlank { null },
                        isTask = o.optBoolean("is_task", false)
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
