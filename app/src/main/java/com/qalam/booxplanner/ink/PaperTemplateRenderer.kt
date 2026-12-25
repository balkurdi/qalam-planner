package com.qalam.booxplanner.ink

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import com.qalam.booxplanner.model.PaperTemplate

/**
 * High-contrast, density-scaled (dp) paper template renderer tuned for 300 PPI BOOX Kaleido 3 E-Ink.
 * Uses medium-dark slate (#5C6B7A), deep slate (#2D3A46), and crimson (#B71C1C) so lines stay crisp
 * and clearly visible on E-Ink displays without washing out into faint light gray.
 */
object PaperTemplateRenderer {

    private const val COLOR_BG = 0xFFFFFFFF.toInt()
    private const val COLOR_SLATE = 0xFF5C6B7A.toInt()
    private const val COLOR_SLATE_MAJOR = 0xFF2D3A46.toInt()
    private const val COLOR_SLATE_DASH = 0xFF6B7B8C.toInt()
    private const val COLOR_CRIMSON = 0xFFB71C1C.toInt()
    private const val COLOR_DOT = 0xFF455A64.toInt()

    fun drawTemplate(
        canvas: Canvas,
        width: Int,
        height: Int,
        density: Float,
        template: PaperTemplate,
        isRtl: Boolean = false,
        scrollOffsetY: Float = 0f
    ) {
        canvas.drawColor(COLOR_BG)
        if (width <= 0 || height <= 0) return

        val dp = density.coerceAtLeast(1f)
        val sy = scrollOffsetY.coerceAtLeast(0f)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_SLATE
            strokeWidth = 1.15f * dp
        }

        val majorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_SLATE_MAJOR
            strokeWidth = 1.75f * dp
        }

        val crimsonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_CRIMSON
            strokeWidth = 1.55f * dp
        }

        when (template) {
            PaperTemplate.BLANK -> {
                // Pure crisp white E-Ink sheet
            }

            PaperTemplate.LINED -> {
                val topHeader = 44f * dp
                val spacing = 32f * dp
                // Top header rule (in document space)
                val headerScreenY = topHeader - sy
                if (headerScreenY in -4f..height.toFloat()) {
                    canvas.drawLine(0f, headerScreenY, width.toFloat(), headerScreenY, majorPaint)
                }
                val firstIndex = kotlin.math.max(1, kotlin.math.floor(((sy - topHeader) / spacing).toDouble()).toInt())
                var docY = topHeader + firstIndex * spacing
                val docEnd = sy + height
                while (docY < docEnd) {
                    val screenY = docY - sy
                    if (screenY >= 0f && screenY <= height) {
                        canvas.drawLine(0f, screenY, width.toFloat(), screenY, linePaint)
                    }
                    docY += spacing
                }
                // Crimson margin line (left in LTR, right in RTL)
                val marginOffset = 48f * dp
                val marginX = if (isRtl) width - marginOffset else marginOffset
                canvas.drawLine(marginX, 0f, marginX, height.toFloat(), crimsonPaint)
            }

            PaperTemplate.ARABIC_RULED -> {
                // Wider 42dp baselines + dashed mid-guide + right crimson double margin
                val topHeader = 44f * dp
                val spacing = 42f * dp
                val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = COLOR_SLATE_DASH
                    strokeWidth = 1.0f * dp
                    pathEffect = DashPathEffect(floatArrayOf(5f * dp, 5f * dp), 0f)
                }

                // Header band in document space
                val headerScreenY = topHeader - sy
                if (headerScreenY in -8f..height.toFloat()) {
                    canvas.drawLine(0f, headerScreenY, width.toFloat(), headerScreenY, majorPaint)
                    canvas.drawLine(0f, headerScreenY + 3f * dp, width.toFloat(), headerScreenY + 3f * dp, linePaint)
                }

                val firstIndex = kotlin.math.max(1, kotlin.math.floor(((sy - topHeader) / spacing).toDouble()).toInt())
                var docY = topHeader + firstIndex * spacing
                val docEnd = sy + height + spacing
                while (docY < docEnd) {
                    val midScreenY = (docY - spacing * 0.5f) - sy
                    if (midScreenY >= 0f && midScreenY <= height) {
                        canvas.drawLine(0f, midScreenY, width.toFloat(), midScreenY, dashPaint)
                    }
                    val screenY = docY - sy
                    if (screenY >= 0f && screenY <= height) {
                        canvas.drawLine(0f, screenY, width.toFloat(), screenY, linePaint)
                    }
                    docY += spacing
                }

                // Right crimson margin (classic Arabic notebook style)
                val rightMarginX = width - 46f * dp
                canvas.drawLine(rightMarginX, 0f, rightMarginX, height.toFloat(), crimsonPaint)
                val secondMarginX = rightMarginX + 3.5f * dp
                crimsonPaint.strokeWidth = 0.95f * dp
                canvas.drawLine(secondMarginX, 0f, secondMarginX, height.toFloat(), crimsonPaint)
            }

            PaperTemplate.GRID -> {
                // 24dp grid with 5x darker/thicker major lines every 5 cells
                val step = 24f * dp
                var col = 0
                var x = step
                while (x < width) {
                    col++
                    val p = if (col % 5 == 0) majorPaint else linePaint
                    canvas.drawLine(x, 0f, x, height.toFloat(), p)
                    x += step
                }
                val firstRow = kotlin.math.max(1, kotlin.math.floor((sy / step).toDouble()).toInt())
                var row = firstRow
                var docY = row * step
                val docEnd = sy + height
                while (docY < docEnd) {
                    val screenY = docY - sy
                    if (screenY >= 0f && screenY <= height) {
                        val p = if (row % 5 == 0) majorPaint else linePaint
                        canvas.drawLine(0f, screenY, width.toFloat(), screenY, p)
                    }
                    row++
                    docY += step
                }
            }

            PaperTemplate.DOTTED -> {
                val step = 24f * dp
                val dotRadius = 1.75f * dp
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = COLOR_DOT
                }
                val firstRow = kotlin.math.max(1, kotlin.math.floor((sy / step).toDouble()).toInt())
                var docY = firstRow * step
                val docEnd = sy + height
                while (docY < docEnd) {
                    val screenY = docY - sy
                    if (screenY >= 0f && screenY <= height) {
                        var x = step
                        while (x < width - step * 0.3f) {
                            canvas.drawCircle(x, screenY, dotRadius, dotPaint)
                            x += step
                        }
                    }
                    docY += step
                }
            }

            PaperTemplate.CORNELL -> {
                val headerH = 62f * dp
                val cueWidth = (width * 0.27f).coerceIn(110f * dp, 240f * dp)
                val cueX = if (isRtl) width - cueWidth else cueWidth

                val headerScreenY = headerH - sy
                if (headerScreenY in -4f..height.toFloat()) {
                    canvas.drawLine(0f, headerScreenY, width.toFloat(), headerScreenY, majorPaint)
                }
                // Cue column crimson divider below header all the way down the scrolled sheet
                val cueStartY = kotlin.math.max(0f, headerScreenY)
                if (cueStartY < height) {
                    canvas.drawLine(cueX, cueStartY, cueX, height.toFloat(), crimsonPaint)
                }

                // Ruled lines inside main notes area
                val lineSpacing = 30f * dp
                val notesLeft = if (isRtl) 0f else cueX
                val notesRight = if (isRtl) cueX else width.toFloat()
                val firstIndex = kotlin.math.max(1, kotlin.math.floor(((sy - headerH) / lineSpacing).toDouble()).toInt())
                var docY = headerH + firstIndex * lineSpacing
                val docEnd = sy + height
                while (docY < docEnd) {
                    val screenY = docY - sy
                    if (screenY >= 0f && screenY <= height) {
                        canvas.drawLine(notesLeft, screenY, notesRight, screenY, linePaint)
                    }
                    docY += lineSpacing
                }

                // Crisp high-contrast section labels (in document space near top)
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_SLATE_MAJOR
                    textSize = 11f * dp
                    isFakeBoldText = true
                }
                val pad = 10f * dp
                val topLabelY = 22f * dp - sy
                val bodyLabelY = headerH + 18f * dp - sy
                if (isRtl) {
                    labelPaint.textAlign = Paint.Align.RIGHT
                    if (topLabelY in 0f..height.toFloat()) {
                        canvas.drawText("الموضوع / الاجتماع", width - pad, topLabelY, labelPaint)
                    }
                    if (bodyLabelY in 0f..height.toFloat()) {
                        canvas.drawText("النقاط والأسئلة", width - pad, bodyLabelY, labelPaint)
                        canvas.drawText("ملاحظات الاجتماع", cueX - pad, bodyLabelY, labelPaint)
                    }
                } else {
                    labelPaint.textAlign = Paint.Align.LEFT
                    if (topLabelY in 0f..height.toFloat()) {
                        canvas.drawText("TOPIC / MEETING", pad, topLabelY, labelPaint)
                    }
                    if (bodyLabelY in 0f..height.toFloat()) {
                        canvas.drawText("CUES / QUESTIONS", pad, bodyLabelY, labelPaint)
                        canvas.drawText("MEETING NOTES", cueX + pad, bodyLabelY, labelPaint)
                    }
                }
            }
        }
    }
}
