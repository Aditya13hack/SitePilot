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

enum class SpeechLanguage(
    val label: String,
    val whisperLanguage: String,
    val whisperTask: String,
    val androidLocaleTag: String,
    val inputHint: String
) {
    AUTO("Auto", "", "translate", "en-IN", "Auto-detect → English ticket"),
    ENGLISH("English", "en", "transcribe", "en-IN", "English speech → English ticket"),
    HINDI("Hindi", "hi", "translate", "hi-IN", "हिन्दी speech → English ticket"),
    HINGLISH("Hinglish", "hi", "translate", "en-IN", "Hindi + English mix → English ticket"),
    MARATHI("Marathi", "mr", "translate", "mr-IN", "मराठी speech → English ticket"),
    KANNADA("Kannada", "kn", "translate", "kn-IN", "ಕನ್ನಡ speech → English ticket");

    val requiresMultilingualModel: Boolean
        get() = this != ENGLISH
}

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
    suspend fun transcribePcm(
        samples: FloatArray,
        sampleRateHz: Int,
        language: SpeechLanguage = SpeechLanguage.AUTO
    ): SttTranscription
    fun release()
}

/**
 * Pure helper mapping user-selected speech language + model capability to Whisper flags.
 * English-only `.en` models must stay on `language = ""`, `task = "transcribe"`.
 * Multilingual models (`base`, `small`, `medium`, etc.) use `task = "translate"` for
 * Auto / Hindi / Hinglish / Marathi so STT emits English text directly.
 */
object WhisperTaskConfig {
    fun resolve(selected: SpeechLanguage, isEnglishOnlyModel: Boolean): Pair<String, String> =
        if (isEnglishOnlyModel) {
            "" to "transcribe"
        } else {
            selected.whisperLanguage to selected.whisperTask
        }
}

/**
 * Direct Sherpa-ONNX 2.0.4 offline recognizer loading multilingual Whisper Small (int8)
 * models from filesDir/models/stt/. Intentionally ignores tiny / English-only `.en` models.
 */
class SherpaOnnxSttEngine(context: Context) : OfflineSttEngine {
    private val appContext = context.applicationContext
    override val backendKind: SttBackendKind = SttBackendKind.SHERPA_ONNX
    private var recognizerRef: OfflineRecognizer? = null
    private var recognizerLangKey: String? = null

    override fun isReady(): Boolean = ModelLocations.isMultilingualSttPresent(appContext)

    fun isMultilingualModelReady(): Boolean = ModelLocations.isMultilingualSttPresent(appContext)

    override suspend fun transcribePcm(
        samples: FloatArray,
        sampleRateHz: Int,
        language: SpeechLanguage
    ): SttTranscription = withContext(Dispatchers.Default) {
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
            val langKey = "${language.name}|${isMultilingualModelReady()}"
            val recognizer = if (recognizerRef != null && recognizerLangKey == langKey) {
                recognizerRef!!
            } else {
                release()
                createRecognizer(sampleRateHz, language).also {
                    recognizerRef = it
                    recognizerLangKey = langKey
                }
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
        recognizerLangKey = null
        if (current != null) {
            runCatching { current.release() }
        }
    }

    private fun createRecognizer(
        sampleRateHz: Int,
        selectedLanguage: SpeechLanguage
    ): OfflineRecognizer {
        val dir = ModelLocations.sttDir(appContext)
        val files = dir.listFiles().orEmpty()
        val tokensFile = ModelLocations.findTokensFile(dir)
            ?: error("Missing tokens.txt / small-tokens.txt in ${dir.absolutePath}")

        val eligibleOnnx = files.filter {
            it.extension.equals("onnx", true) &&
                !it.name.contains("tiny", ignoreCase = true) &&
                !it.name.contains(".en", ignoreCase = true)
        }

        val encoder = eligibleOnnx
            .filter { it.name.contains("encoder", true) }
            .sortedByDescending { it.name.contains("small", true) }
            .sortedByDescending { it.name.contains("int8", true) }
            .firstOrNull()
        val decoder = eligibleOnnx
            .filter { it.name.contains("decoder", true) }
            .sortedByDescending { it.name.contains("small", true) }
            .sortedByDescending { it.name.contains("int8", true) }
            .firstOrNull()
        val joiner = eligibleOnnx
            .filter { it.name.contains("joiner", true) }
            .sortedByDescending { it.name.contains("int8", true) }
            .firstOrNull()
        val singleModel = eligibleOnnx
            .filter {
                !it.name.contains("encoder", true) &&
                    !it.name.contains("decoder", true) &&
                    !it.name.contains("joiner", true)
            }
            .sortedByDescending { it.name.contains("int8", true) }
            .firstOrNull()

        val modelConfig = OfflineModelConfig().apply {
            tokens = tokensFile.absolutePath
            numThreads = 4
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
                    val (resolvedLang, resolvedTask) = WhisperTaskConfig.resolve(
                        selected = selectedLanguage,
                        isEnglishOnlyModel = isEnglishOnly
                    )
                    whisper = OfflineWhisperModelConfig().apply {
                        this.encoder = encoder.absolutePath
                        this.decoder = decoder.absolutePath
                        language = resolvedLang
                        task = resolvedTask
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
 * EXTRA_PREFER_OFFLINE enabled. Passes the selected locale (en-IN / hi-IN / mr-IN).
 */
class AndroidOfflineSttFallback(context: Context) : OfflineSttEngine {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeRecognizer: SpeechRecognizer? = null
    private var sessionStartMs: Long = 0L

    override val backendKind: SttBackendKind = SttBackendKind.ANDROID_OFFLINE

    override fun isReady(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    override suspend fun transcribePcm(
        samples: FloatArray,
        sampleRateHz: Int,
        language: SpeechLanguage
    ): SttTranscription = SttTranscription(
        text = "",
        latencyMs = 0L,
        backend = backendKind,
        error = "Android SpeechRecognizer captures directly from the microphone"
    )

    fun startListening(
        language: SpeechLanguage = SpeechLanguage.AUTO,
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
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.androidLocaleTag)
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
            "Offline language pack missing — push multilingual Whisper or type manually"
        else -> "Offline speech unavailable (code $code) — type note manually"
    }
}
