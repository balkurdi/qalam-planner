package com.qalam.booxplanner.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiJsonParserTest {

    @Test
    fun extractsCandidateTextFromGeminiEnvelope() {
        val rawEnvelope = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "{\"text\": \"مرحبا Hello\"}" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val extracted = GeminiJsonParser.extractCandidateText(rawEnvelope)
        assertEquals("{\"text\": \"مرحبا Hello\"}", extracted)
    }

    @Test
    fun parsesMarkdownFencedBilingualOcrResult() {
        val rawModelOutput = """
            ```json
            {
              "text": "اجتماع الفريق غداً الساعة 10:00\nReview Q3 budget with Tariq",
              "extracted_items": [
                {
                  "title": "اجتماع الفريق",
                  "date_iso": "2026-12-26",
                  "start_time": "10:00",
                  "end_time": "11:00",
                  "location": "عمان - المكتب الرئيسي",
                  "is_task": false
                },
                {
                  "title": "Review Q3 budget with Tariq",
                  "date_iso": "invalid-date",
                  "start_time": "",
                  "is_task": true
                }
              ]
            }
            ```
        """.trimIndent()

        val result = GeminiJsonParser.parseOcrResult(rawModelOutput, fallbackDateIso = "2026-12-25")
        assertTrue(result.text.contains("اجتماع الفريق"))
        assertTrue(result.text.contains("Review Q3 budget"))
        assertEquals(2, result.extractedItems.size)

        val first = result.extractedItems[0]
        assertEquals("اجتماع الفريق", first.title)
        assertEquals("2026-12-26", first.dateIso)
        assertEquals("10:00", first.startTime)
        assertEquals("11:00", first.endTime)
        assertEquals("عمان - المكتب الرئيسي", first.location)
        assertFalse(first.isTask)

        val second = result.extractedItems[1]
        assertEquals("2026-12-25", second.dateIso) // Fell back cleanly on invalid date
        assertNull(second.startTime)
        assertTrue(second.isTask)
    }

    @Test
    fun fallsBackGracefullyWhenOcrReturnsPlainText() {
        val plain = "ملاحظة سريعة بدون JSON"
        val res = GeminiJsonParser.parseOcrResult(plain, "2026-12-25")
        assertEquals(plain, res.text)
        assertTrue(res.extractedItems.isEmpty())
    }

    @Test
    fun parsesMultiSpeakerMeetingJsonCompletely() {
        val meetingJson = """
            {
              "title_suggestion": "اجتماع خطة الإطلاق - Launch Sync",
              "segments": [
                { "speaker_id": "Speaker 1", "timestamp": "00:00", "text": "يعطيكم العافية جميعاً، خلينا نبدأ بخطة الإطلاق." },
                { "speaker_id": "Speaker 2", "timestamp": "00:18", "text": "We should finalize the BOOX build by Sunday 9:30." }
              ],
              "summary": "Team aligned on the Amman launch schedule and QA milestones.",
              "key_points": ["Confirmed bilingual support", "Reviewed E-Ink latency"],
              "decisions": ["Launch target set for Sunday"],
              "action_items": ["Send APK to testers"],
              "extracted_items": [
                {
                  "title": "Finalize BOOX build",
                  "date_iso": "2026-12-27",
                  "start_time": "9:30",
                  "is_task": true
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiJsonParser.parseMeetingResult(meetingJson, "2026-12-25")
        assertEquals("اجتماع خطة الإطلاق - Launch Sync", parsed.titleSuggestion)
        assertEquals(2, parsed.segments.size)
        assertEquals("Speaker 1", parsed.segments[0].speakerId)
        assertEquals("00:18", parsed.segments[1].timestamp)
        assertEquals(2, parsed.keyPoints.size)
        assertEquals(1, parsed.decisions.size)
        assertEquals(1, parsed.actionItems.size)
        assertEquals(1, parsed.extractedItems.size)
        assertEquals("09:30", parsed.extractedItems[0].startTime)
    }
}
