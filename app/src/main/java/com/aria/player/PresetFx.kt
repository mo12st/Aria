package com.aria.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** Sound presets built on our own DSP. Index 0 = off (bit-exact passthrough). */
object Presets {
    const val OFF = 0; const val RADIO = 1; const val CONCERT = 2; const val EIGHT_D = 3; const val UNDERWATER = 4; const val CATHEDRAL = 5
    const val COUNT = 6
}

private class Biquad(private val b0: Float, private val b1: Float, private val b2: Float, private val a1: Float, private val a2: Float) {
    private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f
    fun process(x: Float): Float {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1; x1 = x; y2 = y1; y1 = y
        return y
    }
    companion object {
        fun lowpass(f: Float, sr: Int): Biquad {
            val w = 2.0 * PI * f / sr; val c = cos(w).toFloat(); val al = (sin(w) / (2 * 0.7071)).toFloat(); val a0 = 1 + al
            return Biquad((1 - c) / 2 / a0, (1 - c) / a0, (1 - c) / 2 / a0, -2 * c / a0, (1 - al) / a0)
        }
        fun highpass(f: Float, sr: Int): Biquad {
            val w = 2.0 * PI * f / sr; val c = cos(w).toFloat(); val al = (sin(w) / (2 * 0.7071)).toFloat(); val a0 = 1 + al
            return Biquad((1 + c) / 2 / a0, -(1 + c) / a0, (1 + c) / 2 / a0, -2 * c / a0, (1 - al) / a0)
        }
    }
}

private class Comb(val n: Int, val fb: Float, val damp: Float) {
    val buf = FloatArray(n); var i = 0; var lp = 0f
    fun process(x: Float): Float {
        val y = buf[i]
        lp = y * (1 - damp) + lp * damp
        buf[i] = x + lp * fb
        if (++i == n) i = 0
        return y
    }
}

private class Allpass(val n: Int, val g: Float) {
    val buf = FloatArray(n); var i = 0
    fun process(x: Float): Float {
        val b = buf[i]
        val y = -x + b
        buf[i] = x + b * g
        if (++i == n) i = 0
        return y
    }
}

/** Pure-Kotlin DSP core (no Android types) so it can be unit tested. Samples are 16-bit-scale floats, interleaved stereo. */
class PresetDsp(private val sr: Int, val mode: Int) {
    private val radioHp = arrayOf(Biquad.highpass(380f, sr), Biquad.highpass(380f, sr))
    private val radioLp = arrayOf(Biquad.lowpass(2800f, sr), Biquad.lowpass(2800f, sr))
    private val uwLp = arrayOf(Array(2) { Biquad.lowpass(450f, sr) }, Array(2) { Biquad.lowpass(450f, sr) })
    private val combsL: Array<Comb>; private val combsR: Array<Comb>
    private val apL: Array<Allpass>; private val apR: Array<Allpass>
    private val wet: Float; private val dry: Float
    // 8D state
    private var t = 0L
    private val delayLen = 64
    private val dl = FloatArray(delayLen); private val dr = FloatArray(delayLen); private var dpos = 0
    private var lpL = 0f; private var lpR = 0f

    init {
        val (fb, scale, w, d) = when (mode) {
            Presets.CONCERT -> listOf(0.84f, 1f, 0.38f, 0.85f)
            Presets.CATHEDRAL -> listOf(0.94f, 1.9f, 0.5f, 0.75f)
            else -> listOf(0.8f, 1f, 0f, 1f)
        }
        val base = floatArrayOf(0.0297f, 0.0371f, 0.0411f, 0.0437f)
        fun len(sec: Float, extra: Int) = max(8, (sec * scale * sr).toInt() + extra)
        combsL = Array(4) { Comb(len(base[it], 0), fb, 0.25f) }
        combsR = Array(4) { Comb(len(base[it], 23), fb, 0.25f) }
        apL = arrayOf(Allpass(len(0.005f, 0), 0.5f), Allpass(len(0.0017f, 0), 0.5f))
        apR = arrayOf(Allpass(len(0.005f, 11), 0.5f), Allpass(len(0.0017f, 7), 0.5f))
        wet = w; dry = d
    }

    private fun clip(x: Float) = if (x > 32767f) 32767f else if (x < -32768f) -32768f else x

    /** Processes [frames] interleaved stereo frames in place. */
    fun process(b: FloatArray, frames: Int) {
        if (mode == Presets.OFF) return
        for (f in 0 until frames) {
            val l = b[2 * f]; val r = b[2 * f + 1]
            var ol = l; var or = r
            when (mode) {
                Presets.RADIO -> {
                    var m = (l + r) * 0.5f
                    m = radioHp[1].process(radioHp[0].process(m))
                    m = radioLp[1].process(radioLp[0].process(m))
                    m = tanh(m / 32768f * 2.2f) * 32768f * 0.85f
                    ol = m; or = m
                }
                Presets.UNDERWATER -> {
                    ol = uwLp[1][0].process(uwLp[0][0].process(l)) * 1.6f
                    or = uwLp[1][1].process(uwLp[0][1].process(r)) * 1.6f
                }
                Presets.CONCERT, Presets.CATHEDRAL -> {
                    val inp = (l + r) * 0.5f * 0.25f
                    var sl = 0f; var sr2 = 0f
                    for (c in combsL) sl += c.process(inp)
                    for (c in combsR) sr2 += c.process(inp)
                    for (a in apL) sl = a.process(sl)
                    for (a in apR) sr2 = a.process(sr2)
                    ol = l * dry + sl * wet * 2.2f
                    or = r * dry + sr2 * wet * 2.2f
                }
                Presets.EIGHT_D -> {
                    val ang = 2.0 * PI * (t++) / (sr * 8.0)   // one full turn every 8 seconds
                    val p = (sin(ang) * 0.9).toFloat()          // -1 left .. +1 right
                    val front = cos(ang).toFloat()              // >0 in front, <0 behind
                    val m = (l + r) * 0.5f; val s = (l - r) * 0.5f
                    val th = (p + 1f) * (PI / 4).toFloat()
                    val gl = (cos(th) * 1.4142f); val gr = (sin(th) * 1.4142f)
                    // interaural delay on the far ear (up to ~0.7 ms)
                    dl[dpos] = m * gl; dr[dpos] = m * gr
                    val maxD = (0.0007f * sr).coerceAtMost(delayLen - 2f)
                    val dL = max(0f, p) * maxD; val dR = max(0f, -p) * maxD
                    fun tap(buf: FloatArray, d: Float): Float {
                        val i0 = (dpos - d.toInt() + delayLen) % delayLen
                        val i1 = (i0 - 1 + delayLen) % delayLen
                        val fr = d - d.toInt()
                        return buf[i0] * (1 - fr) + buf[i1] * fr
                    }
                    var xl = tap(dl, dL) + s * 0.4f; var xr = tap(dr, dR) + s * -0.4f
                    dpos = (dpos + 1) % delayLen
                    // "behind you" is darker
                    val k = 0.22f; lpL += (xl - lpL) * k; lpR += (xr - lpR) * k
                    val back = max(0f, -front) * 0.75f
                    xl += (lpL - xl) * back; xr += (lpR - xr) * back
                    ol = xl; or = xr
                }
            }
            b[2 * f] = clip(ol); b[2 * f + 1] = clip(or)
        }
    }
}

class PresetProcessor : BaseAudioProcessor() {
    @Volatile var mode: Int = Presets.OFF
    private var dsp: PresetDsp? = null
    private var dspMode = -1
    private var rate = 44100
    private var scratch = FloatArray(0)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2)
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        rate = inputAudioFormat.sampleRate; dsp = null; dspMode = -1
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining).order(ByteOrder.nativeOrder())
        val m = mode
        if (m == Presets.OFF) { out.put(inputBuffer); out.flip(); return }
        if (dsp == null || dspMode != m) { dsp = PresetDsp(rate, m); dspMode = m }
        val frames = remaining / 4
        if (scratch.size < frames * 2) scratch = FloatArray(frames * 2)
        for (i in 0 until frames * 2) scratch[i] = inputBuffer.short.toFloat()
        dsp!!.process(scratch, frames)
        for (i in 0 until frames * 2) out.putShort(scratch[i].toInt().toShort())
        while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        out.flip()
    }

    override fun onFlush() { dsp = null; dspMode = -1 }
    override fun onReset() { dsp = null; dspMode = -1 }
}

object PresetFx {
    val processor = PresetProcessor()
    fun apply(mode: Int) { processor.mode = mode.coerceIn(0, Presets.COUNT - 1) }
}
