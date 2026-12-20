package com.chanakya4code.sitepilot.ai

import android.content.Context
import java.io.File

data class LocalModelStatus(
    val sttDirPath: String,
    val sherpaAarPresent: Boolean,
    val hasSttModelFiles: Boolean,
    val sttModelReady: Boolean,
    val sttIsMultilingual: Boolean,
    val sttSummary: String,
    val llmModelPath: String,
    val llmModelReady: Boolean,
    val llmFileSizeMb: Long,
    val adbPushCommand: String,
    val multilingualSttHelpCommand: String
)

object ModelLocations {
    const val LLM_RELATIVE_DIR = "models/llm"
    const val LLM_FILE_NAME = "gemma-3-1b-it.litertlm"
    const val STT_RELATIVE_DIR = "models/stt"
    private const val SHERPA_CLASS = "com.k2fsa.sherpa.onnx.OfflineRecognizer"

    fun llmDir(context: Context): File =
        File(context.applicationContext.filesDir, LLM_RELATIVE_DIR)

    fun llmModelFile(context: Context): File =
        File(llmDir(context), LLM_FILE_NAME)

    fun sttDir(context: Context): File =
        File(context.applicationContext.filesDir, STT_RELATIVE_DIR)

    fun isSherpaRuntimeAvailable(): Boolean = try {
        Class.forName(SHERPA_CLASS)
        true
    } catch (_: Throwable) {
        false
    }

    fun findTokensFile(dir: File): File? {
        val files = dir.listFiles().orEmpty()
        return files.firstOrNull { it.name.equals("tokens.txt", ignoreCase = true) }
            ?: files.firstOrNull { it.name.equals("small-tokens.txt", ignoreCase = true) }
            ?: files.firstOrNull { it.name.endsWith("-tokens.txt", ignoreCase = true) }
    }

    fun isMultilingualSttPresent(context: Context): Boolean {
        val dir = sttDir(context)
        val files = dir.listFiles().orEmpty()
        val hasTokens = findTokensFile(dir) != null
        if (!hasTokens) return false
        val encoders = files.filter {
            it.name.contains("encoder", true) &&
                it.extension.equals("onnx", true) &&
                !it.name.contains("tiny", ignoreCase = true) &&
                !it.name.contains(".en", ignoreCase = true)
        }
        val decoders = files.filter {
            it.name.contains("decoder", true) &&
                it.extension.equals("onnx", true) &&
                !it.name.contains("tiny", ignoreCase = true) &&
                !it.name.contains(".en", ignoreCase = true)
        }
        val singleModels = files.filter {
            it.extension.equals("onnx", true) &&
                !it.name.contains("encoder", true) &&
                !it.name.contains("decoder", true) &&
                !it.name.contains("joiner", true) &&
                !it.name.contains("tiny", ignoreCase = true) &&
                !it.name.contains(".en", ignoreCase = true)
        }
        return (encoders.isNotEmpty() && decoders.isNotEmpty()) || singleModels.isNotEmpty()
    }

    fun inspectStatus(context: Context): LocalModelStatus {
        val pkg = context.applicationContext.packageName
        val llmFile = llmModelFile(context)
        val sttFolder = sttDir(context)
        val aarPresent = isSherpaRuntimeAvailable()

        val sttFiles = sttFolder.listFiles().orEmpty()
        val hasTokens = findTokensFile(sttFolder) != null
        val hasMultilingualOnnx = isMultilingualSttPresent(context)
        val hasAnyOnnx = sttFiles.any { it.extension.equals("onnx", ignoreCase = true) }
        val sttReady = aarPresent && hasTokens && hasMultilingualOnnx
        val isMultilingual = sttReady

        val sttSummary = when {
            sttReady ->
                "Whisper Small active (EN / HI / Hinglish / MR / KN → EN)"
            aarPresent && hasAnyOnnx && !hasMultilingualOnnx ->
                "Legacy/English-only model ignored — push whisper-small (int8) + tokens.txt"
            aarPresent && !hasAnyOnnx ->
                "AAR loaded — push whisper-small (int8) + tokens.txt to models/stt/"
            !aarPresent && hasAnyOnnx ->
                "ONNX files found — add app/libs/sherpa-onnx.aar and rebuild"
            else ->
                "Fallback active (Android offline SpeechRecognizer / manual input)"
        }

        val llmReady = llmFile.isFile && llmFile.length() > 1024L * 1024L
        val llmSizeMb = if (llmFile.isFile) llmFile.length() / (1024L * 1024L) else 0L

        val pushCmd = buildString {
            appendLine("adb shell \"run-as $pkg mkdir -p files/models/llm files/models/stt\"")
            appendLine("adb push $LLM_FILE_NAME /data/local/tmp/")
            appendLine("adb shell \"run-as $pkg cp /data/local/tmp/$LLM_FILE_NAME files/models/llm/\"")
            appendLine("adb push small-encoder.int8.onnx small-decoder.int8.onnx tokens.txt /data/local/tmp/")
            append("adb shell \"run-as $pkg cp /data/local/tmp/small-encoder.int8.onnx /data/local/tmp/small-decoder.int8.onnx /data/local/tmp/tokens.txt files/models/stt/\"")
        }

        val multilingualCmd = buildString {
            appendLine("# Provision multilingual Whisper Small int8 (EN + HI + Hinglish + MR + KN -> EN)")
            appendLine("adb shell \"run-as $pkg rm -f files/models/stt/*.onnx files/models/stt/*tokens.txt\"")
            appendLine("adb push small-encoder.int8.onnx small-decoder.int8.onnx tokens.txt /data/local/tmp/")
            append("adb shell \"run-as $pkg cp /data/local/tmp/small-encoder.int8.onnx /data/local/tmp/small-decoder.int8.onnx /data/local/tmp/tokens.txt files/models/stt/\"")
        }

        return LocalModelStatus(
            sttDirPath = sttFolder.absolutePath,
            sherpaAarPresent = aarPresent,
            hasSttModelFiles = hasTokens && hasAnyOnnx,
            sttModelReady = sttReady,
            sttIsMultilingual = isMultilingual,
            sttSummary = sttSummary,
            llmModelPath = llmFile.absolutePath,
            llmModelReady = llmReady,
            llmFileSizeMb = llmSizeMb,
            adbPushCommand = pushCmd,
            multilingualSttHelpCommand = multilingualCmd
        )
    }
}
