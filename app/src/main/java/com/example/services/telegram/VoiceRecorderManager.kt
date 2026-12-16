package com.example.services.telegram

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

data class RecordedVoiceResult(
    val file: File,
    val mimeType: String,
    val durationSeconds: Int,
    val waveformBars: List<Float>,
)

data class VoiceRecordingUiState(
    val isRecording: Boolean = false,
    val isLocked: Boolean = false,
    val elapsedMs: Long = 0L,
    val liveAmplitudes: List<Float> = emptyList(),
)

/**
 * Wraps Android's MediaRecorder for Telegram voice notes, preferring OGG/Opus on Android 10+
 * with an automatic AAC/MP4 fallback when a device codec rejects OGG.
 */
class VoiceRecorderManager(
    private val context: Context,
    private val mediaCache: MediaCache,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(VoiceRecordingUiState())
    val state: StateFlow<VoiceRecordingUiState> = _state.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var activeMimeType: String = "audio/ogg"
    private var startedAtMs: Long = 0L
    private var samplerJob: Job? = null
    private val collectedSamples = mutableListOf<Float>()

    fun startRecording(): Boolean {
        if (recorder != null) return true

        val preferOpus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        if (preferOpus && tryStartWithFormat(useOpus = true)) {
            beginSampling()
            return true
        }
        if (tryStartWithFormat(useOpus = false)) {
            beginSampling()
            return true
        }
        cleanupInternal(deleteOutput = true)
        return false
    }

    fun lockRecording() {
        if (!_state.value.isRecording) return
        _state.value = _state.value.copy(isLocked = true)
    }

    fun cancelRecording() {
        cleanupInternal(deleteOutput = true)
        _state.value = VoiceRecordingUiState()
    }

    fun stopAndBuildResult(): RecordedVoiceResult? {
        val activeRecorder = recorder ?: run {
            _state.value = VoiceRecordingUiState()
            return null
        }
        val file = outputFile
        val mime = activeMimeType
        val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        val samplesSnapshot = synchronized(collectedSamples) { collectedSamples.toList() }

        samplerJob?.cancel()
        samplerJob = null

        val stoppedCleanly = runCatching {
            activeRecorder.stop()
            true
        }.getOrDefault(false)
        runCatching { activeRecorder.reset() }
        runCatching { activeRecorder.release() }

        recorder = null
        outputFile = null
        _state.value = VoiceRecordingUiState()

        if (!stoppedCleanly || file == null || !file.exists() || file.length() <= 0L || elapsed < MIN_VOICE_MS) {
            file?.delete()
            return null
        }

        val durationSec = (elapsed / 1000.0).roundToInt().coerceAtLeast(1)
        val resampled = resampleWaveform(samplesSnapshot, targetBars = 48)
        return RecordedVoiceResult(
            file = file,
            mimeType = mime,
            durationSeconds = durationSec,
            waveformBars = resampled,
        )
    }

    fun release() {
        cleanupInternal(deleteOutput = true)
        _state.value = VoiceRecordingUiState()
    }

    @Suppress("DEPRECATION")
    private fun tryStartWithFormat(useOpus: Boolean): Boolean {
        val ext = if (useOpus) "ogg" else "m4a"
        val mime = if (useOpus) "audio/ogg" else "audio/mp4"
        val target = mediaCache.allocateVoiceRecordingFile(ext) ?: return false

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }

        return try {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            if (useOpus && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mr.setOutputFormat(MediaRecorder.OutputFormat.OGG)
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                mr.setAudioEncodingBitRate(32_000)
                mr.setAudioSamplingRate(48_000)
            } else {
                mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                mr.setAudioEncodingBitRate(48_000)
                mr.setAudioSamplingRate(44_100)
            }
            mr.setAudioChannels(1)
            mr.setOutputFile(target.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            outputFile = target
            activeMimeType = mime
            startedAtMs = System.currentTimeMillis()
            synchronized(collectedSamples) { collectedSamples.clear() }
            _state.value = VoiceRecordingUiState(
                isRecording = true,
                isLocked = false,
                elapsedMs = 0L,
                liveAmplitudes = emptyList(),
            )
            true
        } catch (_: Throwable) {
            runCatching { mr.reset() }
            runCatching { mr.release() }
            target.delete()
            false
        }
    }

    private fun beginSampling() {
        samplerJob?.cancel()
        samplerJob = scope.launch {
            while (isActive && recorder != null) {
                val maxAmp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = (maxAmp / 22_000f).coerceIn(0.08f, 1f)
                val tailWindow = synchronized(collectedSamples) {
                    collectedSamples.add(normalized)
                    collectedSamples.takeLast(28)
                }
                _state.value = _state.value.copy(
                    elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L),
                    liveAmplitudes = tailWindow,
                )
                delay(75L)
            }
        }
    }

    private fun cleanupInternal(deleteOutput: Boolean) {
        samplerJob?.cancel()
        samplerJob = null
        recorder?.let { mr ->
            runCatching { mr.stop() }
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
        recorder = null
        if (deleteOutput) {
            outputFile?.delete()
        }
        outputFile = null
    }

    companion object {
        const val MIN_VOICE_MS = 700L

        fun resampleWaveform(samples: List<Float>, targetBars: Int = 48): List<Float> {
            if (samples.isEmpty()) return List(targetBars) { 0.22f }
            if (samples.size == targetBars) return samples.map { it.coerceIn(0.08f, 1f) }
            return List(targetBars) { idx ->
                val srcIdx = ((idx.toFloat() / targetBars) * samples.size)
                    .toInt()
                    .coerceIn(0, samples.lastIndex)
                samples[srcIdx].coerceIn(0.08f, 1f)
            }
        }
    }
}
