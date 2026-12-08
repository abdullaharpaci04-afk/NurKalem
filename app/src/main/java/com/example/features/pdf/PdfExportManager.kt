package com.example.features.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.DisplayNote
import com.example.features.handwriting.HandwritingSerializer
import com.example.features.handwriting.renderHandwritingToBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exports notes to clean multi-page PDF documents (using native android.graphics.pdf.PdfDocument)
 * and full workspace backups to JSON via Android Storage Access Framework (SAF).
 */
class PdfExportManager(private val context: Context) {

    suspend fun exportNoteToPdfUri(note: DisplayNote, targetUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            val pdfDoc = PdfDocument()
            try {
                val pageWidth = 595 // A4 at 72 dpi
                val pageHeight = 842
                val margin = 42f
                val contentWidth = (pageWidth - margin * 2).toInt()

                var pageNumber = 1
                var page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                var canvas = page.canvas
                var y = margin + 12f

                // Header accent bar
                val accentPaint = Paint().apply { color = Color.parseColor("#125B50") }
                canvas.drawRect(margin, margin, pageWidth - margin, margin + 4f, accentPaint)
                y += 18f

                // Title
                val titlePaint = TextPaint().apply {
                    isAntiAlias = true
                    color = Color.parseColor("#1C211E")
                    textSize = 20f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                }
                val titleLayout = StaticLayout.Builder
                    .obtain(note.doc.title.ifBlank { "Başlıksız Not" }, 0, note.doc.title.ifBlank { "Başlıksız Not" }.length, titlePaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
                canvas.save()
                canvas.translate(margin, y)
                titleLayout.draw(canvas)
                canvas.restore()
                y += titleLayout.height + 8f

                // Metadata line (Date, Tags, E2EE status, Risale citation)
                val dateFmt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("tr"))
                val dateStr = dateFmt.format(note.doc.updatedAt?.toDate() ?: Date())
                val metaParts = buildList {
                    add("NurKalem • $dateStr")
                    if (note.doc.risaleBook.isNotBlank()) {
                        add("Risale: ${note.doc.risaleBook} ${note.doc.risaleSection}".trim())
                    }
                    if (note.doc.tags.isNotEmpty()) {
                        add("Etiketler: ${note.doc.tags.joinToString(", ")}")
                    }
                    if (note.doc.encrypted) add("AES-256-GCM Şifreli")
                }
                val metaPaint = TextPaint().apply {
                    isAntiAlias = true
                    color = Color.parseColor("#535D57")
                    textSize = 9.5f
                }
                val metaText = metaParts.joinToString("  |  ")
                val metaLayout = StaticLayout.Builder
                    .obtain(metaText, 0, metaText.length, metaPaint, contentWidth)
                    .build()
                canvas.save()
                canvas.translate(margin, y)
                metaLayout.draw(canvas)
                canvas.restore()
                y += metaLayout.height + 14f

                // Optional Risale-i Nur Excerpt Box
                if (note.doc.risaleQuote.isNotBlank()) {
                    val quotePaint = TextPaint().apply {
                        isAntiAlias = true
                        color = Color.parseColor("#5A1E28")
                        textSize = 11f
                        typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                    }
                    val quoteText = "“${note.doc.risaleQuote}”"
                    val quoteLayout = StaticLayout.Builder
                        .obtain(quoteText, 0, quoteText.length, quotePaint, contentWidth - 20)
                        .build()
                    val boxPaint = Paint().apply { color = Color.parseColor("#FAF2EC") }
                    canvas.drawRect(margin, y, pageWidth - margin, y + quoteLayout.height + 16f, boxPaint)
                    val barPaint = Paint().apply { color = Color.parseColor("#8F2D3A") }
                    canvas.drawRect(margin, y, margin + 4f, y + quoteLayout.height + 16f, barPaint)
                    canvas.save()
                    canvas.translate(margin + 12f, y + 8f)
                    quoteLayout.draw(canvas)
                    canvas.restore()
                    y += quoteLayout.height + 26f
                }

                // Body text (paginated cleanly across pages if long)
                val bodyText = buildString {
                    append(note.decryptedContent)
                    if (note.doc.ocrText.isNotBlank()) {
                        append("\n\n--- El Yazısı OCR Metni ---\n")
                        append(note.doc.ocrText)
                    }
                }.ifBlank { "(Metin içeriği yok)" }

                val bodyPaint = TextPaint().apply {
                    isAntiAlias = true
                    color = Color.parseColor("#1C211E")
                    textSize = 11.5f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                }
                val bodyLayout = StaticLayout.Builder
                    .obtain(bodyText, 0, bodyText.length, bodyPaint, contentWidth)
                    .setLineSpacing(4f, 1.15f)
                    .build()

                for (line in 0 until bodyLayout.lineCount) {
                    val lineHeight = bodyLayout.getLineBottom(line) - bodyLayout.getLineTop(line)
                    if (y + lineHeight > pageHeight - margin) {
                        pdfDoc.finishPage(page)
                        pageNumber++
                        page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                        canvas = page.canvas
                        y = margin
                    }
                    val start = bodyLayout.getLineStart(line)
                    val end = bodyLayout.getLineEnd(line)
                    canvas.drawText(bodyText, start, end, margin, y - bodyLayout.getLineAscent(line), bodyPaint)
                    y += lineHeight
                }

                // Render Handwriting Canvas on a dedicated page if present
                val strokes = HandwritingSerializer.decode(note.doc.handwritingJson)
                if (strokes.isNotEmpty()) {
                    pdfDoc.finishPage(page)
                    pageNumber++
                    page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    val headingPaint = Paint().apply {
                        isAntiAlias = true
                        color = Color.parseColor("#125B50")
                        textSize = 13f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    canvas.drawText("M-Pencil El Yazısı Notu", margin, margin + 12f, headingPaint)
                    val bmp = renderHandwritingToBitmap(strokes, widthPx = 1020, heightPx = 1360)
                    val dest = Rect(
                        margin.toInt(),
                        (margin + 28).toInt(),
                        (pageWidth - margin).toInt(),
                        (pageHeight - margin).toInt()
                    )
                    canvas.drawBitmap(bmp, null, dest, null)
                    bmp.recycle()
                }

                pdfDoc.finishPage(page)
                context.contentResolver.openOutputStream(targetUri)?.use { outputStream ->
                    pdfDoc.writeTo(outputStream)
                } ?: return@withContext Result.failure(IllegalStateException("Hedef PDF dosyası yazılamadı."))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                pdfDoc.close()
            }
        }

    suspend fun exportBackupJsonToUri(notes: List<DisplayNote>, targetUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val root = JSONObject().apply {
                    put("app", "NurKalem")
                    put("schemaVersion", 1)
                    put("exportedAtMillis", System.currentTimeMillis())
                    val arr = JSONArray()
                    for (item in notes) {
                        arr.put(
                            JSONObject().apply {
                                put("id", item.doc.id)
                                put("title", item.doc.title)
                                put("content", item.doc.content) // Preserves E2EE ciphertext if encrypted!
                                put("encrypted", item.doc.encrypted)
                                put("folderId", item.doc.folderId)
                                put("tags", JSONArray(item.doc.tags))
                                put("risaleBook", item.doc.risaleBook)
                                put("risaleSection", item.doc.risaleSection)
                                put("risalePage", item.doc.risalePage)
                                put("risaleQuote", item.doc.risaleQuote)
                                put("handwritingJson", item.doc.handwritingJson)
                                put("ocrText", item.doc.ocrText)
                                put("audioDurationSec", item.doc.audioDurationSec)
                                put("pinned", item.doc.pinned)
                            }
                        )
                    }
                    put("notes", arr)
                }
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                } ?: return@withContext Result.failure(IllegalStateException("Yedek dosyası yazılamadı."))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
