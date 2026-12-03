package com.aria.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Ambient mode: mic pass-through into the music stream so the user hears their
 * surroundings. This is awareness, NOT noise cancellation (real ANC is not
 * possible over Bluetooth latency). Light cleanup only: one-pole high-pass to
 * cut rumble, and a soft noise gate to tame constant hiss. No AI denoise yet.
 */
object Ambient {
    private const val CH = "ambient_mode"
    @Volatile var running = false
    @Volatile var adaptive = false
    private var worker: Thread? = null
    private var lastGain = -1f

    fun hasPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun start(ctx: Context) {
        if (running || !hasPermission(ctx)) return
        ContextCompat.startForegroundService(ctx, Intent(ctx, AmbientService::class.java).setAction("start"))
    }

    fun stop(ctx: Context) {
        ctx.startService(Intent(ctx, AmbientService::class.java).setAction("stop"))
    }

    internal fun runLoop() {
        val rate = 44100
        val chIn = AudioFormat.CHANNEL_IN_MONO
        val chOut = AudioFormat.CHANNEL_OUT_STEREO
        val enc = AudioFormat.ENCODING_PCM_16BIT
        val minIn = AudioRecord.getMinBufferSize(rate, chIn, enc)
        val minOut = AudioTrack.getMinBufferSize(rate, chOut, enc)
        var rec: AudioRecord? = null
        var track: AudioTrack? = null
        try {
            rec = AudioRecord(MediaRecorder.AudioSource.MIC, rate, chIn, enc, maxOf(minIn, rate / 5 * 2))
            track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(enc).setChannelMask(chOut).build())
                .setBufferSizeInBytes(maxOf(minOut, rate / 5 * 4))
                .setTransferMode(AudioTrack.MODE_STREAM).build()
            val buf = ShortArray(1024)
            var hpPrevIn = 0f; var hpPrevOut = 0f; var env = 0f
            rec.startRecording(); track.play()
            while (running) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                val out = ShortArray(n * 2)
                for (i in 0 until n) {
                    val x = buf[i].toFloat()
                    val hp = 0.97f * (hpPrevOut + x - hpPrevIn) // ~200 Hz high-pass
                    hpPrevIn = x; hpPrevOut = hp
                    env = 0.999f * env + 0.001f * kotlin.math.abs(hp)
                    val g = if (env < 250f) 0.15f else 1f // soft gate: quiet hiss ducked, sound passes
                    val v = (hp * g).toInt().coerceIn(-32768, 32767).toShort()
                    out[i * 2] = v; out[i * 2 + 1] = v
                }
                track.write(out, 0, out.size)
                if (adaptive) {
                    // Masking: raise music toward full volume as surroundings get loud, ease back when quiet.
                    val gain = 0.7f + 0.3f * ((env - 300f) / 3000f).coerceIn(0f, 1f)
                    if (kotlin.math.abs(gain - lastGain) > 0.02f) { lastGain = gain; Player.setAdaptiveVolume(gain) }
                }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { rec?.stop() }; runCatching { rec?.release() }
            runCatching { track?.stop() }; runCatching { track?.release() }
        }
    }

    class AmbientService : Service() {
        override fun onBind(intent: Intent?): IBinder? = null
        override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
            if (intent?.action == "stop") {
                running = false
                lastGain = -1f
                Player.setAdaptiveVolume(1f)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CH, "Ambient mode", NotificationManager.IMPORTANCE_LOW))
            val pi = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(this, CH)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("Ambient mode on · وضع الصوت المحيط شغال")
                .setContentText("Mic is passing outside sound into your headphones · المايك بيسمّعك اللي حواليك")
                .setContentIntent(pi).setOngoing(true).build()
            if (Build.VERSION.SDK_INT >= 34) startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            else startForeground(2, n)
            if (!running) {
                running = true
                worker = Thread { runLoop() }.also { it.start() }
            }
            return START_STICKY
        }

        override fun onDestroy() {
            running = false
            Player.setAdaptiveVolume(1f)
            worker?.join(500)
            worker = null
            super.onDestroy()
        }
    }
}
