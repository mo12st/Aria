package com.aria.player

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

val Accents = listOf(0xFFF5C518, 0xFF9C7BFF, 0xFF4FC3F7, 0xFF66BB6A, 0xFFFF7043, 0xFFEC407A, 0xFFFFCA28).map { Color(it) }

@Composable
fun tr(en: String, ar: String, eg: String? = null): String {
    val l = LocalConfiguration.current.locales[0]
    return if (l.language == "ar") {
        if (l.country == "EG") (eg ?: Egyptian.map[en] ?: ar) else ar
    } else en
}

@Composable
private fun legacyScheme(s: Settings, dark: Boolean, amoled: Boolean): ColorScheme {
    val ctx = LocalContext.current
    val a = Accents[s.accent.coerceIn(0, Accents.lastIndex)]
    var scheme = if (s.dynamic && Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else if (dark) {
        darkColorScheme(
            primary = a, onPrimary = Color(0xFF14121C), secondary = a, tertiary = a,
            background = Color(0xFF0B0B0F), surface = Color(0xFF16161D), surfaceVariant = Color(0xFF23232C),
            onBackground = Color(0xFFF4F2FA), onSurface = Color(0xFFF4F2FA), onSurfaceVariant = Color(0xFFA9A7B5),
        )
    } else {
        val la = if (s.accent == 0) Color(0xFFFA2D48) else a
        lightColorScheme(
            primary = la, onPrimary = Color.White, secondary = la, tertiary = la,
            background = Color.White, surface = Color(0xFFF7F7FA), surfaceVariant = Color(0xFFF0F0F5),
            onBackground = Color(0xFF111114), onSurface = Color(0xFF111114), onSurfaceVariant = Color(0xFF6C6C75),
        )
    }
    if (dark && amoled) scheme = scheme.copy(background = Color.Black, surface = Color.Black, surfaceVariant = Color(0xFF151515))
    return scheme
}

@Composable
fun resolveLook(s: Settings, id: String = s.look): Look {
    val sysDark = isSystemInDarkTheme()
    return when (id) {
        "streamline" -> Look(id, "Streamline", "Streamline", "Streamline", legacyScheme(s, when (s.themeMode) { 1 -> false; 2 -> true; else -> sysDark }, s.amoled), null,
            Color.Transparent, Shapes())
        "daylight" -> Look(id, "Daylight", "Daylight", "Daylight", legacyScheme(s, false, false), null, Color.Transparent, Shapes())
        "oled" -> Look(id, "OLED Black", "أسود OLED", "أسود OLED", legacyScheme(s, true, true), null, Color.Transparent, Shapes())
        "album" -> {
            val art by rememberArtColor(Player.current, Color(0xFF3A2A6C))
            val c by androidx.compose.animation.animateColorAsState(art, androidx.compose.animation.core.tween(800), label = "albumTheme")
            val prim = androidx.compose.ui.graphics.lerp(c, Color.White, 0.6f)
            Look(id, "Album color", "لون الألبوم", "لون الألبوم",
                darkColorScheme(primary = prim, onPrimary = Color(0xFF101014), secondary = prim, tertiary = prim,
                    background = Color(0xFF0B0B0F), surface = Color(0x26FFFFFF), surfaceVariant = Color(0x2EFFFFFF),
                    onBackground = Color(0xFFF6F4FB), onSurface = Color(0xFFF6F4FB), onSurfaceVariant = Color(0xFFC4C1D0)),
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(c, androidx.compose.ui.graphics.lerp(c, Color(0xFF0B0B0F), 0.7f), Color(0xFF0B0B0F))),
                Color(0x66000000), Shapes())
        }
        else -> staticLook(id) ?: resolveLook(s, "streamline")
    }
}

@Composable
fun AriaTheme(s: Settings, content: @Composable () -> Unit) {
    val look = resolveLook(s)
    androidx.compose.runtime.CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(colorScheme = look.scheme, shapes = look.shapes, typography = typographyFor(look), content = content)
    }
}
