package com.aria.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player as M3Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private var bassFx: BassBoost? = null
    private var virtFx: Virtualizer? = null
    private var eqFx: Equalizer? = null
    private var loudFx: LoudnessEnhancer? = null
    private var fxSession = -1
    private var bassLevel = 0
    private var virtLevel = 0
    private var cur: Settings = Settings()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        val rf = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: android.content.Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(SpatialFx.processor, PresetFx.processor))
                    .build()
        }
        player = ExoPlayer.Builder(this, rf)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        session = MediaSession.Builder(this, player).build()
        setMediaNotificationProvider(androidx.media3.session.DefaultMediaNotificationProvider(this).apply { setSmallIcon(R.drawable.ic_notify) })
        player.addListener(object : M3Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) { setupFx(audioSessionId) }
        })
        setupFx(player.audioSessionId)
        AudioFxInfo.probe()
        scope.launch {
            Prefs.settings.collect { s ->
                player.playbackParameters = PlaybackParameters(s.speed)
                player.skipSilenceEnabled = s.skipSilence
                player.setHandleAudioBecomingNoisy(s.pauseOnUnplug)
                bassLevel = s.bass; virtLevel = s.virtualizer; cur = s
                SpatialFx.apply(s.spatialOn, s.spatialWidth); PresetFx.apply(s.fxPreset, s.fxIntensity, s.eightDMode)
                applyFx()
            }
        }
    }

    private fun setupFx(id: Int) {
        if (id == C.AUDIO_SESSION_ID_UNSET || id == fxSession) return
        fxSession = id
        try { bassFx?.release(); virtFx?.release(); eqFx?.release(); loudFx?.release() } catch (_: Exception) {}
        bassFx = try { BassBoost(0, id) } catch (_: Exception) { null }
        virtFx = try { Virtualizer(0, id) } catch (_: Exception) { null }
        eqFx = try { Equalizer(0, id) } catch (_: Exception) { null }
        loudFx = try { LoudnessEnhancer(id) } catch (_: Exception) { null }
        AudioFxInfo.learnFromSession(bassFx, virtFx, eqFx, loudFx)
        applyFx()
    }

    private fun applyFx() {
        try { bassFx?.let { it.setStrength(bassLevel.toShort()); it.enabled = bassLevel > 0 } } catch (_: Exception) {}
        try { virtFx?.let { it.setStrength(virtLevel.toShort()); it.enabled = virtLevel > 0 } } catch (_: Exception) {}
        try {
            eqFx?.let { e ->
                val n = e.numberOfBands.toInt()
                if (cur.eqOn) {
                    if (cur.eqPreset >= 0 && cur.eqPreset < e.numberOfPresets) e.usePreset(cur.eqPreset.toShort())
                    else {
                        val levels = cur.eqBands.split(",").mapNotNull { it.trim().toIntOrNull() }
                        val lo = e.bandLevelRange[0].toInt(); val hi = e.bandLevelRange[1].toInt()
                        for (b in 0 until n) e.setBandLevel(b.toShort(), (levels.getOrNull(b) ?: 0).coerceIn(lo, hi).toShort())
                    }
                }
                e.enabled = cur.eqOn
            }
        } catch (_: Exception) {}
        try { loudFx?.let { it.setTargetGain(cur.normGain); it.enabled = cur.normalize } } catch (_: Exception) {}
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        try { bassFx?.release(); virtFx?.release(); eqFx?.release(); loudFx?.release() } catch (_: Exception) {}
        session?.release(); session = null
        player.release()
        super.onDestroy()
    }
}

/** Probes which platform audio effects this device supports (queried once on the global mix). */
object AudioFxInfo {
    var probed by mutableStateOf(false); private set
    var eqSupported = false; var eqPresets: List<String> = emptyList()
    var eqBandCount = 0; var eqFreqs: List<Int> = emptyList()
    var eqMinLevel = -1500; var eqMaxLevel = 1500
    var bassSupported = false; var virtSupported = false; var loudnessSupported = false
    /** Updates support flags from effects created on the real playback session. */
    fun learnFromSession(b: BassBoost?, v: Virtualizer?, e: Equalizer?, l: LoudnessEnhancer?) {
        if (e != null && !eqSupported) {
            eqSupported = true
            eqPresets = (0 until e.numberOfPresets).map { e.getPresetName(it.toShort()) }
            eqBandCount = e.numberOfBands.toInt()
            eqFreqs = (0 until e.numberOfBands).map { e.getCenterFreq(it.toShort()) }
            eqMinLevel = e.bandLevelRange[0].toInt(); eqMaxLevel = e.bandLevelRange[1].toInt()
        }
        if (b != null && b.strengthSupported) bassSupported = true
        if (v != null && v.strengthSupported) virtSupported = true
        if (l != null) loudnessSupported = true
        probed = true
    }
    fun probe() {
        if (probed) return; probed = true
        try {
            val e = Equalizer(0, 0)
            eqSupported = true
            eqPresets = (0 until e.numberOfPresets).map { e.getPresetName(it.toShort()) }
            eqBandCount = e.numberOfBands.toInt()
            eqFreqs = (0 until e.numberOfBands).map { e.getCenterFreq(it.toShort()) }
            eqMinLevel = e.bandLevelRange[0].toInt(); eqMaxLevel = e.bandLevelRange[1].toInt()
            e.release()
        } catch (_: Exception) {}
        try { val b = BassBoost(0, 0); bassSupported = b.strengthSupported; b.release() } catch (_: Exception) {}
        try { val v = Virtualizer(0, 0); virtSupported = v.strengthSupported; v.release() } catch (_: Exception) {}
        try { val l = LoudnessEnhancer(0); loudnessSupported = true; l.release() } catch (_: Exception) {}
    }
}
