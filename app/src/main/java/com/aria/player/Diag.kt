package com.aria.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Log

/**
 * ANC experiment: measure the real audio-path latency on this device.
 * True noise cancellation needs the anti-noise to arrive within ~1 ms of the
 * noise (phase budget). We measure the best-case output/input latency the
 * platform grants (low-latency flags) and log it for the report.
 */
object Diag {
    private const val TAG = "AriaDiag"

    fun run(ctx: Context) {
        Thread {
            try {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val rate = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 44100
                val framesPerBuffer = am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 0
                val bufMs = framesPerBuffer * 1000f / rate
                Log.i(TAG, "device=${android.os.Build.MODEL} sdk=${android.os.Build.VERSION.SDK_INT}")
                // 360 audio: what does the platform Spatializer actually support here?
                if (android.os.Build.VERSION.SDK_INT >= 32) {
                    val sp = am.spatializer
                    Log.i(TAG, "spatializer available=${sp.isAvailable} enabled=${sp.isEnabled} headTracker=${sp.isHeadTrackerAvailable} immersiveLevel=${sp.immersiveAudioLevel}")
                } else Log.i(TAG, "spatializer requires API 32+ (device is ${android.os.Build.VERSION.SDK_INT})")
                Log.i(TAG, "outputSampleRate=$rate framesPerBuffer=$framesPerBuffer bufferMs=%.2f".format(bufMs))

                // Low-latency output path (AAudio MMAP equivalent via FLAG_LOW_LATENCY)
                val minOut = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                var track: AudioTrack? = null
                try {
                    track = AudioTrack.Builder()
                        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setFlags(AudioAttributes.FLAG_LOW_LATENCY).build())
                        .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(minOut).setTransferMode(AudioTrack.MODE_STREAM).build()
                    Log.i(TAG, "lowLatencyTrack bufferFrames=${track.bufferSizeInFrames} bufferMs=%.2f state=${track.state}".format(track.bufferSizeInFrames * 1000f / rate))
                } catch (e: Throwable) { Log.i(TAG, "lowLatencyTrack failed: ${e.message}") }
                finally { track?.release() }

                // Input path
                val minIn = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                var rec: AudioRecord? = null
                try {
                    rec = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minIn)
                    Log.i(TAG, "micRecord bufferFrames=${rec.bufferSizeInFrames} bufferMs=%.2f state=${rec.state}".format(rec.bufferSizeInFrames * 1000f / rate))
                } catch (e: Throwable) { Log.i(TAG, "micRecord failed: ${e.message}") }
                finally { rec?.release() }

                // Cancellation depth estimate for round-trip latencies 1..300 ms:
                // residual amplitude of tone + delayed inverted copy = 2*|sin(pi*f*L)|
                Log.i(TAG, "cancelDepth(dB) by roundTripMs at 100Hz/250Hz/500Hz:")
                listOf(1f, 2f, 5f, 10f, 20f, 50f, 100f, 150f, 200f, 300f).forEach { lMs ->
                    val l = lMs / 1000f
                    fun depth(f: Float): Float {
                        val r = 2f * kotlin.math.abs(kotlin.math.sin(Math.PI * f * l)).toFloat()
                        return if (r <= 0f) -60f else (20f * kotlin.math.log10(r))
                    }
                    Log.i(TAG, "  L=%5.0f ms -> 100Hz %5.1f dB, 250Hz %5.1f dB, 500Hz %5.1f dB".format(lMs, depth(100f), depth(250f), depth(500f)))
                }
                Log.i(TAG, "done")
            } catch (e: Throwable) { Log.e(TAG, "diag failed", e) }
        }.start()
    }
}
