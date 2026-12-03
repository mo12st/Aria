package com.aria.player

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player as M3Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

object Player {
    private lateinit var ctx: Context
    private var controller: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())
    private var pending: (() -> Unit)? = null

    var current by mutableStateOf<Song?>(null); private set
    var isPlaying by mutableStateOf(false); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableStateOf(M3Player.REPEAT_MODE_OFF); private set
    var durationMs by mutableLongStateOf(0L); private set
    var sleepEndsAt by mutableLongStateOf(0L); private set
    var queueSize by mutableStateOf(0); private set
    val audioSessionId: Int get() = 0

    fun init(c: Context) {
        ctx = c.applicationContext
    }

    /** Ambient "adaptive volume": relative music gain 0.7-1.0 driven by mic loudness. */
    fun setAdaptiveVolume(v: Float) { controller?.volume = v.coerceIn(0f, 1f) }

    fun connect() {
        if (controller != null) return
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val f = MediaController.Builder(ctx, token).buildAsync()
        f.addListener({
            val c = try { f.get() } catch (_: Exception) { return@addListener }
            controller = c
            c.addListener(object : M3Player.Listener {
                override fun onEvents(player: M3Player, events: M3Player.Events) {
                    sync(player)
                    if (events.containsAny(M3Player.EVENT_MEDIA_ITEM_TRANSITION, M3Player.EVENT_PLAY_WHEN_READY_CHANGED, M3Player.EVENT_TIMELINE_CHANGED, M3Player.EVENT_POSITION_DISCONTINUITY)) saveQueue()
                }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    mediaItem?.mediaId?.toLongOrNull()?.let { History.record(it) }
                }
            })
            sync(c)
            pending?.invoke(); pending = null
        }, ContextCompat.getMainExecutor(ctx))
    }

    private fun sync(p: M3Player) {
        isPlaying = p.isPlaying
        shuffle = p.shuffleModeEnabled
        repeat = p.repeatMode
        durationMs = if (p.duration > 0) p.duration else 0L
        queueSize = p.mediaItemCount
        current = p.currentMediaItem?.mediaId?.toLongOrNull()?.let { Library.byId[it] }
    }

    private fun qprefs() = ctx.getSharedPreferences("queue", Context.MODE_PRIVATE)

    /** Persists queue ids, index and position so a killed process can resume where it was. */
    fun saveQueue() {
        val c = controller ?: return
        val n = c.mediaItemCount
        if (n == 0) return
        val ids = (0 until n).joinToString(",") { c.getMediaItemAt(it).mediaId }
        qprefs().edit().putString("ids", ids).putInt("index", c.currentMediaItemIndex).putLong("pos", c.currentPosition.coerceAtLeast(0)).apply()
    }

    /** Restores the saved queue paused (never auto-plays). Call after the library is loaded. */
    fun restoreQueue() {
        val run = run@{
            val c = controller ?: return@run
            if (c.mediaItemCount > 0) return@run
            val q = qprefs()
            val songs = (q.getString("ids", "") ?: "").split(",").mapNotNull { it.toLongOrNull() }.mapNotNull { Library.byId[it] }
            if (songs.isEmpty()) return@run
            val idx = q.getInt("index", 0).coerceIn(0, songs.lastIndex)
            c.setMediaItems(songs.map { toItem(it) }, idx, q.getLong("pos", 0L))
            c.prepare()
        }
        if (controller == null) { connect(); if (pending == null) pending = run } else run()
    }

    fun position(): Long = controller?.currentPosition ?: 0L

    fun play(list: List<Song>, index: Int) {
        val run = {
            val c = controller!!
            c.setMediaItems(list.map { toItem(it) }, index, 0L)
            c.prepare(); c.play()
        }
        if (controller == null) { connect(); pending = run } else run()
    }

    private fun toItem(s: Song) = MediaItem.Builder()
        .setMediaId(s.id.toString())
        .setUri(s.uri)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(s.title).setArtist(s.artist).setAlbumTitle(s.album).build())
        .build()

    fun queueSongs(): List<Song> { val c = controller ?: return emptyList(); return (0 until c.mediaItemCount).mapNotNull { c.getMediaItemAt(it).mediaId.toLongOrNull()?.let { id -> Library.byId[id] } } }
    fun queueIndex(): Int = controller?.currentMediaItemIndex ?: 0
    fun skipTo(i: Int) { controller?.let { it.seekToDefaultPosition(i); it.play() } }
    fun toggle() { controller?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun next() { controller?.seekToNextMediaItem() }
    fun previous() {
        controller?.let { if (it.currentPosition > 3000) it.seekTo(0) else it.seekToPreviousMediaItem() }
    }
    fun seekTo(ms: Long) { controller?.seekTo(ms) }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                M3Player.REPEAT_MODE_OFF -> M3Player.REPEAT_MODE_ALL
                M3Player.REPEAT_MODE_ALL -> M3Player.REPEAT_MODE_ONE
                else -> M3Player.REPEAT_MODE_OFF
            }
        }
    }

    private val sleepRunnable = Runnable { controller?.pause(); sleepEndsAt = 0L }
    fun setSleep(minutes: Int) {
        handler.removeCallbacks(sleepRunnable)
        if (minutes <= 0) { sleepEndsAt = 0L; return }
        sleepEndsAt = System.currentTimeMillis() + minutes * 60_000L
        handler.postDelayed(sleepRunnable, minutes * 60_000L)
    }
}
