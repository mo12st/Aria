package com.aria.player

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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

@Composable
fun NowPlaying(s: Settings, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val song = Player.current
    var pos by remember { mutableLongStateOf(0L) }
    var drag by remember { mutableStateOf<Float?>(null) }
    var showPane by remember(s.showLyrics) { mutableStateOf(s.showLyrics) }
    var reload by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf("") } // "", search, paste, sleep

    val view = LocalView.current
    DisposableEffect(s.keepScreenOn) {
        view.keepScreenOn = s.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(song?.id) { while (true) { pos = Player.position(); delay(150) } }

    val lyricsState by produceState(false to (null as Lyrics?), song?.id, reload, s.lyricsAuto, s.lyricsFolder) {
        value = false to null
        val r = song?.let { withContext(Dispatchers.IO) { LyricsRepo.load(ctx, it, s.lyricsFolder, s.lyricsAuto) } }
        value = true to r
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && song != null) scope.launch(Dispatchers.IO) {
            try {
                val t = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                if (t != null && LrcParser.parse(t, "import") != null) { LyricsRepo.save(ctx, song, t); reload++ }
            } catch (_: Exception) {}
        }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.background)))) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(32.dp)) }
                Spacer(Modifier.weight(1f))
                Text(tr("Now playing", "قيد التشغيل"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, null) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(tr("Search lyrics online", "ابحث عن الكلمات")) }, { menu = false; dialog = "search" }, leadingIcon = { Icon(Icons.Rounded.Search, null) })
                        DropdownMenuItem({ Text(tr("Import lyrics file", "استيراد ملف كلمات")) }, { menu = false; importLauncher.launch(arrayOf("*/*")) }, leadingIcon = { Icon(Icons.Rounded.FileOpen, null) })
                        DropdownMenuItem({ Text(tr("Paste lyrics", "لصق الكلمات")) }, { menu = false; dialog = "paste" }, leadingIcon = { Icon(Icons.Rounded.ContentPaste, null) })
                        DropdownMenuItem({ Text(tr("Remove saved lyrics", "حذف الكلمات المحفوظة")) }, {
                            menu = false; song?.let { LyricsRepo.clear(ctx, it); reload++ }
                        }, leadingIcon = { Icon(Icons.Rounded.Delete, null) })
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (showPane) {
                    LyricsPane(
                        s, lyricsState.first, lyricsState.second, pos,
                        onSeek = { Player.seekTo(it) },
                        onSearch = { dialog = "search" },
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                        onPaste = { dialog = "paste" },
                    )
                } else {
                    Artwork(song, Modifier.fillMaxWidth().aspectRatio(1f), 800, s.roundArt)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(song?.title ?: "", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song?.artist ?: "", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val dur = Player.durationMs.coerceAtLeast(1L)
            Slider(
                value = (drag ?: pos.toFloat()).coerceIn(0f, dur.toFloat()),
                onValueChange = { drag = it },
                onValueChangeFinished = { drag?.let { Player.seekTo(it.toLong()) }; drag = null },
                valueRange = 0f..dur.toFloat(),
            )
            Row(Modifier.fillMaxWidth()) {
                Text(fmt((drag ?: pos.toFloat()).toLong()), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.weight(1f))
                Text(fmt(Player.durationMs), style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton({ Player.toggleShuffle() }) {
                    Icon(Icons.Rounded.Shuffle, null, tint = if (Player.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton({ Player.previous() }, Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipPrevious, null, Modifier.size(36.dp)) }
                FilledIconButton({ Player.toggle() }, Modifier.size(72.dp)) {
                    Icon(if (Player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, Modifier.size(40.dp))
                }
                IconButton({ Player.next() }, Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipNext, null, Modifier.size(36.dp)) }
                IconButton({ Player.cycleRepeat() }) {
                    Icon(
                        if (Player.repeat == M3Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, null,
                        tint = if (Player.repeat != M3Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconButton({ showPane = !showPane }) {
                    Icon(Icons.Rounded.Lyrics, null, tint = if (showPane) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton({ dialog = "sleep" }) {
                    Icon(Icons.Rounded.Bedtime, null, tint = if (Player.sleepEndsAt > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton({
                    try {
                        ctx.startActivity(Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, ctx.packageName)
                            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                        })
                    } catch (_: Exception) {
                        Toast.makeText(ctx, tr0(ctx, "No system equalizer found", "لا يوجد معادل صوت في النظام"), Toast.LENGTH_SHORT).show()
                    }
                }) { Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }

    when (dialog) {
        "search" -> if (song != null) LyricsSearchDialog(song, onDismiss = { dialog = "" }) { raw ->
            LyricsRepo.save(ctx, song, raw); reload++; dialog = ""
        }
        "paste" -> PasteDialog(onDismiss = { dialog = "" }) { raw ->
            if (song != null && LrcParser.parse(raw, "paste") != null) { LyricsRepo.save(ctx, song, raw); reload++ }
            dialog = ""
        }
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
    s: Settings, done: Boolean, lyrics: Lyrics?, pos: Long,
    onSeek: (Long) -> Unit, onSearch: () -> Unit, onImport: () -> Unit, onPaste: () -> Unit,
) {
    if (!done) { CircularProgressIndicator(); return }
    if (lyrics == null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Lyrics, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Text(tr("No lyrics found for this song", "لم يتم العثور على كلمات لهذه الأغنية"), textAlign = TextAlign.Center)
            Button(onSearch) { Text(tr("Search online", "بحث على الإنترنت")) }
            FilledTonalButton(onImport) { Text(tr("Import .lrc / .txt", "استيراد ملف")) }
            TextButton(onPaste) { Text(tr("Paste lyrics", "لصق الكلمات")) }
        }
        return
    }
    val state = rememberLazyListState()
    val active = if (lyrics.synced && s.lyricsSync) {
        var lo = 0; var hi = lyrics.lines.lastIndex; var ans = -1
        while (lo <= hi) { val mid = (lo + hi) / 2; if (lyrics.lines[mid].timeMs <= pos) { ans = mid; lo = mid + 1 } else hi = mid - 1 }
        ans
    } else -1
    LaunchedEffect(active) {
        if (active >= 0) state.animateScrollToItem(active, -(state.layoutInfo.viewportSize.height / 3))
    }
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        itemsIndexed(lyrics.lines) { i, line ->
            val isActive = i == active
            val color by animateColorAsState(
                if (active < 0 || isActive) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.40f),
                label = "lc"
            )
            Text(
                line.text.ifBlank { "♪" },
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = lyrics.synced && line.timeMs >= 0) { onSeek(line.timeMs) }
                    .padding(vertical = 7.dp, horizontal = 4.dp),
                color = if (isActive) MaterialTheme.colorScheme.primary else color,
                fontSize = (if (isActive) s.lyricsSize + 4 else s.lyricsSize).sp,
                lineHeight = ((if (isActive) s.lyricsSize + 4 else s.lyricsSize) * 1.35f).sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
        item {
            Text(tr("Lyrics: ${lyrics.source}", "الكلمات: ${lyrics.source}", "الكلمات: ${lyrics.source}"), Modifier.padding(top = 24.dp),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
