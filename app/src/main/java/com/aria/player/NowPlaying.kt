package com.aria.player

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalView
import androidx.media3.common.Player as M3Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Demo { var lyrics: Boolean? = null; var menu: Boolean = false }

@Composable
fun NowPlaying(s: Settings, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val song = Player.current
    val posState = remember { mutableLongStateOf(0L) }
    var pos by posState
    var drag by remember { mutableStateOf<Float?>(null) }
    var showPane by remember { mutableStateOf(Demo.lyrics ?: s.showLyrics) }
    var reload by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(Demo.menu) }
    val noSpotifyMsg = tr("Spotify is not installed", "سبوتيفاي مش متسطب", "سبوتيفاي مش متسطب")
    val shareTitle = tr("Share track", "شارك الأغنية", "شير الأغنية")
    var dialog by remember { mutableStateOf("") } // "", search, paste, sleep, playlist

    val tintTarget by rememberArtColor(song, MaterialTheme.colorScheme.surfaceVariant)
    val tint by animateColorAsState(tintTarget, tween(700), label = "tint")
    val white = Color.White
    fun chipBg(on: Boolean) = if (on) tint.copy(alpha = 0.55f) else Color.Transparent
    val dim = Color.White.copy(alpha = 0.65f)

    val view = LocalView.current
    DisposableEffect(s.keepScreenOn) {
        view.keepScreenOn = s.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(song?.id) { while (true) { pos = Player.position(); delay(60) } }

    val lyricsState by produceState(false to (null as Lyrics?), song?.id, reload, s.lyricsAuto, s.lyricsFolder) {
        value = false to null
        val r = song?.let { withContext(Dispatchers.IO) { LyricsRepo.load(ctx, it, s.lyricsFolder, s.lyricsAuto) } }
        value = true to r
    }

    var transRetry by remember { mutableIntStateOf(0) }
    val transState by produceState<TransState>(TransState.Off, lyricsState, s.translateOn, s.translateLang, s.translateProvider, transRetry) {
        val l = lyricsState.second
        if (!s.translateOn || l == null || song == null) { value = TransState.Off; return@produceState }
        value = TransState.Working(0, 0, 0)
        value = withContext(Dispatchers.IO) { Translator.get(ctx, song, l, s.translateLang, s.translateProvider) { st -> value = st } }
    }
    var askTranslate by remember { mutableStateOf(false) }
    val onSet = remember(s.pluginsOn) { s.pluginsOn.split(',').filter { it.isNotBlank() }.toSet() }
    val spriteSpec = remember(onSet, Plugins.installed) { Plugins.sprite(onSet) }
    val trailSpec = remember(onSet, Plugins.installed) { Plugins.trail(onSet) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && song != null) scope.launch(Dispatchers.IO) {
            try {
                val t = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                if (t != null && LrcParser.parse(t, "import") != null) { LyricsRepo.save(ctx, song, t); reload++ }
            } catch (_: Exception) {}
        }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(if (s.npStyle == 3) listOf(androidx.compose.ui.graphics.lerp(tint, Color(0xFF0A0C12), 0.1f), androidx.compose.ui.graphics.lerp(tint, Color(0xFF0A0C12), 0.75f), Color(0xFF0A0C12)) else listOf(androidx.compose.ui.graphics.lerp(tint, Color(0xFF0A0C12), 0.35f), Color(0xFF0A0C12))))) {
        if (showPane) LivingBackground(song, Modifier.fillMaxSize())
        if (!showPane && s.npStyle == 1) Box(Modifier.fillMaxWidth().aspectRatio(0.86f)) {
            Crossfade(song?.id, animationSpec = tween(500), label = "posterFade") { Artwork(song, Modifier.fillMaxSize(), 900, false) }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x80000000), 0.28f to Color.Transparent, 0.5f to Color.Transparent, 1f to Color(0xFF0A0C12))))
        }
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(28.dp), tint = white) }
                if (showPane) {
                    Artwork(song, Modifier.size(44.dp), 128, s.roundArt)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(song?.title ?: "", color = white, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song?.artist ?: "", color = dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (song != null) LikeButton(song.id, white)
                } else {
                    Spacer(Modifier.weight(1f))
                    Text(tr("Playing from your library", "قيد التشغيل من مكتبتك", "شغّال من مكتبتك"), color = dim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    if (song != null) Box(Modifier.padding(end = 8.dp).size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) { LikeButton(song.id, white) }
                }
                Box {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable { menu = true }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MoreVert, null, tint = white) }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                // Ambient artwork glow behind both the artwork and the lyrics pane (dimmer under lyrics).
                if (showPane) Artwork(song, Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { alpha = 0.2f; scaleX = 1.08f; scaleY = 1.08f }.blur(64.dp), 256, s.roundArt)
                if (showPane) {
                    LyricsPane(
                        s, lyricsState.first, lyricsState.second, posState, transState, { transRetry++ },
                        onSeek = { Player.seekTo(it) },
                        onSearch = { dialog = "search" },
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                        onPaste = { dialog = "paste" },
                    )
                } else {
                    if (s.npStyle == 1) Spacer(Modifier.fillMaxSize()) else if (s.npStyle == 2) {
                        var angle by remember { mutableFloatStateOf(0f) }
                        LaunchedEffect(Player.isPlaying) { while (Player.isPlaying) { angle = (angle + 0.6f) % 360f; delay(16) } }
                        Box(Modifier.fillMaxWidth(0.78f).aspectRatio(1f).shadow(28.dp, CircleShape, ambientColor = tint, spotColor = tint).clip(CircleShape).background(Color(0xFF05060A)), contentAlignment = Alignment.Center) {
                            Artwork(song, Modifier.fillMaxSize(0.94f).clip(CircleShape).graphicsLayer { rotationZ = angle }, 900, false)
                            Box(Modifier.fillMaxSize(0.94f).clip(CircleShape).border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape))
                            Box(Modifier.fillMaxSize(0.30f).clip(CircleShape).background(Color(0xFF05060A)), contentAlignment = Alignment.Center) { Box(Modifier.fillMaxSize(0.28f).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) }
                        }
                    } else Crossfade(song?.id, animationSpec = tween(500), label = "artFade") {
                        Artwork(song, Modifier.fillMaxWidth(if (s.npStyle == 3) 1f else 0.8f).aspectRatio(1f).shadow(if (s.npStyle == 3) 32.dp else 24.dp, RoundedCornerShape(if (s.npStyle == 3) 10.dp else 20.dp), ambientColor = Color.Black, spotColor = Color.Black), 900, s.roundArt || s.npStyle == 3)
                    }
                }
            }
            if (!showPane) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = if (s.npStyle == 2) Alignment.CenterHorizontally else Alignment.Start) {
                        Text(song?.title ?: "", color = white, fontSize = if (s.npStyle == 1) 32.sp else if (s.npStyle == 3) 26.sp else 22.sp, fontWeight = if (s.npStyle == 1 || s.npStyle == 3) FontWeight.ExtraBold else FontWeight.Bold, textAlign = if (s.npStyle == 2) TextAlign.Center else TextAlign.Start, letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song?.artist ?: "", color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (song != null) LikeButton(song.id, white, 24)
                }
            }
            Spacer(Modifier.height(10.dp))
            run {
                val modes = listOf(tr("Outside your head", "خارج رأسك", "بره دماغك"), tr("All around", "حولك", "حواليك"), tr("Behind you", "خلفك", "ورا ضهرك"), tr("Ear to ear", "من أذن لأذن", "من ودن لودن"), tr("Full surround", "محيطي كامل", "سراوند كامل"))
                val on = s.fxPreset == Presets.EIGHT_D
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.10f))
                        .clickable { scope.launch {
                            val m = s.eightDMode.coerceIn(0, 4)
                            if (!on) Prefs.setFxPreset(Presets.EIGHT_D) else if (m < 4) Prefs.setEightDMode(m + 1) else { Prefs.setFxPreset(Presets.OFF); Prefs.setEightDMode(0) }
                        } }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AIcon(AI.Eq, tint = if (on) MaterialTheme.colorScheme.onPrimary else white, size = 22.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("8D", color = if (on) MaterialTheme.colorScheme.onPrimary else white, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(if (on) modes[s.eightDMode.coerceIn(0, 4)] else tr("Off, tap to turn on", "متوقف، اضغط للتشغيل", "مقفول، دوس للتشغيل"), color = if (on) MaterialTheme.colorScheme.onPrimary else dim, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (on) "${s.eightDMode.coerceIn(0, 4) + 1}/5" else "", color = if (on) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else dim, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)) {
            val dur = Player.durationMs.coerceAtLeast(1L)
            SeekBar(
                value = (drag ?: pos.toFloat()).coerceIn(0f, dur.toFloat()), max = dur.toFloat(), color = white,
                onDrag = { drag = it }, onDone = { drag?.let { Player.seekTo(it.toLong()) }; drag = null },
                sprite = spriteSpec, trail = trailSpec, playing = Player.isPlaying,
            )
            Row(Modifier.fillMaxWidth()) {
                Text(fmt((drag ?: pos.toFloat()).toLong()), color = dim, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(fmt(Player.durationMs), color = dim, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).then(if (s.npStyle == 2) Modifier.clip(RoundedCornerShape(40.dp)).background(Color.White.copy(alpha = 0.08f)).padding(vertical = 6.dp) else Modifier), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconPill(AI.Shuffle, { Player.toggleShuffle() }, tint = if (Player.shuffle) MaterialTheme.colorScheme.primary else dim)
                IconPill(AI.Prev, { Player.previous() }, tint = white, box = 64.dp, size = 38.dp)
                Box(
                    Modifier.size(if (s.npStyle == 1) 84.dp else if (s.npStyle == 3) 80.dp else 76.dp).clip(if (s.npStyle == 1) RoundedCornerShape(24.dp) else CircleShape).background(if (s.npStyle == 0 || s.npStyle == 3) white else MaterialTheme.colorScheme.primary).pressable { Player.toggle() },
                    contentAlignment = Alignment.Center,
                ) { AIcon(if (Player.isPlaying) AI.Pause else AI.Play, tint = if (s.npStyle == 0 || s.npStyle == 3) Color.Black else MaterialTheme.colorScheme.onPrimary, size = 36.dp) }
                IconPill(AI.Next, { Player.next() }, tint = white, box = 64.dp, size = 38.dp)
                IconPill(if (Player.repeat == M3Player.REPEAT_MODE_ONE) AI.RepeatOne else AI.Repeat, { Player.cycleRepeat() }, tint = if (Player.repeat != M3Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else dim)
            }
            }
            run {
                val am = remember { ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
                val mx = remember { am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() }
                var vol by remember { mutableFloatStateOf(am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat()) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeDown, null, Modifier.size(20.dp), tint = dim)
                    Slider(vol, { vol = it; am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, it.toInt(), 0) }, Modifier.weight(1f), valueRange = 0f..mx,
                        colors = SliderDefaults.colors(thumbColor = white, activeTrackColor = white, inactiveTrackColor = Color.White.copy(alpha = 0.2f)))
                    Icon(Icons.Rounded.VolumeUp, null, Modifier.size(20.dp), tint = dim)
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp, top = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(if (showPane) Color.White else Color.White.copy(alpha = 0.12f)).clickable { showPane = !showPane }.padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AIcon(AI.Lyrics, tint = if (showPane) Color.Black else white, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Lyrics", "الكلمات", "الكلمات"), color = if (showPane) Color.Black else white, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(12.dp))
                Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)).clickable { dialog = "queue" }.padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.QueueMusic, null, Modifier.size(18.dp), tint = white)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Queue", "قائمة التشغيل", "القايمة"), color = white, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

    if (menu) {
        data class MI(val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: String, val danger: Boolean = false, val act: () -> Unit)
        val groups = listOf(
            listOf(
                MI(Icons.Rounded.PlaylistAdd, tr("Add to playlist", "إضافة إلى قائمة", "ضيف لقائمة")) { dialog = "playlist" },
                MI(Icons.Rounded.Bedtime, if (Player.sleepEndsAt > 0) tr("Sleep timer (on)", "مؤقت النوم (مفعّل)", "مؤقت النوم (شغّال)") else tr("Sleep timer", "مؤقت النوم", "مؤقت النوم")) { dialog = "sleep" },
                MI(Icons.Rounded.GraphicEq, if (s.eqOn) tr("Equalizer: on", "المعادل: مفعّل", "الإيكولايزر: شغّال") else tr("Equalizer: off", "المعادل: متوقف", "الإيكولايزر: مقفول")) { scope.launch { Prefs.setEqOn(!s.eqOn) } },
            ),
            listOf(
                MI(Icons.Rounded.OpenInNew, tr("Open in Spotify", "افتح في سبوتيفاي", "افتح في سبوتيفاي")) { song?.let { SpotifyBridge.openSong(ctx, it, noSpotifyMsg) } },
                MI(Icons.Rounded.Share, tr("Share track", "شارك الأغنية", "شير الأغنية")) { song?.let { SpotifyBridge.shareSong(ctx, it, shareTitle) } },
            ),
            listOf(
                MI(Icons.Rounded.Translate, if (s.translateOn) tr("Translation: on", "الترجمة: مفعّلة", "الترجمة: شغّالة") else tr("Translate lyrics", "ترجمة الكلمات", "ترجم الكلمات")) {
                    if (s.translateOn) scope.launch { Prefs.setTranslateOn(false) }
                    else if (s.translateAck) scope.launch { Prefs.setTranslateOn(true) } else askTranslate = true
                },
                MI(Icons.Rounded.Search, tr("Search lyrics online", "ابحث عن الكلمات", "دوّر على الكلمات")) { dialog = "search" },
                MI(Icons.Rounded.FileOpen, tr("Import lyrics file", "استيراد ملف كلمات", "استورد ملف كلمات")) { importLauncher.launch(arrayOf("*/*")) },
                MI(Icons.Rounded.ContentPaste, tr("Paste lyrics", "لصق الكلمات", "الصق الكلمات")) { dialog = "paste" },
                MI(Icons.Rounded.Delete, tr("Remove saved lyrics", "حذف الكلمات المحفوظة", "امسح الكلمات المحفوظة"), true) { song?.let { LyricsRepo.clear(ctx, it); reload++ } },
            ),
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { menu = false }) {
            Column(
                Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(top = 56.dp, end = 16.dp, start = 56.dp)
                    .shadow(24.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(tint, Color(0xFF12141C), 0.7f).copy(alpha = 0.97f), Color(0xFF12141C).copy(alpha = 0.97f))))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                    .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {}
                    .padding(vertical = 8.dp),
            ) {
                groups.forEachIndexed { gi, g ->
                    if (gi > 0) Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)))
                    g.forEach { m ->
                        Row(Modifier.fillMaxWidth().clickable { menu = false; m.act() }.padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(if (m.danger) Color(0x33FF6B6B) else Color.White.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                                Icon(m.icon, null, Modifier.size(20.dp), tint = if (m.danger) Color(0xFFFF8A8A) else white)
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(m.label, color = if (m.danger) Color(0xFFFF8A8A) else white, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
    }

    if (dialog == "queue") {
        val qs = remember(Player.current, Player.queueSize) { Player.queueSongs() }
        val qi = Player.queueIndex()
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { dialog = "" }) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.82f).clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(tint, Color(0xFF0E0F12), 0.6f), Color(0xFF0E0F12))))
                .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {}.systemBarsPadding().padding(16.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.3f)))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Queue", "قائمة التشغيل", "القايمة"), color = white, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)), verticalAlignment = Alignment.CenterVertically) {
                        IconPill(AI.Shuffle, { Player.toggleShuffle() }, tint = if (Player.shuffle) MaterialTheme.colorScheme.primary else dim)
                        IconPill(if (Player.repeat == M3Player.REPEAT_MODE_ONE) AI.RepeatOne else AI.Repeat, { Player.cycleRepeat() }, tint = if (Player.repeat != M3Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else dim)
                    }
                }
                Text(tr("${qs.size} songs", "${qs.size} أغنية", "${qs.size} أغنية"), color = dim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                val ls = androidx.compose.foundation.lazy.rememberLazyListState(maxOf(qi - 1, 0))
                androidx.compose.foundation.lazy.LazyColumn(state = ls, modifier = Modifier.weight(1f)) {
                    androidx.compose.foundation.lazy.itemsIndexed(qs) { i, sg ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (i == qi) Color.White.copy(alpha = 0.10f) else Color.Transparent).clickable { Player.skipTo(i) }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Artwork(sg, Modifier.size(48.dp), 128, true)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(sg.title, color = if (i == qi) MaterialTheme.colorScheme.primary else white, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(sg.artist, color = dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (i == qi) AIcon(AI.Play, tint = MaterialTheme.colorScheme.primary, size = 18.dp)
                        }
                    }
                }
            }
        }
    }

    if (askTranslate) AlertDialog(
        onDismissRequest = { askTranslate = false },
        title = { Text(tr("Translate lyrics?", "ترجمة الكلمات؟", "عايز تترجم الكلمات؟")) },
        text = { Text(tr(
            "Machine translation runs on your device with Google ML Kit. The first time, it downloads a language model (about 30 MB per language). Translations can be inaccurate, especially for slang and poetry. Change the target language in Settings.",
            "تعمل الترجمة الآلية على جهازك بواسطة Google ML Kit. في أول مرة سيتم تنزيل نموذج اللغة (حوالي 30 ميغابايت لكل لغة). قد تكون الترجمة غير دقيقة، خاصة مع العامية والشعر. يمكنك تغيير لغة الترجمة من الإعدادات.",
            "الترجمة آلية وبتشتغل على موبايلك بـ Google ML Kit. أول مرة هتنزّل نموذج اللغة (حوالي 30 ميجا لكل لغة). ممكن تبقى مش دقيقة، خصوصا مع العامية والشعر. تقدر تغيّر لغة الترجمة من الإعدادات.")) },
        confirmButton = { TextButton({ askTranslate = false; scope.launch { Prefs.setTranslateAck(true); Prefs.setTranslateOn(true) } }) { Text(tr("Turn on", "تشغيل", "شغّل")) } },
        dismissButton = { TextButton({ askTranslate = false }) { Text(tr("Cancel", "إلغاء", "إلغاء")) } },
    )

    when (dialog) {
        "search" -> if (song != null) LyricsSearchDialog(song, onDismiss = { dialog = "" }) { raw ->
            LyricsRepo.save(ctx, song, raw); reload++; dialog = ""
        }
        "paste" -> PasteDialog(onDismiss = { dialog = "" }) { raw ->
            if (song != null && LrcParser.parse(raw, "paste") != null) { LyricsRepo.save(ctx, song, raw); reload++ }
            dialog = ""
        }
        "playlist" -> if (song != null) AddToPlaylistDialog(song.id) { dialog = "" }
        "sleep" -> AlertDialog(
            onDismissRequest = { dialog = "" }, confirmButton = {},
            title = { Text(tr("Sleep timer", "مؤقت النوم")) },
            text = {
                Column {
                    listOf(0, 10, 15, 30, 45, 60, 90).forEach { m ->
                        Text(
                            if (m == 0) tr("Off", "إيقاف") else tr("$m minutes", "$m دقيقة", "$m دقيقة"),
                            Modifier.fillMaxWidth().clickable { Player.setSleep(m); dialog = "" }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
        )
    }
}

fun tr0(ctx: android.content.Context, en: String, ar: String) =
    ctx.resources.configuration.locales[0].let {
        if (it.language == "ar") (if (it.country == "EG") (Egyptian.map[en] ?: ar) else ar) else en
    }

@Composable
fun LyricsPane(
    s: Settings, done: Boolean, lyrics: Lyrics?, posState: MutableLongState, trans: TransState, onRetry: () -> Unit,
    onSeek: (Long) -> Unit, onSearch: () -> Unit, onImport: () -> Unit, onPaste: () -> Unit,
) {
    if (!done) { CircularProgressIndicator(color = Color.White); return }
    if (lyrics == null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Lyrics, null, Modifier.size(48.dp), tint = Color.White)
            Text(tr("No lyrics found for this song", "لم يتم العثور على كلمات لهذه الأغنية", "مفيش كلمات للأغنية دي"), textAlign = TextAlign.Center, color = Color.White)
            Button(onSearch) { Text(tr("Search online", "بحث على الإنترنت", "دوّر أونلاين")) }
            FilledTonalButton(onImport) { Text(tr("Import .lrc / .txt", "استيراد ملف", "استورد ملف")) }
            TextButton(onPaste) { Text(tr("Paste lyrics", "لصق الكلمات", "الصق الكلمات"), color = Color.White) }
        }
        return
    }
    val state = rememberLazyListState()
    val synced = lyrics.synced && s.lyricsSync
    val active by remember(lyrics, synced) {
        derivedStateOf {
            if (!synced) -1 else {
                val pos = posState.longValue
                var lo = 0; var hi = lyrics.lines.lastIndex; var ans = -1
                while (lo <= hi) { val mid = (lo + hi) / 2; if (lyrics.lines[mid].timeMs <= pos) { ans = mid; lo = mid + 1 } else hi = mid - 1 }
                ans
            }
        }
    }
    LaunchedEffect(active) {
        if (active >= 0) state.animateScrollToItem(active, -(state.layoutInfo.viewportSize.height / 4))
    }
    val size = s.lyricsSize + 10
    val ctxL = androidx.compose.ui.platform.LocalContext.current
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize()
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.12f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            }, contentPadding = PaddingValues(top = 56.dp, bottom = 240.dp)) {
            itemsIndexed(lyrics.lines) { i, line ->
                val dist = if (active < 0) 0 else Math.abs(i - active)
                LyricLineItem(
                    line, lyrics.lines.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 5000), dist, synced && active >= 0, size, posState,
                    (trans as? TransState.Ready)?.lines?.getOrNull(i)?.takeIf { it.isNotBlank() && it != line.text }, s.translateFirst,
                    onLong = {
                        val sub = (trans as? TransState.Ready)?.lines?.getOrNull(i)
                        val cm = ctxL.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("lyrics", if (sub.isNullOrBlank()) line.text else line.text + "\n" + sub))
                        Toast.makeText(ctxL, tr0(ctxL, "Copied", "تم النسخ"), Toast.LENGTH_SHORT).show()
                    },
                ) { if (lyrics.synced && line.timeMs >= 0) onSeek(line.timeMs) }
            }
            item {
                when (trans) {
                    is TransState.Ready -> Column(Modifier.padding(top = 16.dp)) {
                        Text(tr("Machine translation (${trans.engine}). May be inaccurate. Long-press a line to copy it.", "ترجمة آلية (${trans.engine}). قد تكون غير دقيقة. اضغط مطولا على سطر لنسخه.", "ترجمة آلية (${trans.engine}). ممكن تبقى مش دقيقة. اضغط مطولا على سطر لنسخه."), fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                        TextButton({ Translator.clearCache(ctxL); onRetry() }) { Text(tr("Clear cache and retranslate", "مسح الذاكرة وإعادة الترجمة", "امسح الكاش وترجم تاني"), color = Color.White) }
                    }
                    is TransState.Same -> Text(tr("The lyrics are already in the target language.", "الكلمات بنفس لغة الترجمة.", "الكلمات أصلا بنفس لغة الترجمة."), Modifier.padding(top = 16.dp), fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                    else -> {}
                }
                Text(tr("Lyrics: ${lyrics.source}", "الكلمات: ${lyrics.source}", "الكلمات: ${lyrics.source}"), Modifier.padding(top = 24.dp),
                    fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
            }
        }
        val lang = Translator.targets.firstOrNull { it.first == s.translateLang }?.second ?: s.translateLang
        val msg: String? = when (trans) {
            is TransState.Working -> when (trans.stage) {
                1 -> if (s.translateProvider >= 1) tr("Contacting the online translator…", "جارٍ الاتصال بخدمة الترجمة…", "بكلّم خدمة الترجمة…") else tr("Downloading the translation model ($lang, about 30 MB)…", "جارٍ تنزيل نموذج الترجمة ($lang، حوالي 30 ميغابايت)…", "بنزّل نموذج الترجمة ($lang، حوالي 30 ميجا)…")
                2 -> tr("Translating ${trans.done}/${trans.total}…", "جارٍ الترجمة ${trans.done}/${trans.total}…", "بترجم ${trans.done}/${trans.total}…")
                else -> tr("Detecting the language…", "جارٍ تحديد لغة الكلمات…", "بحدد لغة الكلمات…")
            }
            is TransState.Error -> when (trans.kind) {
                1 -> tr("Couldn't download the translation model. Check your internet connection and try again.", "تعذّر تنزيل نموذج الترجمة. تحقق من الإنترنت وحاول مرة أخرى.", "معرفتش أنزّل نموذج الترجمة. اتأكد من النت وجرّب تاني.")
                4 -> tr("The free online quota for today is used up (5000 characters per day). Switch to ML Kit (offline) in Settings or try tomorrow.", "انتهت الحصة المجانية للخدمة الإلكترونية اليوم (5000 حرف يوميا). بدّل إلى ML Kit (دون إنترنت) من الإعدادات أو جرّب غدا.", "الحصة المجانية خلصت النهارده (5000 حرف في اليوم). بدّل لـ ML Kit (أوفلاين) من الإعدادات أو جرّب بكره.")
                6 -> tr("The free Gemini quota is used up for now. Try again later or switch engine in Settings.", "انتهت حصة Gemini المجانية حاليا. حاول لاحقا أو بدّل المحرك من الإعدادات.", "حصة Gemini المجانية خلصت دلوقتي. جرّب بعدين أو غيّر المحرك من الإعدادات.")
                7 -> tr("Gemini rejected the API key. Check it in Settings > Lyrics.", "رفض Gemini مفتاح API. تحقق منه في الإعدادات > الكلمات.", "Gemini رفض مفتاح الـ API. اتأكد منه في الإعدادات > الكلمات.")
                5 -> tr("Couldn't reach the online translator. Check your internet connection.", "تعذّر الوصول لخدمة الترجمة. تحقق من الإنترنت.", "معرفتش أوصل لخدمة الترجمة. اتأكد من النت.")
                2 -> tr("This language isn't supported for translation (${trans.msg}).", "هذه اللغة غير مدعومة للترجمة (${trans.msg}).", "اللغة دي مش مدعومة للترجمة (${trans.msg}).")
                3 -> tr("Couldn't detect the language of these lyrics.", "تعذّر تحديد لغة هذه الكلمات.", "معرفتش أحدد لغة الكلمات دي.")
                else -> tr("Translation failed: ${trans.msg}", "فشلت الترجمة: ${trans.msg}", "الترجمة فشلت: ${trans.msg}")
            }
            is TransState.Same -> tr("These lyrics are already in $lang.", "الكلمات بنفس اللغة ($lang).", "الكلمات أصلا بـ $lang.")
            else -> null
        }
        if (msg != null) Row(
            Modifier.align(Alignment.TopCenter).padding(top = 6.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (trans is TransState.Working) { CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }
            Text(msg, Modifier.weight(1f, fill = false), color = Color.White, fontSize = 12.sp)
            if (trans is TransState.Error) TextButton(onRetry, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(tr("Retry", "إعادة", "جرّب تاني"), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp) }
        }
    }
}

private fun strongRtl(s: String): Boolean {
    for (c in s) {
        val d = Character.getDirectionality(c)
        if (d == Character.DIRECTIONALITY_LEFT_TO_RIGHT) return false
        if (d == Character.DIRECTIONALITY_RIGHT_TO_LEFT || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC) return true
    }
    return false
}

private fun karaoke(line: LyricLine, nextTime: Long, pos: Long): AnnotatedString {
    val end = nextTime.coerceIn(line.timeMs + 800, line.timeMs + 9000)
    val words: List<Triple<Long, Long, String>> = line.words?.let { ws ->
        ws.mapIndexed { k, w -> Triple(w.first, ws.getOrNull(k + 1)?.first ?: end, w.second) }
    } ?: run {
        val parts = line.text.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return AnnotatedString("\u266A")
        val total = parts.sumOf { it.length + 1 }.toFloat()
        var acc = 0f
        parts.map { w ->
            val st = line.timeMs + ((end - line.timeMs) * acc / total).toLong()
            acc += (w.length + 1)
            Triple(st, line.timeMs + ((end - line.timeMs) * acc / total).toLong(), w)
        }
    }
    return buildAnnotatedString {
        words.forEachIndexed { i, (st, en, w) ->
            val p = ((pos - st).toFloat() / (en - st).coerceAtLeast(1)).coerceIn(0f, 1f)
            withStyle(SpanStyle(color = Color.White.copy(alpha = 0.42f + 0.58f * p))) { append(w) }
            if (i < words.lastIndex) append(" ")
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LyricLineItem(
    line: LyricLine, nextTime: Long, dist: Int, synced: Boolean, size: Int, pos: MutableLongState, sub0: String?, swap: Boolean, onLong: () -> Unit, onClick: () -> Unit,
) {
    val sub = if (swap && sub0 != null) line.text else sub0
    val isActive = synced && dist == 0
    val ctxMotion = androidx.compose.ui.platform.LocalContext.current
    val alpha by animateFloatAsState(if (!synced) 0.92f else when (dist) { 0 -> 1f; 1 -> 0.5f; 2 -> 0.34f; else -> 0.22f }, tween(450), label = "a")
    val reduced = remember { android.provider.Settings.Global.getFloat(ctxMotion.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val scale by animateFloatAsState(if (!synced || isActive) 1f else 0.9f, if (reduced) snap() else spring(dampingRatio = 0.72f, stiffness = 120f), label = "s")
    val lift by animateFloatAsState(if (synced && isActive) -2f else 0f, if (reduced) snap() else tween(420), label = "lift")
    val blur by animateDpAsState(if (!synced || dist <= 1) 0.dp else (minOf(dist, 5) * 1.1f).dp, tween(450), label = "b")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val text = if (swap && sub0 != null) AnnotatedString(sub0) else if (isActive) karaoke(line, nextTime, pos.longValue) else AnnotatedString(line.text.ifBlank { "\u266A" })
    // Align each line to its own text direction, so English lines stay left-aligned in an Arabic UI.
    val lineRtl = remember(text.text) { strongRtl(text.text) }
    val subRtl = sub?.let { remember(it) { strongRtl(it) } } == true
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale; translationY = lift.dp.toPx(); transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f) }
            .then(if (blur > 0.dp) Modifier.blur(blur) else Modifier)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(vertical = 14.dp, horizontal = 6.dp),
    ) {
        Text(
            text, Modifier.fillMaxWidth(),
            color = Color.White.copy(alpha = alpha),
            fontSize = size.sp, lineHeight = (size * 1.3f).sp,
            fontWeight = if (isActive || !synced) FontWeight.ExtraBold else FontWeight.SemiBold, textAlign = if (lineRtl) TextAlign.Right else TextAlign.Left,
        )
        if (sub != null) Text(
            sub, Modifier.fillMaxWidth().padding(top = 3.dp),
            color = Color.White.copy(alpha = alpha * 0.75f),
            fontSize = (size * 0.62f).sp, lineHeight = (size * 0.8f).sp,
            fontWeight = FontWeight.Medium, textAlign = if (subRtl) TextAlign.Right else TextAlign.Left,
        )
    }
}

@Composable
fun LyricsSearchDialog(song: Song, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var q by remember { mutableStateOf("${song.artist} ${song.title}") }
    var results by remember { mutableStateOf<List<LrcResult>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun go() {
        busy = true
        scope.launch { results = withContext(Dispatchers.IO) { LrcLib.search(q) }; busy = false }
    }
    LaunchedEffect(Unit) { go() }
    AlertDialog(
        onDismissRequest = onDismiss, confirmButton = { TextButton(onDismiss) { Text(tr("Close", "إغلاق")) } },
        title = { Text(tr("Search lyrics (LRCLIB)", "بحث عن الكلمات (LRCLIB)")) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    trailingIcon = { IconButton({ go() }) { Icon(Icons.Rounded.Search, null) } })
                Spacer(Modifier.height(8.dp))
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                val r = results
                if (r != null && r.isEmpty() && !busy) Text(tr("Nothing found. Try a shorter search.", "لا توجد نتائج. جرّب بحثا أقصر."))
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    itemsIndexed(r ?: emptyList()) { _, it ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(it.synced ?: it.plain ?: "") }.padding(vertical = 8.dp)) {
                            Text(it.track, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${it.artist} · ${fmt(it.durationSec * 1000L)} · " + if (it.synced != null) tr("synced", "متزامنة") else tr("text only", "نص فقط"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
    )
}

@Composable
fun PasteDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var t by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton({ onSave(t) }) { Text(tr("Save", "حفظ")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Cancel", "إلغاء")) } },
        title = { Text(tr("Paste lyrics", "لصق الكلمات")) },
        text = {
            OutlinedTextField(t, { t = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 320.dp),
                placeholder = { Text(tr("Plain text or LRC with [mm:ss.xx] timestamps", "نص عادي أو LRC مع [mm:ss.xx]")) })
        },
    )
}
