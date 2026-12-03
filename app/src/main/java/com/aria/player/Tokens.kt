package com.aria.player

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.isSpecified

/** Design tokens from docs/DESIGN.md. Spacing is a 4dp grid, radius has three values. */
object Space { val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp; val xxl = 32.dp; val huge = 48.dp; val margin = 20.dp }
object Radius { val art = 6.dp; val feature = 10.dp }

/** Editorial type scale: strong hierarchy, one family. */
fun editorialTypography(f: FontFamily) = Typography(
    displayLarge = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp),
    displayMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 34.sp),
    displaySmall = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 30.sp),
    headlineLarge = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp),
    headlineSmall = TextStyle(fontFamily = f, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = f, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = f, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = f, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = f, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = f, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontFamily = f, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = f, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.2.sp),
)

/** Inter (OFL), bundled as a variable font. Arabic glyphs fall back to the system Arabic font. */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val InterFamily = FontFamily(
    listOf(400, 500, 600, 700, 800).map { w ->
        Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

/** Fraunces (OFL) for Latin display titles, a refined serif with variable weight. */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val DisplayFamily = FontFamily(
    listOf(500, 600, 700, 800).map { w ->
        Font(R.font.fraunces, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

/** Noto Kufi Arabic (OFL), used for all text when the app language is Arabic or Egyptian. */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val KufiFamily = FontFamily(
    listOf(400, 500, 600, 700, 800).map { w ->
        Font(R.font.noto_kufi_arabic, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

/** One clean sans-serif family keeps the interface modern and readable. Arabic uses Kufi throughout. */
fun premiumTypography(arabic: Boolean, text: FontFamily = InterFamily): Typography =
    if (arabic) arabicSafe(editorialTypography(KufiFamily)) else editorialTypography(text)

/** Same sizes and weights as English. Arabic must not be letter-spaced (it breaks the joins) and needs about 18% more line height. */
private fun arabicSafe(b: Typography): Typography {
    fun f(s: TextStyle) = s.copy(letterSpacing = 0.sp, lineHeight = if (s.lineHeight.isSpecified) (s.lineHeight.value * 1.18f).sp else s.lineHeight)
    return Typography(
        f(b.displayLarge), f(b.displayMedium), f(b.displaySmall), f(b.headlineLarge), f(b.headlineMedium), f(b.headlineSmall),
        f(b.titleLarge), f(b.titleMedium), f(b.titleSmall), f(b.bodyLarge), f(b.bodyMedium), f(b.bodySmall), f(b.labelLarge), f(b.labelMedium), f(b.labelSmall),
    )
}
