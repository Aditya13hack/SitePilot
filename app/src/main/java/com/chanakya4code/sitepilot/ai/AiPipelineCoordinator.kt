package com.chanakya4code.sitepilot.ai

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class AiStage {
    data object Idle : AiStage()
    data class Recording(val backend: SttBackendKind) : AiStage()
    data class Transcribing(val backend: SttBackendKind) : AiStage()
    data object Structuring : AiStage()
    data class Completed(
        val transcript: String,
        val result: LlmExtractionResult,
        val sttLatencyMs: Long,
        val sttBackend: SttBackendKind
    ) : AiStage()
    data class Failed(val message: String) : AiStage()
}

data class AiMetrics(
    val lastSttLatencyMs: Long = 0L,
    val lastLlmLatencyMs: Long = 0L,
    val activeLabel: String = "Idle"
)

/**
 * Coordinates Audio -> STT -> LLM sequentially so STT and LLM never compete
 * for device RAM or thermal headroom simultaneously.
 */
class AiPipelineCoordinator(
    private val recorder: AudioRecorderManager,
    private val sherpaEngine: SherpaOnnxSttEngine,
    private val androidFallbackStt: AndroidOfflineSttFallback,
    private val llmEngine: OfflineLlmEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null
    private var timerJob: Job? = null

    private val _stage = MutableStateFlow<AiStage>(AiStage.Idle)
    val stage: StateFlow<AiStage> = _stage.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _metrics = MutableStateFlow(AiMetrics())
    val metrics: StateFlow<AiMetrics> = _metrics.asStateFlow()

    private var activeSttMode: SttBackendKind? = null
    private var activeLanguage: SpeechLanguage = SpeechLanguage.AUTO

    fun currentSttBackend(): SttBackendKind =
        if (sherpaEngine.isReady()) SttBackendKind.SHERPA_ONNX else SttBackendKind.ANDROID_OFFLINE

    fun isSttMultilingual(): Boolean = sherpaEngine.isMultilingualModelReady()

    fun isLlmModelReady(): Boolean = llmEngine.isModelFileReady()

    fun startVoiceCapture(language: SpeechLanguage = SpeechLanguage.AUTO) {
        cancelTimers()
        _partialTranscript.value = ""
        _elapsedSeconds.value = 0
        activeLanguage = language

        val mode = currentSttBackend()
        activeSttMode = mode

        // Make sure LLM is unloaded from active memory only if starting Sherpa-ONNX decoding
        // so both neural runtimes never contend simultaneously.
        if (mode == SttBackendKind.SHERPA_ONNX) {
            llmEngine.releaseAsync()
            val started = recorder.start { autoSamples ->
                scope.launch {
                    finishSherpaPipeline(autoSamples, activeLanguage)
                }
            }
            if (started.isFailure) {
                activeSttMode = null
                _stage.value = AiStage.Failed(
                    started.exceptionOrNull()?.message ?: "Microphone unavailable"
                )
                return
            }
            _stage.value = AiStage.Recording(mode)
            _metrics.value = _metrics.value.copy(activeLabel = "Recording")
            startElapsedTicker()
        } else {
            _stage.value = AiStage.Recording(mode)
            _metrics.value = _metrics.value.copy(activeLabel = "Listening")
            startElapsedTicker()
            androidFallbackStt.startListening(
                language = language,
                onPartial = { partial ->
                    _partialTranscript.value = partial
                },
                onFinished = { transcription ->
                    cancelTimers()
                    activeSttMode = null
                    scope.launch {
                        handleTranscriptionComplete(transcription, activeLanguage)
                    }
                }
            )
        }
    }

    fun stopVoiceCapture() {
        cancelTimers()
        val mode = activeSttMode ?: return
        val lang = activeLanguage
        activeSttMode = null
        if (mode == SttBackendKind.SHERPA_ONNX) {
            activeJob?.cancel()
            activeJob = scope.launch {
                _stage.value = AiStage.Transcribing(SttBackendKind.SHERPA_ONNX)
                _metrics.value = _metrics.value.copy(activeLabel = "STT")
                val pcm = recorder.stopAndDrain()
                finishSherpaPipeline(pcm, lang)
            }
        } else {
            _stage.value = AiStage.Transcribing(SttBackendKind.ANDROID_OFFLINE)
            _metrics.value = _metrics.value.copy(activeLabel = "STT")
            androidFallbackStt.stopListening()
        }
    }

    fun structureFromManualTranscript(
        transcript: String,
        language: SpeechLanguage = SpeechLanguage.AUTO
    ) {
        val cleaned = transcript.trim()
        if (cleaned.isEmpty()) {
            _stage.value = AiStage.Failed("Enter or record a note before running AI structuring.")
            return
        }
        cancelTimers()
        activeJob?.cancel()
        activeJob = scope.launch {
            runLlmPhase(
                transcript = cleaned,
                sttLatencyMs = 0L,
                sttBackend = currentSttBackend(),
                language = language
            )
        }
    }

    fun resetStage() {
        cancelTimers()
        activeJob?.cancel()
        recorder.release()
        androidFallbackStt.release()
        activeSttMode = null
        _partialTranscript.value = ""
        _elapsedSeconds.value = 0
        _stage.value = AiStage.Idle
        _metrics.value = _metrics.value.copy(activeLabel = "Idle")
    }

    fun releaseIdleResources() {
        recorder.release()
        sherpaEngine.release()
        androidFallbackStt.release()
        llmEngine.releaseAsync()
        _metrics.value = _metrics.value.copy(activeLabel = "Idle")
    }

    private suspend fun finishSherpaPipeline(pcmSamples: FloatArray, language: SpeechLanguage) {
        cancelTimers()
        _stage.value = AiStage.Transcribing(SttBackendKind.SHERPA_ONNX)
        _metrics.value = _metrics.value.copy(activeLabel = "STT")
        val transcription = sherpaEngine.transcribePcm(
            samples = pcmSamples,
            sampleRateHz = AudioRecorderManager.SAMPLE_RATE_HZ,
            language = language
        )
        // Always release Sherpa-ONNX native recognizer before starting LiteRT-LM.
        sherpaEngine.release()
        handleTranscriptionComplete(transcription, language)
    }

    private suspend fun handleTranscriptionComplete(
        transcription: SttTranscription,
        language: SpeechLanguage
    ) {
        _metrics.value = _metrics.value.copy(lastSttLatencyMs = transcription.latencyMs)
        if (transcription.text.isBlank()) {
            _stage.value = AiStage.Failed(
                transcription.error ?: "No speech recognized. Try again or enter text manually."
            )
            _metrics.value = _metrics.value.copy(activeLabel = "Idle")
            return
        }
        _partialTranscript.value = transcription.text
        runLlmPhase(
            transcript = transcription.text,
            sttLatencyMs = transcription.latencyMs,
            sttBackend = transcription.backend,
            language = language
        )
    }

    private suspend fun runLlmPhase(
        transcript: String,
        sttLatencyMs: Long,
        sttBackend: SttBackendKind,
        language: SpeechLanguage
    ) {
        _stage.value = AiStage.Structuring
        _metrics.value = _metrics.value.copy(activeLabel = "LLM")
        val result = llmEngine.structureTicket(transcript, language)
        _metrics.value = AiMetrics(
            lastSttLatencyMs = sttLatencyMs,
            lastLlmLatencyMs = result.latencyMs,
            activeLabel = "Idle"
        )
        _stage.value = AiStage.Completed(
            transcript = transcript,
            result = result,
            sttLatencyMs = sttLatencyMs,
            sttBackend = sttBackend
        )
    }

    private fun startElapsedTicker() {
        timerJob?.cancel()
        timerJob = scope.launch {
            var secs = 0
            while (secs < AudioRecorderManager.MAX_DURATION_SECONDS) {
                _elapsedSeconds.value = secs
                delay(1_000L)
                secs += 1
            }
            if (activeSttMode == SttBackendKind.ANDROID_OFFLINE) {
                stopVoiceCapture()
            }
        }
    }

    private fun cancelTimers() {
        timerJob?.cancel()
        timerJob = null
    }
}
