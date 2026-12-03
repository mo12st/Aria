package com.aria.player

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

val Accents = listOf(0xFF9B8CFF, 0xFF7EA6FF, 0xFF58C6B2, 0xFFFF8A7A, 0xFF6BCBFF, 0xFF91C987, 0xFFEA86B4, 0xFFE5B86A).map { Color(it) }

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
    val tp = Plugins.theme(s.pluginsOn.split(',').filter { it.isNotBlank() }.toSet())
    var scheme = if (tp != null && dark) {
        val acc = tp["accent"] ?: a
        darkColorScheme(
            primary = acc, onPrimary = Color(0xFF0A0C14), secondary = acc, tertiary = acc,
            background = tp["background"] ?: Color(0xFF0A0C12), surface = tp["surface"] ?: Color(0xFF141824), surfaceVariant = tp["surfaceVariant"] ?: Color(0xFF1E2433),
            onBackground = tp["onBackground"] ?: Color(0xFFF1F3FA), onSurface = tp["onBackground"] ?: Color(0xFFF1F3FA), onSurfaceVariant = tp["onSurfaceVariant"] ?: Color(0xFF9AA2B8),
        )
    } else if (s.dynamic && Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else if (dark) {
        darkColorScheme(
            primary = a, onPrimary = if (a.luminance() > 0.45f) Color(0xFF0E0F12) else Color.White, secondary = a, tertiary = a,
            background = Color(0xFF0B0B0E), surface = Color(0xFF141418), surfaceVariant = Color(0xFF202027),
            outline = Color(0xFF303038), outlineVariant = Color(0xFF303038),
            onBackground = Color(0xFFF5F3EF), onSurface = Color(0xFFF5F3EF), onSurfaceVariant = Color(0xFFA6A3A0),
        )
    } else {
        val la = when (s.accent) { 0 -> Color(0xFF4C3FE6); 1 -> Color(0xFF2F66E8); else -> a }
        lightColorScheme(
            primary = la, onPrimary = Color.White, secondary = la, tertiary = la,
            background = Color(0xFFF7F6F2), surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFECEBE6),
            outline = Color(0xFFD8D6CF), outlineVariant = Color(0xFFD8D6CF),
            onBackground = Color(0xFF171719), onSurface = Color(0xFF171719), onSurfaceVariant = Color(0xFF65636A),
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
                    background = Color(0xFF0A0C12), surface = Color(0x26FFFFFF), surfaceVariant = Color(0x2EFFFFFF),
                    onBackground = Color(0xFFF6F4FB), onSurface = Color(0xFFF6F4FB), onSurfaceVariant = Color(0xFFC4C1D0)),
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(c, androidx.compose.ui.graphics.lerp(c, Color(0xFF0A0C12), 0.7f), Color(0xFF0A0C12))),
                Color(0x66000000), Shapes())
        }
        else -> staticLook(id) ?: resolveLook(s, "streamline")
    }
}

@Composable
fun AriaTheme(s: Settings, content: @Composable () -> Unit) {
    val look = resolveLook(s)
    androidx.compose.runtime.CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(colorScheme = look.scheme, shapes = look.shapes, typography = typographyFor(look, s.language.startsWith("ar") || (s.language.isEmpty() && java.util.Locale.getDefault().language == "ar")), content = content)
    }
}
