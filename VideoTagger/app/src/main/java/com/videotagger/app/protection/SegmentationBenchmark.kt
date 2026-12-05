package com.videotagger.app.protection

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.os.Debug
import com.videotagger.app.diagnostics.AppDiagnostics
import java.io.File
import java.nio.FloatBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * On-device benchmark. Each model is run on the CPU provider and on the current provider (NNAPI) in separate sessions,
 * so the two can be compared. It reports session initialization, the first (warm-up) run, repeated-inference latency
 * and native memory. It never changes the provider the app uses.
 */
object SegmentationBenchmark {
    private const val FEATURE = "Smart Protection benchmark"
    private const val WARMUP_RUNS = 3
    private const val MEASURED_RUNS = 30
    private const val DEFAULT_INPUT_SIZE = 640L
    private const val BYTES_PER_MB = 1_048_576.0

    data class Result(
        val model: String,
        val provider: String,
        val initMs: Long,
        val warmupMs: Long,
        val medianMs: Double,
        val p90Ms: Double,
        val minMs: Double,
        val maxMs: Double,
        val nativeHeapDeltaMb: Double,
        val error: String?
    ) {
        fun describe(): String = if (error != null) {
            "Failed: $error"
        } else {
            "init ${initMs} ms · warm-up ${warmupMs} ms · median ${fmt(medianMs)} ms · p90 ${fmt(p90Ms)} ms · " +
                "min ${fmt(minMs)} · max ${fmt(maxMs)} · native heap +${fmt(nativeHeapDeltaMb)} MB · $MEASURED_RUNS runs"
        }

        fun summary(): String = "$model | $provider | ${describe()}"

        private fun fmt(value: Double) = "%.1f".format(value)
    }

    private class Source(val name: String, val load: suspend () -> File)

    /** Runs every model on both providers. [onProgress] is called on the caller's dispatcher before each step. */
    suspend fun run(context: Context, onProgress: (String) -> Unit = {}): List<Result> {
        val app = context.applicationContext
        val results = mutableListOf<Result>()
        val models = sources(app)
        val total = models.size * 2
        var step = 0
        val copies = File(app.cacheDir, "benchmark-models").apply { mkdirs() }
        try {
            for (source in models) {
                val file = try {
                    source.load()
                } catch (failure: Exception) {
                    step += 2
                    val failed = Result(source.name, "-", 0, 0, 0.0, 0.0, 0.0, 0.0, 0.0, failure.message ?: "model not available")
                    results += failed
                    logResult(app, failed)
                    continue
                }
                for (forceCpu in listOf(true, false)) {
                    step++
                    val label = if (forceCpu) "CPU" else "current provider"
                    onProgress("${source.name} · $label  ($step of $total)")
                    val result = withContext(Dispatchers.Default) { benchmark(app, source.name, file, forceCpu) }
                    results += result
                    logResult(app, result)
                }
            }
        } finally {
            copies.deleteRecursively()
        }
        withContext(Dispatchers.IO) {
            AppDiagnostics.recordInformation(app, FEATURE, "Benchmark complete", "Segmentation benchmark finished: ${results.size} measurements",
                results.joinToString("\n") { it.summary() })
        }
        return results
    }

    private suspend fun logResult(app: Context, result: Result) = withContext(Dispatchers.IO) {
        AppDiagnostics.recordInformation(app, FEATURE, "Benchmark result", result.summary(), "")
    }

    private fun sources(app: Context): List<Source> {
        val list = mutableListOf<Source>()
        for (spec in SmartProtectionModelManager.models.distinctBy { it.fileName }) {
            list += Source(spec.fileName) { SmartProtectionModelManager.ensureInstalled(app, spec) }
        }
        list += Source("erax-anti-nsfw-yolo11n-v1.1.onnx") { copyAsset(app, "smart_protection/erax-anti-nsfw-yolo11n-v1.1.onnx") }
        // The custom YOLO11-seg model is not packaged. The detector uses the copy in app storage, so the benchmark does too.
        val custom = File(app.filesDir, SmartProtectionDetector.SEGMENTATION_MODEL_FILE)
        list += Source(SmartProtectionDetector.SEGMENTATION_ASSET_NAME) {
            if (custom.isFile) custom else error("not installed on this device")
        }
        return list
    }

    private suspend fun copyAsset(app: Context, assetPath: String): File = withContext(Dispatchers.IO) {
        val out = File(File(app.cacheDir, "benchmark-models"), assetPath.substringAfterLast('/'))
        app.assets.open(assetPath).use { input -> out.outputStream().use { input.copyTo(it) } }
        out
    }

    private fun benchmark(app: Context, name: String, file: File, forceCpu: Boolean): Result {
        var session: SmartProtectionOrtSession? = null
        var tensor: OnnxTensor? = null
        return try {
            val heapBefore = Debug.getNativeHeapAllocatedSize()
            val initStart = System.nanoTime()
            val created = SmartProtectionSessionFactory.create(app, file, FEATURE, forceCpu)
            session = created
            val initMs = (System.nanoTime() - initStart) / 1_000_000L
            val ort = created.session
            val inputName = ort.inputNames.first()
            val info = ort.inputInfo[inputName]?.info as? TensorInfo ?: error("The model input is not a tensor")
            val shape = info.shape.map { if (it <= 0L) DEFAULT_INPUT_SIZE else it }.toLongArray()
            val size = shape.fold(1L) { acc, dim -> acc * dim }.toInt()
            val input = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), FloatBuffer.wrap(FloatArray(size) { 0.5f }), shape)
            tensor = input
            val inputs = mapOf(inputName to input)

            val warmupStart = System.nanoTime()
            ort.run(inputs).use { }
            val warmupMs = (System.nanoTime() - warmupStart) / 1_000_000L
            repeat(WARMUP_RUNS - 1) { ort.run(inputs).use { } }

            val times = DoubleArray(MEASURED_RUNS)
            for (i in 0 until MEASURED_RUNS) {
                val start = System.nanoTime()
                ort.run(inputs).use { }
                times[i] = (System.nanoTime() - start) / 1_000_000.0
            }
            times.sort()
            val heapDeltaMb = (Debug.getNativeHeapAllocatedSize() - heapBefore) / BYTES_PER_MB
            Result(name, created.provider, initMs, warmupMs,
                medianMs = times[MEASURED_RUNS / 2], p90Ms = times[(MEASURED_RUNS * 9) / 10],
                minMs = times.first(), maxMs = times.last(), nativeHeapDeltaMb = heapDeltaMb, error = null)
        } catch (failure: Exception) {
            Result(name, session?.provider ?: if (forceCpu) "CPU" else "current provider", 0, 0, 0.0, 0.0, 0.0, 0.0, 0.0,
                failure.message ?: failure.javaClass.simpleName)
        } finally {
            tensor?.close()
            session?.session?.close()
        }
    }
}
