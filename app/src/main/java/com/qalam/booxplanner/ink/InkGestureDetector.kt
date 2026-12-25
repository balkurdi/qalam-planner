package com.qalam.booxplanner.ink

import com.qalam.booxplanner.model.StrokePoint
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure JVM-testable gesture detector for BOOX stylus handwriting:
 * 1. Scribble-to-Erase (`التعرف التلقائي على الشخبطة المتعرجة للمسح`): detects compact rapid
 *    back-and-forth zigzag strokes over existing ink.
 * 2. Quick Pen Task Signals (`إشارات القلم السريع`): detects a checkmark (✓) to complete a
 *    nearby task box, or a diagonal forward slash (/) to carry a task box forward to tomorrow.
 */
object InkGestureDetector {

    enum class QuickTaskSignal {
        NONE,
        CHECK_DONE,
        SLASH_CARRY_TOMORROW
    }

    data class Bounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
        val width: Float get() = max(0f, maxX - minX)
        val height: Float get() = max(0f, maxY - minY)
        val diagonal: Float get() = hypot(width, height)
        val centerX: Float get() = (minX + maxX) * 0.5f
        val centerY: Float get() = (minY + maxY) * 0.5f
    }

    fun computeBounds(points: List<StrokePoint>): Bounds? {
        if (points.isEmpty()) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        return Bounds(minX, minY, maxX, maxY)
    }

    /**
     * Returns true when [points] represents a deliberate scribble-to-erase zigzag stroke
     * (>= 4 horizontal or vertical direction reversals, high path-length / diagonal ratio).
     */
    fun isScribbleErase(points: List<StrokePoint>, density: Float = 1f): Boolean {
        if (points.size < 10) return false
        val dp = density.coerceAtLeast(1f)
        val bounds = computeBounds(points) ?: return false
        if (bounds.width < 22f * dp && bounds.height < 22f * dp) return false
        if (bounds.diagonal < 26f * dp) return false

        var pathLen = 0f
        var xReversals = 0
        var yReversals = 0
        var lastDirX = 0
        var lastDirY = 0
        val minStep = 4.5f * dp

        var prev = points[0]
        for (i in 1 until points.size) {
            val cur = points[i]
            val dx = cur.x - prev.x
            val dy = cur.y - prev.y
            val seg = hypot(dx, dy)
            if (seg < minStep) continue
            pathLen += seg

            val dirX = if (abs(dx) >= minStep * 0.65f) (if (dx > 0f) 1 else -1) else 0
            val dirY = if (abs(dy) >= minStep * 0.65f) (if (dy > 0f) 1 else -1) else 0

            if (dirX != 0) {
                if (lastDirX != 0 && dirX != lastDirX) xReversals++
                lastDirX = dirX
            }
            if (dirY != 0) {
                if (lastDirY != 0 && dirY != lastDirY) yReversals++
                lastDirY = dirY
            }
            prev = cur
        }

        val maxReversals = max(xReversals, yReversals)
        val totalReversals = xReversals + yReversals
        val densityRatio = pathLen / bounds.diagonal.coerceAtLeast(1f)
        val endDist = hypot(points.last().x - points.first().x, points.last().y - points.first().y)

        return (maxReversals >= 4 || totalReversals >= 6) &&
            densityRatio >= 3.0f &&
            pathLen >= 130f * dp &&
            endDist <= bounds.diagonal * 1.1f
    }

    /**
     * Detects quick task gestures drawn directly over/near a task checkbox:
     * - Checkmark (✓): short downward segment followed by longer upward-right segment
     * - Slash (/): single clean diagonal stroke crossing a box
     */
    fun detectQuickTaskSignal(points: List<StrokePoint>, density: Float = 1f): QuickTaskSignal {
        if (points.size < 3) return QuickTaskSignal.NONE
        val dp = density.coerceAtLeast(1f)
        val bounds = computeBounds(points) ?: return QuickTaskSignal.NONE
        if (bounds.diagonal < 10f * dp || bounds.diagonal > 110f * dp) return QuickTaskSignal.NONE

        // Find lowest point (largest y) for checkmark vertex detection
        var bottomIdx = 0
        var maxY = points[0].y
        for (i in 1 until points.size) {
            if (points[i].y > maxY) {
                maxY = points[i].y
                bottomIdx = i
            }
        }
        val first = points.first()
        val last = points.last()
        val bottom = points[bottomIdx]

        if (bottomIdx in 1 until points.lastIndex) {
            val downDy = bottom.y - first.y
            val upDy = bottom.y - last.y
            val totalDx = last.x - first.x
            if (downDy >= 6f * dp && upDy >= 10f * dp && abs(totalDx) >= 8f * dp) {
                return QuickTaskSignal.CHECK_DONE
            }
        }

        // Single clean diagonal slash across the checkbox
        var pathLen = 0f
        for (i in 1 until points.size) {
            pathLen += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        val endDist = hypot(last.x - first.x, last.y - first.y)
        val straightness = if (pathLen > 0f) endDist / pathLen else 0f
        val dx = abs(last.x - first.x)
        val dy = abs(last.y - first.y)
        if (straightness > 0.85f && endDist in (12f * dp)..(85f * dp) && dx > 5f * dp && dy > 5f * dp) {
            val slope = dy / dx.coerceAtLeast(1f)
            if (slope in 0.45f..2.6f) {
                return QuickTaskSignal.SLASH_CARRY_TOMORROW
            }
        }
        return QuickTaskSignal.NONE
    }
}
