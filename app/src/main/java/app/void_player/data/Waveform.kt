package app.void_player.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.File
import java.nio.ByteOrder
import uniffi.void_core.waveformPeaks

object Waveform {
    private const val BUCKETS = 64

    fun cached(context: Context, songId: Long): List<Float>? {
        val file = File(context.cacheDir, "waveform-$songId.txt")
        if (!file.exists()) return null
        return runCatching {
            file.readText().split(",").map { it.toFloat() }
        }.getOrNull()
    }

    fun compute(context: Context, song: Song): List<Float> {
        cached(context, song.id)?.let { return it }
        val samples = decode(context, song)
        val peaks = waveformPeaks(samples, BUCKETS.toUInt())
        runCatching {
            File(context.cacheDir, "waveform-${song.id}.txt")
                .writeText(peaks.joinToString(","))
        }
        return peaks
    }

    private fun decode(context: Context, song: Song): List<Float> {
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
        val samples = ArrayList<Float>()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var guard = 0
        while (!outputDone && guard++ < 100_000) {
            if (!inputDone) {
                val index = codec.dequeueInputBuffer(10_000)
                if (index >= 0) {
                    val buffer = codec.getInputBuffer(index)!!
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(
                            index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val outIndex = codec.dequeueOutputBuffer(info, 10_000)
            if (outIndex >= 0) {
                val buffer = codec.getOutputBuffer(outIndex)!!
                buffer.order(ByteOrder.LITTLE_ENDIAN)
                val shorts = buffer.asShortBuffer()
                var i = 0
                while (i < shorts.remaining()) {
                    samples.add(shorts.get(i) / 32768f)
                    i += 64
                }
                codec.releaseOutputBuffer(outIndex, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                    outputDone = true
                }
            }
        }
        codec.stop()
        codec.release()
        extractor.release()
        return samples
    }
}
