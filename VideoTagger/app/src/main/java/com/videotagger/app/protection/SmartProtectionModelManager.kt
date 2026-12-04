package com.videotagger.app.protection

import android.content.Context
import com.videotagger.app.diagnostics.AppDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

internal data class SmartProtectionModelSpec(
    val id: String,
    val fileName: String,
    val sourceClasses: List<String>,
    val category: String,
    val bytes: Long,
    val sha256: String
)

data class SmartProtectionModelProgress(
    val modelName: String = "",
    val installedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val installing: Boolean = false,
    val error: String? = null
) {
    val percent: Int get() = if (totalBytes <= 0L) 0 else (installedBytes * 100L / totalBytes).toInt().coerceIn(0, 100)
}

/** Installs packaged segmentation heads on demand, verifies their digests, and caches them privately. */
object SmartProtectionModelManager {
    private val lock = Mutex()
    private val jobGuard = Any()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var installJob: kotlinx.coroutines.Job? = null
    private val failedModels = mutableSetOf<String>()
    private val mutableProgress = MutableStateFlow(SmartProtectionModelProgress())
    val progress = mutableProgress.asStateFlow()

    internal val models = listOf(
        SmartProtectionModelSpec("nipple", "nsfw-seg-breast-s.onnx", listOf("breast", "areola", "nipple"), "nipple",
            40_516_239L, "88fe160bc203e2cb6362e767e814e08f6702ef3cf35c6a237862a2ea39fda715"),
        SmartProtectionModelSpec("nude_breasts", "nsfw-seg-breast-s.onnx", listOf("breast", "areola", "nipple"), "nude_breasts",
            40_516_239L, "88fe160bc203e2cb6362e767e814e08f6702ef3cf35c6a237862a2ea39fda715"),
        SmartProtectionModelSpec("vagina", "nsfw-seg-vagina-s.onnx", listOf("vagina"), "vagina",
            40_513_115L, "75426f1c41e9dc41c5859af6697b895e98587603ea2e4957ebaca9e102bc4ba4"),
        SmartProtectionModelSpec("penis", "nsfw-seg-penis-s.onnx", listOf("penis"), "penis",
            40_513_114L, "7c01ccfa58ece44a5d015663b233cb2e908fa72809e2b8a0757546e74b40f7cc")
    )

    internal fun modelsFor(enabledCategories: Set<String>): List<SmartProtectionModelSpec> =
        models.filter { it.category in enabledCategories }

    internal fun isInstalled(context: Context, spec: SmartProtectionModelSpec): Boolean =
        File(context.applicationContext.filesDir, "smart_protection/models/${spec.fileName}")
            .let { it.isFile && it.length() == spec.bytes }

    internal fun requestInstall(context: Context, enabledCategories: Set<String>, retry: Boolean = false) {
        val needed = modelsFor(enabledCategories).distinctBy { it.fileName }
        if (needed.isEmpty()) return
        if (!retry && needed.all { isInstalled(context, it) }) return
        synchronized(jobGuard) {
            if (retry) {
                mutableProgress.value = SmartProtectionModelProgress()
                failedModels.removeAll(needed.map { it.id }.toSet())
            }
            if (installJob?.isActive == true || (mutableProgress.value.error != null && !retry)) return
            installJob = downloadScope.launch {
                val failures = ArrayList<String>()
                val failed = synchronized(jobGuard) { failedModels.toSet() }
                needed.filterNot { isInstalled(context, it) || it.id in failed }.forEach { spec ->
                    runCatching { ensureInstalled(context, spec) }.onFailure { failure ->
                        failures += "${spec.category}: ${failure.message.orEmpty()}"
                        synchronized(jobGuard) { failedModels += spec.id }
                        AppDiagnostics.recordWarning(context, "Smart Protection", "Installing segmentation model",
                            "A packaged segmentation model could not be verified and installed; box detection remains available",
                            "model=${spec.fileName}; ${failure.message.orEmpty()}")
                    }
                }
                if (failures.isNotEmpty()) mutableProgress.value = SmartProtectionModelProgress(
                    modelName = "segmentation", error = failures.joinToString("; ").take(240))
            }
        }
    }

    /** Copies required packaged weights off the player analysis coroutine so box detection stays responsive. */
    fun installedModelCount(context: Context): Int = models.distinctBy { it.fileName }.count { spec ->
        File(context.applicationContext.filesDir, "smart_protection/models/${spec.fileName}")
            .let { it.isFile && it.length() == spec.bytes }
    }

    internal suspend fun ensureInstalled(context: Context, spec: SmartProtectionModelSpec): File = withContext(Dispatchers.IO) {
        lock.withLock {
            val directory = File(context.applicationContext.filesDir, "smart_protection/models")
            if (!directory.exists() && !directory.mkdirs()) throw IOException("Could not create the private Smart Protection model folder.")
            val model = File(directory, spec.fileName)
            if (model.isFile && model.length() == spec.bytes && sha256(model) == spec.sha256) return@withLock model
            if (model.exists() && !model.delete()) throw IOException("Could not replace the invalid ${spec.fileName} model.")
            val assetPath = "smart_protection/models/${spec.fileName}"
            val packagedAsset = runCatching { context.assets.list("smart_protection/models").orEmpty().contains(spec.fileName) }
                .getOrDefault(false)
            if (packagedAsset) {
                val partial = File(directory, "${spec.fileName}.part")
                if (partial.exists()) partial.delete()
                mutableProgress.value = SmartProtectionModelProgress(spec.category, totalBytes = spec.bytes, installing = true)
                context.assets.open(assetPath).use { input -> FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    var copied = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        copied += count
                        mutableProgress.value = SmartProtectionModelProgress(spec.category, copied, spec.bytes, installing = true)
                    }
                    output.fd.sync()
                } }
                if (partial.length() != spec.bytes || sha256(partial) != spec.sha256) {
                    partial.delete()
                    throw IOException("The packaged ${spec.fileName} model failed integrity verification.")
                }
                if (!partial.renameTo(model)) throw IOException("Could not install packaged ${spec.fileName} in app-private storage.")
                AppDiagnostics.recordInformation(context, "Smart Protection", "Installing segmentation model",
                    "A packaged segmentation model was verified and copied to this device",
                    "model=${spec.fileName}; bytes=${spec.bytes}; sha256=${spec.sha256}; source=app assets")
                mutableProgress.value = SmartProtectionModelProgress(spec.category, spec.bytes, spec.bytes)
                model
            } else {
                throw IOException("Packaged model ${spec.fileName} is missing; reinstall the app package.")
            }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
