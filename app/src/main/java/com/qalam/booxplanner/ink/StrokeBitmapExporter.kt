package com.qalam.booxplanner.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.PenTool
import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders strokes onto a pure white high-DPI PNG WITHOUT any paper template lines,
 * maximizing OCR accuracy for mixed Arabic & English handwriting sent to Gemini Vision.
 */
object StrokeBitmapExporter {

    private val qalamCos = cos(Math.toRadians(38.0)).toFloat()
    private val qalamSin = sin(Math.toRadians(38.0)).toFloat()

    fun exportCleanWhitePng(
        strokes: List<InkStroke>,
        sourceDensity: Float,
        maxDimensionPx: Int = 2048
    ): ByteArray? {
        if (strokes.isEmpty()) return null

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE

        for (stroke in strokes) {
            for (pt in stroke.points) {
                minX = min(minX, pt.x)
                minY = min(minY, pt.y)
                maxX = max(maxX, pt.x)
                maxY = max(maxY, pt.y)
            }
        }
        if (minX == Float.MAX_VALUE) return null

        val dp = sourceDensity.coerceAtLeast(1f)
        val margin = 48f * dp
        val contentW = max(120f * dp, (maxX - minX) + margin * 2f)
        val contentH = max(120f * dp, (maxY - minY) + margin * 2f)

        // Upscale small sketches for sharp OCR while capping max dimension at 2048px
        val desiredScale = min(
            maxDimensionPx / max(contentW, contentH),
            max(1.5f, 1600f / max(contentW, contentH))
        ).coerceIn(0.5f, 3.0f)

        val outW = ceil(contentW * desiredScale).toInt().coerceIn(256, maxDimensionPx)
        val outH = ceil(contentH * desiredScale).toInt().coerceIn(256, maxDimensionPx)

        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        canvas.save()
        canvas.scale(desiredScale, desiredScale)
        canvas.translate(-minX + margin, -minY + margin)

        val penPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val highlighterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path()

        // Draw highlighters first so ink stays crisp on top
        for (stroke in strokes.filter { it.tool == PenTool.HIGHLIGHTER }) {
            val pts = stroke.points
            if (pts.isEmpty()) continue
            highlighterPaint.color = (stroke.colorInt and 0x00FFFFFF) or (0x55 shl 24)
            highlighterPaint.strokeWidth = stroke.widthDp * dp
            path.reset()
            path.moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                path.lineTo(pts[i].x, pts[i].y)
            }
            canvas.drawPath(path, highlighterPaint)
        }

        // Draw pen & Arabic qalam strokes cleanly on top
        for (stroke in strokes.filter { it.tool == PenTool.PEN || it.tool == PenTool.QALAM }) {
            val pts = stroke.points
            if (pts.isEmpty()) continue
            when (stroke.tool) {
                PenTool.PEN -> {
                    val first = pts[0]
                    fillPaint.color = stroke.colorInt
                    val startW = max(1.4f * dp, stroke.widthDp * dp * (0.55f + first.pressure.coerceIn(0.4f, 1f) * 0.85f))
                    canvas.drawCircle(first.x, first.y, startW * 0.5f, fillPaint)
                    if (pts.size > 1) {
                        var px = first.x
                        var py = first.y
                        var pmx = first.x
                        var pmy = first.y
                        penPaint.color = stroke.colorInt
                        for (i in 1 until pts.size) {
                            val cur = pts[i]
                            val mx = (px + cur.x) * 0.5f
                            val my = (py + cur.y) * 0.5f
                            penPaint.strokeWidth = max(1.4f * dp, stroke.widthDp * dp * (0.55f + cur.pressure.coerceIn(0.1f, 1f) * 0.85f))
                            path.reset()
                            path.moveTo(pmx, pmy)
                            path.quadTo(px, py, mx, my)
                            canvas.drawPath(path, penPaint)
                            pmx = mx
                            pmy = my
                            px = cur.x
                            py = cur.y
                        }
                    }
                }

                PenTool.QALAM -> {
                    fillPaint.color = stroke.colorInt
                    penPaint.color = stroke.colorInt
                    for (i in pts.indices) {
                        val p0 = pts[max(0, i - 1)]
                        val p1 = pts[i]
                        val nibPx = max(2.8f * dp, stroke.widthDp * dp * (0.72f + p1.pressure.coerceIn(0.2f, 1f) * 0.55f))
                        val hdx = qalamCos * nibPx * 0.5f
                        val hdy = -qalamSin * nibPx * 0.5f
                        path.reset()
                        path.moveTo(p0.x - hdx, p0.y - hdy)
                        path.lineTo(p0.x + hdx, p0.y + hdy)
                        path.lineTo(p1.x + hdx, p1.y + hdy)
                        path.lineTo(p1.x - hdx, p1.y - hdy)
                        path.close()
                        canvas.drawPath(path, fillPaint)
                        penPaint.strokeWidth = max(1.2f * dp, nibPx * 0.16f)
                        canvas.drawLine(p0.x, p0.y, p1.x, p1.y, penPaint)
                    }
                }

                else -> Unit
            }
        }

        canvas.restore()

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bitmap.recycle()
        return baos.toByteArray()
    }
}
