package com.aria.player

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
fun AriaTheme(s: Settings, content: @Composable () -> Unit) {
    val dark = when (s.themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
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
        lightColorScheme(primary = a, secondary = a, tertiary = a)
    }
    if (dark && s.amoled) {
        scheme = scheme.copy(background = Color.Black, surface = Color.Black, surfaceVariant = Color(0xFF151515))
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
