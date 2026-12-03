package com.aria.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

private fun vivid(rgb: Int, satBoost: Float = 1.35f, minL: Float = 0.38f, maxL: Float = 0.62f): Color {
    val hsl = FloatArray(3)
    androidx.core.graphics.ColorUtils.colorToHSL(rgb, hsl)
    hsl[1] = (hsl[1] * satBoost).coerceIn(0f, 1f)
    hsl[2] = hsl[2].coerceIn(minL, maxL)
    return Color(androidx.core.graphics.ColorUtils.HSLToColor(hsl))
}

/** Lyrics background: a procedural animated gradient built from the artwork's palette. No artwork is drawn, so nothing is enlarged or pixelated. */
@Composable
fun LivingBackground(song: Song?, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val colors by produceState(listOf(Color(0xFF7C4DFF), Color(0xFF00B0FF), Color(0xFFFF4081)), song?.id) {
        value = withContext(Dispatchers.IO) {
            val b = song?.let { Art.load(ctx, it, 96) } ?: return@withContext value
            val p = Palette.from(b).maximumColorCount(24).generate()
            val raw = listOfNotNull(p.vibrantSwatch, p.dominantSwatch, p.lightVibrantSwatch, p.mutedSwatch, p.darkVibrantSwatch, p.lightMutedSwatch)
                .map { it.rgb }.distinct()
            val list = raw.map { vivid(it) }
            when {
                list.isEmpty() -> value
                list.size >= 4 -> list
                else -> list + list.map { vivid(androidx.core.graphics.ColorUtils.blendARGB(it.toArgb(), 0xFFFFFFFF.toInt(), 0.25f), 1.2f, 0.45f, 0.7f) }
            }
        }
    }
    // colours change smoothly when the song changes
    val c0 by animateColorAsState(colors[0 % colors.size], tween(900), label = "c0")
    val c1 by animateColorAsState(colors[1 % colors.size], tween(900), label = "c1")
    val c2 by animateColorAsState(colors[2 % colors.size], tween(900), label = "c2")
    val c3 by animateColorAsState(colors[3 % colors.size], tween(900), label = "c3")
    val reduce = remember {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val phase = if (reduce) 0f else {
        val t = rememberInfiniteTransition(label = "bg")
        t.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(30000, easing = LinearEasing)), label = "ph").value
    }
    Box(modifier.clipToBounds().background(Color.Black)) {
        Canvas(Modifier.fillMaxSize().blur(40.dp)) {
            val w = size.width; val h = size.height
            val base = androidx.compose.ui.graphics.lerp(c0, Color.Black, 0.55f)
            drawRect(Brush.verticalGradient(listOf(base, androidx.compose.ui.graphics.lerp(c1, Color.Black, 0.7f))))
            val blobs = listOf(c0, c1, c2, c3, c1.copy(alpha = 1f))
            blobs.forEachIndexed { i, c ->
                val a = phase * (if (i % 2 == 0) 1f else -1f) + i * 1.9f
                val center = Offset(w * (0.5f + 0.42f * cos(a + i)), h * (0.5f + 0.40f * sin(a * 0.8f + i * 0.7f)))
                val r = maxOf(w, h) * (0.8f + 0.12f * sin(a * 1.3f))
                drawCircle(
                    Brush.radialGradient(0f to c.copy(alpha = 0.9f), 0.3f to c.copy(alpha = 0.62f), 0.6f to c.copy(alpha = 0.22f), 0.85f to c.copy(alpha = 0.05f), 1f to Color.Transparent, center = center, radius = r),
                    radius = r, center = center,
                )
            }
        }
        // keep lyrics readable
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.18f), Color.Black.copy(alpha = 0.45f)))))
    }
}
