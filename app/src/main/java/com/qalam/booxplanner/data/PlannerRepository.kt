package com.qalam.booxplanner.data

import android.content.Context
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.DailyNote
import com.qalam.booxplanner.model.DayActivitySummary
import com.qalam.booxplanner.model.HandwritingPage
import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.MeetingRecord
import com.qalam.booxplanner.model.PaperTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PlannerRepository(context: Context) {

    private val db = PlannerDatabaseHelper(context.applicationContext)
    private val settingsStore = SettingsStore(context.applicationContext)

    fun loadSettingsSync(): AppSettings = settingsStore.load()

    fun saveSettingsSync(settings: AppSettings) = settingsStore.save(settings)

    suspend fun getPagesForDate(dateIso: String, defaultTemplate: PaperTemplate): List<HandwritingPage> =
        withContext(Dispatchers.IO) {
            db.getPagesForDate(dateIso, defaultTemplate)
        }

    suspend fun addPage(dateIso: String, pageIndex: Int, template: PaperTemplate): HandwritingPage =
        withContext(Dispatchers.IO) {
            db.insertPage(dateIso, pageIndex, template)
        }

    suspend fun savePage(
        dateIso: String,
        pageIndex: Int,
        template: PaperTemplate,
        strokes: List<InkStroke>
    ) = withContext(Dispatchers.IO) {
        db.savePageStrokesAndTemplate(dateIso, pageIndex, template, strokes)
    }

    suspend fun deletePage(dateIso: String, pageIndex: Int) = withContext(Dispatchers.IO) {
        db.deletePage(dateIso, pageIndex)
    }

    suspend fun getDailyNote(dateIso: String): DailyNote = withContext(Dispatchers.IO) {
        db.getDailyNote(dateIso)
    }

    suspend fun saveDailyNote(dateIso: String, text: String) = withContext(Dispatchers.IO) {
        db.saveDailyNote(dateIso, text)
    }

    suspend fun appendToDailyNote(dateIso: String, addition: String): DailyNote =
        withContext(Dispatchers.IO) {
            val current = db.getDailyNote(dateIso)
            val combined = if (current.textContent.isBlank()) {
                addition.trim()
            } else {
                current.textContent.trimEnd() + "\n\n" + addition.trim()
            }
            db.saveDailyNote(dateIso, combined)
            DailyNote(dateIso = dateIso, textContent = combined, updatedAt = System.currentTimeMillis())
        }

    suspend fun getAppointmentsForDate(dateIso: String): List<Appointment> =
        withContext(Dispatchers.IO) {
            db.getAppointmentsForDate(dateIso)
        }

    suspend fun getAllAppointments(): List<Appointment> = withContext(Dispatchers.IO) {
        db.getAllAppointments()
    }

    fun getAllAppointmentsSync(): List<Appointment> = db.getAllAppointments()

    suspend fun upsertAppointment(appt: Appointment): Appointment = withContext(Dispatchers.IO) {
        db.upsertAppointment(appt)
    }

    suspend fun deleteAppointment(id: Long) = withContext(Dispatchers.IO) {
        db.deleteAppointment(id)
    }

    suspend fun getAllMeetings(): List<MeetingRecord> = withContext(Dispatchers.IO) {
        db.getAllMeetings()
    }

    suspend fun upsertMeeting(meeting: MeetingRecord): MeetingRecord = withContext(Dispatchers.IO) {
        db.upsertMeeting(meeting)
    }

    suspend fun deleteMeeting(id: Long) = withContext(Dispatchers.IO) {
        db.deleteMeeting(id)
    }

    suspend fun getActivityRange(startIso: String, endIso: String): Map<String, DayActivitySummary> =
        withContext(Dispatchers.IO) {
            db.getActivityRange(startIso, endIso)
        }

    fun getAllNonEmptyPagesByDateSync(defaultTemplate: PaperTemplate): Map<String, List<HandwritingPage>> =
        db.getAllNonEmptyPagesByDate(defaultTemplate)

    fun getAllNonEmptyDailyNotesSync(): Map<String, DailyNote> =
        db.getAllNonEmptyDailyNotes()

    fun savePageWithExactTimestampSync(
        dateIso: String,
        pageIndex: Int,
        template: PaperTemplate,
        strokes: List<InkStroke>,
        updatedAtMs: Long
    ) = db.savePageWithExactTimestamp(dateIso, pageIndex, template, strokes, updatedAtMs)

    fun saveDailyNoteWithExactTimestampSync(dateIso: String, text: String, updatedAtMs: Long) =
        db.saveDailyNoteWithExactTimestamp(dateIso, text, updatedAtMs)

    suspend fun getLinksForDate(dateIso: String): List<com.qalam.booxplanner.model.NoteLink> =
        withContext(Dispatchers.IO) { db.getLinksForDate(dateIso) }

    suspend fun addNoteLink(sourceDateIso: String, targetDateIso: String, note: String = "") =
        withContext(Dispatchers.IO) { db.addNoteLink(sourceDateIso, targetDateIso, note) }

    suspend fun deleteNoteLink(id: Long) =
        withContext(Dispatchers.IO) { db.deleteNoteLink(id) }

    suspend fun getAllPeople(): List<com.qalam.booxplanner.model.PersonProfile> =
        withContext(Dispatchers.IO) { db.getAllPeople() }

    suspend fun upsertPerson(person: com.qalam.booxplanner.model.PersonProfile) =
        withContext(Dispatchers.IO) { db.upsertPerson(person) }

    suspend fun deletePerson(name: String) =
        withContext(Dispatchers.IO) { db.deletePerson(name) }

    suspend fun getTaskBoxesForDate(dateIso: String): List<com.qalam.booxplanner.model.TaskCheckbox> =
        withContext(Dispatchers.IO) { db.getTaskBoxesForDate(dateIso) }

    suspend fun getAllOpenTaskBoxesBefore(dateIso: String): List<com.qalam.booxplanner.model.TaskCheckbox> =
        withContext(Dispatchers.IO) { db.getAllOpenTaskBoxesBefore(dateIso) }

    suspend fun upsertTaskBox(box: com.qalam.booxplanner.model.TaskCheckbox) =
        withContext(Dispatchers.IO) { db.upsertTaskBox(box) }

    suspend fun deleteTaskBox(id: String) =
        withContext(Dispatchers.IO) { db.deleteTaskBox(id) }
}
