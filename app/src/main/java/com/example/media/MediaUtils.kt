package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max

data class PickedFilePayload(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray
)

object MediaUtils {
    private const val TAG = "MediaUtils"
    const val INLINE_MAX_BYTES = 450_000 // Safe inline limit for a single Firestore doc after Base64 + encryption
    const val CHUNK_RAW_BYTES = 360_000  // ~480KB Base64 per chunk doc
    const val MAX_FILE_BYTES = 3_600_000 // ~3.6 MB max encrypted attachment across up to 10 chunks

    fun compressImageFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 960,
        quality: Int = 72
    ): ByteArray? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            var sampleSize = 1
            val longest = max(boundsOpts.outWidth, boundsOpts.outHeight)
            while (longest / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val scaled = scaleBitmapDown(rawBitmap, maxDimension)
            val output = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
            var bytes = output.toByteArray()
            var q = quality
            while (bytes.size > INLINE_MAX_BYTES && q > 35) {
                output.reset()
                q -= 10
                scaled.compress(Bitmap.CompressFormat.JPEG, q, output)
                bytes = output.toByteArray()
            }
            if (scaled != rawBitmap) scaled.recycle()
            rawBitmap.recycle()
            bytes
        }.onFailure {
            Log.w(TAG, "Image compression failed", it)
        }.getOrNull()
    }

    fun compressAvatarBase64(context: Context, uri: Uri): String? {
        val bytes = compressImageFromUri(context, uri, maxDimension = 220, quality = 70) ?: return null
        if (bytes.size > 85_000) return null
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun decodeBase64Bitmap(b64: String?): Bitmap? {
        if (b64.isNullOrBlank()) return null
        return runCatching {
            val bytes = Base64.decode(b64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    fun readFileFromUri(context: Context, uri: Uri): PickedFilePayload? {
        return runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            var fileName = "archivo_${System.currentTimeMillis()}"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val queried = cursor.getString(idx)
                        if (!queried.isNullOrBlank()) fileName = queried
                    }
                }
            }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            PickedFilePayload(fileName.take(150), mimeType.take(96), bytes)
        }.onFailure {
            Log.w(TAG, "File read failed", it)
        }.getOrNull()
    }

    fun saveFileToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<String> {
        return runCatching {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank { "archivo_nexo" }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Nexo")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("No se pudo crear el archivo en Descargas")
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("No se pudo escribir el archivo")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                "Descargas/Nexo/$safeName"
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Nexo")
                dir.mkdirs()
                val outFile = File(dir, safeName)
                FileOutputStream(outFile).use { it.write(bytes) }
                outFile.absolutePath
            }
        }
    }

    fun formatBytes(size: Long): String = when {
        size < 1024 -> "$size B"
        size < 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f KB", size / 1024.0)
        else -> String.format(Locale.getDefault(), "%.2f MB", size / (1024.0 * 1024.0))
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }

    fun getAudioDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun shareText(context: Context, text: String, title: String = "Compartir código Nexo") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    fun startRecording(): Boolean {
        return runCatching {
            val file = File(context.cacheDir, "nexo_voice_${System.currentTimeMillis()}.m4a")
            currentFile = file
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(32_000) // Optimized for fast sending on slow internet
                setAudioSamplingRate(22_050)
                setMaxDuration(90_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            startedAtMs = System.currentTimeMillis()
            true
        }.getOrElse {
            cancelRecording()
            false
        }
    }

    fun stopRecording(): Pair<ByteArray, Long>? {
        val rec = recorder ?: return null
        val file = currentFile ?: return null
        val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(500L)
        recorder = null
        return runCatching {
            rec.stop()
            rec.release()
            val bytes = file.readBytes()
            val duration = MediaUtils.getAudioDurationMs(file).takeIf { it > 0L } ?: elapsed
            file.delete()
            currentFile = null
            if (bytes.isEmpty()) null else Pair(bytes, duration)
        }.getOrElse {
            runCatching { rec.release() }
            runCatching { file.delete() }
            currentFile = null
            null
        }
    }

    fun cancelRecording() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        runCatching { currentFile?.delete() }
        currentFile = null
    }
}

class VoiceNotePlayer(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    var activeMessageId: String? = null
        private set

    fun playBytes(
        messageId: String,
        bytes: ByteArray,
        onComplete: () -> Unit,
        onError: () -> Unit
    ) {
        stop()
        runCatching {
            val tempFile = File(context.cacheDir, "nexo_play_${messageId}.m4a")
            FileOutputStream(tempFile).use { it.write(bytes) }
            mediaPlayer = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                setOnCompletionListener {
                    activeMessageId = null
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    activeMessageId = null
                    onError()
                    true
                }
                prepare()
                start()
            }
            activeMessageId = messageId
        }.onFailure {
            activeMessageId = null
            onError()
        }
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        activeMessageId = null
    }

    fun progressFraction(): Float {
        val player = mediaPlayer ?: return 0f
        return runCatching {
            val dur = player.duration.coerceAtLeast(1)
            (player.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        }.getOrDefault(0f)
    }
}
