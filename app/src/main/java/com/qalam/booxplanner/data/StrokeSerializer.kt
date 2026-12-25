package com.qalam.booxplanner.data

import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.PenTool
import com.qalam.booxplanner.model.StrokePoint
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

object StrokeSerializer {

    fun serialize(strokes: List<InkStroke>): String {
        if (strokes.isEmpty()) return "[]"
        val arr = JSONArray()
        for (stroke in strokes) {
            val obj = JSONObject()
            obj.put("id", stroke.id)
            obj.put("t", stroke.tool.name)
            obj.put("c", stroke.colorInt)
            obj.put("w", round2(stroke.widthDp))
            val pts = JSONArray()
            for (pt in stroke.points) {
                val pArr = JSONArray()
                pArr.put(round1(pt.x))
                pArr.put(round1(pt.y))
                pArr.put(round2(pt.pressure))
                if (pt.tilt != 0f) {
                    pArr.put(round2(pt.tilt))
                }
                pts.put(pArr)
            }
            obj.put("p", pts)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserialize(json: String?): List<InkStroke> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val result = ArrayList<InkStroke>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "s_$i")
                val toolName = obj.optString("t", PenTool.PEN.name)
                val tool = runCatching { PenTool.valueOf(toolName) }.getOrDefault(PenTool.PEN)
                val colorInt = obj.optInt("c", 0xFF111111.toInt())
                val widthDp = obj.optDouble("w", 2.8).toFloat()
                val ptsArr = obj.optJSONArray("p") ?: continue
                val points = ArrayList<StrokePoint>(ptsArr.length())
                for (j in 0 until ptsArr.length()) {
                    val pArr = ptsArr.optJSONArray(j) ?: continue
                    if (pArr.length() < 2) continue
                    val x = pArr.optDouble(0, 0.0).toFloat()
                    val y = pArr.optDouble(1, 0.0).toFloat()
                    val pressure = if (pArr.length() >= 3) pArr.optDouble(2, 0.5).toFloat() else 0.5f
                    val tilt = if (pArr.length() >= 4) pArr.optDouble(3, 0.0).toFloat() else 0f
                    points.add(StrokePoint(x = x, y = y, pressure = pressure, tilt = tilt))
                }
                if (points.isNotEmpty()) {
                    result.add(
                        InkStroke(
                            id = id,
                            tool = tool,
                            colorInt = colorInt,
                            widthDp = widthDp,
                            points = points
                        )
                    )
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun round1(v: Float): Double = (v * 10f).roundToInt() / 10.0
    private fun round2(v: Float): Double = (v * 100f).roundToInt() / 100.0
}
