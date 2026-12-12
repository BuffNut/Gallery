package com.videotagger.app.protection

import android.content.Context
import android.os.Build
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtProvider
import ai.onnxruntime.OrtSession
import com.videotagger.app.diagnostics.AppDiagnostics
import java.io.File

internal data class SmartProtectionOrtSession(val session: OrtSession, val provider: String)

/** Chooses only providers compiled into the installed ONNX Runtime package and always keeps CPU fallback. */
internal object SmartProtectionSessionFactory {
    fun create(context: Context, modelFile: File, feature: String, forceCpu: Boolean = false): SmartProtectionOrtSession {
        val environment = OrtEnvironment.getEnvironment()
        val available: Set<OrtProvider> = runCatching { OrtEnvironment.getAvailableProviders().toSet() }.getOrDefault(emptySet())
        val cpuOnly = forceCpu || SmartProtectionTuning.puryFiProvider == "CPU" || SmartProtectionTuning.puryFiProvider == "XNNPACK"
        val candidates = if (cpuOnly) emptyList() else buildList {
            if (OrtProvider.QNN in available) add(OrtProvider.QNN)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && OrtProvider.NNAPI in available) add(OrtProvider.NNAPI)
        }

        // XNNPACK: optimised CPU kernels bundled with ONNX Runtime. Unsupported operators still run on the CPU.
        if (!forceCpu && SmartProtectionTuning.puryFiProvider == "XNNPACK") {
            val options = OrtSession.SessionOptions()
            try {
                options.setIntraOpNumThreads(SmartProtectionTuning.cpuThreads)
                options.addXnnpack(emptyMap())
                val session = environment.createSession(modelFile.absolutePath, options)
                AppDiagnostics.recordInformation(context, feature, "Initializing inference provider",
                    "ONNX Runtime is using the XNNPACK CPU kernels", "model_file=${modelFile.name}; threads=${SmartProtectionTuning.cpuThreads}")
                return SmartProtectionOrtSession(session, "XNNPACK")
            } catch (error: Exception) {
                AppDiagnostics.recordWarning(context, feature, "Initializing inference provider",
                    "XNNPACK could not load the model; using the plain CPU provider",
                    "model_file=${modelFile.name}; ${error.message.orEmpty()}")
            } finally {
                options.close()
            }
        }

        for (provider in candidates) {
            val options = OrtSession.SessionOptions()
            try {
                options.setIntraOpNumThreads(2)
                when (provider) {
                    OrtProvider.NNAPI -> options.addNnapi()
                    OrtProvider.QNN -> options.addQnn(mapOf("backend_type" to "htp"))
                    else -> continue
                }
                val session = environment.createSession(modelFile.absolutePath, options)
                val selected = when (provider) {
                    OrtProvider.NNAPI -> "NNAPI (CPU fallback allowed)"
                    OrtProvider.QNN -> "Qualcomm QNN HTP (CPU fallback allowed)"
                    else -> provider.name
                }
                AppDiagnostics.recordInformation(context, feature, "Initializing inference provider",
                    "ONNX Runtime selected an available Android acceleration provider", "provider=$selected; model_file=${modelFile.name}")
                return SmartProtectionOrtSession(session, selected)
            } catch (error: Exception) {
                AppDiagnostics.recordWarning(context, feature, "Initializing inference provider",
                    "An available ONNX acceleration provider could not load the model",
                    "provider=${provider.name}; model_file=${modelFile.name}; ${error.message.orEmpty()}")
            } finally {
                options.close()
            }
        }

        val options = OrtSession.SessionOptions()
        return try {
            options.setIntraOpNumThreads(SmartProtectionTuning.cpuThreads)
            val session = environment.createSession(modelFile.absolutePath, options)
            AppDiagnostics.recordInformation(context, feature, "Initializing inference provider",
                "ONNX Runtime is using its CPU provider", "model_file=${modelFile.name}; threads=${SmartProtectionTuning.cpuThreads}; available_providers=${available.joinToString { it.name }}")
            SmartProtectionOrtSession(session, "CPU")
        } finally {
            options.close()
        }
    }
}
