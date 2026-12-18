package com.example.data.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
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
import java.util.UUID

data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val elapsedSec: Int = 0,
    val fileUri: String? = null,
)

data class VoicePlaybackState(
    val playingMessageId: String? = null,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val positionSec: Int = 0,
)

/**
 * Native free Android MediaRecorder (AAC .m4a) + MediaPlayer manager for WhatsApp-style Voice Notes.
 */
class VoiceNoteManager(
    private val appContext: Context,
    private val scope: CoroutineScope,
) {
    private val _recordingState = MutableStateFlow(VoiceRecordingState())
    val recordingState: StateFlow<VoiceRecordingState> = _recordingState.asStateFlow()

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var currentRecordFile: File? = null
    private var recordTimerJob: Job? = null

    private var player: MediaPlayer? = null
    private var playbackTickerJob: Job? = null

    fun startRecording(): Boolean {
        stopPlayback()
        cancelRecording()

        val dir = File(appContext.filesDir, "voice_notes").apply { mkdirs() }
        val file = File(dir, "voice_${UUID.randomUUID()}.m4a")
        currentRecordFile = file

        return try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64_000)
            mr.setAudioSamplingRate(22_050)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr

            _recordingState.value = VoiceRecordingState(isRecording = true, elapsedSec = 0)
            recordTimerJob = scope.launch(Dispatchers.Main) {
                var sec = 0
                while (isActive && _recordingState.value.isRecording) {
                    delay(1_000L)
                    sec++
                    _recordingState.value = _recordingState.value.copy(elapsedSec = sec)
                }
            }
            true
        } catch (_: Exception) {
            releaseRecorder()
            file.delete()
            currentRecordFile = null
            _recordingState.value = VoiceRecordingState()
            false
        }
    }

    fun finishRecording(): Pair<String, Int>? {
        val durationSec = _recordingState.value.elapsedSec.coerceAtLeast(1)
        val file = currentRecordFile
        recordTimerJob?.cancel()
        recordTimerJob = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
            // Short tap (<300ms) can throw on MediaRecorder.stop()
        }
        releaseRecorder()
        _recordingState.value = VoiceRecordingState()
        currentRecordFile = null

        if (file == null || !file.exists() || file.length() < 64L) {
            file?.delete()
            return null
        }
        return Uri.fromFile(file).toString() to durationSec
    }

    fun cancelRecording() {
        recordTimerJob?.cancel()
        recordTimerJob = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        releaseRecorder()
        currentRecordFile?.delete()
        currentRecordFile = null
        _recordingState.value = VoiceRecordingState()
    }

    fun togglePlayback(messageId: String, mediaUri: String) {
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
                setDataSource(appContext, Uri.parse(mediaUri))
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                }
                start()
            }
            player = mp
            _playbackState.value = VoicePlaybackState(
                playingMessageId = messageId,
                isPlaying = true,
                progress = 0f,
                positionSec = 0,
            )
            playbackTickerJob = scope.launch(Dispatchers.Main) {
                while (isActive && player != null) {
                    val mpLocal = player ?: break
                    if (mpLocal.isPlaying) {
                        val total = mpLocal.duration.coerceAtLeast(1)
                        val pos = mpLocal.currentPosition.coerceAtLeast(0)
                        _playbackState.value = VoicePlaybackState(
                            playingMessageId = messageId,
                            isPlaying = true,
                            progress = (pos.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                            positionSec = pos / 1000,
                        )
                    }
                    delay(200L)
                }
            }
        } catch (_: Exception) {
            stopPlayback()
        }
    }

    fun stopPlayback() {
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        _playbackState.value = VoicePlaybackState()
    }

    fun release() {
        cancelRecording()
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
