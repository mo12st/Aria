package com.aria.player

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.core.net.toUri
import kotlinx.coroutines.launch

@Composable
private fun Section(title: String) {
    Text(title, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SwitchRow(title: String, sub: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = sub?.let { { Text(it) } },
        trailingContent = { Switch(checked, onChange) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
        modifier = Modifier.clickable { onChange(!checked) },
    )
}

@Composable
private fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, label: (Float) -> String, onDone: (Float) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row { Text(title, Modifier.weight(1f)); Text(label(v), color = MaterialTheme.colorScheme.primary) }
        Slider(v, { v = it }, valueRange = range, steps = steps, onValueChangeFinished = { onDone(v) })
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
        Text(title)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, n -> FilterChip(selected == i, { onSelect(i) }, label = { Text(n, maxLines = 1, softWrap = false) }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(s: Settings, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            scope.launch { Prefs.setLyricsFolder(uri.toString()) }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Text(tr("Settings", "الإعدادات", "الإعدادات"), Modifier.statusBarsPadding().padding(start = 20.dp, top = 20.dp, bottom = 8.dp), fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Section(tr("Appearance", "المظهر"))
                ChoiceRow(tr("Theme", "السمة"), listOf(tr("System", "النظام"), tr("Light", "فاتح"), tr("Dark", "داكن")), s.themeMode) { scope.launch { Prefs.setTheme(it) } }
                SwitchRow(tr("AMOLED black", "أسود AMOLED"), tr("Pure black background in dark theme", "خلفية سوداء تماما في السمة الداكنة"), s.amoled) { scope.launch { Prefs.setAmoled(it) } }
                SwitchRow(tr("Dynamic colors", "ألوان ديناميكية"), tr("Use wallpaper colors (Android 12+)", "ألوان الخلفية (أندرويد 12+)"), s.dynamic) { scope.launch { Prefs.setDynamic(it) } }
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(tr("Accent color", "لون التمييز"))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Accents.forEachIndexed { i, c ->
                            Box(
                                Modifier.size(38.dp).clip(CircleShape).background(c)
                                    .border(if (s.accent == i) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                    .clickable { scope.launch { Prefs.setAccent(i) } }
                            )
                        }
                    }
                    if (s.dynamic) Text(tr("Turn off dynamic colors to use the accent.", "أوقف الألوان الديناميكية لاستخدام لون التمييز."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                var icon by remember { mutableStateOf(AppIcons.current(ctx)) }
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(tr("App icon", "أيقونة التطبيق"))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppIcons.variants.forEach { v ->
                            val d = AppIcons.drawables.getValue(v)
                            Box(
                                Modifier.size(52.dp).clip(CircleShape)
                                    .border(if (icon == v) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    .clickable { AppIcons.set(ctx, v); icon = v }
                            ) {
                                Image(painterResource(d.first), null, Modifier.fillMaxSize())
                                Image(painterResource(d.second), null, Modifier.fillMaxSize())
                            }
                        }
                    }
                    Text(tr("The launcher may take a few seconds to refresh.", "قد يستغرق المشغل بضع ثوان ليحدّث الأيقونة."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ChoiceRow(tr("Language", "اللغة"), listOf(tr("System", "النظام"), "English", "العربية", "مصري"), listOf("", "en", "ar", "ar-EG").indexOf(s.language).coerceAtLeast(0)) {
                    scope.launch { Prefs.setLanguage(listOf("", "en", "ar", "ar-EG")[it]) }
                }
                SwitchRow(tr("Round artwork corners", "زوايا دائرية للأغلفة"), null, s.roundArt) { scope.launch { Prefs.setRoundArt(it) } }
                SwitchRow(tr("Artwork in lists", "الأغلفة في القوائم"), null, s.artInLists) { scope.launch { Prefs.setArtInLists(it) } }
                SliderRow(tr("Album grid columns", "أعمدة الألبومات"), s.gridColumns.toFloat(), 2f..4f, 1, { it.toInt().toString() }) { scope.launch { Prefs.setGrid(it.toInt()) } }
                SwitchRow(tr("Keep screen on in player", "إبقاء الشاشة مضاءة في المشغل"), null, s.keepScreenOn) { scope.launch { Prefs.setKeepScreenOn(it) } }

                Section(tr("Lyrics", "الكلمات"))
                SwitchRow(tr("Show lyrics in player", "عرض الكلمات في المشغل"), null, s.showLyrics) { scope.launch { Prefs.setShowLyrics(it) } }
                SwitchRow(tr("Highlight current line", "تمييز السطر الحالي"), tr("Follows the song when the lyrics have timestamps", "يتبع الأغنية عند وجود توقيت"), s.lyricsSync) { scope.launch { Prefs.setLyricsSync(it) } }
                SwitchRow(tr("Find lyrics online automatically", "البحث عن الكلمات تلقائيا"), tr("Uses LRCLIB when none are found locally. Results are saved for offline use.", "يستخدم LRCLIB عند عدم وجودها محليا. تُحفظ النتائج للاستخدام دون إنترنت."), s.lyricsAuto) { scope.launch { Prefs.setLyricsAuto(it) } }
                SwitchRow(tr("Translate lyrics", "ترجمة الكلمات", "ترجمة الكلمات"), tr("Machine translation on your device (ML Kit), shown under each line. Also a button in the player.", "ترجمة آلية على جهازك (ML Kit) تظهر تحت كل سطر. وهناك زر في المشغل.", "ترجمة آلية على موبايلك (ML Kit) تحت كل سطر. وفيه زرار في المشغل."), s.translateOn) { scope.launch { Prefs.setTranslateAck(true); Prefs.setTranslateOn(it) } }
                ChoiceRow(tr("Translate into", "الترجمة إلى", "الترجمة إلى"), Translator.targets.map { it.second }, Translator.targets.indexOfFirst { it.first == s.translateLang }.coerceAtLeast(0)) { scope.launch { Prefs.setTranslateLang(Translator.targets[it].first) } }
                SliderRow(tr("Lyrics text size", "حجم خط الكلمات"), s.lyricsSize.toFloat(), 14f..40f, 25, { "${it.toInt()} sp" }) { scope.launch { Prefs.setLyricsSize(it.toInt()) } }
                ListItem(
                    headlineContent = { Text(tr("Lyrics folder", "مجلد الكلمات")) },
                    supportingContent = { Text(if (s.lyricsFolder.isBlank()) tr("Not set. Pick a folder with .lrc files.", "غير محدد. اختر مجلدا فيه ملفات lrc.") else s.lyricsFolder.toUri().lastPathSegment ?: "") },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                    modifier = Modifier.clickable { folderPicker.launch(null) },
                )
                if (s.lyricsFolder.isNotBlank()) TextButton({ scope.launch { Prefs.setLyricsFolder("") } }, Modifier.padding(start = 12.dp)) { Text(tr("Clear folder", "إزالة المجلد")) }

                Section(tr("Playback", "التشغيل"))
                SliderRow(tr("Playback speed", "سرعة التشغيل"), s.speed, 0.5f..2f, 14, { "%.2fx".format(it) }) { scope.launch { Prefs.setSpeed(it) } }
                SwitchRow(tr("Skip silence", "تخطي الصمت"), null, s.skipSilence) { scope.launch { Prefs.setSkipSilence(it) } }
                SwitchRow(tr("Pause when headphones unplug", "إيقاف مؤقت عند فصل السماعة"), null, s.pauseOnUnplug) { scope.launch { Prefs.setPauseOnUnplug(it) } }

                Section(tr("Sound", "الصوت"))
                SliderRow(tr("Bass boost", "تعزيز الباس"), s.bass.toFloat(), 0f..1000f, 0, { "${it.toInt() / 10}%" }) { scope.launch { Prefs.setBass(it.toInt()) } }
                SliderRow(tr("Virtualizer (surround)", "المحيط الافتراضي"), s.virtualizer.toFloat(), 0f..1000f, 0, { "${it.toInt() / 10}%" }) { scope.launch { Prefs.setVirtualizer(it.toInt()) } }
                Text(tr("Bass and virtualizer depend on your device. A full equalizer opens from the player.", "الباس والمحيط يعتمدان على جهازك. المعادل الكامل يُفتح من المشغل."),
                    Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Section(tr("Library", "المكتبة"))
                SliderRow(tr("Ignore tracks shorter than", "تجاهل المقاطع الأقصر من"), s.minLenSec.toFloat(), 0f..120f, 11, { "${it.toInt()} s" }) { scope.launch { Prefs.setMinLen(it.toInt()) } }

                Section(tr("About", "حول"))
                ListItem(
                    headlineContent = { Text("Aria 0.1.0") },
                    supportingContent = { Text(tr("Local music player. Online lyrics from LRCLIB (lrclib.net), a community lyrics database.", "مشغل موسيقى محلي. الكلمات من LRCLIB (lrclib.net)، قاعدة بيانات مجتمعية.")) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                )
            }
        }
    }
}
