package com.aria.player

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
private fun Section(title: String) {
    Text(title, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

private fun fmtFreq(mHz: Int) = if (mHz >= 1_000_000) "${mHz / 1_000_000} kHz" else "${mHz / 1000} Hz"

@Composable
private fun RowIconBox(k: AI) {
    Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)), contentAlignment = Alignment.Center) {
        AIcon(k, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
    }
}

@Composable
private fun RowDivider() {
    Box(Modifier.padding(start = 64.dp, end = 16.dp).fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)))
}

@Composable
private fun SwitchRow(icon: AI, title: String, sub: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        leadingContent = { RowIconBox(icon) },
        headlineContent = { Text(title) },
        supportingContent = sub?.let { { Text(it) } },
        trailingContent = { GlowToggle(checked, onChange) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable { onChange(!checked) },
    )
    RowDivider()
}

@Composable
private fun SliderRow(icon: AI, title: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, label: (Float) -> String, onDone: (Float) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { RowIconBox(icon); Spacer(Modifier.width(16.dp)); Text(title, Modifier.weight(1f), fontSize = 16.sp); Text(label(v), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) }
        Slider(v, { v = it }, Modifier.padding(start = 48.dp), valueRange = range, steps = steps, onValueChangeFinished = { onDone(v) })
    }
    RowDivider()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ChoiceRow(icon: AI, title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { RowIconBox(icon); Spacer(Modifier.width(16.dp)); Text(title, fontSize = 16.sp) }
        Spacer(Modifier.height(10.dp))
        FlowRow(Modifier.padding(start = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, n -> Pill(n, selected == i) { onSelect(i) } }
        }
    }
    RowDivider()
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(s: Settings, lab: Boolean = false, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var askOnline by remember { mutableStateOf(false) }
    var askGemini by remember { mutableStateOf(false) }
    if (askGemini) {
        var keyText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askGemini = false },
            title = { Text(tr("Natural translation with Gemini", "ترجمة طبيعية بـ Gemini", "ترجمة طبيعية بـ Gemini")) },
            text = { Column {
                Text(tr(
                    "This engine reads the whole song and translates by meaning, idioms and metaphors included, so it reads like natural native text. It needs a free API key from Google AI Studio (aistudio.google.com/apikey). Only the lyric text is sent to Google, never audio or file names. The key stays on this phone. Free-tier limits apply.",
                    "يقرأ هذا المحرك الأغنية كاملة ويترجم بالمعنى مع الأمثال والمجاز، فتبدو الترجمة طبيعية. يحتاج مفتاح API مجاني من Google AI Studio (aistudio.google.com/apikey). يُرسل نص الكلمات فقط إلى Google دون الصوت أو أسماء الملفات. يبقى المفتاح على هذا الهاتف. تنطبق حدود الباقة المجانية.",
                    "المحرك ده بيقرا الأغنية كلها وبيترجم بالمعنى بما فيه التعبيرات والمجاز، فالترجمة بتطلع طبيعية. محتاج مفتاح API مجاني من Google AI Studio (aistudio.google.com/apikey). نص الكلمات بس بيتبعت لـ Google، مش الصوت ولا أسماء الملفات. المفتاح بيفضل على الموبايل. حدود الباقة المجانية بتنطبق."))
                OutlinedTextField(keyText, { keyText = it }, Modifier.fillMaxWidth().padding(top = 12.dp), singleLine = true, label = { Text("API key") })
            } },
            confirmButton = { TextButton({ if (keyText.isNotBlank()) { GeminiProvider.setKey(keyText); askGemini = false; scope.launch { Prefs.setTranslateProvider(2) } } }) { Text(tr("Save and use", "حفظ واستخدام", "احفظ واستخدم")) } },
            dismissButton = { TextButton({ askGemini = false }) { Text(tr("Cancel", "إلغاء", "إلغاء")) } },
        )
    }
    if (askOnline) AlertDialog(
        onDismissRequest = { askOnline = false },
        title = { Text(tr("Use the online translator?", "استخدام المترجم عبر الإنترنت؟", "تستخدم المترجم أونلاين؟")) },
        text = { Text(tr(
            "Lyrics text (not audio, not your file names) is sent to MyMemory (mymemory.translated.net) over the internet. It is free with a limit of 5000 characters per day, and usually reads more naturally than the offline engine because it translates a few lines at a time. Results are cached on your phone. Machine translation can still be wrong.",
            "يتم إرسال نص الكلمات (وليس الصوت ولا أسماء ملفاتك) إلى MyMemory (mymemory.translated.net) عبر الإنترنت. الخدمة مجانية بحد 5000 حرف يوميا، وغالبا تبدو أكثر طبيعية من المحرك دون إنترنت لأنها تترجم عدة أسطر معا. تُحفظ النتائج على هاتفك. قد تبقى الترجمة الآلية خاطئة.",
            "نص الكلمات (مش الصوت ولا أسماء ملفاتك) بيتبعت لـ MyMemory (mymemory.translated.net) عبر النت. مجاني بحد 5000 حرف في اليوم، وغالبا بيطلع أطبع من المحرك الأوفلاين لأنه بيترجم كام سطر مع بعض. النتايج بتتحفظ على موبايلك. الترجمة الآلية ممكن تبقى غلط برضه.")) },
        confirmButton = { TextButton({ askOnline = false; scope.launch { Prefs.setTranslateOnlineAck(true); Prefs.setTranslateProvider(1) } }) { Text(tr("Use online", "استخدم الإنترنت", "استخدم أونلاين")) } },
        dismissButton = { TextButton({ askOnline = false }) { Text(tr("Cancel", "إلغاء", "إلغاء")) } },
    )
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            scope.launch { Prefs.setLyricsFolder(uri.toString()) }
        }
    }
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Text(if (lab) tr("Audio Lab", "معمل الصوت", "معمل الصوت") else tr("Settings", "الإعدادات", "الإعدادات"), Modifier.statusBarsPadding().padding(start = 20.dp, top = 20.dp, bottom = 8.dp), fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (!lab) item { ProfileCard(s) }
            if (!lab) item { SearchField(q) { q = it } }
if (!lab) item { SectionCard(q, tr("Appearance", "المظهر"), AI.Moon, "look theme dark light amoled accent color icon language grid artwork round screen") {
                Text(tr("Look", "الشكل", "الشكل"), Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(LOOK_IDS.size) { i -> LookCard(s, LOOK_IDS[i]) { scope.launch { Prefs.setLook(LOOK_IDS[i]) } } }
                }
                Spacer(Modifier.height(8.dp))
                ChoiceRow(AI.Play, tr("Player layout", "تخطيط المشغّل", "شكل المشغّل"), listOf(tr("Classic", "كلاسيكي", "كلاسيك"), tr("Poster", "بوستر", "بوستر"), tr("Vinyl", "أسطوانة", "اسطوانة"), tr("Cover", "غلاف", "غلاف")), s.npStyle.coerceIn(0, 3)) { scope.launch { Prefs.setNpStyle(it) } }
                if (s.look == "streamline") {
                    ChoiceRow(AI.Moon, tr("Mode", "الوضع", "الوضع"), listOf(tr("System", "النظام"), tr("Light", "فاتح"), tr("Dark", "داكن")), s.themeMode) { scope.launch { Prefs.setTheme(it) } }
                    SwitchRow(AI.Moon, tr("AMOLED black", "أسود AMOLED"), tr("Pure black background in dark theme", "خلفية سوداء تماما في السمة الداكنة"), s.amoled) { scope.launch { Prefs.setAmoled(it) } }
                }
                if (s.look in LEGACY_LOOKS) SwitchRow(AI.Eq, tr("Dynamic colors", "ألوان ديناميكية"), tr("Use wallpaper colors (Android 12+)", "ألوان الخلفية (أندرويد 12+)"), s.dynamic) { scope.launch { Prefs.setDynamic(it) } }
                if (s.look in LEGACY_LOOKS) Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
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
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                ChoiceRow(AI.Translate, tr("Language", "اللغة"), listOf(tr("System", "النظام"), "English", "العربية", "مصري"), listOf("", "en", "ar", "ar-EG").indexOf(s.language).coerceAtLeast(0)) {
                    scope.launch { Prefs.setLanguage(listOf("", "en", "ar", "ar-EG")[it]) }
                }
                SwitchRow(AI.Note, tr("Round artwork corners", "زوايا دائرية للأغلفة"), null, s.roundArt) { scope.launch { Prefs.setRoundArt(it) } }
                SwitchRow(AI.Library, tr("Artwork in lists", "الأغلفة في القوائم"), null, s.artInLists) { scope.launch { Prefs.setArtInLists(it) } }
                SliderRow(AI.Library, tr("Album grid columns", "أعمدة الألبومات"), s.gridColumns.toFloat(), 2f..4f, 1, { it.toInt().toString() }) { scope.launch { Prefs.setGrid(it.toInt()) } }
                SwitchRow(AI.Play, tr("Keep screen on in player", "إبقاء الشاشة مضاءة في المشغل"), null, s.keepScreenOn) { scope.launch { Prefs.setKeepScreenOn(it) } }

} }
if (!lab) item { SectionCard(q, tr("Lyrics", "الكلمات"), AI.Lyrics, "lyrics translate translation engine online offline folder size") {
                SwitchRow(AI.Lyrics, tr("Show lyrics in player", "عرض الكلمات في المشغل"), null, s.showLyrics) { scope.launch { Prefs.setShowLyrics(it) } }
                SwitchRow(AI.Lyrics, tr("Highlight current line", "تمييز السطر الحالي"), tr("Follows the song when the lyrics have timestamps", "يتبع الأغنية عند وجود توقيت"), s.lyricsSync) { scope.launch { Prefs.setLyricsSync(it) } }
                SwitchRow(AI.Search, tr("Find lyrics online automatically", "البحث عن الكلمات تلقائيا"), tr("Uses LRCLIB when none are found locally. Results are saved for offline use.", "يستخدم LRCLIB عند عدم وجودها محليا. تُحفظ النتائج للاستخدام دون إنترنت."), s.lyricsAuto) { scope.launch { Prefs.setLyricsAuto(it) } }
                SwitchRow(AI.Translate, tr("Translate lyrics", "ترجمة الكلمات", "ترجمة الكلمات"), tr("Machine translation shown under each line (engine below). Also a button in the player.", "ترجمة آلية على جهازك (ML Kit) تظهر تحت كل سطر. وهناك زر في المشغل.", "ترجمة آلية على موبايلك (ML Kit) تحت كل سطر. وفيه زرار في المشغل."), s.translateOn) { scope.launch { Prefs.setTranslateAck(true); Prefs.setTranslateOn(it) } }
                ChoiceRow(AI.Translate, tr("Translation engine", "محرك الترجمة", "محرك الترجمة"), listOf("ML Kit (" + tr("offline", "دون إنترنت", "أوفلاين") + ")", "MyMemory (" + tr("online", "عبر الإنترنت", "أونلاين") + ")", tr("Gemini AI (meaning-based)", "Gemini AI (بالمعنى)", "Gemini AI (بالمعنى)")), s.translateProvider) { i ->
                    if (i == 2 && !GeminiProvider.hasKey()) askGemini = true
                    else if (i == 1 && !s.translateOnlineAck) askOnline = true else scope.launch { Prefs.setTranslateProvider(i) }
                }
                ChoiceRow(AI.Translate, tr("Translate into", "الترجمة إلى", "الترجمة إلى"), Translator.targets.map { it.second }, Translator.targets.indexOfFirst { it.first == s.translateLang }.coerceAtLeast(0)) { scope.launch { Prefs.setTranslateLang(Translator.targets[it].first) } }
                SwitchRow(AI.Translate, tr("Show translation first", "عرض الترجمة أولا", "اظهر الترجمة الأول"), tr("The translated line is the big one, the original goes below it.", "السطر المترجم هو الكبير والأصلي تحته.", "السطر المترجم هو الكبير والأصلي تحته."), s.translateFirst) { scope.launch { Prefs.setTranslateFirst(it) } }
                SliderRow(AI.Lyrics, tr("Lyrics text size", "حجم خط الكلمات"), s.lyricsSize.toFloat(), 14f..40f, 25, { "${it.toInt()} sp" }) { scope.launch { Prefs.setLyricsSize(it.toInt()) } }
                ListItem(
                    headlineContent = { Text(tr("Lyrics folder", "مجلد الكلمات")) },
                    supportingContent = { Text(if (s.lyricsFolder.isBlank()) tr("Not set. Pick a folder with .lrc files.", "غير محدد. اختر مجلدا فيه ملفات lrc.") else s.lyricsFolder.toUri().lastPathSegment ?: "") },
                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    modifier = Modifier.clickable { folderPicker.launch(null) },
                )
                if (s.lyricsFolder.isNotBlank()) TextButton({ scope.launch { Prefs.setLyricsFolder("") } }, Modifier.padding(start = 12.dp)) { Text(tr("Clear folder", "إزالة المجلد")) }

} }
item { SectionCard(q, tr("Playback", "التشغيل"), AI.Play, "playback speed silence headphones") {
                SliderRow(AI.Play, tr("Playback speed", "سرعة التشغيل"), s.speed, 0.5f..2f, 14, { "%.2fx".format(it) }) { scope.launch { Prefs.setSpeed(it) } }
                SwitchRow(AI.Next, tr("Skip silence", "تخطي الصمت"), null, s.skipSilence) { scope.launch { Prefs.setSkipSilence(it) } }
                SwitchRow(AI.Pause, tr("Pause when headphones unplug", "إيقاف مؤقت عند فصل السماعة"), null, s.pauseOnUnplug) { scope.launch { Prefs.setPauseOnUnplug(it) } }

} }
item { SectionCard(q, tr("Sound", "الصوت"), AI.Eq, "sound audio equalizer bass virtualizer normalize volume output gapless") {
                LaunchedEffect(Unit) { AudioFxInfo.probe() }
                if (AudioFxInfo.probed && !AudioFxInfo.eqSupported) {
                    Text(tr("This device has no equalizer effect, so the controls stay hidden.", "هذا الجهاز لا يوفر معادل صوت، لذا تبقى عناصر التحكم مخفية.", "الجهاز ده مفيهوش إكولايزر، فأدوات التحكم مخفية."),
                        Modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    SwitchRow(AI.Eq, tr("Equalizer", "المعادل", "الإكولايزر"), null, s.eqOn) { scope.launch { Prefs.setEqOn(it) } }
                    if (s.eqOn) {
                        val presets = AudioFxInfo.eqPresets
                        if (presets.isNotEmpty()) ChoiceRow(AI.Eq, tr("Preset", "النمط", "النمط"), presets + tr("Custom", "مخصص", "مخصص"), if (s.eqPreset in presets.indices) s.eqPreset else presets.size) { i -> scope.launch { Prefs.setEqPreset(if (i >= presets.size) -1 else i) } }
                        if (s.eqPreset !in presets.indices && AudioFxInfo.eqBandCount > 0) {
                            val levels = remember(s.eqBands) { s.eqBands.split(",").mapNotNull { it.trim().toIntOrNull() } }
                            AudioFxInfo.eqFreqs.forEachIndexed { b, f ->
                                SliderRow(AI.Eq, fmtFreq(f), (levels.getOrNull(b) ?: 0).toFloat(), AudioFxInfo.eqMinLevel.toFloat()..AudioFxInfo.eqMaxLevel.toFloat(), 0, { "%+.1f dB".format(it / 100f) }) { v -> scope.launch { val l = levels.toMutableList(); while (l.size < AudioFxInfo.eqBandCount) l.add(0); l[b] = v.toInt(); Prefs.setEqBands(l.joinToString(",")) } }
                            }
                        }
                    }
                }
                if (!AudioFxInfo.probed || AudioFxInfo.bassSupported) SliderRow(AI.Eq, tr("Bass boost", "تعزيز الباس"), s.bass.toFloat(), 0f..1000f, 0, { "${it.toInt() / 10}%" }) { scope.launch { Prefs.setBass(it.toInt()) } }
                else Text(tr("Bass boost is not supported on this device.", "تعزيز الباس غير مدعوم على هذا الجهاز.", "تعزيز الباس مش مدعوم على الجهاز ده."), Modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!AudioFxInfo.probed || AudioFxInfo.virtSupported) SliderRow(AI.Eq, tr("Virtualizer (surround)", "المحيط الافتراضي"), s.virtualizer.toFloat(), 0f..1000f, 0, { "${it.toInt() / 10}%" }) { scope.launch { Prefs.setVirtualizer(it.toInt()) } }
                else Text(tr("Virtualizer is not supported on this device.", "المحيط الافتراضي غير مدعوم على هذا الجهاز.", "المحيط الافتراضي مش مدعوم على الجهاز ده."), Modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!AudioFxInfo.probed || AudioFxInfo.loudnessSupported) {
                    SwitchRow(AI.Eq, tr("Volume normalization", "توحيد مستوى الصوت", "توحيد مستوى الصوت"), tr("Boosts quiet songs toward a target level. It is not true ReplayGain.", "يرفع الأغاني الهادئة نحو مستوى مستهدف. ليست معايرة ReplayGain حقيقية.", "بيرفع الأغاني الهادية لمستوى معين. مش ReplayGain حقيقي."), s.normalize) { scope.launch { Prefs.setNormalize(it) } }
                    if (s.normalize) SliderRow(AI.Eq, tr("Target gain", "الكسب المستهدف", "الكسب المستهدف"), s.normGain.toFloat(), 0f..900f, 0, { "+%.1f dB".format(it / 100f) }) { scope.launch { Prefs.setNormGain(it.toInt()) } }
                }
                val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> scope.launch { if (granted) { Prefs.setAmbientOn(true); Ambient.start(ctx) } } }
                SwitchRow(AI.Eq, tr("Ambient mode", "وضع الصوت المحيط", "وضع الصوت المحيط"), tr("Passes outside sound from the mic into your headphones, so you stay aware of your surroundings. Not noise cancellation. Uses the microphone and extra battery.", "بيمرر الصوت الخارجي من المايك لسماعتك عشان تفضل واخد بالك من اللي حواليك. مش إلغاء ضوضاء. بيستخدم المايك وبطارية إضافية.", "بيشغّل المايك ويسمّعك اللي حواليك في السماعة. مش إلغاء ضوضاء، وهياكل بطارية شوية."), s.ambientOn) { on -> scope.launch { if (on) { if (Ambient.hasPermission(ctx)) { Prefs.setAmbientOn(true); Ambient.start(ctx) } else micLauncher.launch(android.Manifest.permission.RECORD_AUDIO) } else { Prefs.setAmbientOn(false); Ambient.stop(ctx) } } }
                if (s.ambientOn) SwitchRow(AI.Eq, tr("Adaptive volume", "الصوت التكيفي", "الصوت التكيفي"), tr("Raises the music when your surroundings get loud, to mask noise. Not noise cancellation; it just turns the music up relative to your volume.", "بيعلّي المزيكا لما الضوضاء حواليك تعلي، عشان يغطي عليها. مش إلغاء ضوضاء، هو بس بيعلي الصوت نسبة لمستواك.", "بيعلّي المزيكا لما الدوشة حواليك تزيد. مش إلغاء ضوضاء، بس بيغطي عليها."), s.adaptiveOn) { on -> scope.launch { Prefs.setAdaptiveOn(on); Ambient.adaptive = on } }
                SwitchRow(AI.Eq, tr("360 audio (prototype)", "الصوت المحيطي 360 (تجريبي)", "الـ 360 (تجريبي)"), tr("Widens the stereo image with our own effect. It is not the phone's head-tracked spatial audio; that is controlled by Android's sound settings.", "يوسع الصورة الستيريو بمؤثرنا الخاص. ليس الصوت المحيطي بتتبع الرأس الخاص بالهاتف؛ ذلك تتحكم فيه إعدادات الصوت في أندرويد.", "بيوسّع الصوت بمؤثر من عندنا. مش الصوت المحيطي بتتبع الرأس بتاع الموبايل؛ ده بيتحكم فيه من إعدادات الصوت في أندرويد."), s.spatialOn) { scope.launch { Prefs.setSpatialOn(it) } }
                if (s.spatialOn) SliderRow(AI.Eq, tr("Width", "الاتساع", "الاتساع"), s.spatialWidth.toFloat(), 0f..100f, 0, { "${it.toInt()}%" }) { scope.launch { Prefs.setSpatialWidth(it.toInt()) } }
                ChoiceRow(AI.Eq, tr("Sound presets", "أنماط الصوت", "أنماط الصوت"),
                    listOf(tr("Off", "إيقاف", "إيقاف"), tr("Old radio", "راديو قديم", "راديو قديم"), tr("Live concert", "حفلة حية", "حفلة لايف"), tr("8D audio", "صوت 8D", "صوت 8D"), tr("Underwater", "تحت الماء", "تحت المية"), tr("Cathedral", "كاتدرائية", "كاتدرائية"), tr("Bass club", "نادي الباس", "كلوب باس"), tr("Vocal boost", "تعزيز الصوت", "تعلية الصوت"), tr("Night mode", "الوضع الليلي", "وضع الليل"), tr("Vocal remover", "إزالة الصوت", "شيل الصوت")),
                    s.fxPreset.coerceIn(0, Presets.COUNT - 1)) { scope.launch { Prefs.setFxPreset(it) } }
                if (s.fxPreset == Presets.EIGHT_D) ChoiceRow(AI.Eq, tr("8D mode", "نمط 8D", "نوع الـ 8D"),
                    listOf(tr("Outside your head", "خارج رأسك", "بره دماغك"), tr("All around", "حولك", "حواليك"), tr("Behind you", "خلفك", "ورا ضهرك"), tr("Ear to ear", "من أذن لأذن", "من ودن لودن"), tr("Full surround", "محيطي كامل", "سراوند كامل")),
                    s.eightDMode.coerceIn(0, 4)) { scope.launch { Prefs.setEightDMode(it) } }
                if (s.fxPreset > 0) SliderRow(AI.Eq, tr("Effect intensity", "شدة المؤثر", "قوة المؤثر"), s.fxIntensity.toFloat(), 0f..100f, 0, { "${it.toInt()}%" }) { scope.launch { Prefs.setFxIntensity(it.toInt()) } }
                Text(tr("Our own effects, applied to your music. 8D rotates the sound around your head and works best on headphones. Night mode evens out loud and quiet parts. Vocal remover only works when the vocal is mixed in the center. Not tested by ear on a real phone yet.", "مؤثرات من تطويرنا على موسيقاك. صوت 8D يدور حول رأسك ويعمل أفضل بالسماعات. لم يُجرَّب بالأذن على هاتف حقيقي بعد.", "مؤثرات من عندنا على المزيكا. الـ 8D بيلف حوالين راسك وأحسن بالسماعات. لسه متجرّبش بالودن على موبايل حقيقي."),
                    Modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tr("Gapless playback is always on. The output device (speaker, headphones, Bluetooth) is chosen by Android, not by the app.", "التشغيل المتصل يعمل دائما. جهاز الإخراج (السماعة أو البلوتوث) يختاره أندرويد وليس التطبيق.", "التشغيل المتصل شغال دايما. جهاز الصوت (السماعة أو البلوتوث) أندرويد هو اللي بيختاره مش التطبيق."),
                    Modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

} }
if (!lab) item { SectionCard(q, tr("Library", "المكتبة"), AI.Library, "library hidden excluded folders duration") {
                SwitchRow(AI.Library, tr("Show hidden items", "إظهار العناصر المخفية", "اظهر العناصر المخفية"), tr("Shows everything, including call recordings, voice notes and ringtones.", "يعرض كل شيء بما فيه تسجيلات المكالمات والملاحظات الصوتية والنغمات.", "بيعرض كل حاجة حتى تسجيلات المكالمات والملاحظات الصوتية والنغمات."), s.showHidden) { scope.launch { Prefs.setShowHidden(it) } }
                var newEx by remember { mutableStateOf("") }
                Text(tr("Excluded folders", "المجلدات المستبعدة", "المجلدات المستبعدة"), Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                val exList = s.excluded.lines().map { it.trim() }.filter { it.isNotEmpty() }
                androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    exList.forEach { f -> InputChip(false, { scope.launch { Prefs.setExcluded(exList.filter { it != f }.joinToString("\n")) } }, label = { Text(f, maxLines = 1, softWrap = false) }, trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(16.dp)) }) }
                }
                Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newEx, { newEx = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text(tr("Folder name", "اسم المجلد", "اسم المجلد")) })
                    TextButton({ if (newEx.isNotBlank()) { scope.launch { Prefs.setExcluded((exList + newEx.trim()).joinToString("\n")) }; newEx = "" } }) { Text(tr("Add", "إضافة", "ضيف")) }
                }
                TextButton({ scope.launch { Prefs.setExcluded(DEFAULT_EXCLUDED) } }, Modifier.padding(horizontal = 12.dp)) { Text(tr("Reset to defaults", "استعادة الافتراضي", "رجّع الافتراضي")) }
                SliderRow(AI.Sort, tr("Ignore tracks shorter than", "تجاهل المقاطع الأقصر من"), s.minLenSec.toFloat(), 0f..120f, 11, { "${it.toInt()} s" }) { scope.launch { Prefs.setMinLen(it.toInt()) } }

} }
if (!lab) item { SectionCard(q, tr("Plugin packs", "حزم الإضافات", "حزم الإضافات"), AI.Plus, "plugins packs cat rainbow trail sprite") {
                    PluginsSection(s)
} }
if (!lab) item { SectionCard(q, tr("Library tools", "أدوات المكتبة", "أدوات المكتبة"), AI.Library, "tools export csv m3u8 json playlist health duplicates missing tags library") {
                    LibraryToolsSection()
} }
if (!lab) item { SectionCard(q, tr("Backup and restore", "النسخ الاحتياطي والاستعادة", "نسخ احتياطي واستعادة"), AI.Down, "backup restore export import json playlists settings") {
                    BackupSection()
} }
if (!lab) item { SectionCard(q, tr("Updates", "التحديثات", "التحديثات"), AI.Down, "updates version download install") {
                UpdateRow()
} }
if (!lab) item { SectionCard(q, tr("About", "حول"), AI.Note, "about version lrclib") {
                ListItem(
                    headlineContent = { Text(tr("Bocchi", "بوتشي", "بوتشي") + " 0.2.9") },
                    supportingContent = { Text(tr("Local music player. Online lyrics from LRCLIB (lrclib.net), a community lyrics database.", "مشغل موسيقى محلي. الكلمات من LRCLIB (lrclib.net)، قاعدة بيانات مجتمعية.")) },
                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                )
            } }
        }
    }
}

@Composable
private fun LookCard(s: Settings, id: String, onPick: () -> Unit) {
    val look = resolveLook(s, id)
    val sel = s.look == id
    val c = look.scheme
    Column(Modifier.width(104.dp).clickable(onClick = onPick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(104.dp, 150.dp).clip(RoundedCornerShape(14.dp))
                .background(look.bg ?: androidx.compose.ui.graphics.SolidColor(c.background))
                .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (look.retro != 0) Box(Modifier.fillMaxWidth().height(8.dp).background(c.primary))
                Box(Modifier.fillMaxWidth(0.6f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(c.onBackground.copy(alpha = 0.85f)))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(2) { Box(Modifier.weight(1f).height(26.dp).clip(look.shapes.small).background(c.surfaceVariant).retroDecor(look, look.shapes.small)) }
                }
                Box(Modifier.fillMaxWidth(0.85f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(c.onBackground.copy(alpha = 0.35f)))
                Box(Modifier.fillMaxWidth(0.5f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(c.onBackground.copy(alpha = 0.35f)))
            }
            Box(Modifier.align(Alignment.BottomCenter).padding(8.dp).fillMaxWidth().height(22.dp).clip(look.shapes.small).background(c.primary.copy(alpha = 0.9f)))
        }
        Text(tr(look.en, look.ar, look.eg), Modifier.padding(top = 6.dp), fontSize = 12.sp, maxLines = 1, softWrap = false,
            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun UpdateRow() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val st = Updater.state
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(tr("Current version", "الإصدار الحالي", "الإصدار الحالي") + ": " + Updater.currentVersion(ctx))
        Spacer(Modifier.height(8.dp))
        when (st) {
            is UpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); Text(tr("Checking…", "جارٍ التحقق…", "بشوف…")) }
            is UpdateState.UpToDate -> Text(tr("You have the latest version.", "لديك أحدث إصدار.", "معاك آخر إصدار."), color = MaterialTheme.colorScheme.primary)
            is UpdateState.Available -> {
                Text(tr("Version ${st.version} is available", "الإصدار ${st.version} متاح", "الإصدار ${st.version} متاح"), fontWeight = FontWeight.Bold)
                if (st.notes.isNotBlank()) Text(st.notes, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
                Text(if (st.sha256 != null) tr("Checksum published: will be verified.", "تم نشر بصمة الملف وسيتم التحقق منها.", "في بصمة للملف وهتتأكد منها.") else tr("No checksum published for this release.", "لا توجد بصمة منشورة لهذا الإصدار.", "مفيش بصمة منشورة للإصدار ده."), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button({ scope.launch { Updater.download(ctx, st) } }, Modifier.padding(top = 8.dp)) { Text(tr("Download", "تنزيل", "نزّل"), maxLines = 1, softWrap = false) }
            }
            is UpdateState.Downloading -> {
                val p = if (st.total > 0) (st.done.toFloat() / st.total).coerceIn(0f, 1f) else 0f
                Text(tr("Downloading ${st.version}… ${(p * 100).toInt()}%", "جارٍ تنزيل ${st.version}… ${(p * 100).toInt()}%", "بنزّل ${st.version}… ${(p * 100).toInt()}%"))
                LinearProgressIndicator({ p }, Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            is UpdateState.Ready -> {
                Text(if (st.verified) tr("Downloaded and verified.", "تم التنزيل والتحقق.", "اتنزّل واتأكدنا منه.") else tr("Downloaded (no checksum to verify).", "تم التنزيل (دون بصمة للتحقق).", "اتنزّل (من غير بصمة نتأكد منها)."))
                Button({ if (!Updater.install(ctx, st.file)) android.widget.Toast.makeText(ctx, tr0(ctx, "Allow installs from Bocchi, then press Install again", "اسمح بالتثبيت من بوتشي ثم اضغط تثبيت مرة أخرى"), android.widget.Toast.LENGTH_LONG).show() }, Modifier.padding(top = 8.dp)) { Text(tr("Install", "تثبيت", "ثبّت"), maxLines = 1, softWrap = false) }
            }
            is UpdateState.Error -> Text(tr("Update failed: ${st.msg}", "فشل التحديث: ${st.msg}", "التحديث فشل: ${st.msg}"), color = MaterialTheme.colorScheme.error)
            else -> {}
        }
        if (st !is UpdateState.Checking && st !is UpdateState.Downloading)
            FilledTonalButton({ scope.launch { Updater.check(ctx) } }, Modifier.padding(top = 8.dp)) { Text(tr("Check for updates", "التحقق من التحديثات", "شوف في تحديث"), maxLines = 1, softWrap = false) }
        Text(tr("Updates come from the GitHub releases of mo12st/Aria. Android asks you to confirm the install.", "التحديثات من إصدارات GitHub للمستودع mo12st/Aria. سيطلب منك أندرويد تأكيد التثبيت.", "التحديثات من إصدارات GitHub بتاعة mo12st/Aria. أندرويد هيطلب منك تأكد التثبيت."), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun SearchField(q: String, onChange: (String) -> Unit) {
    OutlinedTextField(q, onChange, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), singleLine = true,
        shape = RoundedCornerShape(28.dp),
        placeholder = { Text(tr("Search settings", "ابحث في الإعدادات", "دوّر في الإعدادات")) },
        leadingIcon = { AIcon(AI.Search, size = 20.dp) },
        trailingIcon = { if (q.isNotEmpty()) IconPill(AI.Close, { onChange("") }, box = 36.dp, size = 18.dp) })
}

@Composable
private fun ProfileCard(s: Settings) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val f = java.io.File(ctx.filesDir, "profile_${System.currentTimeMillis()}.jpg")
                val src = android.graphics.BitmapFactory.decodeStream(ctx.contentResolver.openInputStream(uri)) ?: return@launch
                val side = minOf(src.width, src.height)
                val sq = android.graphics.Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
                val out = android.graphics.Bitmap.createScaledBitmap(sq, minOf(side, 512), minOf(side, 512), true)
                f.outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
                Prefs.setProfilePhoto(f.absolutePath)
            } catch (_: Exception) {}
        }
    }
    var name by remember(s.profileName) { mutableStateOf(s.profileName) }
    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))))
        .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(s, 68.dp) { picker.launch("image/*") }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            OutlinedTextField(name, { name = it; scope.launch { Prefs.setProfileName(it.take(24)) } }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(tr("Your name", "اسمك", "اسمك")) }, shape = RoundedCornerShape(16.dp))
            Row {
                TextButton({ picker.launch("image/*") }) { Text(tr("Change photo", "تغيير الصورة", "غيّر الصورة"), maxLines = 1, softWrap = false) }
                if (s.profilePhoto.isNotBlank()) TextButton({ scope.launch { Prefs.setProfilePhoto("") } }) { Text(tr("Remove", "إزالة", "شيل"), maxLines = 1, softWrap = false) }
            }
        }
    }
}

@Composable
private fun PluginsSection(s: Settings) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { Plugins.reload(ctx) }
    val on = s.pluginsOn.split(',').filter { it.isNotBlank() }.toSet()
    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text(tr("Packs are data only (a manifest and an image). They download from github.com/mo12st/Aria, are checked against a published SHA-256, and no code runs. Only one sprite and one trail can be on at a time.",
            "الحزم بيانات فقط (ملف وصف وصورة). تُنزَّل من github.com/mo12st/Aria ويُتحقق منها ببصمة SHA-256 ولا يتم تشغيل أي كود. يمكن تفعيل شخصية واحدة ومسار واحد فقط.",
            "الحزم بيانات بس (ملف وصف وصورة). بتتنزّل من github.com/mo12st/Aria وبيتأكد منها ببصمة SHA-256 ومفيش كود بيتشغّل. تقدر تفعّل شخصية واحدة ومسار واحد بس."),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Plugins.installed.forEach { p ->
        SwitchRow(AI.Plus, p.name, if (p.type == "theme") tr("Color theme (dark mode)", "سمة ألوان (الوضع الداكن)", "سمة ألوان (الوضع الداكن)") else if (p.type == "sprite") tr("Animated character on the seek bar", "شخصية متحركة على شريط التقدم", "شخصية بتتحرك على شريط التقدم") else tr("Colored trail behind the progress", "مسار ملوّن خلف التقدم", "مسار ملوّن ورا التقدم"), p.id in on) { v ->
            val others = Plugins.installed.filter { it.type == p.type && it.id != p.id }.map { it.id }.toSet()
            val next = (on - others).let { if (v) it + p.id else it - p.id }
            scope.launch { Prefs.setPluginsOn(next.joinToString(",")) }
        }
        TextButton({ Plugins.remove(ctx, p.id); scope.launch { Prefs.setPluginsOn((on - p.id).joinToString(",")) } }, Modifier.padding(start = 12.dp)) { Text(tr("Remove ${p.name}", "إزالة ${p.name}", "شيل ${p.name}")) }
    }
    var importMsg by remember { mutableStateOf("") }
    val themePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(kotlinx.coroutines.Dispatchers.IO) { try { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().take(20_000).toByteArray().toString(Charsets.UTF_8) } } catch (_: Exception) { null } }
            val err = if (text == null) "format" else Plugins.importText(ctx, text)
            importMsg = err ?: "ok"
        }
    }
    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton({ themePicker.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text(tr("Import theme file (.json)", "استيراد ملف سمة (.json)", "استورد ملف سمة (.json)")) }
    }
    if (importMsg.isNotEmpty()) Text(if (importMsg == "ok") tr("Theme imported. Switch it on above.", "تم استيراد السمة. فعّلها من الأعلى.", "السمة اتضافت. شغّلها من فوق.") else tr("That file is not a valid theme (needs type, id, name and #RRGGBB colors).", "هذا الملف ليس سمة صالحة (يلزم type و id و name وألوان #RRGGBB).", "الملف ده مش سمة صالحة (محتاج type و id و name وألوان #RRGGBB)."), Modifier.padding(horizontal = 20.dp), fontSize = 13.sp, color = if (importMsg == "ok") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
    val avail = Plugins.store.filter { sp -> Plugins.installed.none { it.id == sp.id } }
    avail.forEach { sp ->
        ListItem(
            headlineContent = { Text(sp.name) },
            supportingContent = { Text(sp.description + " (" + (sp.bytes / 1024 + 1) + " KB)") },
            trailingContent = { FilledTonalButton({ scope.launch { if (Plugins.install(ctx, sp)) Prefs.setPluginsOn((on.filter { id -> Plugins.installed.firstOrNull { it.id == id }?.type != sp.type } + sp.id).joinToString(",")) } }, enabled = !Plugins.busy) { Text(tr("Install", "تثبيت", "نزّل")) } },
            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        )
    }
    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton({ scope.launch { Plugins.refreshStore() } }, enabled = !Plugins.busy) { Text(tr("Check for packs online", "البحث عن حزم", "دوّر على حزم")) }
        if (Plugins.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    }
    if (Plugins.status == "net") Text(tr("Couldn't reach the pack list. Check your internet connection.", "تعذّر الوصول لقائمة الحزم. تحقق من الإنترنت.", "معرفتش أوصل لقائمة الحزم. اتأكد من النت."), Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
    if (Plugins.status == "hash") Text(tr("The download did not match its published checksum, so it was rejected.", "الملف لا يطابق البصمة المنشورة فتم رفضه.", "الملف مش مطابق للبصمة المنشورة فاتـرفض."), Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
}

@Composable
private fun BackupSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var inclSettings by remember { mutableStateOf(true) }
    var inclLists by remember { mutableStateOf(true) }
    var msg by remember { mutableStateOf<String?>(null) }
    fun show(r: Backup.Result, restore: Boolean) {
        msg = if (!r.ok) tr0(ctx, "Failed: ${r.error}", "فشل: ${r.error}") else if (restore)
            tr0(ctx, "Restored ${r.settings} settings, ${r.lists} playlists. Songs matched: ${r.songsMatched}, not found on this device: ${r.songsMissing}.", "تمت استعادة ${r.settings} إعداد و${r.lists} قائمة. أغان تم العثور عليها: ${r.songsMatched}، غير موجودة على هذا الجهاز: ${r.songsMissing}.")
        else tr0(ctx, "Backup saved (${r.settings} settings, ${r.lists} playlists).", "تم حفظ النسخة (${r.settings} إعداد، ${r.lists} قائمة).")
    }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if (uri != null) scope.launch { show(Backup.export(ctx, uri, inclSettings, inclLists), false) } }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) scope.launch { show(Backup.import(ctx, uri, inclSettings, inclLists), true) } }
    SwitchRow(AI.Settings, tr("Settings", "الإعدادات", "الإعدادات"), null, inclSettings) { inclSettings = it }
    SwitchRow(AI.Library, tr("Playlists and liked songs", "القوائم والأغاني المفضلة", "القوايم واللايكات"), tr("Stored by title, artist and length. Audio files are never included.", "تُحفظ بالعنوان والفنان والمدة. ملفات الصوت لا تُضمَّن أبدا.", "بتتحفظ بالعنوان والفنان والمدة. ملفات الصوت مبتتحطش أبدا."), inclLists) { inclLists = it }
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ saver.launch("bocchi-backup.json") }, enabled = inclSettings || inclLists) { Text(tr("Back up", "نسخ احتياطي", "اعمل نسخة"), maxLines = 1, softWrap = false) }
        FilledTonalButton({ opener.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, enabled = inclSettings || inclLists) { Text(tr("Restore", "استعادة", "استعد"), maxLines = 1, softWrap = false) }
    }
    msg?.let { Text(it, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Text(tr("Restore replaces your current playlists and liked songs with the backup's.", "الاستعادة تستبدل قوائمك وأغانيك المفضلة الحالية بما في النسخة.", "الاستعادة بتبدّل قوايمك واللايكات الحالية باللي في النسخة."), Modifier.padding(horizontal = 20.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LibraryToolsSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val songs = Library.songs
    var msg by remember { mutableStateOf<String?>(null) }
    var kind by remember { mutableStateOf("csv") }
    val health = remember(songs) { LibraryTools.health(songs) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) scope.launch {
            val text = when (kind) { "m3u8" -> LibraryTools.m3u8(songs); "json" -> LibraryTools.json(songs); else -> LibraryTools.csv(songs) }
            val ok = withContext(Dispatchers.IO) { try { ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null } catch (_: Exception) { false } }
            msg = if (ok) tr0(ctx, "Exported ${songs.size} songs.", "تم تصدير ${songs.size} أغنية.") else tr0(ctx, "Export failed.", "فشل التصدير.")
        }
    }
    Text(tr("Export your library list (titles, artists, albums, paths). Audio files are never included or uploaded.", "صدّر قائمة مكتبتك (العناوين والفنانين والألبومات والمسارات). ملفات الصوت لا تُضمَّن ولا تُرفع أبدا.", "صدّر قايمة مكتبتك (العناوين والفنانين والألبومات والمسارات). ملفات الصوت مبتتحطش ولا بتترفع أبدا."), Modifier.padding(horizontal = 20.dp, vertical = 4.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton({ kind = "csv"; saver.launch("bocchi-library.csv") }, enabled = songs.isNotEmpty()) { Text("CSV", maxLines = 1) }
        FilledTonalButton({ kind = "m3u8"; saver.launch("bocchi-library.m3u8") }, enabled = songs.isNotEmpty()) { Text("M3U8", maxLines = 1) }
        FilledTonalButton({ kind = "json"; saver.launch("bocchi-library.json") }, enabled = songs.isNotEmpty()) { Text("JSON", maxLines = 1) }
    }
    msg?.let { Text(it, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Text(tr("Library health", "صحة المكتبة", "صحة المكتبة"), Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp), style = MaterialTheme.typography.titleMedium)
    val lines = listOf(
        tr("Missing artist", "بلا فنان", "من غير فنان") to health.missingArtist.size,
        tr("Missing album", "بلا ألبوم", "من غير ألبوم") to health.missingAlbum.size,
        tr("Missing year", "بلا سنة", "من غير سنة") to health.missingYear.size,
        tr("Missing genre", "بلا نوع", "من غير نوع") to health.missingGenre.size,
        tr("Likely duplicates (groups)", "مكررات محتملة (مجموعات)", "تكرارات محتملة (مجموعات)") to health.duplicates.size,
        tr("Shorter than 30 s", "أقصر من 30 ثانية", "أقصر من 30 ثانية") to health.veryShort.size,
    )
    lines.forEach { (n, c) ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
            Text(n, Modifier.weight(1f), fontSize = 14.sp)
            Text(c.toString(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (c == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
        }
    }
    health.duplicates.take(5).forEach { g ->
        Text("• ${g.first().artist} - ${g.first().title} (${g.size}x)", Modifier.padding(horizontal = 20.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
    Text(tr("Read only: nothing is changed or deleted. Duplicates are matched by title, artist and length.", "للقراءة فقط: لا يتم تغيير أو حذف أي شيء. تتم مطابقة المكررات بالعنوان والفنان والمدة.", "للقراءة بس: مفيش حاجة بتتغيّر أو بتتمسح. التكرارات بتتطابق بالعنوان والفنان والمدة."), Modifier.padding(horizontal = 20.dp, vertical = 6.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
