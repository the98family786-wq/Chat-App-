package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val durationMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val outputFilePath: String? = null
)

data class VoicePlaybackState(
    val playingMessageId: String? = null,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val speed: Float = 1.0f
)

class VoiceRecorderPlayer(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var recordingJob: Job? = null
    private var player: MediaPlayer? = null
    private var playbackJob: Job? = null

    private val _recordingState = MutableStateFlow(VoiceRecordingState())
    val recordingState: StateFlow<VoiceRecordingState> = _recordingState.asStateFlow()

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    fun startRecording(scope: CoroutineScope): Boolean {
        return try {
            stopPlayback()
            releaseRecorder()
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            outputFile = file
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
                setAudioEncodingBitRate(96000)
                setAudioSamplingRate(44100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            _recordingState.value = VoiceRecordingState(
                isRecording = true,
                isPaused = false,
                durationMs = 0L,
                amplitudes = emptyList(),
                outputFilePath = file.absolutePath
            )
            startSamplingLoop(scope)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            releaseRecorder()
            false
        }
    }

    private fun startSamplingLoop(scope: CoroutineScope) {
        recordingJob?.cancel()
        recordingJob = scope.launch(Dispatchers.Default) {
            while (isActive && _recordingState.value.isRecording) {
                delay(100L)
                val cur = _recordingState.value
                if (!cur.isPaused) {
                    val amp = try {
                        ((recorder?.maxAmplitude ?: 0) / 32767f).coerceIn(0.08f, 1f)
                    } catch (_: Exception) {
                        0.15f
                    }
                    _recordingState.value = cur.copy(
                        durationMs = cur.durationMs + 100L,
                        amplitudes = (cur.amplitudes + amp).takeLast(40)
                    )
                }
            }
        }
    }

    fun pauseRecording() {
        try {
            recorder?.pause()
            _recordingState.value = _recordingState.value.copy(isPaused = true)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to pause recording", e)
        }
    }

    fun resumeRecording() {
        try {
            recorder?.resume()
            _recordingState.value = _recordingState.value.copy(isPaused = false)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resume recording", e)
        }
    }

    fun cancelRecording() {
        recordingJob?.cancel()
        releaseRecorder()
        outputFile?.delete()
        outputFile = null
        _recordingState.value = VoiceRecordingState()
    }

    fun finishRecording(): Pair<File, Long>? {
        recordingJob?.cancel()
        val duration = _recordingState.value.durationMs
        val file = outputFile
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Stop recording warning: ${e.message}")
        }
        releaseRecorder()
        _recordingState.value = VoiceRecordingState()
        return if (file != null && file.exists() && file.length() > 0L) {
            file to duration
        } else null
    }

    private fun releaseRecorder() {
        try {
            recorder?.reset()
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
    }

    fun togglePlay(messageId: String, sourceUrl: String, scope: CoroutineScope) {
        val current = _playbackState.value
        if (current.playingMessageId == messageId && player != null) {
            if (current.isPlaying) {
                player?.pause()
                _playbackState.value = current.copy(isPlaying = false)
            } else {
                player?.start()
                _playbackState.value = current.copy(isPlaying = true)
            }
            return
        }

        stopPlayback()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(sourceUrl)
                prepareAsync()
                setOnPreparedListener {
                    playbackParams = PlaybackParams().setSpeed(_playbackState.value.speed)
                    start()
                    _playbackState.value = VoicePlaybackState(
                        playingMessageId = messageId,
                        isPlaying = true,
                        durationMs = duration.toLong().coerceAtLeast(1L),
                        positionMs = 0L,
                        progress = 0f,
                        speed = _playbackState.value.speed
                    )
                    startPlaybackTicker(scope, messageId)
                }
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    true
                }
            }
            player = mp
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play voice note", e)
            stopPlayback()
        }
    }

    fun cyclePlaybackSpeed() {
        val next = when (_playbackState.value.speed) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _playbackState.value = _playbackState.value.copy(speed = next)
        try {
            player?.let { mp ->
                if (mp.isPlaying) {
                    mp.playbackParams = PlaybackParams().setSpeed(next)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun startPlaybackTicker(scope: CoroutineScope, messageId: String) {
        playbackJob?.cancel()
        playbackJob = scope.launch(Dispatchers.Main) {
            while (isActive && _playbackState.value.playingMessageId == messageId) {
                val mp = player ?: break
                if (mp.isPlaying) {
                    val pos = mp.currentPosition.toLong()
                    val dur = mp.duration.toLong().coerceAtLeast(1L)
                    _playbackState.value = _playbackState.value.copy(
                        positionMs = pos,
                        durationMs = dur,
                        progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    )
                }
                delay(100L)
            }
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        _playbackState.value = VoicePlaybackState(speed = _playbackState.value.speed)
    }

    fun releaseAll() {
        cancelRecording()
        stopPlayback()
    }

    private companion object {
        const val TAG = "VoiceRecorderPlayer"
    }
}
