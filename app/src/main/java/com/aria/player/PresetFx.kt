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

object EightD { const val OUTSIDE = 0; const val AROUND = 1; const val BEHIND = 2; const val EAR = 3; const val SURROUND = 4; const val COUNT = 5 }

/** Sound presets built on our own DSP. Index 0 = off (bit-exact passthrough). */
object Presets {
    const val OFF = 0; const val RADIO = 1; const val CONCERT = 2; const val EIGHT_D = 3; const val UNDERWATER = 4; const val CATHEDRAL = 5
    const val BASS = 6; const val VOCAL = 7; const val NIGHT = 8; const val KARAOKE = 9
    const val COUNT = 10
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
        private fun norm(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) =
            Biquad((b0 / a0).toFloat(), (b1 / a0).toFloat(), (b2 / a0).toFloat(), (a1 / a0).toFloat(), (a2 / a0).toFloat())
        fun peak(f: Float, db: Float, q: Float, sr: Int): Biquad {
            val a = Math.pow(10.0, db / 40.0); val w = 2.0 * PI * f / sr; val c = cos(w); val al = sin(w) / (2 * q)
            return norm(1 + al * a, -2 * c, 1 - al * a, 1 + al / a, -2 * c, 1 - al / a)
        }
        fun lowShelf(f: Float, db: Float, sr: Int): Biquad {
            val a = Math.pow(10.0, db / 40.0); val w = 2.0 * PI * f / sr; val c = cos(w); val t2 = 2 * sqrt(a) * (sin(w) / 2 * sqrt(2.0))
            return norm(a * ((a + 1) - (a - 1) * c + t2), 2 * a * ((a - 1) - (a + 1) * c), a * ((a + 1) - (a - 1) * c - t2),
                (a + 1) + (a - 1) * c + t2, -2 * ((a - 1) + (a + 1) * c), (a + 1) + (a - 1) * c - t2)
        }
        fun highShelf(f: Float, db: Float, sr: Int): Biquad {
            val a = Math.pow(10.0, db / 40.0); val w = 2.0 * PI * f / sr; val c = cos(w); val t2 = 2 * sqrt(a) * (sin(w) / 2 * sqrt(2.0))
            return norm(a * ((a + 1) + (a - 1) * c + t2), -2 * a * ((a - 1) + (a + 1) * c), a * ((a + 1) + (a - 1) * c - t2),
                (a + 1) - (a - 1) * c + t2, 2 * ((a - 1) - (a + 1) * c), (a + 1) - (a - 1) * c - t2)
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

/** One moving sound source: pans with interaural level and time difference, darkens when behind. */
private class Voice(private val sr: Int) {
    private val delayLen = 64
    private val dl = FloatArray(delayLen); private val dr = FloatArray(delayLen); private var dpos = 0
    private var lpL = 0f; private var lpR = 0f
    var outL = 0f; var outR = 0f
    private fun tap(buf: FloatArray, d: Float): Float {
        val i0 = (dpos - d.toInt() + delayLen) % delayLen
        val i1 = (i0 - 1 + delayLen) % delayLen
        val fr = d - d.toInt()
        return buf[i0] * (1 - fr) + buf[i1] * fr
    }
    /** p: -1 left .. +1 right. back: 0 front .. 1 directly behind. */
    fun process(m: Float, s: Float, p: Float, back: Float, side: Float, darkK: Float = 0.14f) {
        val th = (p + 1f) * (PI / 4).toFloat()
        dl[dpos] = m * cos(th) * 1.4142f; dr[dpos] = m * sin(th) * 1.4142f
        val maxD = (0.0009f * sr).coerceAtMost(delayLen - 2f)
        var xl = tap(dl, max(0f, p) * maxD) + s * (side + 0.2f * p)
        var xr = tap(dr, max(0f, -p) * maxD) - s * (side - 0.2f * p)
        dpos = (dpos + 1) % delayLen
        lpL += (xl - lpL) * darkK; lpR += (xr - lpR) * darkK
        xl += (lpL - xl) * back * 0.9f; xr += (lpR - xr) * back * 0.9f
        val dist = 1f - 0.3f * back
        outL = xl * dist; outR = xr * dist
    }
}

/** Pure-Kotlin DSP core (no Android types) so it can be unit tested. Samples are 16-bit-scale floats, interleaved stereo. */
class PresetDsp(private val sr: Int, val mode: Int, val d8: Int = 1) {
    private val radioHp = arrayOf(Biquad.highpass(380f, sr), Biquad.highpass(380f, sr))
    private val radioLp = arrayOf(Biquad.lowpass(2800f, sr), Biquad.lowpass(2800f, sr))
    private val uwLp = arrayOf(Array(2) { Biquad.lowpass(450f, sr) }, Array(2) { Biquad.lowpass(450f, sr) })
    private val combsL: Array<Comb>; private val combsR: Array<Comb>
    private val apL: Array<Allpass>; private val apR: Array<Allpass>
    private val wet: Float; private val dry: Float
    // 8D state
    private var t = 0L
    private val voiceA = Voice(sr); private val voiceB = Voice(sr); private val voiceC = Voice(sr)
    private val splitLow = arrayOf(Biquad.lowpass(250f, sr), Biquad.lowpass(250f, sr))
    private val decor = Allpass(max(8, (sr * 0.0031f).toInt()), 0.6f)
    private val preDelay = FloatArray((sr * 0.03f).toInt() + 2); private var pdPos = 0
    /** 0..1 blend between the original and the processed sound. */
    @Volatile var intensity = 1f
    // Underwater wobble
    private val uwBuf = Array(2) { FloatArray(2048) }; private var uwPos = 0
    // New presets
    private fun chain(vararg mk: () -> Biquad) = Array(2) { mk.map { f -> f() } }
    private val bassChain = chain({ Biquad.lowShelf(110f, 13f, sr) }, { Biquad.peak(55f, 5f, 1.0f, sr) }, { Biquad.highShelf(7000f, 3f, sr) })
    private val vocalChain = chain({ Biquad.lowShelf(220f, -6f, sr) }, { Biquad.peak(1200f, 4f, 1.0f, sr) }, { Biquad.peak(2800f, 8f, 1.1f, sr) }, { Biquad.highShelf(6500f, 4f, sr) })
    private val nightChain = chain({ Biquad.lowShelf(160f, -8f, sr) }, { Biquad.highShelf(5500f, -3f, sr) })
    private val karaokeLow = arrayOf(Biquad.lowpass(140f, sr), Biquad.lowpass(140f, sr))
    private var env = 0f
    private fun run(c: List<Biquad>, x: Float): Float { var v = x; for (b in c) v = b.process(v); return v }
    private fun soft(x: Float) = tanh(x / 32768f) * 32768f

    init {
        val (fb, scale, w, d) = when (mode) {
            Presets.CONCERT -> listOf(0.88f, 1.15f, 0.6f, 0.8f)
            Presets.CATHEDRAL -> listOf(0.95f, 2.3f, 0.8f, 0.6f)
            Presets.EIGHT_D -> listOf(0.84f, 1.1f, 0.2f, 1f)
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
            val k = intensity
            when (mode) {
                Presets.RADIO -> {
                    var m = (l + r) * 0.5f
                    m = radioHp[1].process(radioHp[0].process(m))
                    m = radioLp[1].process(radioLp[0].process(m))
                    m = tanh(m / 32768f * 2.2f) * 32768f * 0.85f
                    ol = m; or = m
                }
                Presets.UNDERWATER -> {
                    val ul = uwLp[1][0].process(uwLp[0][0].process(l)); val ur = uwLp[1][1].process(uwLp[0][1].process(r))
                    uwBuf[0][uwPos] = ul; uwBuf[1][uwPos] = ur
                    val ph = 2.0 * PI * 0.35 * t / sr; t++
                    fun rd(ch: Int, off: Double): Float {
                        val d = sr * 0.014 + sr * 0.006 * sin(ph + off)
                        val pos = uwPos - d; val i0 = Math.floor(pos).toInt(); val fr = (pos - i0).toFloat()
                        val a = uwBuf[ch][((i0 % 2048) + 2048) % 2048]; val b = uwBuf[ch][(((i0 + 1) % 2048) + 2048) % 2048]
                        return a * (1 - fr) + b * fr
                    }
                    uwPos = (uwPos + 1) % 2048
                    ol = (ul * 0.5f + rd(0, 0.0) * 0.8f) * 1.9f
                    or = (ur * 0.5f + rd(1, 1.6) * 0.8f) * 1.9f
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
                    val m = (l + r) * 0.5f; val s = (l - r) * 0.5f
                    val ti = (t++).toDouble() / sr
                    var xl: Float; var xr: Float; var room: Float
                    when (d8) {
                        EightD.OUTSIDE -> {
                            // fixed source in front, slightly away: pre-delayed room, softened highs, narrow image
                            preDelay[pdPos] = m; val pd = preDelay[(pdPos + 1) % preDelay.size]; pdPos = (pdPos + 1) % preDelay.size
                            voiceA.process(m * 0.8f, s, 0f, 0.25f, 0.45f, 0.2f)
                            xl = voiceA.outL; xr = voiceA.outR
                            val inp = pd * 0.5f
                            var sl = 0f; var sr2 = 0f
                            for (c in combsL) sl += c.process(inp * 0.25f)
                            for (c in combsR) sr2 += c.process(inp * 0.25f)
                            xl += sl * wet * 3.2f; xr += sr2 * wet * 3.2f
                            room = 0f
                        }
                        EightD.AROUND -> {
                            val ang = 2.0 * PI * ti / 6.0
                            voiceA.process(m, s, sin(ang).toFloat(), max(0f, -cos(ang).toFloat()), 0.25f)
                            xl = voiceA.outL; xr = voiceA.outR; room = wet * (0.8f + 1.6f * max(0f, -cos(ang).toFloat()))
                        }
                        EightD.BEHIND -> {
                            // parked behind the head with a slow sway
                            val p = (0.2 * sin(2.0 * PI * ti / 7.0)).toFloat()
                            voiceA.process(m, s, p, 1f, 0.15f, 0.09f)
                            xl = voiceA.outL; xr = voiceA.outR; room = wet * 2.6f
                        }
                        EightD.EAR -> {
                            // hard ping-pong between the ears, no front/back colouring
                            val tri = (2.0 / PI * Math.asin(sin(2.0 * PI * ti / 4.0))).toFloat()
                            voiceA.process(m, s * 0.5f, tri, 0f, 0.1f)
                            xl = voiceA.outL * 1.1f; xr = voiceA.outR * 1.1f; room = 0f
                        }
                        else -> {
                            // full surround: bass stays centred, mids circle one way, highs the other way, sides decorrelated
                            val low = splitLow[1].process(splitLow[0].process(m)); val hi = m - low
                            val a1 = 2.0 * PI * ti / 7.0; val a2 = -2.0 * PI * ti / 4.5 + 2.0
                            voiceA.process(hi * 0.65f, 0f, sin(a1).toFloat(), max(0f, -cos(a1).toFloat()), 0f)
                            voiceB.process(hi * 0.65f, 0f, sin(a2).toFloat(), max(0f, -cos(a2).toFloat()), 0f)
                            val sd = decor.process(s) * 1.1f
                            xl = voiceA.outL + voiceB.outL + low * 0.9f + sd * 0.6f
                            xr = voiceA.outR + voiceB.outR + low * 0.9f - sd * 0.6f
                            room = wet * 2.2f
                        }
                    }
                    if (room > 0f) {
                        val inp = (xl + xr) * 0.5f * 0.25f
                        var sl = 0f; var sr2 = 0f
                        for (c in combsL) sl += c.process(inp)
                        for (c in combsR) sr2 += c.process(inp)
                        for (a2 in apL) sl = a2.process(sl)
                        for (a2 in apR) sr2 = a2.process(sr2)
                        xl = xl * 1.1f + sl * room; xr = xr * 1.1f + sr2 * room
                    }
                    ol = xl; or = xr
                }
                Presets.BASS -> {
                    ol = soft(run(bassChain[0], l * 0.7f) * 1.1f); or = soft(run(bassChain[1], r * 0.7f) * 1.1f)
                }
                Presets.VOCAL -> {
                    ol = soft(run(vocalChain[0], l) * 0.9f); or = soft(run(vocalChain[1], r) * 0.9f)
                }
                Presets.NIGHT -> {
                    val lv = abs(l + r) * 0.5f
                    env += (lv - env) * (if (lv > env) 0.004f else 0.0003f)
                    val thr = 3500f
                    val g = if (env > thr) Math.pow((env / thr).toDouble(), -0.75).toFloat() else 1f
                    val mk = 2.2f
                    ol = soft(run(nightChain[0], l) * g * mk); or = soft(run(nightChain[1], r) * g * mk)
                }
                Presets.KARAOKE -> {
                    val m = (l + r) * 0.5f; val s = (l - r) * 0.5f
                    val low = karaokeLow[1].process(karaokeLow[0].process(m))
                    val v = s * 1.6f + low * 0.9f
                    ol = v; or = v
                }
            }
            if (k < 0.999f) { ol = l + (ol - l) * k; or = r + (or - r) * k }
            b[2 * f] = clip(ol); b[2 * f + 1] = clip(or)
        }
    }
}

class PresetProcessor : BaseAudioProcessor() {
    @Volatile var mode: Int = Presets.OFF
    @Volatile var intensity: Float = 1f
    @Volatile var d8: Int = 1
    private var dspD8 = -1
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
        if (dsp == null || dspMode != m || dspD8 != d8) { dsp = PresetDsp(rate, m, d8); dspMode = m; dspD8 = d8 }
        dsp!!.intensity = intensity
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
    fun apply(mode: Int, intensityPct: Int = 100, d8: Int = 1) { processor.d8 = d8.coerceIn(0, EightD.COUNT - 1); processor.mode = mode.coerceIn(0, Presets.COUNT - 1); processor.intensity = intensityPct.coerceIn(0, 100) / 100f }
}
