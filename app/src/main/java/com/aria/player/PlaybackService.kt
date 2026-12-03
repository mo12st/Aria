package com.aria.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player as M3Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private var bassFx: BassBoost? = null
    private var virtFx: Virtualizer? = null
    private var fxSession = -1
    private var bassLevel = 0
    private var virtLevel = 0
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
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
        scope.launch {
            Prefs.settings.collect { s ->
                player.playbackParameters = PlaybackParameters(s.speed)
                player.skipSilenceEnabled = s.skipSilence
                player.setHandleAudioBecomingNoisy(s.pauseOnUnplug)
                bassLevel = s.bass; virtLevel = s.virtualizer
                applyFx()
            }
        }
    }

    private fun setupFx(id: Int) {
        if (id == C.AUDIO_SESSION_ID_UNSET || id == fxSession) return
        fxSession = id
        try { bassFx?.release(); virtFx?.release() } catch (_: Exception) {}
        bassFx = try { BassBoost(0, id) } catch (_: Exception) { null }
        virtFx = try { Virtualizer(0, id) } catch (_: Exception) { null }
        applyFx()
    }

    private fun applyFx() {
        try { bassFx?.let { it.setStrength(bassLevel.toShort()); it.enabled = bassLevel > 0 } } catch (_: Exception) {}
        try { virtFx?.let { it.setStrength(virtLevel.toShort()); it.enabled = virtLevel > 0 } } catch (_: Exception) {}
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        try { bassFx?.release(); virtFx?.release() } catch (_: Exception) {}
        session?.release(); session = null
        player.release()
        super.onDestroy()
    }
}
