package com.qalam.booxplanner.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.DocumentsContract
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

enum class ExternalNoteKind {
    IMAGE,
    PDF,
    TEXT
}

data class ExternalNoteFile(
    val uriString: String,
    val displayName: String,
    val relativePath: String,
    val kind: ExternalNoteKind,
    val matchedDateIso: String,
    val dateFromName: Boolean,
    val lastModifiedMs: Long,
    val sizeBytes: Long
)

data class RenderedExternalPage(
    val bitmap: Bitmap,
    val pageIndex: Int,
    val totalPages: Int
)

/**
 * Automatic external handwriting folder reader (Storage Access Framework).
 * Designed to read exported/saved handwritten pages from DayNotes, BOOX Notes, or any other
 * tablet notes app — supporting PNG/JPG/WebP images, multi-page PDFs, and TXT/MD notes.
 */
object ExternalNotesManager {

    private val isoDateRegex = Regex("""(?<!\d)(20\d{2})[-_/.](\d{1,2})[-_/.](\d{1,2})(?!\d)""")
    private val compactDateRegex = Regex("""(?<!\d)(20\d{2})(\d{2})(\d{2})(?!\d)""")
    private val dmyDateRegex = Regex("""(?<!\d)(\d{1,2})[-_.](\d{1,2})[-_.](20\d{2})(?!\d)""")

    /**
     * Extracts a calendar date from a filename or nested folder path (e.g. "2026-12-25.pdf",
     * "DayNotes_20261225_p1.png", "2026/12/25/notes.png", "25-12-2026.jpg").
     */
    fun extractDateFromPath(pathOrName: String): LocalDate? {
        isoDateRegex.find(pathOrName)?.let { m ->
            parseDateSafe(
                m.groupValues[1].toIntOrNull() ?: return@let,
                m.groupValues[2].toIntOrNull() ?: return@let,
                m.groupValues[3].toIntOrNull() ?: return@let
            )?.let { return it }
        }
        compactDateRegex.find(pathOrName)?.let { m ->
            parseDateSafe(
                m.groupValues[1].toIntOrNull() ?: return@let,
                m.groupValues[2].toIntOrNull() ?: return@let,
                m.groupValues[3].toIntOrNull() ?: return@let
            )?.let { return it }
        }
        dmyDateRegex.find(pathOrName)?.let { m ->
            parseDateSafe(
                m.groupValues[3].toIntOrNull() ?: return@let,
                m.groupValues[2].toIntOrNull() ?: return@let,
                m.groupValues[1].toIntOrNull() ?: return@let
            )?.let { return it }
        }
        return null
    }

    private fun parseDateSafe(year: Int, month: Int, day: Int): LocalDate? {
        if (year !in 2000..2099 || month !in 1..12 || day !in 1..31) return null
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    fun resolveFolderDisplayName(context: Context, treeUri: Uri): String {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
            } ?: docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "External Folder" }
        }.getOrDefault("External Folder")
    }

    /**
     * Recursively scans a SAF tree URI up to [maxDepth] levels for images, PDFs, and text notes.
     */
    fun scanLinkedFolder(
        context: Context,
        treeUriString: String,
        maxDepth: Int = 4,
        maxFiles: Int = 400
    ): Result<List<ExternalNoteFile>> = runCatching {
        if (treeUriString.isBlank()) return@runCatching emptyList()
        val treeUri = Uri.parse(treeUriString)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val results = ArrayList<ExternalNoteFile>(64)

        fun walk(parentDocId: String, prefixPath: String, depth: Int) {
            if (depth > maxDepth || results.size >= maxFiles) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_SIZE
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                while (c.moveToNext() && results.size < maxFiles) {
                    val docId = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2).orEmpty()
                    val lastMod = if (c.isNull(3)) 0L else c.getLong(3)
                    val size = if (c.isNull(4)) 0L else c.getLong(4)

                    if (name.startsWith(".")) continue
                    val relPath = if (prefixPath.isEmpty()) name else "$prefixPath/$name"

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(docId, relPath, depth + 1)
                    } else {
                        val kind = detectKind(name, mime) ?: continue
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val nameDate = extractDateFromPath(relPath)
                        val effectiveDate = nameDate ?: if (lastMod > 0L) {
                            Instant.ofEpochMilli(lastMod).atZone(ZoneId.systemDefault()).toLocalDate()
                        } else {
                            LocalDate.now()
                        }
                        results.add(
                            ExternalNoteFile(
                                uriString = fileUri.toString(),
                                displayName = name,
                                relativePath = relPath,
                                kind = kind,
                                matchedDateIso = effectiveDate.toString(),
                                dateFromName = nameDate != null,
                                lastModifiedMs = lastMod,
                                sizeBytes = size
                            )
                        )
                    }
                }
            }
        }

        walk(rootDocId, "", 0)
        results.sortedWith(
            compareByDescending<ExternalNoteFile> { it.matchedDateIso }
                .thenByDescending { it.lastModifiedMs }
                .thenBy { it.displayName }
        )
    }

    private fun detectKind(name: String, mime: String): ExternalNoteKind? {
        val lower = name.lowercase()
        return when {
            mime.equals("application/pdf", ignoreCase = true) || lower.endsWith(".pdf") -> ExternalNoteKind.PDF
            mime.startsWith("image/", ignoreCase = true) ||
                lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") -> ExternalNoteKind.IMAGE
            mime.startsWith("text/", ignoreCase = true) || lower.endsWith(".txt") || lower.endsWith(".md") -> ExternalNoteKind.TEXT
            else -> null
        }
    }

    /**
     * Renders an image file or a specific page of a PDF file into a crisp white-background Bitmap
     * suitable both for E-Ink display and Gemini Vision OCR.
     */
    fun renderPageToBitmap(
        context: Context,
        file: ExternalNoteFile,
        pdfPageIndex: Int = 0,
        maxDimensionPx: Int = 1800
    ): Result<RenderedExternalPage> = runCatching {
        val uri = Uri.parse(file.uriString)
        when (file.kind) {
            ExternalNoteKind.IMAGE -> {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
                val rawW = boundsOpts.outWidth.coerceAtLeast(1)
                val rawH = boundsOpts.outHeight.coerceAtLeast(1)
                var sample = 1
                while (max(rawW / sample, rawH / sample) > maxDimensionPx * 2) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: throw IllegalStateException("Could not decode image: ${file.displayName}")

                // Composite onto pure white background in case PNG has transparency
                val whiteBmp = Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(whiteBmp)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(decoded, 0f, 0f, null)
                if (whiteBmp != decoded) decoded.recycle()

                RenderedExternalPage(bitmap = whiteBmp, pageIndex = 0, totalPages = 1)
            }

            ExternalNoteKind.PDF -> {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: throw IllegalStateException("Could not open PDF: ${file.displayName}")
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        val count = renderer.pageCount.coerceAtLeast(1)
                        val safeIdx = pdfPageIndex.coerceIn(0, count - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val scale = (maxDimensionPx.toFloat() / max(page.width, page.height).coerceAtLeast(1))
                                .coerceIn(1.0f, 3.0f)
                            val outW = (page.width * scale).roundToInt().coerceAtLeast(1)
                            val outH = (page.height * scale).roundToInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            RenderedExternalPage(bitmap = bmp, pageIndex = safeIdx, totalPages = count)
                        }
                    }
                }
            }

            ExternalNoteKind.TEXT -> {
                throw IllegalStateException("Text files should be read via readTextContent()")
            }
        }
    }

    fun readTextContent(context: Context, file: ExternalNoteFile, maxChars: Int = 50_000): Result<String> = runCatching {
        val uri = Uri.parse(file.uriString)
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            val text = reader.readText()
            if (text.length > maxChars) text.take(maxChars) else text
        } ?: ""
    }

    fun bitmapToPngBytes(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        return baos.toByteArray()
    }
}
