package com.qalam.booxplanner.ink

import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.StrokePoint
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin geometric eraser engine supporting all 3 modes with fast bounding-box culling,
 * segment-capsule hit testing (so fast eraser sweeps never skip thin strokes), and exact
 * dirty-region reporting for localized E-Ink partial updates.
 */
object StrokeEraserEngine {

    data class BoundsBox(
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float
    ) {
        fun union(other: BoundsBox): BoundsBox = BoundsBox(
            minX = min(minX, other.minX),
            minY = min(minY, other.minY),
            maxX = max(maxX, other.maxX),
            maxY = max(maxY, other.maxY)
        )

        fun expanded(pad: Float): BoundsBox = BoundsBox(
            minX = minX - pad,
            minY = minY - pad,
            maxX = maxX + pad,
            maxY = maxY + pad
        )

        fun intersects(other: BoundsBox): Boolean =
            maxX >= other.minX && minX <= other.maxX && maxY >= other.minY && minY <= other.maxY
    }

    data class EraseResult(
        val strokes: List<InkStroke>,
        val changed: Boolean,
        val dirtyBounds: BoundsBox? = null
    )

    fun computeStrokeBounds(stroke: InkStroke, density: Float): BoundsBox? {
        val pts = stroke.points
        if (pts.isEmpty()) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in pts) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        val pad = stroke.widthDp * density * 0.9f + 4f * density
        return BoundsBox(minX - pad, minY - pad, maxX + pad, maxY + pad)
    }

    /**
     * Erases whole strokes whose segments come within [radiusPx] of (x, y).
     */
    fun eraseWholeStrokes(
        strokes: List<InkStroke>,
        x: Float,
        y: Float,
        radiusPx: Float,
        density: Float
    ): EraseResult = eraseWholeStrokesAlongSegment(strokes, x, y, x, y, radiusPx, density)

    /**
     * Erases whole strokes intersecting the swept eraser capsule from (x0, y0) to (x1, y1).
     */
    fun eraseWholeStrokesAlongSegment(
        strokes: List<InkStroke>,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        radiusPx: Float,
        density: Float,
        precomputedBounds: List<BoundsBox?>? = null
    ): EraseResult {
        if (strokes.isEmpty()) return EraseResult(strokes, false, null)
        val segBox = BoundsBox(min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1))

        var changed = false
        var dirty: BoundsBox? = null
        val kept = ArrayList<InkStroke>(strokes.size)

        for (i in strokes.indices) {
            val s = strokes[i]
            val hitR = radiusPx + s.widthDp * density * 0.5f
            val sBounds = precomputedBounds?.getOrNull(i) ?: computeStrokeBounds(s, density)
            if (sBounds != null && !sBounds.intersects(segBox.expanded(hitR))) {
                kept.add(s)
                continue
            }
            if (strokeTouchesSegment(s, x0, y0, x1, y1, hitR)) {
                changed = true
                if (sBounds != null) {
                    dirty = dirty?.union(sBounds) ?: sBounds
                }
            } else {
                kept.add(s)
            }
        }
        return EraseResult(if (changed) kept else strokes, changed, dirty)
    }

    /**
     * Regular partial eraser at a single point (x, y).
     */
    fun erasePartialPoints(
        strokes: List<InkStroke>,
        x: Float,
        y: Float,
        radiusPx: Float,
        density: Float
    ): EraseResult = erasePartialPointsAlongSegment(strokes, x, y, x, y, radiusPx, density)

    /**
     * Regular partial eraser along swept segment (x0, y0) -> (x1, y1):
     * removes points/segments touched by the eraser capsule and splits remaining continuous runs cleanly.
     */
    fun erasePartialPointsAlongSegment(
        strokes: List<InkStroke>,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        radiusPx: Float,
        density: Float,
        precomputedBounds: List<BoundsBox?>? = null
    ): EraseResult {
        if (strokes.isEmpty()) return EraseResult(strokes, false, null)
        val segBox = BoundsBox(min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1))

        var changed = false
        var dirty: BoundsBox? = null
        val output = ArrayList<InkStroke>(strokes.size + 4)

        for (i in strokes.indices) {
            val s = strokes[i]
            val hitR = radiusPx + s.widthDp * density * 0.45f
            val sBounds = precomputedBounds?.getOrNull(i) ?: computeStrokeBounds(s, density)
            if (sBounds != null && !sBounds.intersects(segBox.expanded(hitR))) {
                output.add(s)
                continue
            }

            val rSq = hitR * hitR
            val pts = s.points
            var anyHit = false
            for (k in pts.indices) {
                val pt = pts[k]
                if (distPointToSegmentSq(pt.x, pt.y, x0, y0, x1, y1) <= rSq) {
                    anyHit = true
                    break
                }
                if (k > 0) {
                    val prev = pts[k - 1]
                    if (segmentToSegmentDistSq(prev.x, prev.y, pt.x, pt.y, x0, y0, x1, y1) <= rSq) {
                        anyHit = true
                        break
                    }
                }
            }

            if (!anyHit) {
                output.add(s)
                continue
            }

            changed = true
            val pad = hitR + s.widthDp * density
            val localDirty = segBox.expanded(pad)
            dirty = dirty?.union(localDirty) ?: localDirty

            var currentRun = ArrayList<StrokePoint>()
            for (k in pts.indices) {
                val pt = pts[k]
                val ptHit = distPointToSegmentSq(pt.x, pt.y, x0, y0, x1, y1) <= rSq
                val bridgeCut = !ptHit && currentRun.isNotEmpty() &&
                    segmentToSegmentDistSq(currentRun.last().x, currentRun.last().y, pt.x, pt.y, x0, y0, x1, y1) <= rSq

                if (ptHit) {
                    if (currentRun.isNotEmpty()) {
                        output.add(s.copy(id = UUID.randomUUID().toString(), points = currentRun))
                        currentRun = ArrayList()
                    }
                } else if (bridgeCut) {
                    // Eraser sliced cleanly across the segment between prev and pt
                    output.add(s.copy(id = UUID.randomUUID().toString(), points = currentRun))
                    currentRun = ArrayList()
                    currentRun.add(pt)
                } else {
                    currentRun.add(pt)
                }
            }
            if (currentRun.isNotEmpty()) {
                output.add(s.copy(id = UUID.randomUUID().toString(), points = currentRun))
            }
        }

        return EraseResult(if (changed) output else strokes, changed, dirty)
    }

    /**
     * Selection / Lasso eraser: removes all ink inside the closed [lassoPolygon], trimming/splitting
     * strokes that cross the boundary and completely removing strokes enclosed within.
     */
    fun eraseInsideLasso(
        strokes: List<InkStroke>,
        lassoPolygon: List<Pair<Float, Float>>,
        density: Float = 1f,
        precomputedBounds: List<BoundsBox?>? = null
    ): EraseResult {
        if (strokes.isEmpty() || lassoPolygon.size < 3) return EraseResult(strokes, false, null)

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for ((px, py) in lassoPolygon) {
            if (px < minX) minX = px
            if (py < minY) minY = py
            if (px > maxX) maxX = px
            if (py > maxY) maxY = py
        }
        val lassoBox = BoundsBox(minX, minY, maxX, maxY)

        var changed = false
        var dirty: BoundsBox? = lassoBox.expanded(12f * density)
        val output = ArrayList<InkStroke>(strokes.size)

        for (i in strokes.indices) {
            val s = strokes[i]
            val sBounds = precomputedBounds?.getOrNull(i) ?: computeStrokeBounds(s, density)
            if (sBounds != null && !sBounds.intersects(lassoBox)) {
                output.add(s)
                continue
            }

            var anyInside = false
            for (pt in s.points) {
                if (pt.x in minX..maxX && pt.y in minY..maxY && isPointInPolygon(pt.x, pt.y, lassoPolygon)) {
                    anyInside = true
                    break
                }
            }
            if (!anyInside) {
                output.add(s)
                continue
            }

            changed = true
            if (sBounds != null) {
                dirty = dirty?.union(sBounds) ?: sBounds
            }
            var currentRun = ArrayList<StrokePoint>()
            for (pt in s.points) {
                val inside = pt.x in minX..maxX && pt.y in minY..maxY && isPointInPolygon(pt.x, pt.y, lassoPolygon)
                if (inside) {
                    if (currentRun.isNotEmpty()) {
                        output.add(s.copy(id = UUID.randomUUID().toString(), points = currentRun))
                        currentRun = ArrayList()
                    }
                } else {
                    currentRun.add(pt)
                }
            }
            if (currentRun.isNotEmpty()) {
                output.add(s.copy(id = UUID.randomUUID().toString(), points = currentRun))
            }
        }

        return EraseResult(if (changed) output else strokes, changed, if (changed) dirty else lassoBox.expanded(12f * density))
    }

    fun isPointInPolygon(x: Float, y: Float, polygon: List<Pair<Float, Float>>): Boolean {
        val n = polygon.size
        if (n < 3) return false
        var inside = false
        var j = n - 1
        for (i in 0 until n) {
            val (xi, yi) = polygon[i]
            val (xj, yj) = polygon[j]
            val intersects = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { it != 0f } ?: 1e-6f) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    private fun strokeTouchesSegment(
        stroke: InkStroke,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        radius: Float
    ): Boolean {
        val rSq = radius * radius
        val pts = stroke.points
        if (pts.isEmpty()) return false
        if (pts.size == 1) {
            return distPointToSegmentSq(pts[0].x, pts[0].y, x0, y0, x1, y1) <= rSq
        }
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            if (segmentToSegmentDistSq(a.x, a.y, b.x, b.y, x0, y0, x1, y1) <= rSq) {
                return true
            }
        }
        return false
    }

    fun distPointToSegmentSq(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq <= 1e-6f) {
            val dx = px - ax
            val dy = py - ay
            return dx * dx + dy * dy
        }
        val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
        val cx = ax + t * abx
        val cy = ay + t * aby
        val dx = px - cx
        val dy = py - cy
        return dx * dx + dy * dy
    }

    private fun segmentToSegmentDistSq(
        ax: Float, ay: Float, bx: Float, by: Float,
        cx: Float, cy: Float, dx: Float, dy: Float
    ): Float {
        if (segmentsIntersect(ax, ay, bx, by, cx, cy, dx, dy)) return 0f
        var best = distPointToSegmentSq(ax, ay, cx, cy, dx, dy)
        best = min(best, distPointToSegmentSq(bx, by, cx, cy, dx, dy))
        best = min(best, distPointToSegmentSq(cx, cy, ax, ay, bx, by))
        best = min(best, distPointToSegmentSq(dx, dy, ax, ay, bx, by))
        return best
    }

    private fun segmentsIntersect(
        ax: Float, ay: Float, bx: Float, by: Float,
        cx: Float, cy: Float, dx: Float, dy: Float
    ): Boolean {
        val d1 = cross(cx, cy, dx, dy, ax, ay)
        val d2 = cross(cx, cy, dx, dy, bx, by)
        val d3 = cross(ax, ay, bx, by, cx, cy)
        val d4 = cross(ax, ay, bx, by, dx, dy)
        return ((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) &&
            ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
    }

    private fun cross(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float): Float =
        (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
}
