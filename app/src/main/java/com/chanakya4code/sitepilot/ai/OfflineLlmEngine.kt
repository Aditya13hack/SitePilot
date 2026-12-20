package com.chanakya4code.sitepilot.ai

import android.content.Context
import android.os.SystemClock
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class LlmExecutionMode(val badgeLabel: String) {
    GEMMA_GPU("Gemma 3 1B · GPU"),
    GEMMA_CPU("Gemma 3 1B · CPU"),
    HEURISTIC("Heuristic Mode (Push .litertlm for Gemma)")
}

data class LlmExtractionResult(
    val draft: StructuredTicketDraft,
    val latencyMs: Long,
    val mode: LlmExecutionMode,
    val usedFallbackReason: String? = null
)

/**
 * Sequential LiteRT-LM wrapper that keeps at most one Engine alive,
 * closes each Conversation immediately after inference, and auto-releases
 * the Engine after [IDLE_RELEASE_MS] to protect memory and thermals.
 */
class OfflineLlmEngine(context: Context) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var engine: Engine? = null
    private var activeMode: LlmExecutionMode = LlmExecutionMode.HEURISTIC
    private var idleJob: Job? = null

    fun isModelFileReady(): Boolean {
        val file = ModelLocations.llmModelFile(appContext)
        return file.isFile && file.length() > 1024L * 1024L
    }

    suspend fun structureTicket(
        transcript: String,
        sourceLanguage: SpeechLanguage = SpeechLanguage.AUTO
    ): LlmExtractionResult =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                val startedAt = SystemClock.elapsedRealtime()
                cancelIdleRelease()

                if (!isModelFileReady()) {
                    val draft = TicketPromptBuilder.heuristicExtract(transcript)
                    return@withLock LlmExtractionResult(
                        draft = draft,
                        latencyMs = SystemClock.elapsedRealtime() - startedAt,
                        mode = LlmExecutionMode.HEURISTIC,
                        usedFallbackReason = "Model file not found in files/models/llm/"
                    )
                }

                val activeEngine = ensureEngineLocked()
                if (activeEngine == null) {
                    val draft = TicketPromptBuilder.heuristicExtract(transcript)
                    return@withLock LlmExtractionResult(
                        draft = draft,
                        latencyMs = SystemClock.elapsedRealtime() - startedAt,
                        mode = LlmExecutionMode.HEURISTIC,
                        usedFallbackReason = "LiteRT-LM engine failed to initialize"
                    )
                }

                val rawOutput = runCatching {
                    val config = ConversationConfig(
                        systemInstruction = Contents.of(TicketPromptBuilder.SYSTEM_INSTRUCTION),
                        samplerConfig = SamplerConfig(
                            topK = 20,
                            topP = 0.9,
                            temperature = 0.1,
                            seed = 42
                        ),
                        maxOutputToken = 384
                    )
                    activeEngine.createConversation(config).use { conversation ->
                        conversation.sendMessage(
                            TicketPromptBuilder.buildUserPrompt(transcript, sourceLanguage)
                        ).toString()
                    }
                }.getOrElse { error ->
                    releaseEngineLocked()
                    scheduleIdleRelease()
                    val draft = TicketPromptBuilder.heuristicExtract(transcript)
                    return@withLock LlmExtractionResult(
                        draft = draft,
                        latencyMs = SystemClock.elapsedRealtime() - startedAt,
                        mode = LlmExecutionMode.HEURISTIC,
                        usedFallbackReason = error.message ?: "Inference error"
                    )
                }

                scheduleIdleRelease()
                val parsed = TicketPromptBuilder.parseLlmJsonOrNull(rawOutput)
                val elapsed = SystemClock.elapsedRealtime() - startedAt
                if (parsed != null) {
                    LlmExtractionResult(
                        draft = parsed,
                        latencyMs = elapsed,
                        mode = activeMode
                    )
                } else {
                    LlmExtractionResult(
                        draft = TicketPromptBuilder.heuristicExtract(transcript),
                        latencyMs = elapsed,
                        mode = LlmExecutionMode.HEURISTIC,
                        usedFallbackReason = "Model output was not valid JSON"
                    )
                }
            }
        }

    suspend fun release() {
        mutex.withLock {
            cancelIdleRelease()
            releaseEngineLocked()
        }
    }

    fun releaseAsync() {
        scope.launch { release() }
    }

    private fun ensureEngineLocked(): Engine? {
        engine?.let { if (it.isInitialized()) return it }
        val modelPath = ModelLocations.llmModelFile(appContext).absolutePath
        val cacheDir = appContext.cacheDir.absolutePath

        val gpuAttempt = runCatching {
            Engine(
                EngineConfig(
                    modelPath = modelPath,
                    backend = Backend.GPU(),
                    maxNumTokens = 2048,
                    cacheDir = cacheDir
                )
            ).apply { initialize() }
        }.getOrNull()

        if (gpuAttempt != null) {
            engine = gpuAttempt
            activeMode = LlmExecutionMode.GEMMA_GPU
            return gpuAttempt
        }

        val cpuAttempt = runCatching {
            Engine(
                EngineConfig(
                    modelPath = modelPath,
                    backend = Backend.CPU(),
                    maxNumTokens = 2048,
                    cacheDir = cacheDir
                )
            ).apply { initialize() }
        }.getOrNull()

        if (cpuAttempt != null) {
            engine = cpuAttempt
            activeMode = LlmExecutionMode.GEMMA_CPU
            return cpuAttempt
        }

        activeMode = LlmExecutionMode.HEURISTIC
        return null
    }

    private fun releaseEngineLocked() {
        runCatching { engine?.close() }
        engine = null
    }

    private fun scheduleIdleRelease() {
        cancelIdleRelease()
        idleJob = scope.launch {
            delay(IDLE_RELEASE_MS)
            mutex.withLock { releaseEngineLocked() }
        }
    }

    private fun cancelIdleRelease() {
        idleJob?.cancel()
        idleJob = null
    }

    companion object {
        const val IDLE_RELEASE_MS = 3 * 60 * 1000L
    }
}
