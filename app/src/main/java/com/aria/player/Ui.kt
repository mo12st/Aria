package com.aria.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Custom line-icon set, drawn on a 24 grid. One stroke width and round caps everywhere. */
enum class AI(val d: String, val filled: Boolean = false) {
    Home("M3.5 11 L12 3.8 L20.5 11 M5.5 9.5 V19.5 Q5.5 20.5 6.5 20.5 H9.5 V14.5 H14.5 V20.5 H17.5 Q18.5 20.5 18.5 19.5 V9.5"),
    Search("M11 4 A7 7 0 1 1 10.99 4 Z M16.2 16.2 L20.5 20.5"),
    Library("M4.5 4.5 V19.5 M9.5 4.5 V19.5 M14.2 5.6 L18.6 19.2"),
    Settings("M4 7 H20 M4 12 H20 M4 17 H20 M9 7 m-2.2 0 a2.2 2.2 0 1 0 4.4 0 a2.2 2.2 0 1 0 -4.4 0 M15.5 12 m-2.2 0 a2.2 2.2 0 1 0 4.4 0 a2.2 2.2 0 1 0 -4.4 0 M8 17 m-2.2 0 a2.2 2.2 0 1 0 4.4 0 a2.2 2.2 0 1 0 -4.4 0"),
    Play("M8 4.8 Q8 3.6 9.1 4.2 L19.6 10.9 Q20.6 12 19.6 13.1 L9.1 19.8 Q8 20.4 8 19.2 Z", true),
    Pause("M7.2 4.5 H10 Q10.8 4.5 10.8 5.3 V18.7 Q10.8 19.5 10 19.5 H7.2 Q6.4 19.5 6.4 18.7 V5.3 Q6.4 4.5 7.2 4.5 Z M14 4.5 H16.8 Q17.6 4.5 17.6 5.3 V18.7 Q17.6 19.5 16.8 19.5 H14 Q13.2 19.5 13.2 18.7 V5.3 Q13.2 4.5 14 4.5 Z", true),
    Next("M5.5 5.6 Q5.5 4.8 6.2 5.2 L16 11.2 Q16.8 12 16 12.8 L6.2 18.8 Q5.5 19.2 5.5 18.4 Z M19 5 V19", false),
    Prev("M18.5 5.6 Q18.5 4.8 17.8 5.2 L8 11.2 Q7.2 12 8 12.8 L17.8 18.8 Q18.5 19.2 18.5 18.4 Z M5 5 V19", false),
    Shuffle("M3.5 7 H7 C12.5 7 11.5 17 17 17 H20.5 M3.5 17 H7 C8.5 17 9.4 16.4 10.2 15.4 M13.8 8.6 C14.6 7.6 15.5 7 17 7 H20.5 M17.8 4 L20.8 7 L17.8 10 M17.8 14 L20.8 17 L17.8 20"),
    Repeat("M17 3.5 L20.5 7 L17 10.5 M3.5 12 V11 Q3.5 7 7.5 7 H20.5 M7 20.5 L3.5 17 L7 13.5 M20.5 12 V13 Q20.5 17 16.5 17 H3.5"),
    RepeatOne("M17 3.5 L20.5 7 L17 10.5 M3.5 12 V11 Q3.5 7 7.5 7 H20.5 M7 20.5 L3.5 17 L7 13.5 M20.5 12 V13 Q20.5 17 16.5 17 H3.5 M11 10.5 L12.4 9.6 V14.6"),
    Heart("M12 20 C5.5 14.8 3.5 11.8 3.5 8.8 C3.5 6 5.5 4.5 7.8 4.5 C9.6 4.5 11.1 5.4 12 6.9 C12.9 5.4 14.4 4.5 16.2 4.5 C18.5 4.5 20.5 6 20.5 8.8 C20.5 11.8 18.5 14.8 12 20 Z"),
    HeartFill("M12 20 C5.5 14.8 3.5 11.8 3.5 8.8 C3.5 6 5.5 4.5 7.8 4.5 C9.6 4.5 11.1 5.4 12 6.9 C12.9 5.4 14.4 4.5 16.2 4.5 C18.5 4.5 20.5 6 20.5 8.8 C20.5 11.8 18.5 14.8 12 20 Z", true),
    Lyrics("M4 7 H20 M4 12 H15 M4 17 H18"),
    Translate("M3.8 17.5 L8.5 6.5 L13.2 17.5 M5.6 13.6 H11.4 M13.5 6.5 H20.5 M17 4.5 V6.5 M14.8 6.5 C15.4 10 17 12.3 20 13.5"),
    Moon("M19.5 14.2 C16.5 19 9.8 19.8 6.2 15.8 C3 12.2 4.6 6.4 9.8 4.2 C7.6 8.6 11.2 14.4 19.5 14.2 Z"),
    AddList("M4 6.5 H20 M4 11.5 H13.5 M4 16.5 H10.5 M17.5 13.5 V21 M13.8 17.2 H21.2"),
    Eq("M6 20 V11 M12 20 V4 M18 20 V8.5"),
    Lab("M6 3.5 V9.5 M6 14.5 V20.5 M12 3.5 V4 M12 9 V20.5 M18 3.5 V12 M18 17 V20.5 M6 12 m-2.5 0 a2.5 2.5 0 1 0 5 0 a2.5 2.5 0 1 0 -5 0 M12 6.5 m-2.5 0 a2.5 2.5 0 1 0 5 0 a2.5 2.5 0 1 0 -5 0 M18 14.5 m-2.5 0 a2.5 2.5 0 1 0 5 0 a2.5 2.5 0 1 0 -5 0"),
    Down("M6 9.5 L12 15.5 L18 9.5"),
    More("M12 5 m-1.4 0 a1.4 1.4 0 1 0 2.8 0 a1.4 1.4 0 1 0 -2.8 0 M12 12 m-1.4 0 a1.4 1.4 0 1 0 2.8 0 a1.4 1.4 0 1 0 -2.8 0 M12 19 m-1.4 0 a1.4 1.4 0 1 0 2.8 0 a1.4 1.4 0 1 0 -2.8 0", true),
    Sort("M8 4.5 V19.5 M4.5 16 L8 19.5 L11.5 16 M16 19.5 V4.5 M12.5 8 L16 4.5 L19.5 8"),
    Check("M5 12.5 L10 17.5 L19 7"),
    Close("M6.5 6.5 L17.5 17.5 M17.5 6.5 L6.5 17.5"),
    Plus("M12 5 V19 M5 12 H19"),
    Back("M15.5 5 L8.5 12 L15.5 19"),
    Note("M9 18 V6 L19 4 V16 M9 18 m-3 0 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0 M19 16 m-3 0 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0"),
}

private val pathCache = HashMap<AI, Path>()
private fun pathOf(k: AI): Path = pathCache.getOrPut(k) { PathParser().parsePathString(k.d).toPath() }

@Composable
fun AIcon(k: AI, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp = 24.dp, stroke: Float = 1.9f) {
    Canvas(modifier.size(size)) {
        val u = this.size.width / 24f
        val p = Path().apply { addPath(pathOf(k)); transform(Matrix().apply { scale(u, u) }) }
        if (k.filled) drawPath(p, tint, style = Fill)
        else drawPath(p, tint, style = Stroke(stroke * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (k == AI.Next || k == AI.Prev) drawPath(p, tint, style = Fill)
    }
}

/** Press feedback: a quick springy scale. */
fun Modifier.pressable(onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press")
    this.graphicsLayer { scaleX = sc; scaleY = sc }.clickable(src, null, onClick = onClick)
}

/** Round icon button with a soft background and press feedback. */
@Composable
fun IconPill(k: AI, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onBackground, bg: Color = Color.Transparent, box: Dp = 44.dp, size: Dp = 22.dp) {
    Box(modifier.size(box).clip(CircleShape).background(bg).pressable(onClick).semantics { contentDescription = k.name; role = androidx.compose.ui.semantics.Role.Button }, contentAlignment = Alignment.Center) { AIcon(k, tint = tint, size = size) }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) = TextTab(text, selected, onClick)

@Composable
fun GlowToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    val track by animateColorAsState(if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f), tween(220), label = "tt")
    val x by animateFloatAsState(if (checked) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "tx")
    Box(Modifier.size(51.dp, 31.dp).clip(CircleShape).background(track).clickable { onChange(!checked) }.padding(2.dp)) {
        Box(Modifier.offset(x = (20.dp * x)).size(27.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun EmptyState(k: AI, title: String, sub: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)))),
            contentAlignment = Alignment.Center,
        ) { AIcon(k, tint = MaterialTheme.colorScheme.primary, size = 36.dp) }
        Spacer(Modifier.height(16.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (sub != null) Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Bottom navigation: four big icons, hairline above, accent tick over the active tab. Tab ids: 0 Home, 1 Search, 2 Library, 4 Audio Lab (3 is Settings, opened from the avatar). */
@Composable
fun FloatingNav(tab: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        Triple(tr("Home", "الرئيسية", "الرئيسية"), AI.Home, 0), Triple(tr("Search", "بحث", "بحث"), AI.Search, 1),
        Triple(tr("Library", "المكتبة", "مكتبتي"), AI.Library, 2), Triple(tr("Audio Lab", "معمل الصوت", "معمل الصوت"), AI.Lab, 4),
    )
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().shadow(14.dp, RoundedCornerShape(30.dp), ambientColor = Color.Black, spotColor = Color.Black)
                .clip(RoundedCornerShape(30.dp)).background(cs.surfaceVariant.copy(alpha = 0.94f))
                .border(1.dp, cs.onBackground.copy(alpha = 0.08f), RoundedCornerShape(30.dp)).padding(5.dp),
        ) {
            items.forEach { (label, icon, i) ->
                val sel = tab == i
                val fg by animateColorAsState(if (sel) cs.onBackground else cs.onSurfaceVariant, tween(200), label = "nf")
                val pill by animateColorAsState(if (sel) cs.onBackground.copy(alpha = 0.12f) else Color.Transparent, tween(220), label = "np")
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(25.dp)).background(pill).pressable { onSelect(i) }.padding(vertical = 8.dp)
                        .semantics(mergeDescendants = true) { role = androidx.compose.ui.semantics.Role.Tab; selected = sel },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AIcon(icon, tint = if (sel) cs.primary else fg, size = 26.dp, stroke = if (sel) 2.3f else 1.7f)
                    Spacer(Modifier.height(3.dp))
                    Text(label, fontSize = 11.sp, color = fg, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Brand mark: three concentric rings with a filled core. */
@Composable
fun BrandMark(size: Dp = 28.dp, ring: Color = MaterialTheme.colorScheme.onBackground, core: Color = MaterialTheme.colorScheme.primary) {
    Canvas(Modifier.size(size)) {
        val c = Offset(this.size.width / 2, this.size.height / 2); val r = this.size.width / 2
        val sw = this.size.width * 0.06f
        drawCircle(ring, r - sw, c, style = Stroke(sw))
        drawCircle(ring, r * 0.62f, c, style = Stroke(sw))
        drawCircle(core, r * 0.26f, c)
    }
}

/** Thin custom seek bar. Optional plugin sprite rides the thumb and a trail paints behind the progress. */
@Composable
fun SeekBar(value: Float, max: Float, color: Color, onDrag: (Float) -> Unit, onDone: () -> Unit,
            sprite: SpriteSpec? = null, trail: TrailSpec? = null, playing: Boolean = false) {
    var dragging by remember { mutableStateOf(false) }
    val th by animateFloatAsState(if (dragging) 9f else 5f, tween(150), label = "thumb")
    var w by remember { mutableFloatStateOf(1f) }
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val still = remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    var clock by remember { mutableLongStateOf(0L) }
    if ((sprite != null || trail != null) && playing && !still) {
        LaunchedEffect(Unit) { while (true) { withFrameMillis { clock = it } } }
    }
    val tall = sprite != null
    Canvas(
        Modifier.fillMaxWidth().height(if (tall) 64.dp else 32.dp)
            .onSizeChanged { w = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(max, rtl) { detectTapGestures { o -> onDrag(((if (rtl) w - o.x else o.x) / w).coerceIn(0f, 1f) * max); onDone() } }
            .pointerInput(max, rtl) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragging = true; onDrag(((if (rtl) w - o.x else o.x) / w).coerceIn(0f, 1f) * max) },
                    onDragEnd = { dragging = false; onDone() }, onDragCancel = { dragging = false; onDone() },
                ) { change, _ -> onDrag(((if (rtl) w - change.position.x else change.position.x) / w).coerceIn(0f, 1f) * max) }
            },
    ) {
        val cy = size.height - 16.dp.toPx(); val h = if (dragging) 6.dp.toPx() else 4.dp.toPx()
        val frac = (value / max).coerceIn(0f, 1f)
        val x = size.width * frac
        val isRtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
        val fx = if (isRtl) size.width - x else x
        drawRoundRect(color.copy(alpha = 0.22f), Offset(0f, cy - h / 2), androidx.compose.ui.geometry.Size(size.width, h), androidx.compose.ui.geometry.CornerRadius(h / 2))
        if (trail != null && x > 2f) {
            val total = (10.dp.toPx() * trail.thickness).coerceAtLeast(4.dp.toPx())
            val bh = total / trail.colors.size
            val t0 = clock / 400f
            trail.colors.forEachIndexed { i, c ->
                val p = Path()
                val step = 6.dp.toPx(); var px = if (isRtl) size.width - x else 0f
                val xEnd = if (isRtl) size.width else x
                val top = cy - total / 2 + i * bh
                val amp = trail.wave * total
                var first = true
                while (px <= xEnd) {
                    val yy = top + kotlin.math.sin((px / 28.dp.toPx()) - t0 * 2f) * amp
                    if (first) { p.moveTo(px, yy); first = false } else p.lineTo(px, yy)
                    px += step
                }
                val yy = top + kotlin.math.sin((xEnd / 28.dp.toPx()) - t0 * 2f) * amp
                p.lineTo(xEnd, yy)
                drawPath(p, c, style = Stroke(bh + 0.6f, cap = StrokeCap.Butt))
            }
        } else drawRoundRect(color, Offset(if (isRtl) size.width - x else 0f, cy - h / 2), androidx.compose.ui.geometry.Size(x, h), androidx.compose.ui.geometry.CornerRadius(h / 2))
        if (sprite != null) {
            val fi = if (playing && !still) ((clock / (1000L / sprite.fps)) % sprite.frames).toInt() else 0
            val sz = 48.dp.toPx()
            val bob = if (playing && !still) kotlin.math.sin(clock / 160f) * 2.dp.toPx() else 0f
            drawImage(sprite.sheet, srcOffset = androidx.compose.ui.unit.IntOffset(fi * sprite.fw, 0), srcSize = androidx.compose.ui.unit.IntSize(sprite.fw, sprite.fh),
                dstOffset = androidx.compose.ui.unit.IntOffset((fx - sz / 2).toInt().coerceIn(0, (size.width - sz).toInt()), (cy - sz + 6.dp.toPx() + bob).toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(sz.toInt(), sz.toInt()), filterQuality = FilterQuality.None)
        } else drawCircle(color, th.dp.toPx(), Offset(fx, cy))
    }
}

private val AvatarColors = listOf(Color(0xFF7C5CFF), Color(0xFFFF6B8B), Color(0xFF29B6F6), Color(0xFF43A047), Color(0xFFFF8A3D))

/** Profile avatar: the picked photo, or the first letter of the name on a gradient. */
@Composable
fun Avatar(s: Settings, size: Dp, onClick: (() -> Unit)? = null) {
    val bmp = remember(s.profilePhoto) {
        if (s.profilePhoto.isBlank()) null else try {
            val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
            android.graphics.BitmapFactory.decodeFile(s.profilePhoto, o)?.asImageBitmap()
        } catch (_: Exception) { null }
    }
    val letter = s.profileName.trim().firstOrNull()?.uppercase() ?: "B"
    val base = AvatarColors[(letter.first().code) % AvatarColors.size]
    Box(
        Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(base, base.copy(alpha = 0.6f))))
            .let { if (onClick != null) it.pressable(onClick) else it },
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) androidx.compose.foundation.Image(bmp, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        else Text(letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
    }
}

/** Settings group: hairline above, small caps title in the accent colour, content directly on the page. Hidden when the search text does not match. */
@Composable
fun SectionCard(q: String, title: String, icon: AI, keys: String, content: @Composable ColumnScope.() -> Unit) {
    if (q.isNotBlank() && !(title + " " + keys).contains(q.trim(), ignoreCase = true)) return
    Column(Modifier.padding(top = 34.dp).fillMaxWidth().padding(bottom = Space.s)) {
        Box(Modifier.padding(horizontal = Space.margin).fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)))
        Row(Modifier.padding(start = Space.margin, end = Space.margin, top = Space.l, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AIcon(icon, tint = MaterialTheme.colorScheme.primary, size = 18.dp)
            Spacer(Modifier.width(Space.s))
            Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 2.4.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        }
        content()
    }
}
