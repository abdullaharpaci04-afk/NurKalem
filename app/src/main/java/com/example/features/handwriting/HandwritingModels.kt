package com.example.features.handwriting

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class PenNibType(
    val labelTr: String,
    val defaultWidthDp: Float,
    val alpha: Float,
    val supportsCalligraphyAngle: Boolean = false
) {
    FOUNTAIN("Dolma Kalem", 4.5f, 1.0f, true),
    BALLPOINT("Tükenmez", 3.2f, 1.0f, false),
    CALLIGRAPHY("Hat Kalemi", 8.0f, 0.96f, true),
    PENCIL("Kurşun Kalem", 3.8f, 0.72f, false),
    HIGHLIGHTER("Fosforlu", 18.0f, 0.32f, false),
    ERASER("Silgi", 22.0f, 1.0f, false)
}

enum class PaperTemplate(val labelTr: String) {
    BLANK("Boş Kağıt"),
    RULED("Çizgili"),
    DOTTED("Noktalı"),
    GRID("Kareli"),
    RISALE_MARGIN("Mütalaa Kenarlı")
}

data class InkPalette(
    val nameTr: String,
    val colors: List<Long>
)

val CuratedInkPalettes = listOf(
    InkPalette(
        nameTr = "Osmanlı Mürekkep",
        colors = listOf(
            0xFF1C211E, // İs Siyahı
            0xFF125B50, // Zümrüt Yeşil
            0xFF8F2D3A, // Risale Bordo
            0xFFB87D2E, // Antik Altın
            0xFF1D4E89, // Çini Lacivert
            0xFF5D4037  // Sepya Kahve
        )
    ),
    InkPalette(
        nameTr = "Modern Akademik",
        colors = listOf(
            0xFF0F172A,
            0xFF2563EB,
            0xFFDC2626,
            0xFF16A34A,
            0xFF7C3AED,
            0xFFEA580C
        )
    ),
    InkPalette(
        nameTr = "Fosforlu Vurgu",
        colors = listOf(
            0xFFFACC15, // Sarı
            0xFF4ADE80, // Yeşil
            0xFF38BDF8, // Mavi
            0xFFFB7185, // Gül
            0xFFC084FC, // Mor
            0xFFFB923C  // Turuncu
        )
    )
)

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 0.5f,
    val tilt: Float = 0f
)

data class HandwritingStroke(
    val nib: PenNibType,
    val colorArgb: Long,
    val baseWidth: Float,
    val points: List<StrokePoint>
) {
    fun composeColor(): Color = Color(colorArgb)
}

object HandwritingSerializer {
    fun encode(strokes: List<HandwritingStroke>): String {
        if (strokes.isEmpty()) return ""
        val root = JSONArray()
        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            val obj = JSONObject()
            obj.put("n", stroke.nib.name)
            obj.put("c", stroke.colorArgb)
            obj.put("w", stroke.baseWidth.toDouble())
            val pts = JSONArray()
            for (pt in stroke.points) {
                pts.put(
                    JSONArray().apply {
                        put(Math.round(pt.x * 10.0) / 10.0)
                        put(Math.round(pt.y * 10.0) / 10.0)
                        put(Math.round(pt.pressure * 100.0) / 100.0)
                    }
                )
            }
            obj.put("p", pts)
            root.put(obj)
        }
        return root.toString()
    }

    fun decode(json: String): List<HandwritingStroke> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val result = ArrayList<HandwritingStroke>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val nib = PenNibType.entries.firstOrNull { it.name == obj.optString("n") }
                    ?: PenNibType.FOUNTAIN
                val colorArgb = obj.optLong("c", 0xFF1C211E)
                val baseWidth = obj.optDouble("w", 4.0).toFloat()
                val ptsArr = obj.optJSONArray("p") ?: continue
                val points = ArrayList<StrokePoint>(ptsArr.length())
                for (j in 0 until ptsArr.length()) {
                    val p = ptsArr.optJSONArray(j) ?: continue
                    if (p.length() >= 2) {
                        points.add(
                            StrokePoint(
                                x = p.optDouble(0, 0.0).toFloat(),
                                y = p.optDouble(1, 0.0).toFloat(),
                                pressure = p.optDouble(2, 0.5).toFloat()
                            )
                        )
                    }
                }
                if (points.isNotEmpty()) {
                    result.add(HandwritingStroke(nib, colorArgb, baseWidth, points))
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
