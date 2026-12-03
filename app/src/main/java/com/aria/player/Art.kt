package com.aria.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Art {
    private val cache = LruCache<String, Bitmap>(80)

    fun load(ctx: Context, s: Song, px: Int): Bitmap? {
        val k = "${s.id}:$px"
        cache.get(k)?.let { return it }
        var bmp: Bitmap? = null
        try {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(ctx, s.uri)
                val data = mmr.embeddedPicture
                if (data != null) {
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(data, 0, data.size, o)
                    var sample = 1
                    while (o.outWidth / (sample * 2) >= px) sample *= 2
                    bmp = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            } finally { mmr.release() }
        } catch (_: Exception) {}
        if (bmp == null && Build.VERSION.SDK_INT >= 29) {
            try { bmp = ctx.contentResolver.loadThumbnail(s.uri, Size(px, px), null) } catch (_: Exception) {}
        }
        if (bmp != null) cache.put(k, bmp)
        return bmp
    }
}

@Composable
fun Artwork(song: Song?, modifier: Modifier = Modifier, px: Int = 256, round: Boolean = true) {
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(null, song?.id, px) {
        value = if (song == null) null else withContext(Dispatchers.IO) { Art.load(ctx, song, px) }
    }
    val shape = if (round) RoundedCornerShape(14.dp) else RoundedCornerShape(0.dp)
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.MusicNote, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

object ArtColor {
    private val cache = HashMap<Long, Int>()
    fun of(ctx: Context, s: Song): Int? {
        cache[s.id]?.let { return it }
        val b = Art.load(ctx, s, 128) ?: return null
        val p = androidx.palette.graphics.Palette.from(b).maximumColorCount(12).generate()
        val sw = p.darkVibrantSwatch ?: p.vibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch ?: return null
        val c = androidx.core.graphics.ColorUtils.blendARGB(sw.rgb, android.graphics.Color.BLACK, 0.35f)
        cache[s.id] = c
        return c
    }
}

@Composable
fun rememberArtColor(song: Song?, fallback: androidx.compose.ui.graphics.Color): androidx.compose.runtime.State<androidx.compose.ui.graphics.Color> {
    val ctx = LocalContext.current
    return produceState(fallback, song?.id) {
        val c = if (song == null) null else withContext(Dispatchers.IO) { ArtColor.of(ctx, song) }
        value = if (c != null) androidx.compose.ui.graphics.Color(c) else fallback
    }
}
