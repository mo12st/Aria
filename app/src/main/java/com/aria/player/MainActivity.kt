package com.aria.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val loaded by Prefs.settings.collectAsState(initial = null)
            val s = loaded
            LaunchedEffect(Unit) { Prefs.migrateV2(); AppIcons.ensureRingDefault(this@MainActivity) }
            if (s != null) {
                LaunchedEffect(s.language) {
                    val cur = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                    if (cur != s.language) AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(s.language))
                }
                AriaTheme(s) {
                    Surface(Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) { Root(s) }
                }
            }
        }
    }
}

private fun audioPerm() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
fun Root(s: Settings) {
    val ctx = LocalContext.current
    var perm by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, audioPerm()) == PackageManager.PERMISSION_GRANTED) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        perm = ContextCompat.checkSelfPermission(ctx, audioPerm()) == PackageManager.PERMISSION_GRANTED
    }
    LaunchedEffect(Unit) {
        if (!perm) {
            val list = if (Build.VERSION.SDK_INT >= 33) arrayOf(audioPerm(), Manifest.permission.POST_NOTIFICATIONS) else arrayOf(audioPerm())
            launcher.launch(list)
        }
        Player.connect()
    }
    // Keep the ambient-mode service in sync with the setting.
    LaunchedEffect(s.ambientOn, s.adaptiveOn) { Ambient.adaptive = s.adaptiveOn; if (s.ambientOn && Ambient.hasPermission(ctx)) Ambient.start(ctx) else if (!s.ambientOn) Ambient.stop(ctx) }
    LaunchedEffect(perm, s.minLenSec, s.excluded, s.showHidden) { if (perm) { Library.refresh(s.minLenSec, s.excluded, s.showHidden); if (!(ctx as? android.app.Activity)?.intent?.getBooleanExtra("aria_demo", false).let { it == true }) Player.restoreQueue() } }

    val act = ctx as? android.app.Activity
    val ex = act?.intent
    val debuggable = (ctx.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    val demo = debuggable && ex?.getBooleanExtra("aria_demo", false) == true
    var tab by remember { mutableIntStateOf(if (demo) (ex?.getIntExtra("aria_tab", 0) ?: 0) else 0) }
    var detail by remember { mutableStateOf<Shelf?>(null) }
    var showNow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { Plugins.reload(ctx) }
    if (demo) LaunchedEffect(Unit) { ex?.getStringExtra("aria_plugins")?.let { Plugins.reload(ctx); Prefs.setPluginsOn(it) } }
    if (demo) LaunchedEffect(perm) {
        if (!perm) return@LaunchedEffect
        val files = java.io.File("/sdcard/Music").listFiles()?.map { it.absolutePath }?.toTypedArray() ?: emptyArray()
        if (files.isNotEmpty()) {
            android.media.MediaScannerConnection.scanFile(ctx, files, null, null)
            kotlinx.coroutines.delay(4000)
            Library.refresh(0)
        }
    }
    if (demo) LaunchedEffect(Library.loaded, Library.songs.size) {
        if (!Library.loaded || Library.songs.isEmpty()) return@LaunchedEffect
        Prefs.setTheme(ex?.getIntExtra("aria_theme", 2) ?: 2)
        Prefs.setLook(ex?.getStringExtra("aria_look") ?: "streamline")
        Prefs.setLanguage(ex?.getStringExtra("aria_lang") ?: "en")
        if (ex?.getBooleanExtra("aria_eq", false) == true) { Prefs.setEqOn(true); Prefs.setEqPreset(-1); Prefs.setBass(400); Prefs.setNormalize(true) }
        if (ex?.getBooleanExtra("aria_ambient", false) == true) { Prefs.setAmbientOn(true); Prefs.setAdaptiveOn(true) }
        if (ex?.getBooleanExtra("aria_spatial", false) == true) Prefs.setSpatialOn(true)
        Prefs.setNpStyle(ex?.getIntExtra("aria_npstyle", 0) ?: 0)
        if (ex?.getBooleanExtra("aria_themeplugin", false) == true) { Plugins.importText(ctx, """{"type":"theme","id":"sunset-demo","name":"Sunset","accent":"#FF8A5B","background":"#120B10","surface":"#1E1319","surfaceVariant":"#2B1B24"}"""); Prefs.setPluginsOn("sunset-demo") }
        ex?.getIntExtra("aria_preset", 0)?.takeIf { it > 0 }?.let { Prefs.setFxPreset(it) }
        Demo.lyrics = ex?.getBooleanExtra("aria_lyrics", true)
        Demo.menu = ex?.getBooleanExtra("aria_menu", false) == true
        if (ex?.getBooleanExtra("aria_diag", false) == true) Diag.run(ctx)
        val songs = Library.songs
        History.seedDemo(songs)
        if (Playlists.liked.isEmpty()) songs.take(3).forEach { Playlists.toggleLike(it.id) }
        if (Playlists.lists.isEmpty()) Playlists.create("Road trip", songs.first().id).also { p -> songs.drop(1).take(3).forEach { Playlists.add(p.id, it.id) } }
        songs.take(3).forEachIndexed { i, sg ->
            LyricsRepo.save(ctx, sg, (0 until 24).joinToString("\n") { n -> "[%02d:%02d.00]%s".format(n * 5 / 60, n * 5 % 60, listOf("Walking through the quiet night", "Every light is calling me", "Hold the moment, let it stay", "Sing it like it's yours to keep")[(n + i) % 4]) })
        }
        if (ex?.getBooleanExtra("aria_play", false) == true) {
            Player.play(songs, 0)
            kotlinx.coroutines.delay(1500)
            Player.seekTo(12_000)
        }
        val pl = ex?.getStringExtra("aria_open")
        if (pl == "liked") detail = Shelf("", "", emptyList(), Color.Transparent, Color.Transparent, Playlists.LIKED)
        if (pl == "playlist") Playlists.lists.firstOrNull()?.let { detail = Shelf("", "", emptyList(), Color.Transparent, Color.Transparent, it.id) }
        if (ex?.getBooleanExtra("aria_now", false) == true) showNow = true
    }
    BackHandler(showNow || detail != null || tab != 0) { if (showNow) showNow = false else if (detail != null) detail = null else tab = 0 }

    val look = LocalLook.current
    Column(Modifier.fillMaxSize().then(if (look?.bg != null) Modifier.background(look.bg) else Modifier)) {
    if (look != null && look.retro != 0) RetroTitleBar(look)
    Box(Modifier.weight(1f).fillMaxWidth().then(if (look != null && look.retro != 0) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)) {
        Scaffold(
            containerColor = if (look?.bg != null) Color.Transparent else MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Column(Modifier.background(look?.bar?.takeIf { it != Color.Transparent } ?: MaterialTheme.colorScheme.background).retroDecor(if (look?.retro == 2) look else null)) {
                    MiniPlayer(s) { showNow = true }
                    FloatingNav(tab) { tab = it; detail = null }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                val d = detail
                if (!perm) {
                    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("Bocchi needs access to your music files.", "يحتاج بوتشي إلى الوصول لملفات الموسيقى.", "بوتشي محتاج يوصل لملفات الأغاني بتاعتك."), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(16.dp))
                        Button({ launcher.launch(arrayOf(audioPerm())) }) { Text(tr("Allow access", "السماح بالوصول", "اسمح بالوصول")) }
                    }
                } else if (d != null) {
                    if (d.playlistId != null) PlaylistScreen(s, d.playlistId) { detail = null } else DetailScreen(s, d) { detail = null }
                } else androidx.compose.animation.Crossfade(tab, animationSpec = androidx.compose.animation.core.tween(220), label = "tabs") { tb ->
                    when (tb) {
                        0 -> HomeTab(s, { tab = 3 }) { detail = it }
                        1 -> SearchTab(s)
                        2 -> LibraryTab(s) { detail = it }
                        4 -> SettingsScreen(s, lab = true) { tab = 0 }
                        else -> SettingsScreen(s) { tab = 0 }
                    }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(showNow, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            NowPlaying(s) { showNow = false }
        }
    }
    }
}
