package com.videotagger.app.browser

import android.media.MediaExtractor
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/** Rebuilds the MP4 sample index when a completed browser download is fragmented or has a tail moov atom. */
internal object Mp4SeekabilityFinalizer {
    data class Outcome(val file: File, val remuxed: Boolean, val reason: String? = null)

    private data class Layout(val moovOffset: Long, val firstMdatOffset: Long, val hasMoof: Boolean)

    fun finalizeIfNeeded(source: File): Outcome {
        if (!source.isFile || source.length() <= 0L || !source.extension.equals("mp4", ignoreCase = true)) {
            return Outcome(source, remuxed = false)
        }
        val layout = runCatching { inspect(source) }.getOrNull()
            ?: return Outcome(source, remuxed = false, reason = "MP4 top-level atoms could not be validated")
        if (layout.moovOffset < 0L) return Outcome(source, remuxed = false, reason = "MP4 has no moov index")
        if (!layout.hasMoof && layout.moovOffset < layout.firstMdatOffset) return Outcome(source, remuxed = false)

        val output = File(source.parentFile, "${source.nameWithoutExtension}.seekable.mp4")
        return runCatching {
            if (output.exists()) output.delete()
            remux(source, output)
            val finalizedLayout = inspect(output)
            check(finalizedLayout.moovOffset >= 0L && finalizedLayout.firstMdatOffset >= 0L && !finalizedLayout.hasMoof) {
                "The remuxed MP4 did not contain a complete sample index"
            }
            check(output.length() > 0L) { "The remuxed MP4 was empty" }
            Outcome(output, remuxed = true)
        }.getOrElse { error ->
            output.delete()
            Outcome(source, remuxed = false, reason = error.message ?: "MP4 remux failed")
        }
    }

    private fun inspect(file: File): Layout {
        var moovOffset = -1L
        var firstMdatOffset = -1L
        var hasMoof = false
        RandomAccessFile(file, "r").use { input ->
            val length = input.length()
            var offset = 0L
            while (offset + 8L <= length) {
                input.seek(offset)
                val size32 = input.readInt().toLong() and 0xffffffffL
                val typeBytes = ByteArray(4)
                input.readFully(typeBytes)
                val type = String(typeBytes, Charsets.US_ASCII)
                var headerSize = 8L
                val atomSize = when (size32) {
                    0L -> length - offset
                    1L -> {
                        headerSize = 16L
                        input.readLong()
                    }
                    else -> size32
                }
                if (type == "uuid") headerSize += 16L
                require(atomSize >= headerSize && atomSize <= length - offset) { "Invalid $type atom size" }
                when (type) {
                    "moov" -> if (moovOffset < 0L) moovOffset = offset
                    "mdat" -> if (firstMdatOffset < 0L) firstMdatOffset = offset
                    "moof" -> hasMoof = true
                }
                offset += atomSize
                if (atomSize == 0L) break
            }
        }
        return Layout(moovOffset, firstMdatOffset, hasMoof)
    }

    private fun remux(source: File, output: File) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            extractor.setDataSource(source.absolutePath)
            muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val trackMap = IntArray(extractor.trackCount) { -1 }
            var initialBufferSize = 1 shl 20
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (!mime.startsWith("video/") && !mime.startsWith("audio/")) continue
                trackMap[index] = muxer.addTrack(format)
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    initialBufferSize = maxOf(initialBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
                if (mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_ROTATION)) {
                    val rotation = format.getInteger(MediaFormat.KEY_ROTATION).let { ((it % 360) + 360) % 360 }
                    if (rotation in setOf(0, 90, 180, 270)) muxer.setOrientationHint(rotation)
                }
                extractor.selectTrack(index)
            }
            check(trackMap.any { it >= 0 }) { "MP4 contains no supported audio or video tracks" }
            muxer.start()
            muxerStarted = true
            var buffer = ByteBuffer.allocateDirect(initialBufferSize.coerceIn(1 shl 20, 32 shl 20))
            val info = MediaCodec.BufferInfo()
            while (true) {
                val sourceTrack = extractor.sampleTrackIndex
                if (sourceTrack < 0) break
                val destinationTrack = trackMap.getOrElse(sourceTrack) { -1 }
                if (destinationTrack < 0) {
                    extractor.advance()
                    continue
                }
                buffer.clear()
                val sampleSize = extractor.readSampleData(buffer, 0)
                check(sampleSize > 0) { "Could not read a complete compressed sample" }
                if (sampleSize > buffer.capacity()) {
                    buffer = ByteBuffer.allocateDirect(sampleSize)
                    val retriedSize = extractor.readSampleData(buffer, 0)
                    check(retriedSize == sampleSize) { "Could not read a complete compressed sample" }
                }
                info.set(0, sampleSize, extractor.sampleTime, extractor.sampleFlags)
                buffer.position(0)
                buffer.limit(sampleSize)
                muxer.writeSampleData(destinationTrack, buffer, info)
                extractor.advance()
            }
            muxer.stop()
            muxerStarted = false
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }
}
