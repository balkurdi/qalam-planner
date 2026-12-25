package com.qalam.booxplanner.ai

import com.qalam.booxplanner.model.ExtractedItem
import com.qalam.booxplanner.model.MeetingAiResult
import com.qalam.booxplanner.model.OcrResult
import com.qalam.booxplanner.model.SpeakerSegment
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Pure Kotlin + org.json parser for Gemini API responses (OCR, Multi-Speaker Meetings,
 * and Appointment/Task Extraction). Resilient to markdown code fences and partial fields.
 */
object GeminiJsonParser {

    /**
     * Extracts the text payload from a raw Gemini generateContent HTTP response JSON.
     */
    fun extractCandidateText(responseBody: String): String {
        val root = JSONObject(responseBody)
        val candidates = root.optJSONArray("candidates")
            ?: throw IllegalStateException("No candidates in Gemini response")
        if (candidates.length() == 0) {
            throw IllegalStateException("Empty candidates in Gemini response")
        }
        val first = candidates.getJSONObject(0)
        val content = first.optJSONObject("content")
            ?: throw IllegalStateException("Missing content in Gemini candidate")
        val parts = content.optJSONArray("parts")
            ?: throw IllegalStateException("Missing parts in Gemini candidate")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val t = part.optString("text", "")
            if (t.isNotEmpty()) sb.append(t)
        }
        return sb.toString().trim()
    }

    /**
     * Strips ```json ... ``` markdown fences and isolates the outer JSON object or array.
     */
    fun stripJsonPayload(raw: String): String {
        var s = raw.trim()
        if (s.startsWith("```")) {
            val firstNewline = s.indexOf('\n')
            if (firstNewline >= 0) {
                s = s.substring(firstNewline + 1)
            }
            val closingFence = s.lastIndexOf("```")
            if (closingFence >= 0) {
                s = s.substring(0, closingFence)
            }
            s = s.trim()
        }
        val firstBrace = s.indexOf('{')
        val lastBrace = s.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return s.substring(firstBrace, lastBrace + 1)
        }
        val firstBracket = s.indexOf('[')
        val lastBracket = s.lastIndexOf(']')
        if (firstBracket >= 0 && lastBracket > firstBracket) {
            return s.substring(firstBracket, lastBracket + 1)
        }
        return s
    }

    fun parseOcrResult(rawText: String, fallbackDateIso: String): OcrResult {
        val cleaned = stripJsonPayload(rawText)
        return try {
            val obj = JSONObject(cleaned)
            val text = obj.optString("text", "").ifBlank { obj.optString("transcribed_text", "") }.trim()
            val itemsArr = obj.optJSONArray("extracted_items")
                ?: obj.optJSONArray("appointments")
                ?: obj.optJSONArray("items")
            val items = parseExtractedItemsArray(itemsArr, fallbackDateIso)
            OcrResult(text = text, extractedItems = items)
        } catch (_: Exception) {
            // If Gemini returned plain text instead of JSON, still preserve the OCR text!
            OcrResult(text = rawText.trim(), extractedItems = emptyList())
        }
    }

    fun parseExtractedItems(rawText: String, fallbackDateIso: String): List<ExtractedItem> {
        val cleaned = stripJsonPayload(rawText)
        return try {
            if (cleaned.startsWith("[")) {
                parseExtractedItemsArray(JSONArray(cleaned), fallbackDateIso)
            } else {
                val obj = JSONObject(cleaned)
                val arr = obj.optJSONArray("extracted_items")
                    ?: obj.optJSONArray("items")
                    ?: obj.optJSONArray("appointments")
                parseExtractedItemsArray(arr, fallbackDateIso)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseMeetingResult(rawText: String, fallbackDateIso: String): MeetingAiResult {
        val cleaned = stripJsonPayload(rawText)
        val obj = JSONObject(cleaned)

        val title = obj.optString("title_suggestion", "")
            .ifBlank { obj.optString("title", "") }
            .trim()

        val segArr = obj.optJSONArray("segments") ?: obj.optJSONArray("transcript")
        val segments = mutableListOf<SpeakerSegment>()
        if (segArr != null) {
            for (i in 0 until segArr.length()) {
                val sObj = segArr.optJSONObject(i) ?: continue
                val speaker = sObj.optString("speaker_id", "")
                    .ifBlank { sObj.optString("speaker", "Speaker 1") }
                    .trim()
                val ts = sObj.optString("timestamp", "00:00").trim()
                val text = sObj.optString("text", "").trim()
                if (text.isNotEmpty()) {
                    segments.add(SpeakerSegment(speakerId = speaker, timestamp = ts, text = text))
                }
            }
        }

        val summary = obj.optString("summary", "").trim()
        val keyPoints = parseStringArray(obj.optJSONArray("key_points"))
        val decisions = parseStringArray(obj.optJSONArray("decisions"))
        val actionItems = parseStringArray(obj.optJSONArray("action_items"))
        val extracted = parseExtractedItemsArray(
            obj.optJSONArray("extracted_items") ?: obj.optJSONArray("appointments"),
            fallbackDateIso
        )

        return MeetingAiResult(
            titleSuggestion = title,
            segments = segments,
            summary = summary,
            keyPoints = keyPoints,
            decisions = decisions,
            actionItems = actionItems,
            extractedItems = extracted
        )
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "").trim()
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }

    private fun parseExtractedItemsArray(arr: JSONArray?, fallbackDateIso: String): List<ExtractedItem> {
        if (arr == null) return emptyList()
        val out = mutableListOf<ExtractedItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optString("title", "").trim()
            if (title.isEmpty()) continue
            val rawDate = o.optString("date_iso", "").ifBlank { o.optString("date", "") }.trim()
            val normalizedDate = normalizeIsoDate(rawDate, fallbackDateIso)
            val startTime = normalizeTime(o.optString("start_time", "").ifBlank { o.optString("time", "") })
            val endTime = normalizeTime(o.optString("end_time", ""))
            val location = o.optString("location", "").trim().ifBlank { null }
            val notes = o.optString("notes", "").trim().ifBlank { null }
            val isTask = o.optBoolean("is_task", false) ||
                o.optString("type", "").equals("task", ignoreCase = true)

            out.add(
                ExtractedItem(
                    title = title,
                    dateIso = normalizedDate,
                    startTime = startTime,
                    endTime = endTime,
                    location = location,
                    notes = notes,
                    isTask = isTask,
                    selected = true
                )
            )
        }
        return out
    }

    internal fun normalizeIsoDate(raw: String, fallback: String): String {
        if (raw.isBlank()) return fallback
        val candidate = raw.take(10)
        return try {
            LocalDate.parse(candidate).toString()
        } catch (_: Exception) {
            fallback
        }
    }

    internal fun normalizeTime(raw: String): String? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned.equals("null", ignoreCase = true)) return null
        val match = Regex("""(\d{1,2}):(\d{2})""").find(cleaned) ?: return null
        val h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return null
        val m = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return null
        return "%02d:%02d".format(h, m)
    }
}
