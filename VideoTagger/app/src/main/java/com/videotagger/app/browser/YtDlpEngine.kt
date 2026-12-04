package com.videotagger.app.browser

import android.content.Context
import com.chaquo.python.Python
import com.videotagger.app.diagnostics.AppDiagnostics
import org.json.JSONObject

data class YtDlpFormat(
    val formatId: String,
    val extension: String,
    val quality: String,
    val kind: String,
    val fileSize: Long?,
    val formatNote: String
)

data class YtDlpExtraction(val title: String, val formats: List<YtDlpFormat>, val thumbnailUrl: String? = null)

object YtDlpEngine {
    fun inspect(context: Context, url: String, userAgent: String, cookieFile: String?): YtDlpExtraction {
        try {
            ensureStarted(context)
            val result = Python.getInstance().getModule("gallery_ytdlp").callAttr(
                "inspect_formats", url, userAgent, cookieFile.orEmpty()
            ).toString()
            val json = JSONObject(result)
            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "No downloadable formats were found."))
            val rows = json.optJSONArray("formats") ?: throw IllegalStateException("The extractor returned no formats.")
            val formats = (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                val formatId = row.optString("format_id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val hasVideo = row.optBoolean("has_video")
                val hasAudio = row.optBoolean("has_audio")
                val kind = when {
                    hasVideo && hasAudio -> "Video + audio"
                    hasVideo -> "Video only"
                    hasAudio -> "Audio only"
                    else -> return@mapNotNull null
                }
                YtDlpFormat(
                    formatId = formatId,
                    extension = row.optString("ext", "media"),
                    quality = row.optString("resolution", "")
                        .ifBlank { row.optString("abr", "").takeIf { it.isNotBlank() }?.let { "$it kbps audio" }.orEmpty() },
                    kind = kind,
                    fileSize = row.optLong("filesize", -1L).takeIf { it > 0L },
                    formatNote = row.optString("format_note", "")
                )
            }
            if (formats.isEmpty()) throw IllegalStateException("This page has no downloadable audio or video formats.")
            val thumbnail = json.optString("thumbnail").takeIf { it.startsWith("https://") || it.startsWith("http://") }
            return YtDlpExtraction(json.optString("title", "Video"), formats, thumbnail)
        } catch (error: Exception) {
            AppDiagnostics.recordError(context, "Downloads", "Extract available formats", "Media format extraction failed", error,
                contextDetails = "URL and cookie values are intentionally omitted.")
            throw error
        }
    }

    fun ensureStarted(context: Context) {
        if (!Python.isStarted()) Python.start(com.chaquo.python.android.AndroidPlatform(context.applicationContext))
    }
}
