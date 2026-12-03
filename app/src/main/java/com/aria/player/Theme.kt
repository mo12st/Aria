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

val Accents = listOf(0xFF6B5CFF, 0xFF3D7BFF, 0xFF3DDBB0, 0xFFFF7A6B, 0xFF4FC3F7, 0xFF66BB6A, 0xFFEC407A, 0xFFF5C518).map { Color(it) }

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
            background = Color(0xFF0E0F12), surface = Color(0xFF16181C), surfaceVariant = Color(0xFF1F2227),
            outline = Color(0xFF2A2D33), outlineVariant = Color(0xFF2A2D33),
            onBackground = Color(0xFFF2F2F0), onSurface = Color(0xFFF2F2F0), onSurfaceVariant = Color(0xFF9A9EA6),
        )
    } else {
        val la = when (s.accent) { 0 -> Color(0xFF4C3FE6); 1 -> Color(0xFF2F66E8); else -> a }
        lightColorScheme(
            primary = la, onPrimary = Color.White, secondary = la, tertiary = la,
            background = Color(0xFFF6F6F4), surface = Color(0xFFECECE9), surfaceVariant = Color(0xFFE2E2DE),
            outline = Color(0xFFD6D6D1), outlineVariant = Color(0xFFD6D6D1),
            onBackground = Color(0xFF111214), onSurface = Color(0xFF111214), onSurfaceVariant = Color(0xFF5E626A),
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
