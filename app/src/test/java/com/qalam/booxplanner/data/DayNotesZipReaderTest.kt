package com.qalam.booxplanner.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DayNotesZipReaderTest {

    @Test
    fun parsesDayNotesV65DayJsonFormatAccurately() {
        val sampleJson = """
            {
              "v": 1,
              "tpl": 0,
              "line": 60.9,
              "h": 2745.5,
              "text": "اجتماع مهم",
              "strokes": [
                {"c": -16777216, "w": 4, "p": "8562,1449,8565,1439"},
                {"c": 1627389696, "w": 18, "p": "1000,2000,3000,2000"}
              ],
              "boxes": [
                {"x": 908.7, "y": 152.2, "k": false, "p": 3, "d": "2026-12-26"},
                {"x": 911.8, "y": 213.2, "k": true}
              ],
              "lbl": [
                {"x": 639.2, "y": 222.1, "t": "احمد طه"}
              ],
              "tags": ["عمل"],
              "u": 1797974857972
            }
        """.trimIndent()

        val page = DayNotesZipReader.parseDayJson("2026-12-23", sampleJson)
        assertEquals("2026-12-23", page.dateIso)
        assertEquals("اجتماع مهم", page.text)
        assertEquals(2, page.strokes.size)
        // Coordinates scaled down by /10f
        assertEquals(856.2f, page.strokes[0].pts[0], 0.01f)
        assertEquals(144.9f, page.strokes[0].pts[1], 0.01f)
        assertFalse(page.strokes[0].isHighlight)
        // Second stroke has alpha < 0xFF -> highlighter
        assertTrue(page.strokes[1].isHighlight)
        assertEquals(2, page.boxes.size)
        assertEquals(3, page.boxes[0].priority)
        assertTrue(page.boxes[1].checked)
        assertEquals(1, page.labels.size)
        assertEquals("احمد طه", page.labels[0].text)
        assertEquals(listOf("عمل"), page.tags)
    }

    @Test
    fun readZipStreamRespectsGoneJsonTimestamps() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { z ->
            z.putNextEntry(ZipEntry("days/2026-12-23.json"))
            z.write("""{"v":1,"tpl":0,"line":60,"h":1500,"text":"Active","strokes":[],"u":2000}""".toByteArray())
            z.closeEntry()

            z.putNextEntry(ZipEntry("days/2026-12-24.json"))
            z.write("""{"v":1,"tpl":0,"line":60,"h":1500,"text":"Deleted","strokes":[],"u":1000}""".toByteArray())
            z.closeEntry()

            z.putNextEntry(ZipEntry("gone.json"))
            z.write("""{"2026-12-24":5000,"2026-12-23":1000}""".toByteArray())
            z.closeEntry()
        }

        val archive = DayNotesZipReader.readZipStream(ByteArrayInputStream(baos.toByteArray()))
        assertNotNull(archive.days["2026-12-23"]) // u=2000 > gone=1000 -> kept
        assertNull(archive.days["2026-12-24"])    // gone=5000 > u=1000 -> skipped
    }

    @Test
    fun externalFolderDateExtractorParsesCommonFilenameAndSubfolderPatterns() {
        assertEquals(LocalDate.of(2026, 12, 25), ExternalNotesManager.extractDateFromPath("2026-12-25.pdf"))
        assertEquals(LocalDate.of(2026, 12, 25), ExternalNotesManager.extractDateFromPath("DayNotes_20261225_p1.png"))
        assertEquals(LocalDate.of(2026, 12, 25), ExternalNotesManager.extractDateFromPath("2026/12/25/page1.jpg"))
        assertEquals(LocalDate.of(2026, 12, 25), ExternalNotesManager.extractDateFromPath("25-12-2026_notes.png"))
        assertNull(ExternalNotesManager.extractDateFromPath("Notebook-5.pdf"))
    }
}
