package com.qalam.booxplanner.data

import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.DailyNote
import com.qalam.booxplanner.model.GlobalSearchResult
import com.qalam.booxplanner.model.MeetingRecord
import com.qalam.booxplanner.model.SearchResultKind
import kotlin.math.max
import kotlin.math.min

/**
 * Fast, offline, Arabic-aware Global Search engine (`البحث الشامل`).
 * Normalizes hamzas (`أإآٱ` -> `ا`), taa marbuta (`ة` -> `ه`), alif maqsura (`ى` -> `ي`),
 * removes tashkeel/diacritics and tatweel (`ـ`), and searches across daily notes, appointments,
 * meetings (title, summary, transcript, action items, decisions), and DayNotes text.
 */
object GlobalSearchEngine {

    private val DIACRITICS_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u0640]")

    fun normalizeArabic(input: String): String {
        if (input.isBlank()) return ""
        return input
            .lowercase()
            .replace(DIACRITICS_REGEX, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .trim()
    }

    fun search(
        query: String,
        dailyNotes: Collection<DailyNote>,
        appointments: Collection<Appointment>,
        meetings: Collection<MeetingRecord>,
        dayNotesTextByDate: Map<String, String> = emptyMap(),
        filterKind: SearchResultKind? = null
    ): List<GlobalSearchResult> {
        val normQ = normalizeArabic(query)
        if (normQ.isEmpty()) return emptyList()
        val results = mutableListOf<GlobalSearchResult>()

        if (filterKind == null || filterKind == SearchResultKind.NOTE) {
            for (note in dailyNotes) {
                if (note.textContent.isBlank()) continue
                val norm = normalizeArabic(note.textContent)
                val idx = norm.indexOf(normQ)
                if (idx >= 0) {
                    results.add(
                        GlobalSearchResult(
                            kind = SearchResultKind.NOTE,
                            title = note.dateIso,
                            snippet = extractSnippet(note.textContent, query),
                            dateIso = note.dateIso
                        )
                    )
                }
            }
        }

        if (filterKind == null || filterKind == SearchResultKind.APPOINTMENT) {
            for (appt in appointments) {
                val combined = listOfNotNull(appt.title, appt.location, appt.notes).joinToString(" • ")
                if (normalizeArabic(combined).contains(normQ)) {
                    results.add(
                        GlobalSearchResult(
                            kind = SearchResultKind.APPOINTMENT,
                            title = appt.title,
                            snippet = buildString {
                                if (!appt.startTime.isNullOrBlank()) append("${appt.startTime} • ")
                                if (!appt.location.isNullOrBlank()) append("${appt.location} • ")
                                append(appt.notes.orEmpty().ifBlank { appt.dateIso })
                            }.trim(),
                            dateIso = appt.dateIso
                        )
                    )
                }
            }
        }

        if (filterKind == null || filterKind == SearchResultKind.MEETING) {
            for (m in meetings) {
                val transcriptText = m.transcriptSegments.joinToString(" ") { it.text }
                val combined = buildString {
                    append(m.title).append(' ')
                    append(m.summary).append(' ')
                    append(m.keyPoints.joinToString(" ")).append(' ')
                    append(m.decisions.joinToString(" ")).append(' ')
                    append(m.actionItems.joinToString(" ")).append(' ')
                    append(transcriptText)
                }
                if (normalizeArabic(combined).contains(normQ)) {
                    results.add(
                        GlobalSearchResult(
                            kind = SearchResultKind.MEETING,
                            title = m.title,
                            snippet = extractSnippet(combined, query),
                            dateIso = m.dateIso,
                            meetingId = m.id
                        )
                    )
                }
            }
        }

        if (filterKind == null || filterKind == SearchResultKind.DAYNOTES) {
            for ((dateIso, text) in dayNotesTextByDate) {
                if (text.isBlank()) continue
                if (normalizeArabic(text).contains(normQ)) {
                    results.add(
                        GlobalSearchResult(
                            kind = SearchResultKind.DAYNOTES,
                            title = "DayNotes • $dateIso",
                            snippet = extractSnippet(text, query),
                            dateIso = dateIso
                        )
                    )
                }
            }
        }

        return results.sortedByDescending { it.dateIso }
    }

    private fun extractSnippet(raw: String, query: String): String {
        val clean = raw.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        if (clean.length <= 120) return clean
        val rawIdx = clean.indexOf(query, ignoreCase = true)
        val center = if (rawIdx >= 0) rawIdx else 0
        val start = max(0, center - 40)
        val end = min(clean.length, start + 120)
        return (if (start > 0) "…" else "") + clean.substring(start, end) + (if (end < clean.length) "…" else "")
    }
}
