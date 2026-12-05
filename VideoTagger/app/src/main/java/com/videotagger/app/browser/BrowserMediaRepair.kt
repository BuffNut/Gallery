package com.videotagger.app.browser

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.abs

/** Container identified from the file's bytes. File names and extensions are never trusted. */
enum class MediaContainer { MP4, MPEG_TS, OTHER }

/**
 * Result of checking one browser download.
 * [file] is what the caller should use from now on: the original, unless a verified repair replaced it.
 * [reason] explains a skipped or partial repair. It never contains URLs, cookies or media content.
 */
data class RepairOutcome(
    val file: File,
    val container: MediaContainer,
    val repaired: Boolean,
    val hasVideo: Boolean,
    val hasAudio: Boolean,
    val reason: String? = null,
)

/**
 * Makes browser downloads seekable by rewriting MPEG-TS data, or MP4 data without a seek index, as an indexed MP4.
 *
 * - Samples are copied, never decoded or re-encoded, so quality and codecs are unchanged.
 * - A repaired file is only accepted after it passes [verifyOutput]: same sample counts, same duration,
 *   a seekable index, and correct seeks near the start, middle and end.
 * - An original file is only replaced after the verified copy exists, using a single rename.
 */
object BrowserMediaRepair {
    private const val TAG = "GalleryMediaRepair"
    private const val DURATION_TOLERANCE_US = 1_000_000L
    // The closest sync sample may sit up to one GOP away from the requested time.
    private const val SEEK_TOLERANCE_US = 10_000_000L
    private const val FREE_SPACE_MARGIN = 64L * 1024 * 1024
    private val MP4_FIRST_ATOMS = setOf("ftyp", "moov", "mdat", "free", "skip", "wide", "styp", "sidx")

    /** Detects the container from the bytes on disk. */
    fun detectContainer(file: File): MediaContainer = when {
        !file.isFile || file.length() < 16L -> MediaContainer.OTHER
        isTransportStream(file) -> MediaContainer.MPEG_TS
        readMp4Layout(file) != null -> MediaContainer.MP4
        else -> MediaContainer.OTHER
    }

    /** Returns (hasVideo, hasAudio), or null when the platform extractor cannot open the file. */
    fun probeTracks(file: File): Pair<Boolean, Boolean>? = runCatching {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            var video = false
            var audio = false
            for (index in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) video = true
                if (mime.startsWith("audio/")) audio = true
            }
            video to audio
        } finally {
            extractor.release()
        }
    }.getOrNull()

    /**
     * Checks a completed download that is saved in a public folder and, only if it needs it, replaces it
     * with a verified seekable MP4. Used for DownloadManager downloads and the one-time scan.
     */
    fun repairInPlace(file: File): RepairOutcome {
        val container = detectContainer(file)
        val probe = if (container == MediaContainer.OTHER) null else probeTracks(file)
        val hasVideo = probe?.first == true
        val hasAudio = probe?.second == true
        val needsRepair = container == MediaContainer.MPEG_TS ||
            (container == MediaContainer.MP4 && readMp4Layout(file)?.seekable != true)
        if (!needsRepair) return RepairOutcome(file, container, false, hasVideo, hasAudio)

        val dir = file.parentFile
            ?: return RepairOutcome(file, container, false, hasVideo, hasAudio, "The file has no folder to write into")
        if (dir.usableSpace < file.length() + FREE_SPACE_MARGIN) {
            return RepairOutcome(file, container, false, hasVideo, hasAudio,
                "Not enough free storage for a safe repair; the original was kept")
        }

        val temp = File(dir, ".${file.nameWithoutExtension}.repairing.mp4")
        val problem = buildVerifiedMp4(listOf(Input(file, setOf("video", "audio"))), temp)
        if (problem != null) {
            return RepairOutcome(file, container, false, hasVideo, hasAudio, "Repair skipped because $problem; the original was kept")
        }

        val target = if (file.name.equals("${file.nameWithoutExtension}.mp4", ignoreCase = true)) file
            else uniqueMp4Name(dir, file.nameWithoutExtension)
        return try {
            // The verified copy replaces the original in one rename. The original is only removed after that.
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            if (target.absolutePath != file.absolutePath) file.delete()
            RepairOutcome(target, container, true, hasVideo, hasAudio)
        } catch (error: Throwable) {
            temp.delete()
            RepairOutcome(file, container, false, hasVideo, hasAudio, "The repaired file could not be saved; the original was kept")
        }
    }

    /**
     * Staging-only repair for yt-dlp output. Writes a verified copy into [workDir] and never touches [source].
     * When [audio] is a separate track, it is placed in the same MP4. If that fails, the video is saved on its
     * own and the outcome's reason says that the sound is missing.
     */
    fun prepareStaging(source: File, audio: File?, workDir: File, baseName: String): RepairOutcome {
        val container = detectContainer(source)
        val probe = if (container == MediaContainer.OTHER) null else probeTracks(source)
        val hasVideo = probe?.first == true
        val sourceHasAudio = probe?.second == true
        val needsRepair = audio != null || container == MediaContainer.MPEG_TS ||
            (container == MediaContainer.MP4 && readMp4Layout(source)?.seekable != true)
        if (!needsRepair) return RepairOutcome(source, container, false, hasVideo, sourceHasAudio)

        val target = File(workDir, "$baseName.repaired.mp4")
        val withAudio = if (audio != null) {
            listOf(Input(source, setOf("video")), Input(audio, setOf("audio")))
        } else {
            listOf(Input(source, setOf("video", "audio")))
        }
        var problem = buildVerifiedMp4(withAudio, target)
        var warning: String? = null
        if (problem != null && audio != null) {
            warning = "The separate audio track could not be placed in the MP4 ($problem), so this file has no sound"
            problem = buildVerifiedMp4(listOf(Input(source, setOf("video"))), target)
        }
        if (problem != null) {
            return RepairOutcome(source, container, false, hasVideo, sourceHasAudio,
                "Repair skipped because $problem; the original was kept")
        }
        val hasAudio = warning == null && (sourceHasAudio || audio != null)
        return RepairOutcome(target, container, true, hasVideo, hasAudio, warning)
    }

    // ---- Verification -----------------------------------------------------------------------------

    /** Writes [target] and verifies it. Returns null when verified, otherwise the reason it was rejected. */
    private fun buildVerifiedMp4(inputs: List<Input>, target: File): String? {
        target.delete()
        val problem = try {
            val stats = remux(inputs, target)
            verifyOutput(target, stats)
        } catch (error: Throwable) {
            Log.w(TAG, "Media repair attempt failed", error)
            "the remux step failed (${error.javaClass.simpleName})"
        }
        if (problem != null) target.delete()
        return problem
    }

    private fun verifyOutput(output: File, expected: RemuxStats): String? {
        val layout = readMp4Layout(output) ?: return "the output is not a readable MP4"
        if (!layout.seekable) return "the output still has no seekable index"
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(output.absolutePath)
            val kindByTrack = HashMap<Int, String>()
            for (index in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
                val kind = when {
                    mime.startsWith("video/") -> "video"
                    mime.startsWith("audio/") -> "audio"
                    else -> null
                }
                if (kind != null) {
                    kindByTrack[index] = kind
                    extractor.selectTrack(index)
                }
            }
            if (kindByTrack.isEmpty()) return "the output has no playable tracks"

            val counts = HashMap<String, Long>()
            var first = Long.MAX_VALUE
            var last = Long.MIN_VALUE
            while (extractor.sampleTrackIndex >= 0) {
                val kind = kindByTrack[extractor.sampleTrackIndex]
                if (kind != null) {
                    counts[kind] = (counts[kind] ?: 0L) + 1L
                    first = minOf(first, extractor.sampleTime)
                    last = maxOf(last, extractor.sampleTime)
                }
                extractor.advance()
            }
            if (counts.keys != expected.samples.keys) return "the output track types differ from the source"
            for ((kind, count) in expected.samples) {
                val written = counts[kind] ?: 0L
                if (written != count) return "the output has $written $kind samples instead of $count"
            }
            val duration = last - first
            if (abs(duration - expected.durationUs) > DURATION_TOLERANCE_US) {
                return "the output duration differs from the source"
            }

            for (target in listOf(0L, duration / 2, maxOf(0L, duration - 2_000_000L))) {
                extractor.seekTo(target, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                if (extractor.sampleTrackIndex < 0) return "seeking to ${target / 1000} ms found no samples"
                val landed = extractor.sampleTime
                if (abs(landed - target) > SEEK_TOLERANCE_US) {
                    return "seeking to ${target / 1000} ms landed at ${landed / 1000} ms"
                }
            }
            null
        } catch (error: Throwable) {
            "verification threw ${error.javaClass.simpleName}"
        } finally {
            extractor.release()
        }
    }

    // ---- Remuxing ---------------------------------------------------------------------------------

    private class Input(val file: File, val kinds: Set<String>) {
        lateinit var extractor: MediaExtractor
        val plans = HashMap<Int, TrackPlan>()
    }

    private class TrackPlan(val kind: String, val format: MediaFormat) {
        var muxerTrack = -1
        var baseUs = Long.MAX_VALUE
        var maxUs = Long.MIN_VALUE
        var samples = 0L
    }

    private class RemuxStats(val samples: Map<String, Long>, val durationUs: Long)

    /**
     * Copies every selected sample into a new MP4 with timestamps rebased to zero. Timestamps are never changed
     * beyond that, and no sample data is decoded.
     */
    private fun remux(inputs: List<Input>, output: File): RemuxStats {
        val plans = mutableListOf<TrackPlan>()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            for (input in inputs) {
                input.extractor = MediaExtractor()
                input.extractor.setDataSource(input.file.absolutePath)
                val extractor = input.extractor
                for (index in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(index)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    val kind = when {
                        mime.startsWith("video/") -> "video"
                        mime.startsWith("audio/") -> "audio"
                        else -> null
                    } ?: continue
                    if (kind !in input.kinds) continue
                    val plan = TrackPlan(kind, format)
                    input.plans[index] = plan
                    plans += plan
                }
            }
            check(plans.isNotEmpty()) { "no video or audio track was found" }

            // Pass 1: read timestamps only, so every track starts at zero and no timestamp becomes negative.
            for (input in inputs) {
                val extractor = input.extractor
                input.plans.keys.forEach { extractor.selectTrack(it) }
                while (extractor.sampleTrackIndex >= 0) {
                    input.plans[extractor.sampleTrackIndex]?.let { plan ->
                        plan.baseUs = minOf(plan.baseUs, extractor.sampleTime)
                        plan.maxUs = maxOf(plan.maxUs, extractor.sampleTime)
                    }
                    extractor.advance()
                }
                extractor.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }
            check(plans.all { it.baseUs != Long.MAX_VALUE }) { "a track contains no samples" }

            val out = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = out
            for (plan in plans) {
                if (plan.kind == "video" && plan.format.containsKey(MediaFormat.KEY_ROTATION)) {
                    val rotation = plan.format.getInteger(MediaFormat.KEY_ROTATION)
                    if (rotation in setOf(0, 90, 180, 270)) out.setOrientationHint(rotation)
                }
                // Throws IllegalArgumentException for a codec that MP4 cannot hold; the caller then keeps the original.
                plan.muxerTrack = out.addTrack(plan.format)
            }
            out.start()
            muxerStarted = true

            // Pass 2: copy the compressed samples unchanged.
            var buffer = ByteBuffer.allocateDirect(1 shl 20)
            val info = MediaCodec.BufferInfo()
            for (input in inputs) {
                val extractor = input.extractor
                extractor.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                while (extractor.sampleTrackIndex >= 0) {
                    val plan = input.plans[extractor.sampleTrackIndex]
                    if (plan == null) {
                        extractor.advance()
                        continue
                    }
                    buffer.clear()
                    var size = extractor.readSampleData(buffer, 0)
                    if (size > buffer.capacity()) {
                        buffer = ByteBuffer.allocateDirect(size)
                        size = extractor.readSampleData(buffer, 0)
                    }
                    check(size > 0) { "a compressed sample could not be read" }
                    val keyFrame = (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                    info.set(0, size, extractor.sampleTime - plan.baseUs,
                        if (keyFrame) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                    buffer.position(0)
                    buffer.limit(size)
                    out.writeSampleData(plan.muxerTrack, buffer, info)
                    plan.samples++
                    extractor.advance()
                }
            }
            out.stop()
            muxerStarted = false
            out.release()
            muxer = null

            val samples = plans.groupingBy { it.kind }.fold(0L) { total, plan -> total + plan.samples }
            val durationUs = plans.maxOf { it.maxUs - it.baseUs }
            return RemuxStats(samples, durationUs)
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            inputs.forEach { input -> runCatching { input.extractor.release() } }
        }
    }

    // ---- Container inspection ---------------------------------------------------------------------

    private data class Mp4Layout(val moovOffset: Long, val firstMdatOffset: Long, val hasMoof: Boolean) {
        /**
         * Has a complete sample index and no fragments. For a local file the index may sit after the media data
         * (MediaMuxer writes it last); seeking works either way, so only a missing index or fragments need repair.
         */
        val seekable: Boolean
            get() = moovOffset >= 0L && !hasMoof
    }

    /** Walks the top-level MP4 atoms. Returns null when the file is not a well-formed MP4. */
    private fun readMp4Layout(file: File): Mp4Layout? = runCatching {
        var moov = -1L
        var mdat = -1L
        var moof = false
        var firstType = ""
        RandomAccessFile(file, "r").use { input ->
            val length = input.length()
            var offset = 0L
            while (offset + 8L <= length) {
                input.seek(offset)
                val size32 = input.readInt().toLong() and 0xffffffffL
                val typeBytes = ByteArray(4)
                input.readFully(typeBytes)
                val type = String(typeBytes, Charsets.US_ASCII)
                if (offset == 0L) firstType = type
                var header = 8L
                val atomSize = when (size32) {
                    0L -> length - offset
                    1L -> {
                        header = 16L
                        input.readLong()
                    }
                    else -> size32
                }
                if (type == "uuid") header += 16L
                require(atomSize >= header && atomSize <= length - offset) { "invalid $type atom" }
                when (type) {
                    "moov" -> if (moov < 0L) moov = offset
                    "mdat" -> if (mdat < 0L) mdat = offset
                    "moof" -> moof = true
                }
                offset += atomSize
            }
        }
        require(firstType in MP4_FIRST_ATOMS) { "not an MP4 file" }
        Mp4Layout(moov, mdat, moof)
    }.getOrNull()

    /** MPEG-TS packets start with 0x47 every 188 bytes (or every 192 bytes with a 4-byte timestamp prefix). */
    private fun isTransportStream(file: File): Boolean {
        val length = file.length()
        RandomAccessFile(file, "r").use { input ->
            for (packetSize in intArrayOf(188, 192)) {
                val prefix = if (packetSize == 192) 4L else 0L
                var matches = 0
                for (packet in 0 until 6) {
                    val offset = prefix + packet.toLong() * packetSize
                    if (offset >= length) break
                    input.seek(offset)
                    if (input.read() != 0x47) {
                        matches = -1
                        break
                    }
                    matches++
                }
                if (matches >= 3) return true
            }
        }
        return false
    }

    private fun uniqueMp4Name(dir: File, base: String): File {
        var candidate = File(dir, "$base.mp4")
        var index = 2
        while (candidate.exists()) {
            candidate = File(dir, "${base}_$index.mp4")
            index++
        }
        return candidate
    }
}
