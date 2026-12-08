package com.example.features.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.example.features.handwriting.HandwritingSerializer
import com.example.features.handwriting.HandwritingStroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class PdfPageMarkup(
    val pageIndex: Int,
    val strokes: List<HandwritingStroke> = emptyList(),
    val stickyNotes: List<String> = emptyList()
)

object PdfMarkupSerializer {
    fun encode(map: Map<Int, PdfPageMarkup>): String {
        if (map.isEmpty()) return ""
        val root = JSONArray()
        for ((pageIdx, markup) in map) {
            if (markup.strokes.isEmpty() && markup.stickyNotes.isEmpty()) continue
            val obj = JSONObject()
            obj.put("page", pageIdx)
            obj.put("strokes", HandwritingSerializer.encode(markup.strokes))
            val notesArr = JSONArray()
            markup.stickyNotes.forEach { notesArr.put(it) }
            obj.put("notes", notesArr)
            root.put(obj)
        }
        return root.toString()
    }

    fun decode(json: String): Map<Int, PdfPageMarkup> {
        if (json.isBlank()) return emptyMap()
        return try {
            val arr = JSONArray(json)
            val result = mutableMapOf<Int, PdfPageMarkup>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val page = obj.optInt("page", 0)
                val strokes = HandwritingSerializer.decode(obj.optString("strokes", ""))
                val notesArr = obj.optJSONArray("notes")
                val notes = mutableListOf<String>()
                if (notesArr != null) {
                    for (j in 0 until notesArr.length()) {
                        notesArr.optString(j)?.takeIf { it.isNotBlank() }?.let { notes.add(it) }
                    }
                }
                result[page] = PdfPageMarkup(page, strokes, notes)
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }
}

data class RenderedPdfPage(
    val pageIndex: Int,
    val pageCount: Int,
    val bitmap: Bitmap
)

/**
 * Renders PDF pages from a zero-permission Storage Access Framework (SAF) URI
 * using Android's native PdfRenderer.
 */
class PdfAnnotationManager(private val context: Context) {

    suspend fun renderPage(uri: Uri, pageIndex: Int, targetWidthPx: Int = 1240): Result<RenderedPdfPage> =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount
                        if (count <= 0) {
                            return@withContext Result.failure(IllegalStateException("PDF sayfası bulunamadı."))
                        }
                        val safeIndex = pageIndex.coerceIn(0, count - 1)
                        renderer.openPage(safeIndex).use { page ->
                            val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                            val heightPx = (page.height * scale).toInt().coerceIn(300, 2600)
                            val bitmap = Bitmap.createBitmap(targetWidthPx, heightPx, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bitmap)
                            canvas.drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            Result.success(RenderedPdfPage(safeIndex, count, bitmap))
                        }
                    }
                } ?: Result.failure(IllegalStateException("PDF dosyası açılamadı. Lütfen tekrar seçin."))
            } catch (e: Exception) {
                Log.e("PdfAnnotationManager", "Failed to render PDF page", e)
                Result.failure(e)
            }
        }
}
