package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

data class EncodedAudioResult(
    val base64: String,
    val durationSec: Long,
    val mimeType: String = "audio/mp4",
    val sizeBytes: Long
)

fun formatAudioDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return "%d:%02d".format(mins, secs)
}

/**
 * Downscales an existing profile photo Base64 string into a tiny avatar thumbnail
 * suitable for /chatPresence (well under Firestore's 60,000-char limit).
 */
suspend fun createPresenceAvatarThumbnail(sourceBase64: String): String = withContext(Dispatchers.Default) {
    if (sourceBase64.isBlank()) return@withContext ""
    if (sourceBase64.length <= 35_000) return@withContext sourceBase64
    runCatching {
        val raw = Base64.decode(sourceBase64, Base64.DEFAULT)
        val bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@withContext ""
        val maxDim = 140
        val w = bitmap.width
        val h = bitmap.height
        val scaled = if (w > maxDim || h > maxDim) {
            val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
            Bitmap.createScaledBitmap(bitmap, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
        } else {
            bitmap
        }
        var quality = 70
        var outBytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            outBytes = out.toByteArray()
            quality -= 12
        } while (outBytes.size > 38_000 && quality >= 30)
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        val encoded = Base64.encodeToString(outBytes, Base64.NO_WRAP)
        if (encoded.length <= 55_000) encoded else ""
    }.getOrDefault("")
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun startRecording(): Result<Unit> {
        return runCatching {
            stopAndDiscard()
            val cacheFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            outputFile = cacheFile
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
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(24_000)
                setMaxDuration(60_000)
                setOutputFile(cacheFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            startedAtMs = System.currentTimeMillis()
        }.onFailure {
            stopAndDiscard()
        }
    }

    suspend fun stopAndEncode(): Result<EncodedAudioResult> = withContext(Dispatchers.IO) {
        val activeRecorder = recorder ?: return@withContext Result.failure(IllegalStateException("No active recording."))
        val file = outputFile
        val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceIn(1L, 60L)
        recorder = null
        outputFile = null

        try {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.release() }

            if (file == null || !file.exists() || file.length() < 256L) {
                return@withContext Result.failure(IllegalStateException("Voice message was too short. Hold or speak for at least 1 second."))
            }
            val bytes = file.readBytes()
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length > 440_000) {
                return@withContext Result.failure(IllegalStateException("Voice note is too large. Please keep it under 60 seconds."))
            }
            Result.success(
                EncodedAudioResult(
                    base64 = base64,
                    durationSec = elapsedSec,
                    mimeType = "audio/mp4",
                    sizeBytes = bytes.size.toLong()
                )
            )
        } finally {
            runCatching { file?.delete() }
        }
    }

    fun stopAndDiscard() {
        recorder?.let { rec ->
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
        recorder = null
        outputFile?.let { file ->
            runCatching { file.delete() }
        }
        outputFile = null
        startedAtMs = 0L
    }
}

class VoicePlaybackController(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    var activeMessageId: String? = null
        private set
    var isPlaying: Boolean = false
        private set

    fun currentPositionMs(): Int = runCatching { mediaPlayer?.currentPosition ?: 0 }.getOrDefault(0)
    fun currentDurationMs(): Int = runCatching { mediaPlayer?.duration ?: 0 }.getOrDefault(0)

    fun togglePlay(
        messageId: String,
        audioBase64: String,
        onStateChanged: (activeId: String?, playing: Boolean, posMs: Int, durMs: Int) -> Unit,
        onError: (String) -> Unit
    ) {
        if (activeMessageId == messageId && mediaPlayer != null) {
            val mp = mediaPlayer!!
            if (mp.isPlaying) {
                runCatching { mp.pause() }
                isPlaying = false
                onStateChanged(messageId, false, currentPositionMs(), currentDurationMs())
            } else {
                runCatching { mp.start() }
                isPlaying = true
                onStateChanged(messageId, true, currentPositionMs(), currentDurationMs())
            }
            return
        }

        stop()
        runCatching {
            val voiceDir = File(context.cacheDir, "voice_playback").apply { mkdirs() }
            val safeId = messageId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "tmp" }
            val audioFile = File(voiceDir, "$safeId.m4a")
            if (!audioFile.exists() || audioFile.length() == 0L) {
                val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
                audioFile.writeBytes(bytes)
            }
            val mp = MediaPlayer().apply {
                setDataSource(audioFile.absolutePath)
                setOnCompletionListener {
                    this@VoicePlaybackController.isPlaying = false
                    this@VoicePlaybackController.activeMessageId = null
                    runCatching { it.release() }
                    this@VoicePlaybackController.mediaPlayer = null
                    onStateChanged(null, false, 0, 0)
                }
                setOnErrorListener { _, _, _ ->
                    this@VoicePlaybackController.stop()
                    onStateChanged(null, false, 0, 0)
                    onError("Unable to play this voice message.")
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            activeMessageId = messageId
            isPlaying = true
            onStateChanged(messageId, true, 0, mp.duration.coerceAtLeast(1000))
        }.onFailure {
            stop()
            onStateChanged(null, false, 0, 0)
            onError("Unable to play this voice message.")
        }
    }

    fun stop() {
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        activeMessageId = null
        isPlaying = false
    }
}
