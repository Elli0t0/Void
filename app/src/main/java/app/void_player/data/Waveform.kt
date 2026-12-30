package app.void_player.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import java.io.File
import java.nio.ByteOrder
import uniffi.void_core.waveformPeaks

object Waveform {
    private const val BUCKETS = 64
    private val workerLock = Any()
    private val priorityWaiting =
        java.util.concurrent.atomic.AtomicInteger()

    fun cached(context: Context, songId: Long): List<Float>? {
        val file = File(context.cacheDir, "waveform-v3-$songId.txt")
        if (!file.exists()) return null
        val peaks = runCatching {
            file.readText().split(",").map { it.toFloat() }
        }.getOrNull()
        if (peaks == null || peaks.size != 96 ||
            peaks.any { !it.isFinite() } ||
            peaks.all { it == 0f }
        ) {
            runCatching { file.delete() }
            return null
        }
        return peaks
    }

    fun compute(
        context: Context,
        song: Song,
        priority: Boolean = false,
        onProgress: ((List<Float>) -> Unit)? = null,
        shouldContinue: () -> Boolean = { true }
    ): List<Float> {
        cached(context, song.id)?.let { return it }
        if (priority) priorityWaiting.incrementAndGet()
        try {
        synchronized(workerLock) {
            cached(context, song.id)?.let { return it }
            val active = {
                shouldContinue() &&
                    (priority || priorityWaiting.get() == 0)
            }
            if (!active()) return emptyList()
            val started = System.nanoTime()
            var sampled = true
            var samples = runCatching {
                decode(context, song, active) { partial ->
                    onProgress?.invoke(
                        waveformPeaks(
                            partial + List(96 - partial.size) { 0f },
                            96u
                        )
                    )
                }
            }.getOrDefault(emptyList())
            if (samples.size == 96 &&
                samples.all { it == 0f } && active()
            ) {
                sampled = false
                samples = runCatching {
                    decodeFull(context, song, active)
                }.getOrDefault(emptyList())
            }
            Log.d(
                "VoidWaveform",
                song.mimeType + " " +
                    ((System.nanoTime() - started) / 1_000_000) +
                    "ms " + if (sampled) "sampled" else "full"
            )
            if (!active()) return emptyList()
            val peaks = waveformPeaks(samples, 96u)
            if (peaks.size != 96 || peaks.all { it == 0f }) {
                return peaks
            }
            runCatching {
                val target = File(
                    context.cacheDir,
                    "waveform-v3-${song.id}.txt"
                )
                val temp = File(
                    context.cacheDir,
                    "waveform-v3-${song.id}.tmp-" +
                        Thread.currentThread().id
                )
                temp.writeText(peaks.joinToString(","))
                if (!temp.renameTo(target)) {
                    target.delete()
                    if (!temp.renameTo(target)) temp.delete()
                }
            }
            return peaks
        }
        } finally {
            if (priority) priorityWaiting.decrementAndGet()
        }
    }

    private fun decode(
        context: Context,
        song: Song,
        shouldContinue: () -> Boolean,
        onProgress: (List<Float>) -> Unit
    ): List<Float> {
        val extractor = MediaExtractor()
        val uri = Uri.parse("content://media/external/audio/media/${song.id}")
        extractor.setDataSource(context, uri, null)
        var track = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val candidate = extractor.getTrackFormat(i)
            if (candidate.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                track = i
                format = candidate
                break
            }
        }
        if (track < 0 || format == null) {
            extractor.release()
            return emptyList()
        }
        extractor.selectTrack(track)
        val codec = MediaCodec.createDecoderByType(
            format.getString(MediaFormat.KEY_MIME)!!
        )
        codec.configure(format, null, null, 0)
        codec.start()
        val durationUs = runCatching {
            format.getLong(MediaFormat.KEY_DURATION)
        }.getOrDefault(song.durationMs * 1000L)
            .takeIf { it > 0L } ?: (song.durationMs * 1000L)
        val samples = ArrayList<Float>(96)
        val info = MediaCodec.BufferInfo()
        try {
            for (bucket in 0 until 96) {
                if (!shouldContinue()) break
                val targetUs = durationUs * bucket / 96L
                extractor.seekTo(
                    targetUs,
                    MediaExtractor.SEEK_TO_CLOSEST_SYNC
                )
                codec.flush()
                var rms: Float? = null
                var inputDone = false
                var guard = 0
                while (rms == null && guard++ < 200 &&
                    shouldContinue()
                ) {
                    if (!inputDone) {
                        val index = codec.dequeueInputBuffer(2_000)
                        if (index >= 0) {
                            val buffer =
                                codec.getInputBuffer(index)!!
                            val size =
                                extractor.readSampleData(buffer, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(
                                    index, 0, 0, 0,
                                    MediaCodec
                                        .BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(
                                    index, 0, size,
                                    extractor.sampleTime, 0
                                )
                                extractor.advance()
                            }
                        }
                    }
                    val outIndex =
                        codec.dequeueOutputBuffer(info, 2_000)
                    if (outIndex >= 0) {
                        val buffer =
                            codec.getOutputBuffer(outIndex)!!
                        buffer.order(ByteOrder.LITTLE_ENDIAN)
                        val shorts = buffer.asShortBuffer()
                        var sum = 0.0
                        var count = 0
                        var i = 0
                        while (i < shorts.remaining()) {
                            val v = shorts.get(i) / 32768f
                            sum += v * v
                            count++
                            i += 8
                        }
                        if (count > 0 && info.size > 0) {
                            rms = kotlin.math.sqrt(
                                sum / count
                            ).toFloat()
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec
                                .BUFFER_FLAG_END_OF_STREAM != 0
                        ) {
                            break
                        }
                    } else if (inputDone && guard > 20) {
                        break
                    }
                }
                samples.add(rms ?: 0f)
                if (samples.size % 12 == 0) {
                    onProgress(samples.toList())
                }
            }
        } finally {
            runCatching { codec.stop() }
            codec.release()
            extractor.release()
        }
        return samples
    }
    private fun decodeFull(
        context: Context,
        song: Song,
        shouldContinue: () -> Boolean
    ): List<Float> {
        val extractor = MediaExtractor()
        val uri = Uri.parse(
            "content://media/external/audio/media/${song.id}"
        )
        extractor.setDataSource(context, uri, null)
        var track = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val candidate = extractor.getTrackFormat(i)
            if (candidate.getString(MediaFormat.KEY_MIME)
                    ?.startsWith("audio/") == true
            ) {
                track = i
                format = candidate
                break
            }
        }
        if (track < 0 || format == null) {
            extractor.release()
            return emptyList()
        }
        extractor.selectTrack(track)
        val codec = MediaCodec.createDecoderByType(
            format.getString(MediaFormat.KEY_MIME)!!
        )
        codec.configure(format, null, null, 0)
        codec.start()
        val samples = ArrayList<Float>()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var guard = 0
        try {
            while (!outputDone && guard++ < 100_000 &&
                shouldContinue()
            ) {
                if (!inputDone) {
                    val index = codec.dequeueInputBuffer(10_000)
                    if (index >= 0) {
                        val buffer = codec.getInputBuffer(index)!!
                        val size =
                            extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(
                                index, 0, 0, 0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                index, 0, size,
                                extractor.sampleTime, 0
                            )
                            extractor.advance()
                        }
                    }
                }
                val outIndex =
                    codec.dequeueOutputBuffer(info, 10_000)
                if (outIndex >= 0) {
                    val buffer = codec.getOutputBuffer(outIndex)!!
                    buffer.order(ByteOrder.LITTLE_ENDIAN)
                    val shorts = buffer.asShortBuffer()
                    var sum = 0.0
                    var count = 0
                    var i = 0
                    while (i < shorts.remaining()) {
                        val v = shorts.get(i) / 32768f
                        sum += v * v
                        count++
                        i += 16
                    }
                    if (count > 0) {
                        samples.add(
                            kotlin.math.sqrt(sum / count).toFloat()
                        )
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec
                            .BUFFER_FLAG_END_OF_STREAM != 0
                    ) {
                        outputDone = true
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            codec.release()
            extractor.release()
        }
        return samples
    }
}
