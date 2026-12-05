package com.videotagger.app.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class DiagnosticEvent(
    val id: String,
    val timestamp: Long,
    val severity: String,
    val feature: String,
    val operation: String,
    val summary: String,
    val details: String,
    val appVersion: String,
    val androidVersion: String,
    val threadName: String,
    val availableMemoryBytes: Long,
    val recoverable: Boolean
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("timestamp", timestamp); put("severity", severity)
        put("feature", feature); put("operation", operation); put("summary", summary)
        put("details", details); put("appVersion", appVersion); put("androidVersion", androidVersion)
        put("threadName", threadName); put("availableMemoryBytes", availableMemoryBytes)
        put("recoverable", recoverable)
    }

    companion object {
        fun fromJson(json: JSONObject) = DiagnosticEvent(
            id = json.optString("id"), timestamp = json.optLong("timestamp"),
            severity = json.optString("severity", "INFORMATION"), feature = json.optString("feature", "App"),
            operation = json.optString("operation"), summary = json.optString("summary"),
            details = json.optString("details"), appVersion = json.optString("appVersion"),
            androidVersion = json.optString("androidVersion"), threadName = json.optString("threadName"),
            availableMemoryBytes = json.optLong("availableMemoryBytes"), recoverable = json.optBoolean("recoverable", true)
        )
    }
}

/** Local-only, bounded diagnostics. Reporting failures are deliberately swallowed. */
object AppDiagnostics {
    private const val PREFS = "gallery_diagnostics"
    private const val LOGGING_ENABLED = "nonessential_logging_enabled"
    private const val CRASH_MARKER = "crash_report_pending"
    private const val MAX_EVENTS = 1000
    private const val MAX_FILE_BYTES = 8_000_000L
    private const val MAX_DETAIL_CHARS = 18_000
    private val lock = Any()
    private val installed = AtomicBoolean(false)
    private val reportingCrash = AtomicBoolean(false)
    private val writer: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "Gallery-Diagnostics").apply { isDaemon = true }
    }
    @Volatile private var appContext: Context? = null
    @Volatile private var previousHandler: Thread.UncaughtExceptionHandler? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (!installed.compareAndSet(false, true)) return
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            if (reportingCrash.compareAndSet(false, true)) {
                try {
                    val app = appContext
                    if (app != null) {
                        persist(createEvent(app, "CRASH", "App", "Uncaught exception", error.message ?: error.javaClass.simpleName,
                            stackTrace(error), thread, recoverable = false), sync = true)
                        runCatching { File(app.filesDir, CRASH_MARKER).writeText("1") }
                    }
                } catch (_: Throwable) {
                    // The crash handler must never replace or recurse into the original failure.
                }
            }
            runCatching { previousHandler?.uncaughtException(thread, error) }
                .onFailure { Process.killProcess(Process.myPid()); kotlin.system.exitProcess(10) }
            if (previousHandler == null) {
                Process.killProcess(Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    fun recordError(context: Context, feature: String, operation: String, summary: String,
                    error: Throwable? = null, details: String = "", contextDetails: String = "") =
        record(context, "ERROR", feature, operation, summary, error, details, contextDetails, recoverable = true)

    fun recordWarning(context: Context, feature: String, operation: String, summary: String,
                      details: String = "", contextDetails: String = "") =
        record(context, "WARNING", feature, operation, summary, null, details, contextDetails, recoverable = true)

    fun recordInformation(context: Context, feature: String, operation: String, summary: String,
                          details: String = "") =
        record(context, "INFORMATION", feature, operation, summary, null, details, "", recoverable = true)

    private fun record(context: Context, severity: String, feature: String, operation: String, summary: String,
                       error: Throwable?, details: String, contextDetails: String, recoverable: Boolean) {
        val app = context.applicationContext
        runCatching { initialize(app) }
        if (!isEnabled(app)) return
        val sourceThread = Thread.currentThread()
        runCatching {
            writer.execute {
                runCatching {
                    val fullDetails = listOfNotNull(error?.let(::stackTrace), details.takeIf { it.isNotBlank() },
                        contextDetails.takeIf { it.isNotBlank() }).joinToString("\n\n")
                    persist(createEvent(app, severity, feature, operation, summary, fullDetails, sourceThread, recoverable), sync = false)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun createEvent(context: Context, severity: String, feature: String, operation: String,
                            summary: String, details: String, thread: Thread, recoverable: Boolean): DiagnosticEvent {
        val version = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toString() else info.versionCode.toString()
        }.getOrDefault("unknown")
        val memory = runCatching {
            val info = ActivityManager.MemoryInfo()
            (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
            info.availMem
        }.getOrDefault(-1L)
        return DiagnosticEvent(UUID.randomUUID().toString(), System.currentTimeMillis(), severity,
            redact(feature).take(80), redact(operation).take(160), redact(summary).take(240), redact(details).take(MAX_DETAIL_CHARS), version,
            "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", redact(thread.name), memory, recoverable)
    }

    private fun persist(event: DiagnosticEvent, sync: Boolean) = synchronized(lock) {
        val context = appContext ?: return@synchronized
        runCatching {
            val directory = File(context.filesDir, "diagnostics")
            if (!directory.exists() && !directory.mkdirs()) return@runCatching
            val file = File(directory, "events.jsonl")
            file.appendText(event.toJson().toString() + "\n", Charsets.UTF_8)
            if (sync) FileOutputStream(file, true).use { it.fd.sync() }
            val exceedsCountLimit = file.useLines(Charsets.UTF_8) { lines -> lines.take(MAX_EVENTS + 1).count() > MAX_EVENTS }
            if (file.length() > MAX_FILE_BYTES || exceedsCountLimit) {
                val retained = mutableListOf<String>()
                var retainedBytes = 0L
                file.useLines(Charsets.UTF_8) { lines ->
                    for (line in lines.toList().asReversed()) {
                        val lineBytes = line.toByteArray(Charsets.UTF_8).size.toLong() + 1L
                        if (retained.size >= MAX_EVENTS || retainedBytes + lineBytes > MAX_FILE_BYTES) break
                        retained.add(line)
                        retainedBytes += lineBytes
                    }
                }
                retained.reverse()
                val temporary = File(directory, "events.tmp")
                temporary.writeText(retained.joinToString("\n", postfix = if (retained.isEmpty()) "" else "\n"), Charsets.UTF_8)
                runCatching { java.nio.file.Files.move(temporary.toPath(), file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE) }
                    .onFailure { temporary.copyTo(file, overwrite = true); temporary.delete() }
            }
        }
    }

    fun load(context: Context): List<DiagnosticEvent> = runCatching {
        val file = File(context.applicationContext.filesDir, "diagnostics/events.jsonl")
        if (!file.isFile) emptyList() else file.useLines(Charsets.UTF_8) { lines ->
            lines.toList().takeLast(MAX_EVENTS).mapNotNull { line ->
                runCatching { DiagnosticEvent.fromJson(JSONObject(line)) }.getOrNull()
            }.sortedByDescending { it.timestamp }
        }
    }.getOrDefault(emptyList())

    fun clear(context: Context) {
        runCatching { synchronized(lock) { File(context.applicationContext.filesDir, "diagnostics/events.jsonl").delete() } }
        runCatching { File(context.applicationContext.filesDir, CRASH_MARKER).delete() }
    }

    fun isEnabled(context: Context): Boolean = runCatching {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(LOGGING_ENABLED, true)
    }.getOrDefault(true)

    fun setEnabled(context: Context, enabled: Boolean) {
        runCatching { context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(LOGGING_ENABLED, enabled).apply() }
    }

    fun consumeCrashNotice(context: Context): Boolean {
        val marker = File(context.applicationContext.filesDir, CRASH_MARKER)
        return runCatching { marker.isFile.also { marker.delete() } }.getOrDefault(false)
    }

    /** Writes every retained event to one text file and returns a share intent for it. Text extras are too large for big logs. */
    fun exportIntent(context: Context, events: List<DiagnosticEvent>): Intent {
        val app = context.applicationContext
        val dir = File(app.cacheDir, "diagnostics-export").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "gallery-diagnostics-${System.currentTimeMillis()}.txt")
        file.writeText(events.joinToString("\n\n---\n\n", transform = ::format), Charsets.UTF_8)
        val uri = androidx.core.content.FileProvider.getUriForFile(app, "${app.packageName}.diagnostics", file)
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Gallery diagnostic reports (${events.size} events)")
            .putExtra(Intent.EXTRA_STREAM, uri)
        // setClipData returns Unit, so it can't be chained; it lets the share target read the file.
        intent.clipData = android.content.ClipData.newRawUri("", uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return intent
    }

    fun shareIntent(event: DiagnosticEvent? = null, events: List<DiagnosticEvent> = emptyList()): Intent =
        Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, if (event != null) "Gallery diagnostic report" else "Gallery diagnostic reports")
            .putExtra(Intent.EXTRA_TEXT, event?.let(::format) ?: events.take(20).joinToString("\n\n---\n\n", transform = ::format))

    fun format(event: DiagnosticEvent): String = buildString {
        appendLine("${event.severity} · ${event.summary}")
        appendLine("Feature: ${event.feature}")
        appendLine("Operation: ${event.operation.ifBlank { "—" }}")
        appendLine("Time: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(event.timestamp))}")
        appendLine("App: ${event.appVersion} · Android ${event.androidVersion}")
        appendLine("Thread: ${event.threadName.ifBlank { "—" }} · Recoverable: ${event.recoverable}")
        if (event.availableMemoryBytes >= 0) appendLine("Available memory: ${event.availableMemoryBytes / (1024 * 1024)} MB")
        if (event.details.isNotBlank()) appendLine("\nDetails:\n${event.details}")
    }

    private fun stackTrace(error: Throwable): String = runCatching {
        StringWriter().also { writer -> error.printStackTrace(PrintWriter(writer)) }.toString()
    }.getOrDefault("${error.javaClass.name}: ${error.message.orEmpty()}")

    private fun redact(value: String): String = value
        .replace(Regex("(?i)(authorization\\s*[:=]\\s*)(?:bearer|basic)\\s+[^\\s,;]+"), "$1[REDACTED]")
        .replace(Regex("(?im)((?:cookie|set-cookie)\\s*[:=]\\s*)[^\\r\\n]+"), "$1[REDACTED]")
        .replace(Regex("(?i)(password|passwd|token|access[_-]?key|x-api-key|x-auth-token|client[_-]?secret)\\s*[:=]\\s*[^\\s,;]+"), "$1=[REDACTED]")
        .replace(Regex("(?i)([?&](?:token|auth|key|signature|sig|password|session|code|credential)=)[^&#\\s]+"), "$1[REDACTED]")
        .replace(Regex("(?i)(https?://[^\\s?#]+)\\?[^\\s#]+"), "$1?[REDACTED]")
        .replace(Regex("(?i)file://[^\\s,;]+"), "file://[LOCAL_URI_REDACTED]")
        .replace(Regex("(?i)/(?:data/user/\\d+|data/data)/[^\\s,;]+"), "[APP_PRIVATE_PATH_REDACTED]")
        .replace(Regex("(?i)/mnt/user/\\d+/[^\\s,;]+"), "[LOCAL_PATH_REDACTED]")
        .replace(Regex("(?i)/(?:storage/emulated/\\d+|sdcard)/[^\\s,;]+"), "[LOCAL_PATH_REDACTED]")
}
