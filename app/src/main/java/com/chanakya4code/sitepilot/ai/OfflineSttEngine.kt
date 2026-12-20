package com.chanakya4code.sitepilot.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class SttBackendKind(val label: String) {
    SHERPA_ONNX("Sherpa-ONNX"),
    ANDROID_OFFLINE("Android Offline STT")
}

data class SttTranscription(
    val text: String,
    val latencyMs: Long,
    val backend: SttBackendKind,
    val error: String? = null
)

interface OfflineSttEngine {
    val backendKind: SttBackendKind
    fun isReady(): Boolean
    suspend fun transcribePcm(samples: FloatArray, sampleRateHz: Int): SttTranscription
    fun release()
}

/**
 * Direct Sherpa-ONNX 2.0.4 offline recognizer loading ONNX models from filesDir/models/stt/.
 * Supports Whisper (e.g., tiny.en int8), Transducer, and SenseVoice layouts.
 */
class SherpaOnnxSttEngine(context: Context) : OfflineSttEngine {
    private val appContext = context.applicationContext
    override val backendKind: SttBackendKind = SttBackendKind.SHERPA_ONNX
    private var recognizerRef: OfflineRecognizer? = null

    override fun isReady(): Boolean {
        val files = ModelLocations.sttDir(appContext).listFiles().orEmpty()
        val hasTokens = files.any { it.name.equals("tokens.txt", ignoreCase = true) }
        val hasEncoder = files.any { it.name.contains("encoder", true) && it.extension.equals("onnx", true) }
        val hasDecoder = files.any { it.name.contains("decoder", true) && it.extension.equals("onnx", true) }
        val hasSingle = files.any { it.extension.equals("onnx", true) }
        return hasTokens && ((hasEncoder && hasDecoder) || hasSingle)
    }

    override suspend fun transcribePcm(samples: FloatArray, sampleRateHz: Int): SttTranscription =
        withContext(Dispatchers.Default) {
            val started = SystemClock.elapsedRealtime()
            if (samples.isEmpty()) {
                return@withContext SttTranscription("", 0L, backendKind, "No audio samples recorded")
            }
            if (!isReady()) {
                return@withContext SttTranscription(
                    "",
                    SystemClock.elapsedRealtime() - started,
                    backendKind,
                    "Sherpa-ONNX model files missing in files/models/stt/"
                )
            }

            try {
                val recognizer = recognizerRef ?: createRecognizer(sampleRateHz).also {
                    recognizerRef = it
                }
                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(samples, sampleRateHz)
                    recognizer.decode(stream)
                    val text = recognizer.getResult(stream).text.trim()
                    SttTranscription(
                        text = text,
                        latencyMs = SystemClock.elapsedRealtime() - started,
                        backend = backendKind
                    )
                } finally {
                    runCatching { stream.release() }
                }
            } catch (t: Throwable) {
                release()
                SttTranscription(
                    text = "",
                    latencyMs = SystemClock.elapsedRealtime() - started,
                    backend = backendKind,
                    error = t.message ?: "Sherpa-ONNX decoding failed"
                )
            }
        }

    override fun release() {
        val current = recognizerRef
        recognizerRef = null
        if (current != null) {
            runCatching { current.release() }
        }
    }

    private fun createRecognizer(sampleRateHz: Int): OfflineRecognizer {
        val dir = ModelLocations.sttDir(appContext)
        val files = dir.listFiles().orEmpty()
        val tokensFile = files.first { it.name.equals("tokens.txt", ignoreCase = true) }

        val encoder = files
            .filter { it.name.contains("encoder", true) && it.extension.equals("onnx", true) }
            .sortedByDescending { it.name.contains("int8", true) }
            .firstOrNull()
        val decoder = files
            .filter { it.name.contains("decoder", true) && it.extension.equals("onnx", true) }
            .sortedByDescending { it.name.contains("int8", true) }
            .firstOrNull()
        val joiner = files
            .filter { it.name.contains("joiner", true) && it.extension.equals("onnx", true) }
            .sortedByDescending { it.name.contains("int8", true) }
            .firstOrNull()
        val singleModel = files
            .filter {
                it.extension.equals("onnx", true) &&
                    !it.name.contains("encoder", true) &&
                    !it.name.contains("decoder", true) &&
                    !it.name.contains("joiner", true)
            }
            .sortedByDescending { it.name.contains("int8", true) }
            .firstOrNull()

        val modelConfig = OfflineModelConfig().apply {
            tokens = tokensFile.absolutePath
            numThreads = 2
            provider = "cpu"
            debug = false

            when {
                encoder != null && decoder != null && joiner != null -> {
                    transducer = OfflineTransducerModelConfig().apply {
                        this.encoder = encoder.absolutePath
                        this.decoder = decoder.absolutePath
                        this.joiner = joiner.absolutePath
                    }
                    modelType = "transducer"
                }

                encoder != null && decoder != null -> {
                    val isEnglishOnly = encoder.name.contains(".en", ignoreCase = true)
                    whisper = OfflineWhisperModelConfig().apply {
                        this.encoder = encoder.absolutePath
                        this.decoder = decoder.absolutePath
                        language = if (isEnglishOnly) "" else "en"
                        task = "transcribe"
                    }
                    modelType = "whisper"
                }

                singleModel != null -> {
                    senseVoice = OfflineSenseVoiceModelConfig().apply {
                        model = singleModel.absolutePath
                    }
                }

                else -> error("Unrecognized ONNX model layout in ${dir.absolutePath}")
            }
        }

        val recognizerConfig = OfflineRecognizerConfig().apply {
            featConfig = FeatureConfig().apply {
                sampleRate = sampleRateHz
                featureDim = 80
            }
            this.modelConfig = modelConfig
            decodingMethod = "greedy_search"
        }

        return OfflineRecognizer(assetManager = null, config = recognizerConfig)
    }
}

/**
 * Fallback offline STT powered by Android's built-in SpeechRecognizer with
 * EXTRA_PREFER_OFFLINE enabled. Always runs on the main thread and destroys itself
 * immediately after each utterance finishes.
 */
class AndroidOfflineSttFallback(context: Context) : OfflineSttEngine {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeRecognizer: SpeechRecognizer? = null
    private var sessionStartMs: Long = 0L

    override val backendKind: SttBackendKind = SttBackendKind.ANDROID_OFFLINE

    override fun isReady(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    override suspend fun transcribePcm(samples: FloatArray, sampleRateHz: Int): SttTranscription =
        SttTranscription(
            text = "",
            latencyMs = 0L,
            backend = backendKind,
            error = "Android SpeechRecognizer captures directly from the microphone"
        )

    fun startListening(
        onPartial: (String) -> Unit,
        onFinished: (SttTranscription) -> Unit
    ) {
        mainHandler.post {
            destroyActive()
            if (!isReady()) {
                onFinished(
                    SttTranscription(
                        text = "",
                        latencyMs = 0L,
                        backend = backendKind,
                        error = "No offline speech service available on device — type note manually."
                    )
                )
                return@post
            }

            sessionStartMs = SystemClock.elapsedRealtime()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            activeRecognizer = recognizer

            var latestPartial = ""
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onPartialResults(partialResults: Bundle?) {
                    val piece = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (piece.isNotBlank()) {
                        latestPartial = piece
                        onPartial(piece)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .takeUnless { it.isNullOrBlank() }
                        ?: latestPartial.trim()
                    val elapsed = SystemClock.elapsedRealtime() - sessionStartMs
                    destroyActive()
                    onFinished(
                        SttTranscription(
                            text = text,
                            latencyMs = elapsed,
                            backend = backendKind
                        )
                    )
                }

                override fun onError(error: Int) {
                    val elapsed = SystemClock.elapsedRealtime() - sessionStartMs
                    val fallbackText = latestPartial.trim()
                    destroyActive()
                    onFinished(
                        SttTranscription(
                            text = fallbackText,
                            latencyMs = elapsed,
                            backend = backendKind,
                            error = if (fallbackText.isBlank()) mapRecognizerError(error) else null
                        )
                    )
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            runCatching { recognizer.startListening(intent) }
                .onFailure { err ->
                    destroyActive()
                    onFinished(
                        SttTranscription(
                            text = "",
                            latencyMs = SystemClock.elapsedRealtime() - sessionStartMs,
                            backend = backendKind,
                            error = err.message ?: "Unable to start offline speech recognizer"
                        )
                    )
                }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { activeRecognizer?.stopListening() }
        }
    }

    override fun release() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            destroyActive()
        } else {
            mainHandler.post { destroyActive() }
        }
    }

    private fun destroyActive() {
        runCatching { activeRecognizer?.cancel() }
        runCatching { activeRecognizer?.destroy() }
        activeRecognizer = null
    }

    private fun mapRecognizerError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
        SpeechRecognizer.ERROR_CLIENT -> "Speech client error"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Offline speech pack not installed on device — type note manually"
        SpeechRecognizer.ERROR_NO_MATCH -> "Could not hear clear speech — try again or type manually"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer busy"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "Offline language pack missing — type note manually"
        else -> "Offline speech unavailable (code $code) — type note manually"
    }
}
