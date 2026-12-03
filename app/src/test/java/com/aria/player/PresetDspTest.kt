package com.aria.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class PresetDspTest {
    private val sr = 44100
    private fun tone(hz: Double, secs: Double, amp: Double = 8000.0): FloatArray {
        val n = (sr * secs).toInt(); val b = FloatArray(n * 2)
        for (i in 0 until n) { val v = (amp * sin(2 * PI * hz * i / sr)).toFloat(); b[2 * i] = v; b[2 * i + 1] = v }
        return b
    }
    private fun rms(b: FloatArray, ch: Int, from: Int, to: Int): Double {
        var s = 0.0; for (i in from until to) { val v = b[2 * i + ch].toDouble(); s += v * v }
        return sqrt(s / (to - from))
    }
    private fun run(mode: Int, b: FloatArray): FloatArray { PresetDsp(sr, mode).process(b, b.size / 2); return b }
    private fun level(mode: Int, hz: Double): Double { val b = run(mode, tone(hz, 1.0)); return rms(b, 0, sr / 2, sr) }

    @Test fun offIsExactPassthrough() {
        val a = tone(440.0, 0.2); val b = a.copyOf(); run(Presets.OFF, b)
        assertTrue(a.contentEquals(b))
    }

    @Test fun radioCutsLowsAndHighs() {
        val mid = level(Presets.RADIO, 1000.0); val low = level(Presets.RADIO, 80.0); val high = level(Presets.RADIO, 10000.0)
        assertTrue("mid/low ${mid / low}", mid / low > 4); assertTrue("mid/high ${mid / high}", mid / high > 4)
    }

    @Test fun underwaterMuffles() {
        val low = level(Presets.UNDERWATER, 200.0); val high = level(Presets.UNDERWATER, 5000.0)
        assertTrue("low/high ${low / high}", low / high > 20)
    }

    @Test fun eightDSwingsBetweenEars() {
        val b = run(Presets.EIGHT_D, tone(1000.0, 8.0)); val w = sr / 4
        var maxR = 0.0; var minR = 1e9
        var i = 0; while (i + w <= b.size / 2) { val r = rms(b, 0, i, i + w) / (rms(b, 1, i, i + w) + 1e-9); maxR = maxOf(maxR, r); minR = minOf(minR, r); i += w }
        assertTrue("max L/R $maxR", maxR > 2.0); assertTrue("min L/R $minR", minR < 0.5)
    }

    @Test fun bassClubBoostsLowsOverMids() {
        val low = level(Presets.BASS, 70.0); val mid = level(Presets.BASS, 1000.0)
        assertTrue("low/mid ${low / mid}", low / mid > 2.5)
    }

    @Test fun vocalBoostLiftsPresenceBand() {
        val v = level(Presets.VOCAL, 2800.0); val l = level(Presets.VOCAL, 100.0)
        assertTrue("presence/low ${v / l}", v / l > 3)
    }

    @Test fun nightModeCompressesDynamics() {
        val loud = level(Presets.NIGHT, 1000.0); val b = run(Presets.NIGHT, tone(1000.0, 1.0, 800.0)); val quiet = rms(b, 0, sr / 2, sr)
        val inRatio = 8000.0 / 800.0; val outRatio = loud / quiet
        assertTrue("out ratio $outRatio < in $inRatio", outRatio < inRatio * 0.7)
    }

    @Test fun vocalRemoverCancelsCenter() {
        val b = run(Presets.KARAOKE, tone(1000.0, 1.0)); assertTrue(rms(b, 0, sr / 2, sr) < 50.0)
    }

    @Test fun intensityZeroIsDry() {
        val a = tone(440.0, 0.3); val b = a.copyOf(); val d = PresetDsp(sr, Presets.RADIO); d.intensity = 0f; d.process(b, b.size / 2)
        var maxd = 0f; for (i in a.indices) maxd = maxOf(maxd, kotlin.math.abs(a[i] - b[i])); assertTrue("diff $maxd", maxd < 1f)
    }

    private fun lrRatios(d8: Int, secs: Double): Pair<Double, Double> {
        val b = tone(1000.0, secs); PresetDsp(sr, Presets.EIGHT_D, d8).process(b, b.size / 2); val w = sr / 4
        var mx = 0.0; var mn = 1e9; var i = 0
        while (i + w <= b.size / 2) { val r = rms(b, 0, i, i + w) / (rms(b, 1, i, i + w) + 1e-9); mx = maxOf(mx, r); mn = minOf(mn, r); i += w }
        return mn to mx
    }

    @Test fun eightDModesAreDistinct() {
        val (earMin, earMax) = lrRatios(EightD.EAR, 8.0)
        assertTrue("ear $earMin..$earMax", earMax > 3 && earMin < 0.33)
        val (arMin, arMax) = lrRatios(EightD.AROUND, 8.0)
        assertTrue("around $arMin..$arMax", arMax > 2 && arMin < 0.5)
        val (bhMin, bhMax) = lrRatios(EightD.BEHIND, 8.0)
        assertTrue("behind $bhMin..$bhMax stays near centre", bhMax < 2.0 && bhMin > 0.5)
        val (osMin, osMax) = lrRatios(EightD.OUTSIDE, 4.0)
        assertTrue("outside $osMin..$osMax stays near centre", osMax < 1.6 && osMin > 0.6)
        // behind is darker than outside/front: less 8 kHz energy
        fun hi(m: Int): Double { val b = tone(8000.0, 1.0); PresetDsp(sr, Presets.EIGHT_D, m).process(b, b.size / 2); return rms(b, 0, sr / 2, sr) }
        assertTrue("behind ${hi(EightD.BEHIND)} < outside ${hi(EightD.OUTSIDE)}", hi(EightD.BEHIND) < hi(EightD.OUTSIDE) * 0.7)
    }

    @Test fun eightDAllModesStayFinite() {
        for (m in 0 until EightD.COUNT) { val b = tone(300.0, 2.0, 32000.0); PresetDsp(sr, Presets.EIGHT_D, m).process(b, b.size / 2); assertTrue(b.all { it.isFinite() && it in -32768f..32767f }) }
    }

    private fun tailEnergy(mode: Int): Double {
        val n = sr * 3; val b = FloatArray(n * 2); b[0] = 20000f; b[1] = 20000f
        run(mode, b)
        var s = 0.0; for (i in (sr * 0.3).toInt() until n) s += b[2 * i].toDouble() * b[2 * i] ; return s
    }

    @Test fun reverbHasTailAndCathedralIsLonger() {
        val dry = tailEnergy(Presets.OFF); val concert = tailEnergy(Presets.CONCERT); val cath = tailEnergy(Presets.CATHEDRAL)
        assertEquals(0.0, dry, 0.0)
        assertTrue("concert tail $concert", concert > 1e6)
        assertTrue("cathedral $cath > concert $concert", cath > concert * 2)
    }

    @Test fun outputStaysFiniteAndClipped() {
        for (m in 1 until Presets.COUNT) { val b = run(m, tone(300.0, 1.0, 32000.0)); assertTrue(b.all { it.isFinite() && it in -32768f..32767f }) }
    }
}
