package com.aria.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Free Spotify bridge: deep links only, no Web API (Spotify's Feb 2026 policy
 * blocks the Web API for non-Premium accounts). Everything here is a search
 * handoff: we open Spotify's own search (or the web fallback) so the user
 * taps the exact match there. Honest label in UI: "Open in Spotify".
 */
object SpotifyBridge {

    private fun enc(q: String): String = Uri.encode(q.trim())

    /** Open Spotify search for [query] in the app, falling back to the web. */
    fun openSearch(ctx: Context, query: String, missingMsg: String) {
        val q = enc(query)
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:$q"))
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/$q"))
        when {
            appIntent.resolveActivity(ctx.packageManager) != null ->
                runCatching { ctx.startActivity(appIntent) }.onFailure { fallbackWeb(ctx, webIntent, missingMsg) }
            else -> fallbackWeb(ctx, webIntent, missingMsg)
        }
    }

    private fun fallbackWeb(ctx: Context, web: Intent, missingMsg: String) {
        if (web.resolveActivity(ctx.packageManager) != null) runCatching { ctx.startActivity(web) }
            .onFailure { Toast.makeText(ctx, missingMsg, Toast.LENGTH_SHORT).show() }
        else Toast.makeText(ctx, missingMsg, Toast.LENGTH_SHORT).show()
    }

    /** Open Spotify search for a song ("artist title"). */
    fun openSong(ctx: Context, song: Song, missingMsg: String) = openSearch(ctx, "${song.artist} ${song.title}", missingMsg)

    /** Open Spotify search for an artist. */
    fun openArtist(ctx: Context, artist: String, missingMsg: String) = openSearch(ctx, artist, missingMsg)

    /** Open Spotify search for an album ("album artist"). */
    fun openAlbum(ctx: Context, album: String, artist: String, missingMsg: String) = openSearch(ctx, "$album $artist", missingMsg)

    /** System share sheet: "Artist - Title" plus an open.spotify.com search link. */
    fun shareSong(ctx: Context, song: Song, chooserTitle: String) {
        val link = "https://open.spotify.com/search/${enc("${song.artist} ${song.title}")}"
        val text = "${song.artist} - ${song.title}\n$link"
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        runCatching { ctx.startActivity(Intent.createChooser(send, chooserTitle)) }
    }
}
