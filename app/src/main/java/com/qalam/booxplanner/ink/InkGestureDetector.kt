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

    enum class StandaloneSignal {
        NONE,
        CHECKMARK,
        SQUARE,
        STAR,
        CIRCLE,
        SLASH_TR_BL
    }

    /**
     * Detects standalone quick pen signals drawn anywhere on the canvas:
     * - [StandaloneSignal.CHECKMARK]: crisp ✓ gesture
     * - [StandaloneSignal.SQUARE]: closed 4-sided box □ (creates a task checkbox at drawn location)
     * - [StandaloneSignal.STAR]: 5-point star ★ (opens Appointments popup)
     * - [StandaloneSignal.CIRCLE]: closed round loop ○ (combined with following TR->BL slash = not done)
     * - [StandaloneSignal.SLASH_TR_BL]: straight diagonal line from top-right to bottom-left (╱)
     */
    fun detectStandaloneSignal(points: List<StrokePoint>, density: Float = 1f): StandaloneSignal {
        if (points.size < 4) return StandaloneSignal.NONE
        val dp = density.coerceAtLeast(1f)
        val bounds = computeBounds(points) ?: return StandaloneSignal.NONE
        val diag = bounds.diagonal
        if (diag < 16f * dp || diag > 160f * dp) return StandaloneSignal.NONE

        val first = points.first()
        val last = points.last()
        val endDist = hypot(last.x - first.x, last.y - first.y)
        val pathLen = computePathLength(points)
        val isClosed = endDist <= max(18f * dp, diag * 0.34f) && pathLen >= diag * 2.1f

        // 1. Check for straight diagonal slash from TOP-RIGHT to BOTTOM-LEFT (╱)
        if (!isClosed && pathLen > 0f) {
            val straightness = endDist / pathLen
            val dxSigned = last.x - first.x
            val dySigned = last.y - first.y
            // Top-right -> bottom-left: dx < 0, dy > 0
            // (Also accept reverse if user drew bottom-left -> top-right? User explicitly said TR -> BL,
            //  let's match TR -> BL cleanly with strict direction check.)
            if (straightness >= 0.88f && dxSigned <= -8f * dp && dySigned >= 8f * dp) {
                val slope = abs(dySigned) / abs(dxSigned).coerceAtLeast(1f)
                if (slope in 0.45f..2.4f && endDist in (12f * dp)..(110f * dp)) {
                    return StandaloneSignal.SLASH_TR_BL
                }
            }
        }

        // 2. Closed shapes: Star (★), Square (□), Circle (○)
        if (isClosed && bounds.width >= 14f * dp && bounds.height >= 14f * dp) {
            val aspect = bounds.width / bounds.height.coerceAtLeast(1f)
            if (aspect in 0.55f..1.85f) {
                val corners = countSharpCorners(points, dp, minAngleDeg = 42.0)
                val radialCv = computeRadialVariance(points, bounds.centerX, bounds.centerY)

                // Star: high radial variation (spikes vs inner valleys) and/or >= 5 sharp turns
                if (corners >= 5 && pathLen >= diag * 2.3f && radialCv >= 0.22f) {
                    return StandaloneSignal.STAR
                }

                // Square: ~4 corners (3..5), flatter edges, moderate radial variance
                if (corners in 3..5 && radialCv in 0.08f..0.28f && hasAxisAlignedEdges(points, dp)) {
                    return StandaloneSignal.SQUARE
                }

                // Circle: smooth loop with low radial variance and few sharp corners
                if (radialCv <= 0.16f && corners <= 2) {
                    return StandaloneSignal.CIRCLE
                }
            }
        }

        // 3. Standalone Checkmark (✓): short down-right stroke followed by longer up-right stroke
        if (!isClosed && diag in (18f * dp)..(125f * dp)) {
            var bottomIdx = 0
            var maxY = points[0].y
            for (i in 1 until points.size) {
                if (points[i].y > maxY) {
                    maxY = points[i].y
                    bottomIdx = i
                }
            }
            if (bottomIdx in 1 until points.lastIndex) {
                val bottom = points[bottomIdx]
                val downDy = bottom.y - first.y
                val downDx = bottom.x - first.x
                val upDy = bottom.y - last.y
                val upDx = last.x - bottom.x
                // Classic ✓: down-right (or slight down), then distinctly longer up-right
                if (downDy >= 6f * dp && upDy >= downDy * 1.15f && upDy >= 12f * dp &&
                    upDx >= 8f * dp && downDx >= -4f * dp
                ) {
                    val leg1Len = computePathLength(points.subList(0, bottomIdx + 1))
                    val leg2Len = computePathLength(points.subList(bottomIdx, points.size))
                    val leg1Straight = hypot(bottom.x - first.x, bottom.y - first.y) / leg1Len.coerceAtLeast(1f)
                    val leg2Straight = hypot(last.x - bottom.x, last.y - bottom.y) / leg2Len.coerceAtLeast(1f)
                    if (leg1Straight >= 0.80f && leg2Straight >= 0.82f) {
                        return StandaloneSignal.CHECKMARK
                    }
                }
            }
        }

        return StandaloneSignal.NONE
    }

    /**
     * Returns true when [slashPoints] is a top-right to bottom-left diagonal line drawn across
     * the inside of [circlePoints] (meaning "task not done yet" / ⊘).
     */
    fun isCircleFollowedBySlashTrBl(
        circlePoints: List<StrokePoint>,
        slashPoints: List<StrokePoint>,
        density: Float = 1f
    ): Boolean {
        val dp = density.coerceAtLeast(1f)
        if (detectStandaloneSignal(circlePoints, dp) != StandaloneSignal.CIRCLE) return false
        if (detectStandaloneSignal(slashPoints, dp) != StandaloneSignal.SLASH_TR_BL) return false
        val cb = computeBounds(circlePoints) ?: return false
        val sb = computeBounds(slashPoints) ?: return false
        val pad = 10f * dp
        return sb.centerX in (cb.minX - pad)..(cb.maxX + pad) &&
            sb.centerY in (cb.minY - pad)..(cb.maxY + pad) &&
            sb.diagonal <= cb.diagonal * 1.45f
    }

    /**
     * Returns true when the last 4 strokes form a compact hashtag (#):
     * 2 roughly vertical strokes + 2 roughly horizontal strokes overlapping in the same small box.
     */
    fun isHashtagCluster(lastFourStrokes: List<List<StrokePoint>>, density: Float = 1f): Boolean {
        if (lastFourStrokes.size != 4) return false
        val dp = density.coerceAtLeast(1f)
        var verticals = 0
        var horizontals = 0
        var uMinX = Float.MAX_VALUE
        var uMinY = Float.MAX_VALUE
        var uMaxX = -Float.MAX_VALUE
        var uMaxY = -Float.MAX_VALUE

        for (pts in lastFourStrokes) {
            if (pts.size < 2) return false
            val b = computeBounds(pts) ?: return false
            val first = pts.first()
            val last = pts.last()
            val dx = abs(last.x - first.x)
            val dy = abs(last.y - first.y)
            val endDist = hypot(dx, dy)
            val pathLen = computePathLength(pts)
            if (pathLen <= 0f || endDist / pathLen < 0.78f) return false
            if (endDist < 12f * dp || endDist > 110f * dp) return false

            when {
                dy > dx * 1.6f -> verticals++
                dx > dy * 1.6f -> horizontals++
                else -> return false
            }
            uMinX = min(uMinX, b.minX)
            uMinY = min(uMinY, b.minY)
            uMaxX = max(uMaxX, b.maxX)
            uMaxY = max(uMaxY, b.maxY)
        }

        if (verticals != 2 || horizontals != 2) return false
        val uw = uMaxX - uMinX
        val uh = uMaxY - uMinY
        return uw in (16f * dp)..(130f * dp) && uh in (16f * dp)..(130f * dp)
    }

    private fun computePathLength(points: List<StrokePoint>): Float {
        var len = 0f
        for (i in 1 until points.size) {
            len += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        return len
    }

    private fun computeRadialVariance(points: List<StrokePoint>, cx: Float, cy: Float): Float {
        if (points.isEmpty()) return 0f
        val radii = FloatArray(points.size)
        var sum = 0f
        for (i in points.indices) {
            val r = hypot(points[i].x - cx, points[i].y - cy)
            radii[i] = r
            sum += r
        }
        val mean = sum / points.size
        if (mean <= 1e-3f) return 0f
        var sq = 0f
        for (r in radii) {
            val d = r - mean
            sq += d * d
        }
        return kotlin.math.sqrt(sq / points.size) / mean
    }

    private fun countSharpCorners(points: List<StrokePoint>, dp: Float, minAngleDeg: Double): Int {
        val step = 7f * dp
        val sampled = ArrayList<StrokePoint>()
        sampled.add(points[0])
        for (i in 1 until points.size) {
            val prev = sampled.last()
            val cur = points[i]
            if (hypot(cur.x - prev.x, cur.y - prev.y) >= step) {
                sampled.add(cur)
            }
        }
        if (sampled.size < 4) return 0
        val cosThreshold = kotlin.math.cos(Math.toRadians(minAngleDeg))
        var corners = 0
        var lastCornerIdx = -2
        for (i in 1 until sampled.lastIndex) {
            val v1x = sampled[i].x - sampled[i - 1].x
            val v1y = sampled[i].y - sampled[i - 1].y
            val v2x = sampled[i + 1].x - sampled[i].x
            val v2y = sampled[i + 1].y - sampled[i].y
            val m1 = hypot(v1x, v1y)
            val m2 = hypot(v2x, v2y)
            if (m1 < 1f || m2 < 1f) continue
            val dot = (v1x * v2x + v1y * v2y) / (m1 * m2)
            // Forward vectors: dot≈1 means straight line; dot < cos(minAngleDeg) means a turn >= minAngleDeg
            if (dot < cosThreshold && i - lastCornerIdx >= 2) {
                corners++
                lastCornerIdx = i
            }
        }
        return corners
    }

    private fun hasAxisAlignedEdges(points: List<StrokePoint>, dp: Float): Boolean {
        var horizCount = 0
        var vertCount = 0
        val minSeg = 4f * dp
        var prev = points[0]
        for (i in 1 until points.size) {
            val cur = points[i]
            val dx = abs(cur.x - prev.x)
            val dy = abs(cur.y - prev.y)
            if (hypot(dx, dy) < minSeg) continue
            if (dx > dy * 2.0f) horizCount++
            else if (dy > dx * 2.0f) vertCount++
            prev = cur
        }
        return horizCount >= 2 && vertCount >= 2
    }
}
