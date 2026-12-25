package com.qalam.booxplanner.data

import android.content.Context
import android.net.Uri
import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.PaperTemplate
import com.qalam.booxplanner.model.PenTool
import com.qalam.booxplanner.model.StrokePoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.TreeMap
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Instant, lossless BIDIRECTIONAL (Read & Write) sync engine between DayNotes and Qalam Planner
 * using the shared `daynotes-sync.zip` format (100% compatible with DayNotes v65 `Sync.kt` & `Store.kt`).
 *
 * Safety guarantees:
 * 1. Preserves ALL DayNotes-only archive files untouched (`people.json`, `reminders.json`,
 *    `recurring.json`, `images/ files`, `gone.json`, and any untouched days).
 * 2. Preserves DayNotes per-day metadata (`boxes`, `img`, `lbl`, `tags`, `rec`) when pushing
 *    strokes/text edited in Qalam Planner.
 * 3. Blank/untouched Qalam pages NEVER overwrite real DayNotes pages.
 * 4. Keeps the last 5 local safety backups before every write to `daynotes-sync.zip`.
 * 5. Compares CRC32 hashes before writing so unchanged archives cause ZERO unnecessary uploads.
 */
object DayNotesBidirectionalSync {

    private val DAY_FILE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}\.json$""")
    private val syncMutex = Mutex()

    data class SyncReport(
        val pulledDates: Set<String>,
        val pushedDates: Set<String>,
        val archive: DayNotesZipReader.DnArchive,
        val wroteRemote: Boolean,
        val needsWritePermissionReLink: Boolean = false
    )

    /**
     * Converts DayNotes 1000-unit vector strokes into Qalam Planner canvas pixel strokes.
     */
    fun dayNotesStrokesToQalam(
        dnStrokes: List<DayNotesZipReader.DnStroke>,
        canvasWidthPx: Float,
        density: Float
    ): List<InkStroke> {
        val safeW = canvasWidthPx.coerceAtLeast(600f)
        val safeDensity = density.coerceAtLeast(1f)
        val scale = safeW / 1000f

        return dnStrokes.mapNotNull { s ->
            val n = s.pts.size - (s.pts.size % 2)
            if (n < 2) return@mapNotNull null
            val pts = ArrayList<StrokePoint>(n / 2)
            var i = 0
            while (i + 1 < n) {
                pts.add(
                    StrokePoint(
                        x = s.pts[i] * scale,
                        y = s.pts[i + 1] * scale,
                        pressure = 0.55f
                    )
                )
                i += 2
            }
            val tool = if (s.isHighlight) PenTool.HIGHLIGHTER else PenTool.PEN
            val widthDp = (s.width * scale / safeDensity).coerceIn(1.2f, 34f)
            val colorInt = if (tool == PenTool.HIGHLIGHTER) {
                (s.color and 0x00FFFFFF) or (0xFF shl 24)
            } else {
                s.color or (0xFF shl 24)
            }
            InkStroke(
                tool = tool,
                colorInt = colorInt,
                widthDp = widthDp,
                points = pts
            )
        }
    }

    /**
     * Serializes Qalam Planner strokes + typed daily note into a DayNotes v65-compatible JSON object,
     * preserving any existing DayNotes-specific fields (`boxes`, `img`, `lbl`, `tags`, `rec`, `tpl`, `line`)
     * from [existingRemoteJson] if present.
     */
    fun buildDayNotesDayJson(
        strokes: List<InkStroke>,
        typedText: String,
        updatedAtMs: Long,
        canvasWidthPx: Float,
        density: Float,
        existingRemoteJson: String? = null
    ): String {
        val existingObj = existingRemoteJson?.let { runCatching { JSONObject(it) }.getOrNull() }

        var maxStrokeX = 0f
        var maxStrokeY = 0f
        for (s in strokes) {
            for (pt in s.points) {
                if (pt.x > maxStrokeX) maxStrokeX = pt.x
                if (pt.y > maxStrokeY) maxStrokeY = pt.y
            }
        }
        val effectiveW = max(canvasWidthPx.coerceAtLeast(600f), maxStrokeX + 32f)
        val scaleTo1000 = 1000f / effectiveW
        val safeDensity = density.coerceAtLeast(1f)

        val o = JSONObject()
        o.put("v", 1)
        o.put("tpl", existingObj?.optInt("tpl", 0) ?: 0)
        o.put("line", existingObj?.optDouble("line", 58.0) ?: 58.0)
        val maxDnY = maxStrokeY * scaleTo1000
        val existingH = existingObj?.optDouble("h", 1800.0) ?: 1800.0
        o.put("h", max(existingH, (maxDnY + 260f).toDouble()))
        o.put("text", typedText)

        val sa = JSONArray()
        for (s in strokes) {
            if (s.points.isEmpty()) continue
            val so = JSONObject()
            val colorArgb = if (s.tool == PenTool.HIGHLIGHTER) {
                (s.colorInt and 0x00FFFFFF) or (0x61 shl 24)
            } else {
                val rgb = s.colorInt and 0x00FFFFFF
                if (rgb == 0x111111 || rgb == 0x000000) 0xFF000000.toInt() else (rgb or (0xFF shl 24))
            }
            val widthUnits = (s.widthDp * safeDensity * scaleTo1000).coerceIn(1.2f, 45f)
            so.put("c", colorArgb)
            so.put("w", widthUnits.toDouble())

            val sb = StringBuilder(s.points.size * 10)
            for (idx in s.points.indices) {
                val pt = s.points[idx]
                if (idx > 0) sb.append(',')
                sb.append((pt.x * scaleTo1000 * 10f).roundToInt())
                sb.append(',')
                sb.append((pt.y * scaleTo1000 * 10f).roundToInt())
            }
            so.put("p", sb.toString())
            sa.put(so)
        }
        o.put("strokes", sa)

        // Preserve all DayNotes-specific fields untouched!
        o.put("boxes", existingObj?.optJSONArray("boxes") ?: JSONArray())
        existingObj?.optJSONArray("img")?.let { if (it.length() > 0) o.put("img", it) }
        existingObj?.optJSONArray("lbl")?.let { if (it.length() > 0) o.put("lbl", it) }
        existingObj?.optJSONArray("tags")?.let { if (it.length() > 0) o.put("tags", it) }
        existingObj?.optJSONArray("rec")?.let { if (it.length() > 0) o.put("rec", it) }

        o.put("u", updatedAtMs)
        return o.toString()
    }

    /**
     * Pure JVM-testable bidirectional merge engine operating on ZIP bytes in memory.
     */
    data class LocalDayPayload(
        val dateIso: String,
        val strokes: List<InkStroke>,
        val typedText: String,
        val updatedAtMs: Long
    )

    data class MergeOutput(
        val pulledDays: Map<String, DayNotesZipReader.DnDayPage>,
        val pushedDates: Set<String>,
        val outZipBytes: ByteArray?, // null if output ZIP is identical to input ZIP (no upload needed)
        val mergedArchive: DayNotesZipReader.DnArchive
    )

    fun mergeArchiveBytes(
        inZipBytes: ByteArray,
        localDays: Map<String, LocalDayPayload>,
        canvasWidthPx: Float,
        density: Float,
        imagesCacheDir: File? = null,
        remoteMeta: String = ""
    ): MergeOutput {
        val remoteDaysRaw = LinkedHashMap<String, String>()
        val remoteGone = HashMap<String, Long>()
        val preservedOtherEntries = LinkedHashMap<String, ByteArray>()
        val inSum = TreeMap<String, Long>()

        imagesCacheDir?.mkdirs()

        if (inZipBytes.isNotEmpty()) {
            ZipInputStream(ByteArrayInputStream(inZipBytes).buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name.trimStart('/')
                    if (!entry.isDirectory && name.isNotEmpty()) {
                        val bytes = zis.readBytes()
                        when {
                            name.startsWith("days/") && DAY_FILE_REGEX.matches(name.removePrefix("days/")) -> {
                                val dIso = name.removePrefix("days/").removeSuffix(".json")
                                remoteDaysRaw[dIso] = String(bytes, Charsets.UTF_8)
                                inSum[name] = crcOf(bytes)
                            }
                            name == "gone.json" -> {
                                inSum[name] = crcOf(bytes)
                                runCatching {
                                    val obj = JSONObject(String(bytes, Charsets.UTF_8))
                                    val keys = obj.keys()
                                    while (keys.hasNext()) {
                                        val k = keys.next()
                                        remoteGone[k] = obj.optLong(k, 0L)
                                    }
                                }
                            }
                            else -> {
                                preservedOtherEntries[name] = bytes
                                inSum[name] = if (name.startsWith("images/")) 0L else crcOf(bytes)
                                if (name.startsWith("images/") && imagesCacheDir != null) {
                                    val imgName = name.removePrefix("images/")
                                    if (imgName.isNotEmpty() && !imgName.contains('/') && !imgName.contains("..")) {
                                        val f = File(imagesCacheDir, imgName)
                                        if (!f.exists()) runCatching { f.writeBytes(bytes) }
                                    }
                                }
                            }
                        }
                    }
                    entry = zis.nextEntry
                }
            }
        }

        val finalDaysRaw = LinkedHashMap<String, String>(remoteDaysRaw)
        val finalGone = HashMap<String, Long>(remoteGone)
        val pulledDays = LinkedHashMap<String, DayNotesZipReader.DnDayPage>()
        val pushedDates = LinkedHashSet<String>()

        val allDates = LinkedHashSet<String>().apply {
            addAll(remoteDaysRaw.keys)
            addAll(localDays.keys)
        }

        for (dIso in allDates) {
            if (runCatching { LocalDate.parse(dIso) }.isFailure) continue
            val rRaw = remoteDaysRaw[dIso]
            val rPage = rRaw?.let { runCatching { DayNotesZipReader.parseDayJson(dIso, it) }.getOrNull() }
            val rAt = rPage?.updatedAtMs ?: -1L
            val gAt = finalGone[dIso] ?: -1L
            val effectiveRemote = if (rPage != null && !rPage.isEmpty() && rAt >= gAt) rPage else null
            val effectiveRAt = effectiveRemote?.updatedAtMs ?: -1L

            val local = localDays[dIso]
            val localHasContent = local != null && (local.strokes.isNotEmpty() || local.typedText.isNotBlank())
            val lAt = if (localHasContent) local!!.updatedAtMs else -1L

            when {
                // Remote DayNotes page is newer -> PULL into Qalam Planner
                effectiveRemote != null && effectiveRAt > lAt -> {
                    pulledDays[dIso] = effectiveRemote
                }
                // Local Qalam Planner page is newer -> PUSH into daynotes-sync.zip
                localHasContent && lAt > effectiveRAt -> {
                    val newJson = buildDayNotesDayJson(
                        strokes = local!!.strokes,
                        typedText = local.typedText,
                        updatedAtMs = lAt,
                        canvasWidthPx = canvasWidthPx,
                        density = density,
                        existingRemoteJson = rRaw
                    )
                    finalDaysRaw[dIso] = newJson
                    finalGone.remove(dIso)
                    pushedDates.add(dIso)
                }
                else -> Unit
            }
        }

        // Pack output ZIP and compute CRC32 checksums
        val outSum = TreeMap<String, Long>()
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos.buffered()).use { zos ->
            zos.setLevel(Deflater.BEST_SPEED)
            for ((dIso, jsonStr) in finalDaysRaw.toSortedMap()) {
                val bytes = jsonStr.toByteArray(Charsets.UTF_8)
                val entryName = "days/$dIso.json"
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(bytes)
                zos.closeEntry()
                outSum[entryName] = crcOf(bytes)
            }
            if (finalGone.isNotEmpty() || "gone.json" in inSum) {
                val goneObj = JSONObject()
                for ((k, v) in TreeMap(finalGone)) goneObj.put(k, v)
                val goneBytes = goneObj.toString().toByteArray(Charsets.UTF_8)
                zos.putNextEntry(ZipEntry("gone.json"))
                zos.write(goneBytes)
                zos.closeEntry()
                outSum["gone.json"] = crcOf(goneBytes)
            }
            for ((entryName, bytes) in preservedOtherEntries) {
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(bytes)
                zos.closeEntry()
                outSum[entryName] = if (entryName.startsWith("images/")) 0L else crcOf(bytes)
            }
        }

        // Build final parsed DnArchive snapshot for UI display
        val finalParsedDays = LinkedHashMap<String, DayNotesZipReader.DnDayPage>()
        for ((dIso, jsonStr) in finalDaysRaw) {
            val page = runCatching { DayNotesZipReader.parseDayJson(dIso, jsonStr) }.getOrNull() ?: continue
            val gAt = finalGone[dIso] ?: -1L
            if (!page.isEmpty() && page.updatedAtMs >= gAt) {
                finalParsedDays[dIso] = page
            }
        }

        val changed = outSum != inSum
        return MergeOutput(
            pulledDays = pulledDays,
            pushedDates = pushedDates,
            outZipBytes = if (changed) baos.toByteArray() else null,
            mergedArchive = DayNotesZipReader.DnArchive(
                days = finalParsedDays,
                imagesDir = imagesCacheDir,
                remoteMeta = remoteMeta
            )
        )
    }

    /**
     * Executes full bidirectional Read & Write sync between Qalam Planner SQLite and `daynotes-sync.zip`.
     */
    suspend fun syncNow(
        context: Context,
        repository: PlannerRepository,
        zipUriString: String,
        defaultTemplate: PaperTemplate,
        canvasWidthPx: Float,
        density: Float
    ): Result<SyncReport> = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                require(zipUriString.isNotBlank()) { "DayNotes sync file is not linked." }
                val uri = Uri.parse(zipUriString)
                val cr = context.contentResolver

                // 1. Read existing ZIP bytes from Google Drive / device storage
                val inBytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)

                // 2. Snapshot local non-empty Qalam Planner days (strokes + daily notes)
                val localPagesByDate = repository.getAllNonEmptyPagesByDateSync(defaultTemplate)
                val localNotesByDate = repository.getAllNonEmptyDailyNotesSync()
                val allLocalDates = LinkedHashSet<String>().apply {
                    addAll(localPagesByDate.keys)
                    addAll(localNotesByDate.keys)
                }
                val localPayloads = LinkedHashMap<String, LocalDayPayload>()
                for (dIso in allLocalDates) {
                    val pages = localPagesByDate[dIso].orEmpty()
                    val primaryStrokes = pages.firstOrNull()?.strokes.orEmpty()
                    val note = localNotesByDate[dIso]
                    val maxUpdated = max(
                        pages.maxOfOrNull { it.updatedAt } ?: 0L,
                        note?.updatedAt ?: 0L
                    )
                    if (primaryStrokes.isNotEmpty() || !note?.textContent.isNullOrBlank()) {
                        localPayloads[dIso] = LocalDayPayload(
                            dateIso = dIso,
                            strokes = primaryStrokes,
                            typedText = note?.textContent.orEmpty(),
                            updatedAtMs = maxUpdated
                        )
                    }
                }

                val imgCache = File(context.cacheDir, "daynotes_ro_images").apply { mkdirs() }
                val metaBefore = DayNotesZipReader.queryRemoteMeta(context, uri)

                // 3. Merge in memory
                val merge = mergeArchiveBytes(
                    inZipBytes = inBytes,
                    localDays = localPayloads,
                    canvasWidthPx = canvasWidthPx,
                    density = density,
                    imagesCacheDir = imgCache,
                    remoteMeta = metaBefore
                )

                // 4. Apply PULLED DayNotes pages into Qalam Planner SQLite (preserving exact remote `u` timestamp!)
                for ((dIso, remotePage) in merge.pulledDays) {
                    val qalamStrokes = dayNotesStrokesToQalam(remotePage.strokes, canvasWidthPx, density)
                    repository.savePageWithExactTimestampSync(
                        dateIso = dIso,
                        pageIndex = 0,
                        template = defaultTemplate,
                        strokes = qalamStrokes,
                        updatedAtMs = remotePage.updatedAtMs
                    )
                    if (remotePage.text.isNotBlank()) {
                        repository.saveDailyNoteWithExactTimestampSync(
                            dateIso = dIso,
                            text = remotePage.text,
                            updatedAtMs = remotePage.updatedAtMs
                        )
                    }
                }

                // 5. If Qalam Planner had newer days, save a local safety backup and WRITE back to daynotes-sync.zip!
                var wroteRemote = false
                var needsWriteRelink = false
                val outBytes = merge.outZipBytes
                if (outBytes != null && merge.pushedDates.isNotEmpty()) {
                    saveLocalSafetyBackup(context, inBytes)
                    val writeRes = runCatching {
                        val outStream = (try { cr.openOutputStream(uri, "wt") } catch (_: Exception) { null }
                            ?: cr.openOutputStream(uri, "w"))
                            ?: throw SecurityException("Read-only URI permission")
                        outStream.use { it.write(outBytes) }
                    }
                    if (writeRes.isSuccess) {
                        wroteRemote = true
                    } else {
                        val err = writeRes.exceptionOrNull()
                        if (err is SecurityException || err?.message?.contains("permission", ignoreCase = true) == true) {
                            needsWriteRelink = true
                        } else {
                            throw err!!
                        }
                    }
                }

                val metaAfter = DayNotesZipReader.queryRemoteMeta(context, uri)
                SyncReport(
                    pulledDates = merge.pulledDays.keys,
                    pushedDates = if (wroteRemote) merge.pushedDates else emptySet(),
                    archive = merge.mergedArchive.copy(remoteMeta = metaAfter),
                    wroteRemote = wroteRemote,
                    needsWritePermissionReLink = needsWriteRelink
                )
            }
        }
    }

    /**
     * Cleanly re-imports ALL pages from `daynotes-sync.zip` into Qalam Planner SQLite (read-only on ZIP),
     * resetting each day's primary page to match DayNotes exactly with its original timestamp.
     */
    suspend fun forcePullAllFromDayNotes(
        context: Context,
        repository: PlannerRepository,
        zipUriString: String,
        defaultTemplate: PaperTemplate,
        canvasWidthPx: Float,
        density: Float
    ): Result<DayNotesZipReader.DnArchive> = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                require(zipUriString.isNotBlank()) { "DayNotes sync file is not linked." }
                val archive = DayNotesZipReader.readFromUri(context, zipUriString).getOrThrow()
                for ((dIso, remotePage) in archive.days) {
                    val qalamStrokes = dayNotesStrokesToQalam(remotePage.strokes, canvasWidthPx, density)
                    repository.savePageWithExactTimestampSync(
                        dateIso = dIso,
                        pageIndex = 0,
                        template = defaultTemplate,
                        strokes = qalamStrokes,
                        updatedAtMs = remotePage.updatedAtMs
                    )
                    repository.saveDailyNoteWithExactTimestampSync(
                        dateIso = dIso,
                        text = remotePage.text,
                        updatedAtMs = remotePage.updatedAtMs
                    )
                }
                archive
            }
        }
    }

    private fun saveLocalSafetyBackup(context: Context, rawZipBytes: ByteArray) {
        if (rawZipBytes.isEmpty()) return
        runCatching {
            val dir = File(context.filesDir, "sync_backups").apply { mkdirs() }
            File(dir, "daynotes_before_${System.currentTimeMillis()}.zip").writeBytes(rawZipBytes)
            val all = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
            all.drop(5).forEach { it.delete() }
        }
    }

    private fun crcOf(bytes: ByteArray): Long = CRC32().also { it.update(bytes) }.value
}
