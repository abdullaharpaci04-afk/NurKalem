package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val OCR_TAG = "OcrAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Optical Character Recognition (OCR) powered by Firebase AI Logic.
 * Recognizes Turkish handwriting (including Ottoman/Risale-i Nur terminology)
 * from M-Pencil canvases and rendered PDF pages so notes become full-text searchable.
 */
class OcrAiService {

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(OCR_TAG, "Primary OCR model timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(OCR_TAG, "Primary OCR model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun extractTextFromBitmap(bitmap: Bitmap, sourceHint: String = "el yazısı"): Result<String> {
        return try {
            val prompt = content {
                image(bitmap)
                text(
                    "Bu $sourceHint görüntüsündeki tüm metni (Türkçe, Osmanlıca terimler veya Arapça ifadeler dahil) " +
                        "doğrudan ve eksiksiz olarak metne dök. Yalnızca okunan metni döndür; ekstra açıklama ekleme. " +
                        "Eğer okunabilir metin yoksa boş yanıt ver."
                )
            }
            val extracted = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString().trim()
            }
            if (extracted.isBlank()) {
                Result.failure(IllegalStateException("Görüntüde okunabilir metin tespit edilemedi."))
            } else {
                Result.success(extracted)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(OCR_TAG, "OCR timed out after fallback", e)
            Result.failure(Exception("OCR işlemi zaman aşımına uğradı. Lütfen tekrar deneyin.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(OCR_TAG, "OCR extraction failed", e)
            Result.failure(e)
        }
    }
}
