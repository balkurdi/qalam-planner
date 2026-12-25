package com.qalam.booxplanner.data

import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.PenTool
import com.qalam.booxplanner.model.StrokePoint
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class DayNotesBidirectionalSyncTest {

    private fun buildZip(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun readZipEntries(zipBytes: ByteArray): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                map[e.name] = zis.readBytes()
                e = zis.nextEntry
            }
        }
        return map
    }

    @Test
    fun roundTripStrokesPreservesPenHighlighterAndCoordinates() {
        val canvasW = 1200f
        val density = 2f
        val original = listOf(
            InkStroke(
                tool = PenTool.PEN,
                colorInt = 0xFF1A365D.toInt(),
                widthDp = 3.0f,
                points = listOf(
                    StrokePoint(120f, 240f, 0.5f),
                    StrokePoint(600f, 360f, 0.7f)
                )
            ),
            InkStroke(
                tool = PenTool.HIGHLIGHTER,
                colorInt = 0xFFFFEB3B.toInt(),
                widthDp = 12.0f,
                points = listOf(
                    StrokePoint(150f, 500f, 0.5f),
                    StrokePoint(900f, 500f, 0.5f)
                )
            )
        )

        val json = DayNotesBidirectionalSync.buildDayNotesDayJson(
            strokes = original,
            typedText = "ملاحظة اختبارية\nTest Note",
            updatedAtMs = 1770000000000L,
            canvasWidthPx = canvasW,
            density = density
        )
        val parsed = DayNotesZipReader.parseDayJson("2026-12-25", json)
        assertEquals(2, parsed.strokes.size)
        assertEquals("ملاحظة اختبارية\nTest Note", parsed.text)
        assertEquals(1770000000000L, parsed.updatedAtMs)
        assertEquals(false, parsed.strokes[0].isHighlight)
        assertEquals(true, parsed.strokes[1].isHighlight)

        val back = DayNotesBidirectionalSync.dayNotesStrokesToQalam(parsed.strokes, canvasW, density)
        assertEquals(2, back.size)
        assertEquals(PenTool.PEN, back[0].tool)
        assertEquals(PenTool.HIGHLIGHTER, back[1].tool)
        assertEquals(120f, back[0].points[0].x, 1.5f)
        assertEquals(240f, back[0].points[0].y, 1.5f)
        assertEquals(900f, back[1].points[1].x, 1.5f)
        assertEquals(500f, back[1].points[1].y, 1.5f)
    }

    @Test
    fun bidirectionalMergePullsNewerRemotePushesNewerLocalAndPreservesMetadata() {
        val remoteOlderWithMeta = JSONObject().apply {
            put("v", 1)
            put("tpl", 2)
            put("line", 64.0)
            put("h", 1900.0)
            put("text", "old remote text")
            put("strokes", JSONArray())
            put("boxes", JSONArray().put(JSONObject().put("t", "keep-box")))
            put("lbl", JSONArray().put(JSONObject().put("text", "keep-label")))
            put("tags", JSONArray().put("work"))
            put("u", 1000L)
        }.toString()

        val remoteNewerDay = JSONObject().apply {
            put("v", 1)
            put("tpl", 0)
            put("line", 58.0)
            put("h", 1800.0)
            put("text", "written in DayNotes")
            put(
                "strokes",
                JSONArray().put(
                    JSONObject().apply {
                        put("c", 0xFF000000.toInt())
                        put("w", 4.0)
                        put("p", "1000,2000,3000,4000")
                    }
                )
            )
            put("u", 5000L)
        }.toString()

        val peopleBytes = """[{"name":"Ahmad"}]""".toByteArray(Charsets.UTF_8)
        val imageBytes = byteArrayOf(1, 2, 3, 4, 5)

        val inZip = buildZip(
            mapOf(
                "days/2026-12-24.json" to remoteOlderWithMeta.toByteArray(Charsets.UTF_8),
                "days/2026-12-25.json" to remoteNewerDay.toByteArray(Charsets.UTF_8),
                "people.json" to peopleBytes,
                "images/pic1.png" to imageBytes
            )
        )

        val localDays = mapOf(
            // Newer local edit on 2026-12-24 -> MUST PUSH & preserve boxes/lbl/tags/tpl
            "2026-12-24" to DayNotesBidirectionalSync.LocalDayPayload(
                dateIso = "2026-12-24",
                strokes = listOf(
                    InkStroke(
                        tool = PenTool.PEN,
                        colorInt = 0xFF000000.toInt(),
                        widthDp = 2.5f,
                        points = listOf(StrokePoint(100f, 100f), StrokePoint(200f, 150f))
                    )
                ),
                typedText = "updated in Qalam",
                updatedAtMs = 3000L
            ),
            // Older local edit on 2026-12-25 -> MUST PULL from DayNotes
            "2026-12-25" to DayNotesBidirectionalSync.LocalDayPayload(
                dateIso = "2026-12-25",
                strokes = emptyList(),
                typedText = "older local",
                updatedAtMs = 2000L
            ),
            // Brand new local day on 2026-12-26 -> MUST PUSH
            "2026-12-26" to DayNotesBidirectionalSync.LocalDayPayload(
                dateIso = "2026-12-26",
                strokes = emptyList(),
                typedText = "new day in Qalam",
                updatedAtMs = 6000L
            )
        )

        val out = DayNotesBidirectionalSync.mergeArchiveBytes(
            inZipBytes = inZip,
            localDays = localDays,
            canvasWidthPx = 1000f,
            density = 2f
        )

        // Verify pulled & pushed sets
        assertEquals(setOf("2026-12-25"), out.pulledDays.keys)
        assertEquals(setOf("2026-12-24", "2026-12-26"), out.pushedDates)
        assertNotNull(out.outZipBytes)

        val entries = readZipEntries(out.outZipBytes!!)
        assertTrue(entries.containsKey("people.json"))
        assertTrue(entries.containsKey("images/pic1.png"))
        assertEquals(peopleBytes.toList(), entries["people.json"]!!.toList())
        assertEquals(imageBytes.toList(), entries["images/pic1.png"]!!.toList())

        // Verify DayNotes-specific metadata survived on 2026-12-24
        val dec24Json = JSONObject(String(entries["days/2026-12-24.json"]!!, Charsets.UTF_8))
        assertEquals("updated in Qalam", dec24Json.getString("text"))
        assertEquals(2, dec24Json.getInt("tpl"))
        assertEquals(1, dec24Json.getJSONArray("boxes").length())
        assertEquals(1, dec24Json.getJSONArray("lbl").length())
        assertEquals(1, dec24Json.getJSONArray("tags").length())
        assertEquals(3000L, dec24Json.getLong("u"))
    }

    @Test
    fun identicalArchiveReturnsNullOutZipBytesAndBlankLocalNeverOverwritesRemote() {
        val remoteDay = JSONObject().apply {
            put("v", 1)
            put("text", "important DayNotes note")
            put("strokes", JSONArray())
            put("u", 4000L)
        }.toString()

        val inZip = buildZip(
            mapOf("days/2026-12-25.json" to remoteDay.toByteArray(Charsets.UTF_8))
        )

        // Case 1: Blank local page with newer timestamp must NEVER overwrite remote
        val blankOut = DayNotesBidirectionalSync.mergeArchiveBytes(
            inZipBytes = inZip,
            localDays = mapOf(
                "2026-12-25" to DayNotesBidirectionalSync.LocalDayPayload(
                    dateIso = "2026-12-25",
                    strokes = emptyList(),
                    typedText = "   ",
                    updatedAtMs = 999999L
                )
            ),
            canvasWidthPx = 1000f,
            density = 2f
        )
        assertEquals(setOf("2026-12-25"), blankOut.pulledDays.keys)
        assertTrue(blankOut.pushedDates.isEmpty())
        assertNull(blankOut.outZipBytes)

        // Case 2: Equal timestamp -> no pull, no push, null outZipBytes (CRC no-op)
        val syncedOut = DayNotesBidirectionalSync.mergeArchiveBytes(
            inZipBytes = inZip,
            localDays = mapOf(
                "2026-12-25" to DayNotesBidirectionalSync.LocalDayPayload(
                    dateIso = "2026-12-25",
                    strokes = emptyList(),
                    typedText = "important DayNotes note",
                    updatedAtMs = 4000L
                )
            ),
            canvasWidthPx = 1000f,
            density = 2f
        )
        assertTrue(syncedOut.pulledDays.isEmpty())
        assertTrue(syncedOut.pushedDates.isEmpty())
        assertNull(syncedOut.outZipBytes)
    }
}
