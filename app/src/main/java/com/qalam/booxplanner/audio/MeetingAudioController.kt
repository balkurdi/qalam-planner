package com.qalam.booxplanner.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RecorderState {
    IDLE,
    RECORDING,
    PAUSED
}

/**
 * Offline AAC .m4a voice recorder (start/pause/resume/stop), local audio file importer,
 * and built-in playback controller for BOOX meeting notes.
 */
class MeetingAudioController(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentOutputFile: File? = null
    private var state: RecorderState = RecorderState.IDLE

    private var mediaPlayer: MediaPlayer? = null
    private var playingPath: String? = null

    val meetingsDir: File
        get() = File(context.filesDir, "meetings").apply { if (!exists()) mkdirs() }

    fun getRecorderState(): RecorderState = state

    fun startRecording(): File {
        stopPlayback()
        releaseRecorder()

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(meetingsDir, "meeting_$stamp.m4a")

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(96_000)
            setAudioSamplingRate(44_100)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }

        recorder = mr
        currentOutputFile = outFile
        state = RecorderState.RECORDING
        return outFile
    }

    fun pauseRecording() {
        if (state == RecorderState.RECORDING) {
            runCatching { recorder?.pause() }
            state = RecorderState.PAUSED
        }
    }

    fun resumeRecording() {
        if (state == RecorderState.PAUSED) {
            runCatching { recorder?.resume() }
            state = RecorderState.RECORDING
        }
    }

    fun stopRecording(): File? {
        val file = currentOutputFile
        if (state != RecorderState.IDLE) {
            runCatching { recorder?.stop() }
        }
        releaseRecorder()
        state = RecorderState.IDLE
        currentOutputFile = null
        return file?.takeIf { it.exists() && it.length() > 0L }
    }

    fun cancelRecording() {
        val file = currentOutputFile
        if (state != RecorderState.IDLE) {
            runCatching { recorder?.stop() }
        }
        releaseRecorder()
        state = RecorderState.IDLE
        currentOutputFile = null
        file?.delete()
    }

    fun importAudioUri(uri: Uri, originalDisplayName: String? = null): Pair<File, Int> {
        val ext = originalDisplayName
            ?.substringAfterLast('.', "")
            ?.lowercase()
            ?.takeIf { it.length in 2..5 && it.all { ch -> ch.isLetterOrDigit() } }
            ?: "m4a"
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val dest = File(meetingsDir, "import_${stamp}.$ext")

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Unable to read selected audio file.")

        val durationSec = probeDurationSeconds(dest)
        return dest to durationSec
    }

    fun probeDurationSeconds(file: File): Int {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            val ms = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            (ms / 1000L).toInt().coerceAtLeast(0)
        } catch (_: Exception) {
            0
        } finally {
            runCatching { mmr.release() }
        }
    }

    // --- Playback ---

    fun startOrResumePlayback(path: String, onCompleted: () -> Unit) {
        if (playingPath == path && mediaPlayer != null) {
            if (!mediaPlayer!!.isPlaying) {
                mediaPlayer!!.start()
            }
            return
        }
        stopPlayback()
        val mp = MediaPlayer().apply {
            setDataSource(path)
            setOnCompletionListener {
                onCompleted()
            }
            prepare()
            start()
        }
        mediaPlayer = mp
        playingPath = path
    }

    fun pausePlayback() {
        runCatching {
            if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
        }
    }

    fun seekTo(ms: Int) {
        runCatching { mediaPlayer?.seekTo(ms) }
    }

    fun isPlayingPath(path: String?): Boolean = path != null && playingPath == path && mediaPlayer?.isPlaying == true

    fun playbackPositionMs(): Int = runCatching { mediaPlayer?.currentPosition ?: 0 }.getOrDefault(0)

    fun playbackDurationMs(): Int = runCatching { mediaPlayer?.duration ?: 0 }.getOrDefault(0)

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        playingPath = null
    }

    fun releaseAll() {
        stopPlayback()
        if (state != RecorderState.IDLE) {
            runCatching { recorder?.stop() }
        }
        releaseRecorder()
        state = RecorderState.IDLE
    }

    private fun releaseRecorder() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
    }
}
