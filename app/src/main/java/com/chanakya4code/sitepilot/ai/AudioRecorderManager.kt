package com.chanakya4code.sitepilot.ai

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * Captures 16 kHz mono 16-bit PCM audio in memory (up to 30 seconds)
 * and releases AudioRecord immediately upon stopping.
 */
class AudioRecorderManager(
    private val sampleRateHz: Int = SAMPLE_RATE_HZ,
    private val maxDurationSeconds: Int = MAX_DURATION_SECONDS
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val capturing = AtomicBoolean(false)
    private var captureJob: Job? = null
    private var activeRecorder: AudioRecord? = null
    private var collectedSamples: FloatArray = FloatArray(0)

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    @SuppressLint("MissingPermission")
    fun start(onAutoStopped: (FloatArray) -> Unit = {}): Result<Unit> {
        if (capturing.get()) {
            return Result.success(Unit)
        }
        val minBufferBytes = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufferBytes <= 0) {
            return Result.failure(IllegalStateException("Device microphone returned invalid buffer size"))
        }

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBufferBytes * 2, sampleRateHz)
            )
        } catch (se: SecurityException) {
            return Result.failure(se)
        } catch (t: Throwable) {
            return Result.failure(t)
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return Result.failure(IllegalStateException("AudioRecord failed to initialize"))
        }

        activeRecorder = recorder
        capturing.set(true)
        _isRecording.value = true
        _elapsedSeconds.value = 0
        _audioLevel.value = 0f

        val maxSampleCount = sampleRateHz * maxDurationSeconds
        val storage = ArrayList<Short>(minOf(sampleRateHz * 10, maxSampleCount))
        val chunk = ShortArray(2048)

        captureJob = scope.launch {
            var hitLimit = false
            val startedAtMs = System.currentTimeMillis()
            try {
                recorder.startRecording()
                while (isActive && capturing.get() && storage.size < maxSampleCount) {
                    val readCount = recorder.read(chunk, 0, chunk.size)
                    if (readCount > 0) {
                        var sumSquares = 0.0
                        val remaining = maxSampleCount - storage.size
                        val takeCount = minOf(readCount, remaining)
                        for (i in 0 until takeCount) {
                            val s = chunk[i]
                            storage.add(s)
                            val normalized = s / 32768.0
                            sumSquares += normalized * normalized
                        }
                        val rms = sqrt(sumSquares / takeCount.coerceAtLeast(1)).toFloat()
                        _audioLevel.value = (rms * 4.5f).coerceIn(0f, 1f)
                        _elapsedSeconds.value = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt()
                        if (storage.size >= maxSampleCount) {
                            hitLimit = true
                        }
                    } else if (readCount < 0) {
                        break
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                activeRecorder = null
                capturing.set(false)
                _isRecording.value = false
                _audioLevel.value = 0f
                collectedSamples = FloatArray(storage.size) { idx -> storage[idx] / 32768f }
                if (hitLimit) {
                    onAutoStopped(collectedSamples)
                }
            }
        }
        return Result.success(Unit)
    }

    suspend fun stopAndDrain(): FloatArray = withContext(Dispatchers.IO) {
        capturing.set(false)
        captureJob?.join()
        captureJob = null
        val samples = collectedSamples
        collectedSamples = FloatArray(0)
        samples
    }

    fun release() {
        capturing.set(false)
        runCatching { activeRecorder?.stop() }
        runCatching { activeRecorder?.release() }
        activeRecorder = null
        captureJob?.cancel()
        captureJob = null
        _isRecording.value = false
        _audioLevel.value = 0f
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val MAX_DURATION_SECONDS = 30
    }
}
