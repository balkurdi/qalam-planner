package com.qalam.booxplanner

import com.qalam.booxplanner.ink.InkGestureDetector
import com.qalam.booxplanner.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class V18GesturesTest {

    @Test
    fun detectsStandaloneCheckmark() {
        val pts = listOf(
            StrokePoint(10f, 30f),
            StrokePoint(15f, 37f),
            StrokePoint(20f, 44f),
            StrokePoint(28f, 30f),
            StrokePoint(36f, 16f),
            StrokePoint(44f, 4f)
        )
        assertEquals(
            InkGestureDetector.StandaloneSignal.CHECKMARK,
            InkGestureDetector.detectStandaloneSignal(pts, density = 1f)
        )
    }

    @Test
    fun detectsSquareShape() {
        val pts = buildList {
            for (x in 10..50 step 5) add(StrokePoint(x.toFloat(), 10f))
            for (y in 15..50 step 5) add(StrokePoint(50f, y.toFloat()))
            for (x in 45 downTo 10 step 5) add(StrokePoint(x.toFloat(), 50f))
            for (y in 45 downTo 10 step 5) add(StrokePoint(10f, y.toFloat()))
        }
        assertEquals(
            InkGestureDetector.StandaloneSignal.SQUARE,
            InkGestureDetector.detectStandaloneSignal(pts, density = 1f)
        )
    }

    @Test
    fun detectsStarShape() {
        val cx = 60f
        val cy = 60f
        val outerR = 32f
        val innerR = 12f
        val vertices = (0 until 10).map { i ->
            val r = if (i % 2 == 0) outerR else innerR
            val angle = Math.toRadians(i * 36.0 - 90.0)
            (cx + (r * cos(angle)).toFloat()) to (cy + (r * sin(angle)).toFloat())
        }
        val pts = buildList {
            for (i in 0 until vertices.size) {
                val (x0, y0) = vertices[i]
                val (x1, y1) = vertices[(i + 1) % vertices.size]
                for (step in 0 until 4) {
                    val t = step / 4f
                    add(StrokePoint(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t))
                }
            }
            add(StrokePoint(vertices[0].first, vertices[0].second))
        }
        assertEquals(
            InkGestureDetector.StandaloneSignal.STAR,
            InkGestureDetector.detectStandaloneSignal(pts, density = 1f)
        )
    }

    @Test
    fun detectsCircleFollowedByTopRightToBottomLeftSlash() {
        val circle = (0..24).map { i ->
            val angle = Math.toRadians(i * 15.0)
            StrokePoint(50f + (20f * cos(angle)).toFloat(), 50f + (20f * sin(angle)).toFloat())
        }
        val slash = listOf(
            StrokePoint(64f, 36f),
            StrokePoint(57f, 43f),
            StrokePoint(50f, 50f),
            StrokePoint(43f, 57f),
            StrokePoint(36f, 64f)
        )
        assertEquals(
            InkGestureDetector.StandaloneSignal.CIRCLE,
            InkGestureDetector.detectStandaloneSignal(circle, density = 1f)
        )
        assertEquals(
            InkGestureDetector.StandaloneSignal.SLASH_TR_BL,
            InkGestureDetector.detectStandaloneSignal(slash, density = 1f)
        )
        assertTrue(InkGestureDetector.isCircleFollowedBySlashTrBl(circle, slash, density = 1f))
    }

    @Test
    fun detectsHashtagCluster() {
        val v1 = listOf(StrokePoint(25f, 10f), StrokePoint(25f, 50f))
        val v2 = listOf(StrokePoint(42f, 10f), StrokePoint(42f, 50f))
        val h1 = listOf(StrokePoint(12f, 22f), StrokePoint(54f, 22f))
        val h2 = listOf(StrokePoint(12f, 38f), StrokePoint(54f, 38f))
        assertTrue(InkGestureDetector.isHashtagCluster(listOf(v1, v2, h1, h2), density = 1f))
    }
}
