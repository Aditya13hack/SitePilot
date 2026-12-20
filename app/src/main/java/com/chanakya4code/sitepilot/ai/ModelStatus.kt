package com.chanakya4code.sitepilot.ai

import android.content.Context
import java.io.File

data class LocalModelStatus(
    val sttDirPath: String,
    val sherpaAarPresent: Boolean,
    val sttModelReady: Boolean,
    val sttSummary: String,
    val llmModelPath: String,
    val llmModelReady: Boolean,
    val llmFileSizeMb: Long,
    val adbPushCommand: String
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

    fun inspectStatus(context: Context): LocalModelStatus {
        val pkg = context.applicationContext.packageName
        val llmFile = llmModelFile(context)
        val sttFolder = sttDir(context)
        val aarPresent = isSherpaRuntimeAvailable()

        val sttFiles = sttFolder.listFiles().orEmpty()
        val hasTokens = sttFiles.any { it.name.equals("tokens.txt", ignoreCase = true) }
        val hasOnnx = sttFiles.any { it.extension.equals("onnx", ignoreCase = true) }
        val sttReady = aarPresent && hasTokens && hasOnnx

        val sttSummary = when {
            sttReady -> "Sherpa-ONNX active (${sttFiles.count { it.extension == "onnx" }} ONNX files)"
            aarPresent && !hasOnnx -> "AAR loaded — push ONNX model + tokens.txt to models/stt/"
            !aarPresent && hasOnnx -> "ONNX files found — add app/libs/sherpa-onnx.aar and rebuild"
            else -> "Fallback active (Android offline SpeechRecognizer / manual input)"
        }

        val llmReady = llmFile.isFile && llmFile.length() > 1024L * 1024L
        val llmSizeMb = if (llmFile.isFile) llmFile.length() / (1024L * 1024L) else 0L

        val pushCmd = buildString {
            appendLine("adb shell \"run-as $pkg mkdir -p files/models/llm files/models/stt\"")
            appendLine("adb push $LLM_FILE_NAME /data/local/tmp/")
            appendLine("adb shell \"run-as $pkg cp /data/local/tmp/$LLM_FILE_NAME files/models/llm/\"")
            appendLine("adb push tiny.en-encoder.int8.onnx tiny.en-decoder.int8.onnx tokens.txt /data/local/tmp/")
            append("adb shell \"run-as $pkg cp /data/local/tmp/tiny.en-encoder.int8.onnx /data/local/tmp/tiny.en-decoder.int8.onnx /data/local/tmp/tokens.txt files/models/stt/\"")
        }

        return LocalModelStatus(
            sttDirPath = sttFolder.absolutePath,
            sherpaAarPresent = aarPresent,
            sttModelReady = sttReady,
            sttSummary = sttSummary,
            llmModelPath = llmFile.absolutePath,
            llmModelReady = llmReady,
            llmFileSizeMb = llmSizeMb,
            adbPushCommand = pushCmd
        )
    }
}
