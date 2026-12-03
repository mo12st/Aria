package com.aria.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** retro: 0 none, 1 glass (Aero-inspired), 2 classic bevel (Win95-inspired). All drawing is original. */
@Immutable
class Look(
    val id: String, val en: String, val ar: String, val eg: String,
    val scheme: ColorScheme, val bg: Brush?, val bar: Color, val shapes: Shapes,
    val font: FontFamily? = null, val retro: Int = 0,
)

val LocalLook = staticCompositionLocalOf<Look?> { null }

val LOOK_IDS = listOf("streamline", "daylight", "oled", "album", "sunset", "ocean", "forest", "midnight", "rose", "ink", "paper", "mocha", "mint", "neon", "aero", "win95")
val LEGACY_LOOKS = setOf("streamline", "daylight", "oled")

private fun Typography.withFont(f: FontFamily) = Typography(
    displayLarge.copy(fontFamily = f), displayMedium.copy(fontFamily = f), displaySmall.copy(fontFamily = f),
    headlineLarge.copy(fontFamily = f), headlineMedium.copy(fontFamily = f), headlineSmall.copy(fontFamily = f),
    titleLarge.copy(fontFamily = f), titleMedium.copy(fontFamily = f), titleSmall.copy(fontFamily = f),
    bodyLarge.copy(fontFamily = f), bodyMedium.copy(fontFamily = f), bodySmall.copy(fontFamily = f),
    labelLarge.copy(fontFamily = f), labelMedium.copy(fontFamily = f), labelSmall.copy(fontFamily = f),
)

fun typographyFor(look: Look, arabic: Boolean = false): Typography = if (look.font != null && !arabic) editorialTypography(look.font) else premiumTypography(arabic)

private fun shapes(r: Int) = Shapes(
    RoundedCornerShape(minOf(r, 6).dp), RoundedCornerShape(r.dp), RoundedCornerShape(r.dp), RoundedCornerShape((r + 4).dp), RoundedCornerShape((r + 8).dp),
)

private fun dark(p: Color, bgc: Color, surf: Color, v: Color, on: Color, onv: Color, sec: Color = p) = darkColorScheme(
    primary = p, onPrimary = Color(0xFF101014), secondary = sec, tertiary = sec,
    background = bgc, surface = surf, surfaceVariant = v, onBackground = on, onSurface = on, onSurfaceVariant = onv,
)

/** Looks that do not depend on the Streamline/Daylight/OLED settings. */
fun staticLook(id: String): Look? = when (id) {
    "sunset" -> Look(id, "Sunset", "الغروب", "غروب الشمس",
        dark(Color(0xFFFFC857), Color(0xFF2A0B3A), Color(0x33FFFFFF), Color(0x33FFFFFF), Color(0xFFFFF3E8), Color(0xFFFFD2B8), Color(0xFFFF7A59)),
        Brush.verticalGradient(listOf(Color(0xFF2A0B3A), Color(0xFF7B2655), Color(0xFFD4553F), Color(0xFFF59E4B))),
        Color(0x66200630), shapes(20))
    "ocean" -> Look(id, "Ocean", "المحيط", "البحر",
        dark(Color(0xFF5EEAD4), Color(0xFF031B34), Color(0x2AFFFFFF), Color(0x2AFFFFFF), Color(0xFFE8F8FF), Color(0xFFA9D6E8), Color(0xFF38BDF8)),
        Brush.verticalGradient(listOf(Color(0xFF031B34), Color(0xFF0A4D68), Color(0xFF088395))),
        Color(0x66021428), shapes(18))
    "forest" -> Look(id, "Forest", "الغابة", "الغابة",
        dark(Color(0xFFB5E48C), Color(0xFF07140D), Color(0x26FFFFFF), Color(0x26FFFFFF), Color(0xFFEFF5E6), Color(0xFFB4C8A8), Color(0xFFD9ED92)),
        Brush.verticalGradient(listOf(Color(0xFF07140D), Color(0xFF14351F), Color(0xFF2A5B34))),
        Color(0x66051009), shapes(16))
    "midnight" -> Look(id, "Midnight", "منتصف الليل", "نص الليل",
        dark(Color(0xFF8AB4FF), Color(0xFF070B1A), Color(0x2EFFFFFF), Color(0x2EFFFFFF), Color(0xFFEAF0FF), Color(0xFF9DAAD0), Color(0xFFB69CFF)),
        Brush.verticalGradient(listOf(Color(0xFF0B1030), Color(0xFF101A4A), Color(0xFF070B1A))),
        Color(0x66070B1A), shapes(18))
    "rose" -> Look(id, "Rose", "وردي", "روز",
        dark(Color(0xFFFFB4C8), Color(0xFF1A0B12), Color(0x2EFFFFFF), Color(0x2EFFFFFF), Color(0xFFFFEEF3), Color(0xFFE0B3C0), Color(0xFFFF8FB1)),
        Brush.verticalGradient(listOf(Color(0xFF4A1530), Color(0xFF2A0F1E), Color(0xFF1A0B12))),
        Color(0x661A0B12), shapes(20))
    "ink" -> Look(id, "Ink", "حبر", "حبر",
        dark(Color(0xFFE8B04A), Color(0xFF0A0A0C), Color(0xFF111114), Color(0xFF1A1A1F), Color(0xFFF2EFE9), Color(0xFFA9A59E)),
        null, Color(0xE60A0A0C), shapes(12))
    "paper" -> Look(id, "Paper", "ورق", "ورق",
        lightColorScheme(
            primary = Color(0xFF9A6A12), onPrimary = Color.White, secondary = Color(0xFF9A6A12), tertiary = Color(0xFF9A6A12),
            background = Color(0xFFF6F3EC), surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFEAE5DA),
            onBackground = Color(0xFF141413), onSurface = Color(0xFF141413), onSurfaceVariant = Color(0xFF5E5A52)),
        null, Color(0xE6F6F3EC), shapes(12))
    "mocha" -> Look(id, "Mocha", "موكا", "موكا",
        dark(Color(0xFFE6B98A), Color(0xFF120D0A), Color(0x2EFFFFFF), Color(0x2EFFFFFF), Color(0xFFF7EEE6), Color(0xFFC9B3A0), Color(0xFFD9A066)),
        Brush.verticalGradient(listOf(Color(0xFF3B2618), Color(0xFF241812), Color(0xFF120D0A))),
        Color(0x66120D0A), shapes(16))
    "mint" -> Look(id, "Mint", "نعناع", "نعناع",
        lightColorScheme(
            primary = Color(0xFF0E9F6E), onPrimary = Color.White, secondary = Color(0xFF34C38F), tertiary = Color(0xFF34C38F),
            background = Color(0xFFF2FBF6), surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFE3F4EA),
            onBackground = Color(0xFF0F2A1E), onSurface = Color(0xFF0F2A1E), onSurfaceVariant = Color(0xFF4F6F5F),
        ),
        Brush.verticalGradient(listOf(Color(0xFFCFF3E0), Color(0xFFF2FBF6), Color(0xFFF2FBF6))),
        Color(0xCCF2FBF6), shapes(18))
    "neon" -> Look(id, "Neon", "نيون", "نيون",
        dark(Color(0xFF00F0FF), Color(0xFF07000F), Color(0xFF14002A), Color(0xFF1F0840), Color(0xFFF6EEFF), Color(0xFFC09BFF), Color(0xFFFF2BD6)),
        Brush.verticalGradient(listOf(Color(0xFF07000F), Color(0xFF1A0036), Color(0xFF07000F))),
        Color(0xCC07000F), shapes(6))
    "aero" -> Look(id, "Aero Glass", "زجاج Aero", "زجاج Aero",
        lightColorScheme(
            primary = Color(0xFF1E7BD8), onPrimary = Color.White, secondary = Color(0xFF3AA0F0), tertiary = Color(0xFF3AA0F0),
            background = Color(0xFF7CC2F2), surface = Color(0x80FFFFFF), surfaceVariant = Color(0x66FFFFFF),
            onBackground = Color(0xFF082B4F), onSurface = Color(0xFF082B4F), onSurfaceVariant = Color(0xFF28557F),
        ),
        Brush.linearGradient(listOf(Color(0xFFB9E4FA), Color(0xFF5DB1EC), Color(0xFF2F7FD0), Color(0xFF7CC2F2)), Offset(0f, 0f), Offset(1400f, 2600f)),
        Color(0x88FFFFFF), shapes(14), null, 1)
    "win95" -> Look(id, "Classic 95", "كلاسيك 95", "كلاسيك 95",
        lightColorScheme(
            primary = Color(0xFF000080), onPrimary = Color.White, secondary = Color(0xFF008080), tertiary = Color(0xFF008080),
            background = Color(0xFFC0C0C0), surface = Color(0xFFC0C0C0), surfaceVariant = Color(0xFFDFDFDF),
            onBackground = Color.Black, onSurface = Color.Black, onSurfaceVariant = Color(0xFF404040),
        ),
        null, Color(0xFFC0C0C0), Shapes(RoundedCornerShape(0.dp), RoundedCornerShape(0.dp), RoundedCornerShape(0.dp), RoundedCornerShape(0.dp), RoundedCornerShape(0.dp)), FontFamily.Monospace, 2)
    else -> null
}

fun Modifier.retroDecor(look: Look?, round: Shape = RoundedCornerShape(12.dp)): Modifier = when (look?.retro) {
    1 -> this.border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.25f))), round)
    2 -> this.drawBehind {
        val w = 2.dp.toPx()
        drawRect(Color.White, Offset.Zero, Size(size.width, w)); drawRect(Color.White, Offset.Zero, Size(w, size.height))
        drawRect(Color.Black, Offset(0f, size.height - w), Size(size.width, w)); drawRect(Color.Black, Offset(size.width - w, 0f), Size(w, size.height))
        drawRect(Color(0xFF808080), Offset(w, size.height - 2 * w), Size(size.width - 2 * w, w)); drawRect(Color(0xFF808080), Offset(size.width - 2 * w, w), Size(w, size.height - 2 * w))
    }
    else -> this
}

/** Decorative window title bar for the retro looks. Original artwork only. */
@Composable
fun RetroTitleBar(look: Look) {
    val glass = look.retro == 1
    Row(
        Modifier.fillMaxWidth()
            .background(
                if (glass) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color(0x9966B6F0)))
                else Brush.horizontalGradient(listOf(Color(0xFF000080), Color(0xFF1084D0)))
            )
            .statusBarsPadding().height(30.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(16.dp).clip(CircleShape).background(if (glass) Color(0xFF1E7BD8) else Color.White)) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(if (glass) Color.White else Color(0xFF000080)).align(Alignment.Center))
        }
        Spacer(Modifier.width(8.dp))
        Text("Bocchi Player", Modifier.weight(1f), color = if (glass) Color(0xFF082B4F) else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
            style = TextStyle(fontFamily = look.font))
        listOf("_", "□", "×").forEachIndexed { i, g ->
            Box(
                Modifier.padding(start = 3.dp).size(width = 22.dp, height = 18.dp)
                    .then(if (glass) Modifier.clip(RoundedCornerShape(4.dp)).background(if (i == 2) Color(0xFFD9442F) else Color.White.copy(alpha = 0.55f)).border(1.dp, Color.White, RoundedCornerShape(4.dp))
                          else Modifier.background(Color(0xFFC0C0C0)).retroDecor(look)),
                contentAlignment = Alignment.Center,
            ) { Text(g, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (glass && i == 2) Color.White else Color.Black, lineHeight = 12.sp) }
        }
    }
}
