package com.example.features.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

/**
 * Manages real voice memo recording (MPEG-4 AAC) and playback in app-private storage.
 */
class AudioRecorderManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentFile: File? = null
    private var startMillis: Long = 0L

    fun startRecording(noteId: String): Result<File> {
        return try {
            stopPlayback()
            val dir = File(context.filesDir, "recordings").apply { mkdirs() }
            val safeId = noteId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "memo" }
            val outFile = File(dir, "memo_${safeId}_${System.currentTimeMillis()}.m4a")

            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            currentFile = outFile
            startMillis = System.currentTimeMillis()
            Result.success(outFile)
        } catch (e: Exception) {
            Log.e("AudioRecorderManager", "Failed to start recording", e)
            releaseRecorder()
            Result.failure(e)
        }
    }

    fun getMaxAmplitudeNormalized(): Float {
        return try {
            val amp = recorder?.maxAmplitude ?: 0
            (amp / 32767f).coerceIn(0.05f, 1f)
        } catch (_: Exception) {
            0.05f
        }
    }

    fun stopRecording(): Pair<File?, Long> {
        val elapsedSec = ((System.currentTimeMillis() - startMillis) / 1000L).coerceAtLeast(1L)
        val file = currentFile
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.w("AudioRecorderManager", "Error stopping recorder cleanly", e)
        } finally {
            releaseRecorder()
        }
        return file to elapsedSec
    }

    fun startPlayback(filePath: String, onCompleted: () -> Unit): Result<Unit> {
        return try {
            stopPlayback()
            val file = File(filePath)
            if (!file.exists()) {
                return Result.failure(IllegalStateException("Ses kaydı bu cihazda bulunamadı."))
            }
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                    onCompleted()
                }
                start()
            }
            player = mp
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("AudioRecorderManager", "Playback failed", e)
            stopPlayback()
            Result.failure(e)
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    fun releaseAll() {
        releaseRecorder()
        stopPlayback()
    }

    private fun releaseRecorder() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
    }
}
