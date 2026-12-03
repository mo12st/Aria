package com.aria.player

import android.graphics.Bitmap
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

private class BgData(val bmp: Bitmap?, val colors: List<Color>)

/** Lyrics background: the song's artwork, strongly blurred and saturated, with slow drifting colour glows. */
@Composable
fun LivingBackground(song: Song?, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val data by produceState(BgData(null, emptyList()), song?.id) {
        value = withContext(Dispatchers.IO) {
            val b = song?.let { Art.load(ctx, it, 64) }
            if (b == null) BgData(null, emptyList()) else {
                val p = Palette.from(b).maximumColorCount(16).generate()
                val cols = listOfNotNull(p.vibrantSwatch, p.lightVibrantSwatch, p.darkVibrantSwatch, p.mutedSwatch, p.dominantSwatch)
                    .map { Color(it.rgb) }.distinct()
                BgData(b, cols)
            }
        }
    }
    val reduce = remember {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val phase = if (reduce) 0f else {
        val t = rememberInfiniteTransition(label = "bg")
        t.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(36000, easing = LinearEasing)), label = "ph").value
    }
    val sat = remember { ColorMatrix().apply { setToSaturation(1.7f) } }
    Box(modifier.background(Color.Black).clipToBounds()) {
        val b = data.bmp
        if (b != null) {
            Image(
                b.asImageBitmap(), null,
                Modifier.fillMaxSize().blur(48.dp).graphicsLayer {
                    scaleX = 1.7f + 0.08f * sin(phase); scaleY = 1.7f + 0.08f * sin(phase)
                    translationX = 60f * cos(phase); translationY = 80f * sin(phase * 0.8f)
                },
                contentScale = ContentScale.Crop, colorFilter = ColorFilter.colorMatrix(sat), alpha = 0.95f,
                filterQuality = FilterQuality.High,
            )
            val cols = data.colors.ifEmpty { listOf(Color(0xFF7C4DFF)) }
            Canvas(Modifier.fillMaxSize()) {
                cols.take(3).forEachIndexed { i, c ->
                    val a = phase + i * 2.1f
                    val center = Offset(size.width * (0.5f + 0.38f * cos(a)), size.height * (0.5f + 0.34f * sin(a * 0.9f + i)))
                    drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.55f), Color.Transparent), center, size.minDimension * 0.75f), size.minDimension * 0.75f, center, blendMode = BlendMode.Plus)
                }
            }
        }
        // keep lyrics readable
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Black.copy(alpha = 0.5f)))))
    }
}
