package com.qalam.booxplanner.ink

import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.StrokePoint
import java.util.UUID

/**
 * Pure Kotlin geometric eraser engine supporting all 3 modes:
 * 1. REGULAR — erases only touched points/segments within the eraser circle, splitting strokes cleanly.
 * 2. STROKE — deletes any entire stroke touched by the eraser.
 * 3. SELECTION — erases everything inside a freeform lasso polygon (ray-casting point-in-polygon).
 */
object StrokeEraserEngine {

    data class EraseResult(
        val strokes: List<InkStroke>,
        val changed: Boolean
    )

    /**
     * Erases whole strokes whose points come within [radiusPx] of (x, y).
     */
    fun eraseWholeStrokes(
        strokes: List<InkStroke>,
        x: Float,
        y: Float,
        radiusPx: Float,
        density: Float
    ): EraseResult {
        if (strokes.isEmpty()) return EraseResult(strokes, false)
        var changed = false
        val kept = ArrayList<InkStroke>(strokes.size)
        for (s in strokes) {
            val hitR = radiusPx + s.widthDp * density * 0.5f
            if (strokeTouchesCircle(s, x, y, hitR)) {
                changed = true
            } else {
                kept.add(s)
            }
        }
        return EraseResult(if (changed) kept else strokes, changed)
    }

    /**
     * Regular partial eraser: removes only the points inside the eraser circle and splits
     * remaining continuous segments into separate clean strokes.
     */
    fun erasePartialPoints(
        strokes: List<InkStroke>,
        x: Float,
        y: Float,
        radiusPx: Float,
        density: Float
    ): EraseResult {
        if (strokes.isEmpty()) return EraseResult(strokes, false)
        var changed = false
        val output = ArrayList<InkStroke>(strokes.size + 4)

        for (s in strokes) {
            val hitR = radiusPx + s.widthDp * density * 0.45f
            val rSq = hitR * hitR

            // Quick reject if no point hits
            var anyHit = false
            for (pt in s.points) {
                val dx = pt.x - x
                val dy = pt.y - y
                if (dx * dx + dy * dy <= rSq) {
                    anyHit = true
                    break
                }
            }
            if (!anyHit) {
                output.add(s)
                continue
            }

            changed = true
            var currentRun = ArrayList<StrokePoint>()
            for (pt in s.points) {
                val dx = pt.x - x
                val dy = pt.y - y
                if (dx * dx + dy * dy <= rSq) {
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

        return EraseResult(if (changed) output else strokes, changed)
    }

    /**
     * Selection / Lasso eraser: removes all ink inside the closed [lassoPolygon], trimming/splitting
     * strokes that cross the boundary and completely removing strokes enclosed within.
     */
    fun eraseInsideLasso(
        strokes: List<InkStroke>,
        lassoPolygon: List<Pair<Float, Float>>
    ): EraseResult {
        if (strokes.isEmpty() || lassoPolygon.size < 3) return EraseResult(strokes, false)

        // Precompute lasso bounding box for fast rejection
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        for ((px, py) in lassoPolygon) {
            if (px < minX) minX = px
            if (py < minY) minY = py
            if (px > maxX) maxX = px
            if (py > maxY) maxY = py
        }

        var changed = false
        val output = ArrayList<InkStroke>(strokes.size)

        for (s in strokes) {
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

        return EraseResult(if (changed) output else strokes, changed)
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

    private fun strokeTouchesCircle(stroke: InkStroke, x: Float, y: Float, radius: Float): Boolean {
        val rSq = radius * radius
        for (pt in stroke.points) {
            val dx = pt.x - x
            val dy = pt.y - y
            if (dx * dx + dy * dy <= rSq) return true
        }
        return false
    }
}
