package app.void_player.playback

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import uniffi.void_core.Equalizer

object EqState {
    @Volatile
    var replayGainDb: Float = 0f
    @Volatile
    var enabled: Boolean = true

    fun setEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences("audio", Context.MODE_PRIVATE)
            .edit().putBoolean("eq_enabled", on).apply()
        enabled = on
    }
    val equalizer: Equalizer = Equalizer()
    val bands = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    fun load(context: Context) {
        val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
        enabled = prefs.getBoolean("eq_enabled", true)
        val gains = bands.indices.map { prefs.getFloat("eq-$it", 0f) }
        equalizer.setGains(gains)
    }

    fun setGain(context: Context, band: Int, gain: Float) {
        val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
        prefs.edit().putFloat("eq-$band", gain).apply()
        load(context)
    }

    val presets: Map<String, List<Float>> = mapOf(
        "Flat" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        "Bass" to listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f),
        "Treble" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 2f, 4f, 5f, 6f),
        "Vocal" to listOf(-2f, -1f, 0f, 2f, 4f, 4f, 3f, 1f, 0f, -1f),
        "Rock" to listOf(5f, 3f, 1f, -1f, -2f, 0f, 2f, 4f, 5f, 5f),
        "Jazz" to listOf(3f, 2f, 1f, 1f, -1f, -1f, 0f, 1f, 2f, 3f)
    )

    fun applyPreset(context: Context, name: String) {
        val gains = presets[name] ?: return
        val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        gains.forEachIndexed { band, gain -> editor.putFloat("eq-$band", gain) }
        editor.apply()
        load(context)
    }

    /** Import AutoEQ ParametricEQ.txt: map each peaking filter to the
     *  nearest EQ band, summing gains. */
    fun importAutoEq(context: Context, text: String): Boolean {
        val gains = FloatArray(10)
        var found = false
        val pattern = Regex(
            """Fc\s+(\d+(?:\.\d+)?)\s+Hz\s+Gain\s+(-?\d+(?:\.\d+)?)\s+dB"""
        )
        pattern.findAll(text).forEach { match ->
            val freq = match.groupValues[1].toFloat()
            val gain = match.groupValues[2].toFloat()
            val band = bands.indices.minByOrNull {
                kotlin.math.abs(kotlin.math.ln(bands[it] / freq))
            } ?: return@forEach
            gains[band] = (gains[band] + gain).coerceIn(-12f, 12f)
            found = true
        }
        if (!found) return false
        val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        gains.forEachIndexed { band, gain -> editor.putFloat("eq-$band", gain) }
        editor.apply()
        load(context)
        return true
    }

    fun gains(context: Context): List<Float> {
        val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
        return bands.indices.map { prefs.getFloat("eq-$it", 0f) }
    }
}

@UnstableApi
class EqProcessor : BaseAudioProcessor() {
    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        EqState.equalizer.setRate(inputAudioFormat.sampleRate.toFloat())
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val format = inputAudioFormat
        val output = replaceOutputBuffer(size)
        if (!EqState.enabled && EqState.replayGainDb == 0f) {
            output.put(inputBuffer)
            output.flip()
            return
        }
        val isFloat = format.encoding == C.ENCODING_PCM_FLOAT
        val count = if (isFloat) size / 4 else size / 2
        val samples = FloatArray(count)
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        for (i in 0 until count) {
            samples[i] = if (isFloat) input.getFloat() else input.getShort() / 32768f
        }
        inputBuffer.position(inputBuffer.limit())
        val gain = Math.pow(10.0, EqState.replayGainDb / 20.0).toFloat()
        val adjusted = if (gain != 1f) {
            FloatArray(count) { (samples[it] * gain).coerceIn(-1f, 1f) }
        } else {
            samples
        }
        val processed = if (EqState.enabled) {
            EqState.equalizer.process(
                adjusted.toList(),
                format.channelCount.toUInt()
            )
        } else {
            adjusted.toList()
        }
        output.order(ByteOrder.nativeOrder())
        for (sample in processed) {
            if (isFloat) {
                output.putFloat(sample)
            } else {
                output.putShort(
                    (sample * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                )
            }
        }
        output.flip()
    }
}
