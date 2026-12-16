package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.File

class VoiceRecorderManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentFile: File? = null
    private var startMillis: Long = 0L

    fun startRecording(): Boolean {
        stopRecording()
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return false
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null && am.getDevices(AudioManager.GET_DEVICES_INPUTS).isEmpty()) {
            return false
        }
        return try {
            val outFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            currentFile = outFile
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64000)
            mr.setAudioSamplingRate(22050)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            startMillis = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start voice recording", e)
            currentFile = null
            false
        }
    }

    fun stopRecording(): Pair<File?, Long> {
        val elapsedSec = ((System.currentTimeMillis() - startMillis) / 1000L).coerceIn(1L, 300L)
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "MediaRecorder stop notice: ${e.message}")
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        val file = currentFile?.takeIf { it.exists() && it.length() > 0L }
        currentFile = null
        return file to elapsedSec
    }

    fun playLocalOrRemote(pathOrUrl: String, onCompleted: () -> Unit) {
        stopPlayback()
        if (pathOrUrl.isBlank()) {
            onCompleted()
            return
        }
        try {
            player = MediaPlayer().apply {
                setDataSource(pathOrUrl)
                setOnCompletionListener {
                    stopPlayback()
                    onCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onCompleted()
                    true
                }
                prepareAsync()
                setOnPreparedListener { start() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to play voice message: ${e.message}")
            onCompleted()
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

    private companion object {
        const val TAG = "VoiceRecorder"
    }
}
