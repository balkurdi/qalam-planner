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
        isRtl: Boolean = false
    ) {
        canvas.drawColor(COLOR_BG)
        if (width <= 0 || height <= 0) return

        val dp = density.coerceAtLeast(1f)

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
                // Top double header rule
                canvas.drawLine(0f, topHeader, width.toFloat(), topHeader, majorPaint)
                var y = topHeader + spacing
                while (y < height - 8f * dp) {
                    canvas.drawLine(0f, y, width.toFloat(), y, linePaint)
                    y += spacing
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

                // Header band
                canvas.drawLine(0f, topHeader, width.toFloat(), topHeader, majorPaint)
                canvas.drawLine(0f, topHeader + 3f * dp, width.toFloat(), topHeader + 3f * dp, linePaint)

                var y = topHeader + spacing
                while (y < height - 10f * dp) {
                    // Dashed mid-guide between previous baseline and current baseline
                    val midY = y - spacing * 0.5f
                    canvas.drawLine(0f, midY, width.toFloat(), midY, dashPaint)
                    // Main baseline
                    canvas.drawLine(0f, y, width.toFloat(), y, linePaint)
                    y += spacing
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
                var row = 0
                var y = step
                while (y < height) {
                    row++
                    val p = if (row % 5 == 0) majorPaint else linePaint
                    canvas.drawLine(0f, y, width.toFloat(), y, p)
                    y += step
                }
            }

            PaperTemplate.DOTTED -> {
                val step = 24f * dp
                val dotRadius = 1.75f * dp
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = COLOR_DOT
                }
                var y = step
                while (y < height - step * 0.3f) {
                    var x = step
                    while (x < width - step * 0.3f) {
                        canvas.drawCircle(x, y, dotRadius, dotPaint)
                        x += step
                    }
                    y += step
                }
            }

            PaperTemplate.CORNELL -> {
                val headerH = 62f * dp
                val summaryH = (height * 0.19f).coerceIn(96f * dp, 180f * dp)
                val summaryTop = (height - summaryH).coerceAtLeast(headerH + 100f * dp)
                val cueWidth = (width * 0.27f).coerceIn(110f * dp, 240f * dp)
                val cueX = if (isRtl) width - cueWidth else cueWidth

                // Header divider
                canvas.drawLine(0f, headerH, width.toFloat(), headerH, majorPaint)
                // Bottom summary divider
                canvas.drawLine(0f, summaryTop, width.toFloat(), summaryTop, majorPaint)
                // Cue column crimson divider between header and summary
                canvas.drawLine(cueX, headerH, cueX, summaryTop, crimsonPaint)

                // Ruled lines inside main notes area
                val lineSpacing = 30f * dp
                val notesLeft = if (isRtl) 0f else cueX
                val notesRight = if (isRtl) cueX else width.toFloat()
                var y = headerH + lineSpacing
                while (y < summaryTop - 6f * dp) {
                    canvas.drawLine(notesLeft, y, notesRight, y, linePaint)
                    y += lineSpacing
                }

                // Ruled lines inside summary area
                var sy = summaryTop + lineSpacing
                while (sy < height - 6f * dp) {
                    canvas.drawLine(0f, sy, width.toFloat(), sy, linePaint)
                    sy += lineSpacing
                }

                // Crisp high-contrast section labels
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_SLATE_MAJOR
                    textSize = 11f * dp
                    isFakeBoldText = true
                }
                val pad = 10f * dp
                if (isRtl) {
                    labelPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("الموضوع / الاجتماع", width - pad, 22f * dp, labelPaint)
                    canvas.drawText("النقاط والأسئلة", width - pad, headerH + 18f * dp, labelPaint)
                    canvas.drawText("ملاحظات الاجتماع", cueX - pad, headerH + 18f * dp, labelPaint)
                    canvas.drawText("الملخص والقرارات", width - pad, summaryTop + 18f * dp, labelPaint)
                } else {
                    labelPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText("TOPIC / MEETING", pad, 22f * dp, labelPaint)
                    canvas.drawText("CUES / QUESTIONS", pad, headerH + 18f * dp, labelPaint)
                    canvas.drawText("MEETING NOTES", cueX + pad, headerH + 18f * dp, labelPaint)
                    canvas.drawText("SUMMARY & DECISIONS", pad, summaryTop + 18f * dp, labelPaint)
                }
            }
        }
    }
}
