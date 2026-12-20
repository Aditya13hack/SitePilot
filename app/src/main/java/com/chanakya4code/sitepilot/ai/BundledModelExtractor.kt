package com.chanakya4code.sitepilot.ai

import android.content.Context
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File

data class BundledAssetEntry(
    val assetPath: String,
    val relativeDestPath: String,
    val sizeBytes: Long
)

sealed class ModelExtractionState {
    data object NotNeeded : ModelExtractionState()
    data class Extracting(
        val copiedBytes: Long,
        val totalBytes: Long,
        val currentFile: String
    ) : ModelExtractionState() {
        val fraction: Float
            get() = if (totalBytes > 0L) (copiedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data object Complete : ModelExtractionState()
    data class Failed(val message: String) : ModelExtractionState()
}

/**
 * Unpacks uncompressed AI model assets bundled inside standalone release APKs
 * (`-PbundleModels=true`) into `filesDir/models/` once on first launch.
 * On normal dev builds without bundled assets, checks return immediately in < 1 ms.
 */
object BundledModelExtractor {
    private const val BUFFER_BYTES = 1024 * 1024 // 1 MB streaming buffer
    private const val MIN_HEADROOM_BYTES = 128L * 1024L * 1024L // 128 MB safety margin

    fun discoverMissingAssets(context: Context): List<BundledAssetEntry> {
        val assets = context.assets
        val filesRoot = context.filesDir
        val manifestSizes = readManifestSizes(context)
        val missing = mutableListOf<BundledAssetEntry>()
        val subDirs = listOf("llm", "stt")

        for (sub in subDirs) {
            val assetDir = "models/$sub"
            val names = runCatching { assets.list(assetDir) }.getOrNull().orEmpty()
            for (name in names) {
                val relKey = "$sub/$name"
                val assetPath = "$assetDir/$name"
                val relDest = "models/$sub/$name"
                val expectedSize = manifestSizes[relKey] ?: resolveAssetSize(context, assetPath)
                val destFile = File(filesRoot, relDest)
                val alreadyValid = destFile.isFile &&
                    destFile.length() > 0L &&
                    (expectedSize <= 0L || destFile.length() == expectedSize)
                if (!alreadyValid) {
                    missing.add(BundledAssetEntry(assetPath, relDest, expectedSize))
                }
            }
        }
        return missing
    }

    fun needsExtraction(context: Context): Boolean =
        discoverMissingAssets(context.applicationContext).isNotEmpty()

    fun extractIfNeeded(context: Context): Flow<ModelExtractionState> = flow {
        val appContext = context.applicationContext
        val missing = discoverMissingAssets(appContext)
        if (missing.isEmpty()) {
            emit(ModelExtractionState.NotNeeded)
            return@flow
        }

        appContext.filesDir.mkdirs()
        val totalBytes = missing.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val availableBytes = runCatching {
            StatFs(appContext.filesDir.absolutePath).availableBytes
        }.getOrDefault(Long.MAX_VALUE)

        if (totalBytes > 0L && availableBytes < totalBytes + MIN_HEADROOM_BYTES) {
            val needMb = (totalBytes + MIN_HEADROOM_BYTES) / (1024L * 1024L)
            val freeMb = availableBytes / (1024L * 1024L)
            emit(
                ModelExtractionState.Failed(
                    "Not enough storage to prepare offline AI models (need ~$needMb MB free, $freeMb MB available)."
                )
            )
            return@flow
        }

        val buffer = ByteArray(BUFFER_BYTES)
        var copiedTotal = 0L

        for (entry in missing) {
            val destFile = File(appContext.filesDir, entry.relativeDestPath)
            destFile.parentFile?.mkdirs()
            val tmpFile = File(destFile.parentFile, "${destFile.name}.tmp")
            val displayName = destFile.name

            emit(
                ModelExtractionState.Extracting(
                    copiedBytes = copiedTotal,
                    totalBytes = totalBytes,
                    currentFile = displayName
                )
            )

            try {
                appContext.assets.open(entry.assetPath).use { input ->
                    tmpFile.outputStream().use { output ->
                        var lastEmitMs = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            copiedTotal += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 80L) {
                                lastEmitMs = now
                                emit(
                                    ModelExtractionState.Extracting(
                                        copiedBytes = copiedTotal,
                                        totalBytes = totalBytes,
                                        currentFile = displayName
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }
                if (entry.sizeBytes > 0L && tmpFile.length() != entry.sizeBytes) {
                    tmpFile.delete()
                    emit(ModelExtractionState.Failed("Corrupted extraction for $displayName. Please retry."))
                    return@flow
                }
                if (destFile.exists()) destFile.delete()
                if (!tmpFile.renameTo(destFile)) {
                    tmpFile.copyTo(destFile, overwrite = true)
                    tmpFile.delete()
                }
            } catch (t: Throwable) {
                tmpFile.delete()
                emit(
                    ModelExtractionState.Failed(
                        "Failed unpacking $displayName: ${t.message ?: "storage error"}"
                    )
                )
                return@flow
            }
        }

        emit(ModelExtractionState.Complete)
    }.flowOn(Dispatchers.IO)

    private fun readManifestSizes(context: Context): Map<String, Long> =
        runCatching {
            context.assets.open("models/bundle_manifest.txt").bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val sep = line.indexOf('=')
                    if (sep <= 0) return@mapNotNull null
                    val key = line.substring(0, sep).trim()
                    val size = line.substring(sep + 1).trim().toLongOrNull() ?: return@mapNotNull null
                    key to size
                }.toMap()
            }
        }.getOrDefault(emptyMap())

    private fun resolveAssetSize(context: Context, assetPath: String): Long =
        runCatching {
            context.assets.openFd(assetPath).use { it.length }
        }.getOrElse {
            runCatching {
                context.assets.open(assetPath).use { input ->
                    var count = 0L
                    val scratch = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(scratch)
                        if (n <= 0) break
                        count += n
                    }
                    count
                }
            }.getOrDefault(-1L)
        }
}
