package com.qalam.booxplanner.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Strictly READ-ONLY reader & vector renderer for DayNotes `daynotes-sync.zip` and
 * `daynotes-backup-*.zip` files (exact schema matched against DayNotes v65 Store.kt & Sync.kt).
 *
 * NEVER writes to or modifies the DayNotes zip file.
 * Coordinate system: DayNotes pages are 1000 units wide (`pageWidth = 1000f`), stroke points
 * in JSON field `"p"` are integers scaled by 10 (`rawInt / 10f`), and highlighter strokes have
 * ARGB alpha < 0xFF.
 */
object DayNotesZipReader {

    private val DAY_FILE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}\.json$""")

    data class DnStroke(
        val pts: FloatArray,
        val color: Int,
        val width: Float
    ) {
        val isHighlight: Boolean get() = (color ushr 24) < 0xFF
    }

    data class DnTaskBox(
        val x: Float,
        val y: Float,
        val checked: Boolean,
        val moved: Boolean = false,
        val priority: Int = 0,
        val due: String = "",
        val isSub: Boolean = false
    )

    data class DnLabel(
        val x: Float,
        val y: Float,
        val text: String
    )

    data class DnImage(
        val file: String,
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float
    )

    data class DnDayPage(
        val dateIso: String,
        val template: Int,
        val lineHeight: Float,
        val pageHeight: Float,
        val text: String,
        val strokes: List<DnStroke>,
        val boxes: List<DnTaskBox>,
        val labels: List<DnLabel>,
        val images: List<DnImage>,
        val tags: List<String>,
        val updatedAtMs: Long
    ) {
        fun isEmpty(): Boolean =
            strokes.isEmpty() && boxes.isEmpty() && labels.isEmpty() && images.isEmpty() && text.isBlank()

        fun contentBottom(): Float {
            var b = 0f
            for (s in strokes) {
                var i = 1
                while (i < s.pts.size) {
                    if (s.pts[i] + s.width > b) b = s.pts[i] + s.width
                    i += 2
                }
            }
            for (t in boxes) if (t.y + lineHeight > b) b = t.y + lineHeight
            for (im in images) if (im.y + im.h > b) b = im.y + im.h
            for (l in labels) if (l.y + lineHeight > b) b = l.y + lineHeight
            return b
        }
    }

    data class DnArchive(
        val days: Map<String, DnDayPage>,
        val imagesDir: File?,
        val remoteMeta: String
    )

    fun parseDayJson(dateIso: String, jsonStr: String): DnDayPage {
        val o = JSONObject(jsonStr)
        val tpl = o.optInt("tpl", 0)
        val line = o.optDouble("line", 55.0).toFloat().coerceAtLeast(24f)
        val height = o.optDouble("h", 1600.0).toFloat().coerceAtLeast(600f)
        val text = o.optString("text", "")
        val updated = o.optLong("u", 0L)

        val strokes = ArrayList<DnStroke>()
        val sa = o.optJSONArray("strokes") ?: JSONArray()
        for (i in 0 until sa.length()) {
            val so = sa.optJSONObject(i) ?: continue
            val raw = so.optString("p", "")
            if (raw.isEmpty()) continue
            val parts = raw.split(',')
            val n = parts.size - (parts.size % 2)
            if (n < 2) continue
            val pts = FloatArray(n)
            for (k in 0 until n) {
                pts[k] = (parts[k].trim().toIntOrNull() ?: 0) / 10f
            }
            strokes.add(
                DnStroke(
                    pts = pts,
                    color = so.optInt("c", Color.BLACK),
                    width = so.optDouble("w", 3.0).toFloat().coerceAtLeast(0.5f)
                )
            )
        }

        val boxes = ArrayList<DnTaskBox>()
        val ba = o.optJSONArray("boxes") ?: JSONArray()
        for (i in 0 until ba.length()) {
            val bo = ba.optJSONObject(i) ?: continue
            boxes.add(
                DnTaskBox(
                    x = bo.optDouble("x", 0.0).toFloat(),
                    y = bo.optDouble("y", 0.0).toFloat(),
                    checked = bo.optBoolean("k", false),
                    moved = bo.optBoolean("m", false),
                    priority = bo.optInt("p", 0),
                    due = bo.optString("d", ""),
                    isSub = bo.optBoolean("s", false)
                )
            )
        }

        val labels = ArrayList<DnLabel>()
        val la = o.optJSONArray("lbl") ?: JSONArray()
        for (i in 0 until la.length()) {
            val lo = la.optJSONObject(i) ?: continue
            val t = lo.optString("t", "").trim()
            if (t.isNotEmpty()) {
                labels.add(
                    DnLabel(
                        x = lo.optDouble("x", 0.0).toFloat(),
                        y = lo.optDouble("y", 0.0).toFloat(),
                        text = t
                    )
                )
            }
        }

        val images = ArrayList<DnImage>()
        val ia = o.optJSONArray("img") ?: JSONArray()
        for (i in 0 until ia.length()) {
            val io = ia.optJSONObject(i) ?: continue
            val f = io.optString("f", "")
            if (f.isNotEmpty() && !f.contains('/') && !f.contains("..")) {
                images.add(
                    DnImage(
                        file = f,
                        x = io.optDouble("x", 0.0).toFloat(),
                        y = io.optDouble("y", 0.0).toFloat(),
                        w = io.optDouble("w", 300.0).toFloat(),
                        h = io.optDouble("h", 200.0).toFloat()
                    )
                )
            }
        }

        val tags = ArrayList<String>()
        val ta = o.optJSONArray("tags") ?: JSONArray()
        for (i in 0 until ta.length()) {
            ta.optString(i, "").trim().takeIf { it.isNotEmpty() }?.let { tags.add(it) }
        }

        return DnDayPage(
            dateIso = dateIso,
            template = tpl,
            lineHeight = line,
            pageHeight = height,
            text = text,
            strokes = strokes,
            boxes = boxes,
            labels = labels,
            images = images,
            tags = tags,
            updatedAtMs = updated
        )
    }

    /**
     * Pure JVM-testable ZIP stream parser. Respects `gone.json` timestamps and extracts
     * embedded images into [imagesCacheDir] when provided.
     */
    fun readZipStream(
        input: InputStream,
        imagesCacheDir: File? = null,
        remoteMeta: String = ""
    ): DnArchive {
        val rawDays = LinkedHashMap<String, String>()
        val goneMap = HashMap<String, Long>()

        imagesCacheDir?.mkdirs()

        ZipInputStream(input.buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.trimStart('/')
                if (!entry.isDirectory) {
                    when {
                        name.startsWith("days/") -> {
                            val fileName = name.removePrefix("days/")
                            if (DAY_FILE_REGEX.matches(fileName)) {
                                val dateIso = fileName.removeSuffix(".json")
                                rawDays[dateIso] = String(zis.readBytes(), Charsets.UTF_8)
                            }
                        }
                        name == "gone.json" -> {
                            runCatching {
                                val obj = JSONObject(String(zis.readBytes(), Charsets.UTF_8))
                                val keys = obj.keys()
                                while (keys.hasNext()) {
                                    val k = keys.next()
                                    goneMap[k] = obj.optLong(k, 0L)
                                }
                            }
                        }
                        name.startsWith("images/") && imagesCacheDir != null -> {
                            val imgName = name.removePrefix("images/")
                            if (imgName.isNotEmpty() && !imgName.contains('/') && !imgName.contains("..")) {
                                val target = File(imagesCacheDir, imgName)
                                if (!target.exists()) {
                                    runCatching {
                                        target.outputStream().use { out -> zis.copyTo(out) }
                                    }
                                }
                            }
                        }
                    }
                }
                entry = zis.nextEntry
            }
        }

        val parsed = LinkedHashMap<String, DnDayPage>()
        for ((dateIso, jsonStr) in rawDays) {
            if (runCatching { LocalDate.parse(dateIso) }.isFailure) continue
            val page = runCatching { parseDayJson(dateIso, jsonStr) }.getOrNull() ?: continue
            val goneAt = goneMap[dateIso] ?: -1L
            if (goneAt > page.updatedAtMs) continue
            if (!page.isEmpty()) {
                parsed[dateIso] = page
            }
        }
        return DnArchive(days = parsed, imagesDir = imagesCacheDir, remoteMeta = remoteMeta)
    }

    fun queryRemoteMeta(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED),
            null,
            null,
            null
        )?.use { c ->
            if (!c.moveToFirst()) "" else {
                val size = if (c.isNull(0)) -1L else c.getLong(0)
                val mod = if (c.isNull(1)) -1L else c.getLong(1)
                if (size <= 0L && mod <= 0L) "" else "$size:$mod"
            }
        } ?: ""
    }.getOrDefault("")

    fun resolveZipDisplayName(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
        } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "daynotes-sync.zip"
    }.getOrDefault("daynotes-sync.zip")

    /**
     * Reads a DayNotes sync/backup ZIP strictly read-only from Android SAF [uriString].
     */
    fun readFromUri(context: Context, uriString: String): Result<DnArchive> = runCatching {
        if (uriString.isBlank()) return@runCatching DnArchive(emptyMap(), null, "")
        val uri = Uri.parse(uriString)
        val meta = queryRemoteMeta(context, uri)
        val imgCache = File(context.cacheDir, "daynotes_ro_images").apply { mkdirs() }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            readZipStream(stream, imgCache, meta)
        } ?: throw IllegalStateException("Could not open DayNotes zip file.")
    }

    /**
     * Renders a DayNotes vector page onto a crisp white-background Bitmap for E-Ink reading and Gemini OCR.
     * Supports ruled guidelines, embedded images, highlighter strokes under ink, quadratic-smoothed ink
     * strokes, task checkboxes (open / checked / moved / priority), and `#name` labels.
     */
    fun renderPageToBitmap(
        page: DnDayPage,
        imagesDir: File?,
        targetWidthPx: Int = 1400,
        drawRuledLines: Boolean = true
    ): Bitmap {
        val scale = targetWidthPx / 1000f
        val contentBottom = max(page.contentBottom() + page.lineHeight * 2.5f, 1250f)
        val clampedPageH = contentBottom.coerceIn(1100f, 3800f)
        val targetHeightPx = (clampedPageH * scale).roundToInt().coerceAtLeast(800)

        val bmp = Bitmap.createBitmap(targetWidthPx, targetHeightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        // 1. Subtle crisp horizontal ruled lines matching DayNotes' exact line spacing
        if (drawRuledLines) {
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFCAD3DC.toInt()
                strokeWidth = max(1.2f, 1.0f * scale)
                style = Paint.Style.STROKE
            }
            val stepPx = (page.lineHeight * scale).coerceAtLeast(24f)
            var y = stepPx * 2f
            while (y < targetHeightPx - stepPx * 0.5f) {
                canvas.drawLine(0f, y, targetWidthPx.toFloat(), y, linePaint)
                y += stepPx
            }
        }

        // 2. Embedded images
        if (imagesDir != null && page.images.isNotEmpty()) {
            for (im in page.images) {
                val imgFile = File(imagesDir, im.file)
                if (!imgFile.exists()) continue
                runCatching {
                    val decoded = BitmapFactory.decodeFile(imgFile.absolutePath) ?: return@runCatching
                    val dst = RectF(
                        im.x * scale,
                        im.y * scale,
                        (im.x + im.w) * scale,
                        (im.y + im.h) * scale
                    )
                    canvas.drawBitmap(decoded, null, dst, null)
                    decoded.recycle()
                }
            }
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val path = Path()

        fun drawStroke(s: DnStroke) {
            val a = s.pts
            if (a.size < 2) return
            val wPx = (s.width * scale).coerceAtLeast(1.8f)
            if (a.size == 2) {
                dotPaint.color = s.color
                canvas.drawCircle(a[0] * scale, a[1] * scale, wPx * 0.55f, dotPaint)
                return
            }
            path.reset()
            path.moveTo(a[0] * scale, a[1] * scale)
            var i = 2
            while (i + 3 < a.size) {
                val cx = a[i] * scale
                val cy = a[i + 1] * scale
                val mx = (cx + a[i + 2] * scale) * 0.5f
                val my = (cy + a[i + 3] * scale) * 0.5f
                path.quadTo(cx, cy, mx, my)
                i += 2
            }
            path.lineTo(a[a.size - 2] * scale, a[a.size - 1] * scale)
            strokePaint.color = s.color
            strokePaint.strokeWidth = wPx
            canvas.drawPath(path, strokePaint)
        }

        // 3. Highlighter strokes first (under ink)
        for (s in page.strokes) if (s.isHighlight) drawStroke(s)
        // 4. Ink strokes on top
        for (s in page.strokes) if (!s.isHighlight) drawStroke(s)

        // 5. Task checkboxes (boxes)
        if (page.boxes.isNotEmpty()) {
            val boxSize = (page.lineHeight * 0.52f * scale).coerceIn(18f, 44f)
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(2f, 2.2f * scale)
            }
            val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = max(2.4f, 2.8f * scale)
            }
            for (b in page.boxes) {
                val cx = b.x * scale
                val cy = b.y * scale
                val half = boxSize * 0.5f
                val rect = RectF(cx - half, cy - half, cx + half, cy + half)
                boxPaint.color = when {
                    b.checked -> 0xFF1B5E20.toInt()
                    b.moved -> 0xFF1A3A6E.toInt()
                    b.priority >= 3 -> 0xFFB71C1C.toInt()
                    else -> Color.BLACK
                }
                canvas.drawRoundRect(rect, 4f * scale, 4f * scale, boxPaint)
                if (b.checked) {
                    markPaint.color = 0xFF1B5E20.toInt()
                    canvas.drawLine(cx - half * 0.5f, cy, cx - half * 0.1f, cy + half * 0.45f, markPaint)
                    canvas.drawLine(cx - half * 0.1f, cy + half * 0.45f, cx + half * 0.55f, cy - half * 0.45f, markPaint)
                } else if (b.moved) {
                    markPaint.color = 0xFF1A3A6E.toInt()
                    canvas.drawLine(cx - half * 0.45f, cy, cx + half * 0.45f, cy, markPaint)
                    canvas.drawLine(cx + half * 0.1f, cy - half * 0.35f, cx + half * 0.45f, cy, markPaint)
                    canvas.drawLine(cx + half * 0.1f, cy + half * 0.35f, cx + half * 0.45f, cy, markPaint)
                }
            }
        }

        // 6. Person #labels
        if (page.labels.isNotEmpty()) {
            val txtSize = (page.lineHeight * 0.50f * scale).coerceIn(18f, 38f)
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1A3A6E.toInt()
                textSize = txtSize
                isFakeBoldText = true
            }
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFEFF3F8.toInt()
                style = Paint.Style.FILL
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1A3A6E.toInt()
                style = Paint.Style.STROKE
                strokeWidth = max(1.5f, 1.5f * scale)
            }
            for (l in page.labels) {
                val shown = "#${l.text}"
                val w = txtPaint.measureText(shown) + txtSize * 0.8f
                val rx = l.x * scale
                val ry = l.y * scale
                val rect = RectF(rx - w, ry - txtSize * 0.72f, rx, ry + txtSize * 0.55f)
                canvas.drawRoundRect(rect, 6f * scale, 6f * scale, bgPaint)
                canvas.drawRoundRect(rect, 6f * scale, 6f * scale, borderPaint)
                canvas.drawText(shown, rect.left + txtSize * 0.4f, ry + txtSize * 0.25f, txtPaint)
            }
        }

        return bmp
    }

    fun bitmapToPngBytes(bmp: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }
}
