package com.qalam.booxplanner.ink

import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.PenTool
import com.qalam.booxplanner.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeEraserEngineTest {

    private fun lineStroke(id: String, y: Float, xs: List<Float>): InkStroke {
        return InkStroke(
            id = id,
            tool = PenTool.PEN,
            colorInt = 0xFF000000.toInt(),
            widthDp = 2.0f,
            points = xs.map { x -> StrokePoint(x = x, y = y, pressure = 0.5f) }
        )
    }

    @Test
    fun regularEraserSplitsStrokeAndKeepsUntouchedEnds() {
        val stroke = lineStroke("s1", 50f, (0..10).map { it * 10f })
        val untouched = lineStroke("s2", 200f, listOf(0f, 50f, 100f))

        val result = StrokeEraserEngine.erasePartialPoints(
            strokes = listOf(stroke, untouched),
            x = 50f,
            y = 50f,
            radiusPx = 15f,
            density = 1f
        )

        assertTrue(result.changed)
        assertNotNull(result.dirtyBounds)
        assertEquals(3, result.strokes.size)
        assertEquals(listOf(0f, 10f, 20f, 30f), result.strokes[0].points.map { it.x })
        assertEquals(listOf(70f, 80f, 90f, 100f), result.strokes[1].points.map { it.x })
        assertEquals("s2", result.strokes[2].id)
    }

    @Test
    fun fastSweptEraserSlicesSparseLongSegmentWithoutSkipping() {
        // Sparse 2-point horizontal stroke from x=0 to x=200 at y=100
        val sparse = lineStroke("sparse", 100f, listOf(0f, 200f))
        // Vertical fast swipe from (100, 50) to (100, 150) crossing the middle
        val partialRes = StrokeEraserEngine.erasePartialPointsAlongSegment(
            strokes = listOf(sparse),
            x0 = 100f, y0 = 50f,
            x1 = 100f, y1 = 150f,
            radiusPx = 8f,
            density = 1f
        )
        assertTrue(partialRes.changed)
        assertEquals(2, partialRes.strokes.size)

        val wholeRes = StrokeEraserEngine.eraseWholeStrokesAlongSegment(
            strokes = listOf(sparse),
            x0 = 100f, y0 = 50f,
            x1 = 100f, y1 = 150f,
            radiusPx = 8f,
            density = 1f
        )
        assertTrue(wholeRes.changed)
        assertEquals(0, wholeRes.strokes.size)
    }

    @Test
    fun wholeStrokeEraserRemovesTouchedStrokeAndPreservesOthers() {
        val hit = lineStroke("hit", 50f, listOf(10f, 50f, 90f))
        val keep = lineStroke("keep", 150f, listOf(10f, 50f, 90f))

        val result = StrokeEraserEngine.eraseWholeStrokes(
            strokes = listOf(hit, keep),
            x = 50f,
            y = 52f,
            radiusPx = 10f,
            density = 1f
        )

        assertTrue(result.changed)
        assertNotNull(result.dirtyBounds)
        assertEquals(1, result.strokes.size)
        assertEquals("keep", result.strokes[0].id)
    }

    @Test
    fun selectionLassoErasesInsidePolygonAndSplitsCrossingStroke() {
        val fullyInside = lineStroke("inside", 50f, listOf(40f, 50f, 60f))
        val crossing = lineStroke("cross", 50f, listOf(10f, 20f, 50f, 80f, 90f))
        val outside = lineStroke("outside", 150f, listOf(40f, 50f, 60f))

        val lasso = listOf(
            30f to 30f,
            70f to 30f,
            70f to 70f,
            30f to 70f
        )

        val result = StrokeEraserEngine.eraseInsideLasso(
            strokes = listOf(fullyInside, crossing, outside),
            lassoPolygon = lasso
        )

        assertTrue(result.changed)
        assertNotNull(result.dirtyBounds)
        assertEquals(3, result.strokes.size)
        assertEquals(listOf(10f, 20f), result.strokes[0].points.map { it.x })
        assertEquals(listOf(80f, 90f), result.strokes[1].points.map { it.x })
        assertEquals("outside", result.strokes[2].id)
    }

    @Test
    fun eraserReturnsUnchangedWhenNothingHit() {
        val stroke = lineStroke("s1", 50f, listOf(10f, 20f, 30f))
        val r1 = StrokeEraserEngine.erasePartialPoints(listOf(stroke), 300f, 300f, 10f, 1f)
        val r2 = StrokeEraserEngine.eraseWholeStrokes(listOf(stroke), 300f, 300f, 10f, 1f)
        val r3 = StrokeEraserEngine.eraseInsideLasso(
            listOf(stroke),
            listOf(200f to 200f, 250f to 200f, 250f to 250f, 200f to 250f)
        )
        assertFalse(r1.changed)
        assertFalse(r2.changed)
        assertFalse(r3.changed)
    }
}
