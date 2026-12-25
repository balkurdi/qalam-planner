package com.qalam.booxplanner.data

import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.PenTool
import com.qalam.booxplanner.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeSerializerTest {

    @Test
    fun serializeAndDeserializeRoundTripsAllToolsAccurately() {
        val original = listOf(
            InkStroke(
                id = "stroke_pen_1",
                tool = PenTool.PEN,
                colorInt = 0xFF111111.toInt(),
                widthDp = 3.0f,
                points = listOf(
                    StrokePoint(12.34f, 45.67f, 0.42f, 0f),
                    StrokePoint(18.9f, 52.1f, 0.78f, 0f)
                )
            ),
            InkStroke(
                id = "stroke_qalam_2",
                tool = PenTool.QALAM,
                colorInt = 0xFF1B365D.toInt(),
                widthDp = 6.8f,
                points = listOf(
                    StrokePoint(100.0f, 200.5f, 0.9f, 0.35f)
                )
            ),
            InkStroke(
                id = "stroke_hl_3",
                tool = PenTool.HIGHLIGHTER,
                colorInt = 0xFFFFEE58.toInt(),
                widthDp = 18.0f,
                points = listOf(
                    StrokePoint(10f, 10f, 0.5f),
                    StrokePoint(250f, 10f, 0.5f)
                )
            )
        )

        val json = StrokeSerializer.serialize(original)
        val restored = StrokeSerializer.deserialize(json)

        assertEquals(3, restored.size)
        assertEquals(PenTool.PEN, restored[0].tool)
        assertEquals(0xFF111111.toInt(), restored[0].colorInt)
        assertEquals(3.0f, restored[0].widthDp, 0.02f)
        assertEquals(2, restored[0].points.size)
        assertEquals(12.3f, restored[0].points[0].x, 0.1f)
        assertEquals(45.7f, restored[0].points[0].y, 0.1f)
        assertEquals(0.42f, restored[0].points[0].pressure, 0.02f)

        assertEquals(PenTool.QALAM, restored[1].tool)
        assertEquals(0.35f, restored[1].points[0].tilt, 0.02f)

        assertEquals(PenTool.HIGHLIGHTER, restored[2].tool)
        assertEquals(18.0f, restored[2].widthDp, 0.02f)
    }

    @Test
    fun handlesEmptyAndCorruptJsonSafely() {
        assertEquals("[]", StrokeSerializer.serialize(emptyList()))
        assertTrue(StrokeSerializer.deserialize("").isEmpty())
        assertTrue(StrokeSerializer.deserialize(null).isEmpty())
        assertTrue(StrokeSerializer.deserialize("not valid json {{{").isEmpty())
    }
}
