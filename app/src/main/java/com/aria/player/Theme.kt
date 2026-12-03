package com.aria.player

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

val Accents = listOf(0xFF9C7BFF, 0xFF4FC3F7, 0xFF66BB6A, 0xFFFF7043, 0xFFEC407A, 0xFFFFCA28).map { Color(it) }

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
            primary = a, onPrimary = Color(0xFF1A1033), secondary = a, tertiary = a,
            background = Color(0xFF0F0B1E), surface = Color(0xFF171230), surfaceVariant = Color(0xFF241E42),
            onBackground = Color(0xFFEDE8FF), onSurface = Color(0xFFEDE8FF),
        )
    } else {
        lightColorScheme(primary = a, secondary = a, tertiary = a)
    }
    if (dark && s.amoled) {
        scheme = scheme.copy(background = Color.Black, surface = Color.Black, surfaceVariant = Color(0xFF151515))
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
