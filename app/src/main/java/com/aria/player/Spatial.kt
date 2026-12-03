package com.aria.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * In-app "360 audio" prototype: real mid/side stereo widening with a short
 * Haas-style delay on the side signal, done in our own DSP so it works on any
 * device. It is NOT the platform's head-tracked spatializer; that is controlled
 * by Android's system settings and apps cannot force it on.
 */
class SpatialWidenProcessor : BaseAudioProcessor() {
    @Volatile var width: Float = 0f // 0f..1f extra side gain; 0 = bit-exact passthrough
    private var ring = FloatArray(1)
    private var ringPos = 0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2)
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        val delaySamples = (inputAudioFormat.sampleRate * 0.008f).toInt().coerceAtLeast(1) // ~8 ms
        ring = FloatArray(delaySamples)
        ringPos = 0
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining).order(ByteOrder.nativeOrder())
        val w = width
        if (w <= 0f) {
            out.put(inputBuffer)
        } else {
            val n = ring.size
            while (inputBuffer.remaining() >= 4) {
                val l = inputBuffer.short.toInt()
                val r = inputBuffer.short.toInt()
                val mid = (l + r) * 0.5f
                val side = (l - r) * 0.5f
                val delayed = ring[ringPos]
                ring[ringPos] = side
                ringPos = (ringPos + 1) % n
                val s = delayed * (1f + w)
                out.putShort((mid + s).toInt().coerceIn(-32768, 32767).toShort())
                out.putShort((mid - s).toInt().coerceIn(-32768, 32767).toShort())
            }
        }
        out.flip()
    }

    override fun onFlush() { ring.fill(0f); ringPos = 0 }
    override fun onReset() { ring.fill(0f); ringPos = 0 }
}

/** Single shared instance so the service's audio sink and the settings screen see the same effect. */
object SpatialFx {
    val processor = SpatialWidenProcessor()
    fun apply(on: Boolean, widthPct: Int) { processor.width = if (on) (widthPct.coerceIn(0, 100) / 100f) else 0f }
}
