package com.aria.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Calendar

fun fmt(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0)
    return java.lang.String.format(java.util.Locale.US, "%d:%02d", t / 60, t % 60)
}

@Composable
private fun SectionTitle(text: String) { SectionHeader(text) }

@Composable
fun greeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        h in 5..11 -> tr("Good morning", "صباح الخير", "صباح الخير")
        h in 12..17 -> tr("Good afternoon", "طاب يومك", "يومك سعيد")
        else -> tr("Good evening", "مساء الخير", "مساء الخير")
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HomeTab(s: Settings, onProfile: () -> Unit = {}, onOpen: (Shelf) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val all = Library.songs
    val ver = History.version
    val recent = remember(all, ver) { History.recent(12) }
    val most = remember(all, ver) { History.most(12) }
    val newest = remember(all) { all.sortedByDescending { it.dateAdded }.take(20) }
    val mixesT = listOf(
        tr("On repeat", "الأكثر تكرارا", "اللي بتسمعه على طول"), tr("Daily Mix", "ميكس اليوم", "ميكس النهارده"),
        tr("Discover", "اكتشف", "اكتشف"), tr("Forgotten favorites", "مفضلات منسية", "أغاني نسيتها"),
        tr("New in your library", "جديد في مكتبتك", "جديد في مكتبتك"), tr("your top tracks", "أكثر أغانيك", "أكتر أغانيك"),
    )
    val likedT = tr("Liked songs", "الأغاني المفضلة", "الأغاني اللي عجبتني")
    val likedSongs = Playlists.songs(Playlists.LIKED)
    val built = remember(all, ver, mixesT) { Mixes.build(all, mixesT[0], mixesT[1], mixesT[2], mixesT[3], mixesT[4], mixesT[5]) }
    val smartT = mapOf(
        "recently_added" to tr("Recently Added", "أضيفت حديثا", "اتضافت جديد"), "most_played" to tr("Most Played", "الأكثر استماعا", "أكتر حاجة بتسمعها"),
        "never_played" to tr("Never Played", "لم تُشغّل أبدا", "عمرك ما شغلتها"), "recently_played" to tr("Recently Played", "شُغّلت مؤخرا", "اللي شغلتها قريب"),
        "forgotten_gems" to tr("Forgotten Gems", "جواهر منسية", "جواهر نسيتها"), "short_tracks" to tr("Short Tracks", "مقاطع قصيرة", "أغاني قصيرة"),
        "long_tracks" to tr("Long Tracks", "مقاطع طويلة", "أغاني طويلة"), "favorites" to tr("Favorites", "المفضلة", "المفضلة"),
        "missing_metadata" to tr("Missing Metadata", "بيانات ناقصة", "بيانات ناقصة"),
    )
    val smart = remember(all, ver, smartT, likedSongs) {
        val st = Stats(HashMap(History.counts), HashMap(History.last), likedSongs.map { it.id }.toSet(), System.currentTimeMillis())
        SmartEngine.builtin.mapIndexedNotNull { i, p ->
            val r = SmartEngine.eval(p, all, st)
            if (r.isEmpty() || p.id == "favorites") null
            else Shelf(smartT[p.id] ?: p.id, "", r, Mixes.gradients[(i + 2) % Mixes.gradients.size].first, Mixes.gradients[(i + 2) % Mixes.gradients.size].second)
        }
    }
    val mixes = (if (likedSongs.isNotEmpty()) listOf(Shelf(likedT, "", likedSongs, Color(0xFFB0124A), Color(0xFF3A0A5C), Playlists.LIKED)) + built else built) + smart
    val artists = remember(all, ver) {
        all.groupBy { it.artist }.entries
            .sortedByDescending { e -> e.value.sumOf { (History.counts[it.id] ?: 0) * 10 + 1 } }
            .filter { it.key != "Unknown" }.take(10)
    }
    if (!Library.loaded || all.isEmpty()) {
        Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
            if (!Library.loaded) CircularProgressIndicator()
            else EmptyState(AI.Note, tr("No music found on this device", "لا توجد موسيقى على هذا الجهاز", "مفيش أغاني على الموبايل ده"), tr("Add audio files and they show up here. Hidden and very short tracks can be changed in Settings > Library.", "أضف ملفات صوتية وستظهر هنا. يمكن تغيير إعدادات المقاطع المخفية والقصيرة من الإعدادات > المكتبة.", "ضيف ملفات صوت وهتظهر هنا. تقدر تغيّر إعدادات المقاطع المخفية والقصيرة من الإعدادات > المكتبة."))
        }
        return
    }
    val quick = (if (recent.isNotEmpty()) recent else newest).take(8)
    val chip = 0

    val sortNames = listOf(
                tr("Recently added", "المضاف حديثا", "اللي اتضاف جديد"), tr("A to Z", "من أ إلى ي", "من أ لـ ي"), tr("Z to A", "من ي إلى أ", "من ي لـ أ"),
                tr("Most played", "الأكثر استماعا", "أكتر حاجة بتسمعها"), tr("Artist", "الفنان", "الفنان"), tr("Duration", "المدة", "المدة"), tr("Album", "الألبوم", "الألبوم"),
            )
        val sortedAll = remember(all, s.homeSort, ver) {
            when (s.homeSort) {
                1 -> all.sortedBy { it.title.lowercase() }
                2 -> all.sortedByDescending { it.title.lowercase() }
                3 -> all.sortedByDescending { History.counts[it.id] ?: 0 }
                4 -> all.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
                5 -> all.sortedByDescending { it.durationMs }
                6 -> all.sortedWith(compareBy({ it.album.lowercase() }, { it.title.lowercase() }))
                else -> all.sortedByDescending { it.dateAdded }
            }
        }
    val cont = Player.current ?: quick.firstOrNull()
    val feats = buildList {
        if (cont != null) add(Feat(tr("Continue listening", "تابع الاستماع", "كمّل سماع"), cont.title, cont.artist, cont) {
            if (Player.current?.id == cont.id) Player.toggle() else Player.play(quick, quick.indexOf(cont).coerceAtLeast(0))
        })
        mixes.take(3).forEach { m -> add(Feat(tr("Made for you", "مختارة لك", "متظبطة ليك"), m.title, m.songs.map { it.artist }.distinct().take(3).joinToString(", "), m.songs.first()) { onOpen(m) }) }
        newest.firstOrNull()?.let { n ->
            val alb = all.filter { it.album == n.album && it.album.isNotBlank() }.ifEmpty { listOf(n) }
            add(Feat(tr("New in your library", "جديد في مكتبتك", "جديد في مكتبتك"), if (n.album.isNotBlank()) n.album else n.title, n.artist, n) { onOpen(Shelf(n.album, n.artist, alb, Mixes.gradients[1].first, Mixes.gradients[1].second)) })
        }
    }
    val recents = (if (recent.isNotEmpty()) recent else newest).take(9)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                BrandMark(30.dp)
                Spacer(Modifier.width(10.dp))
                Text(tr("Bocchi", "بوتشي", "بوتشي"), fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp)
                Spacer(Modifier.width(14.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary).pressable { Player.play(all.shuffled(), 0) }.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(tr("Shuffle all", "شغّل الكل عشوائيا", "شغّل الكل عشوائي"), color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    Spacer(Modifier.width(6.dp))
                    AIcon(AI.Play, tint = MaterialTheme.colorScheme.onPrimary, size = 12.dp)
                }
                Spacer(Modifier.weight(1f))
                Avatar(s, 38.dp, onProfile)
            }
        }
        item {
            Text(greeting() + if (s.profileName.isNotBlank()) ", " + s.profileName.trim() else "", Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp),
                fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, lineHeight = 32.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            run { val c = androidx.compose.ui.platform.LocalContext.current; val v = remember { c.packageManager.getPackageInfo(c.packageName, 0).let { "${it.versionName} (${it.longVersionCode})" } }
                Text("Home v2 / build $v", Modifier.padding(start = 20.dp, bottom = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp) }
        }
        item {
            val lst = androidx.compose.foundation.lazy.rememberLazyListState()
            val w = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * 0.8f).dp
            LazyRow(state = lst, flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(lst),
                contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(feats.size) { i -> FeatCard(feats[i], w) }
            }
        }
        if (recents.isNotEmpty()) {
            item { SectionHeader(if (recent.isNotEmpty()) tr("Recents", "الأخيرة", "اللي سمعته") else tr("Recently added", "أضيف حديثا", "اتضاف جديد")) }
            item {
                val pages = recents.chunked(3)
                val lst = androidx.compose.foundation.lazy.rememberLazyListState()
                val pw = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 44).dp
                LazyRow(state = lst, flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(lst),
                    contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(pages.size) { p ->
                        Column(Modifier.width(pw)) {
                            pages[p].forEachIndexed { j, song -> RecentRow(song, s) { Player.play(recents, p * 3 + j) } }
                        }
                    }
                }
            }
        }
        if (chip == 0) item { SectionTitle(tr("Recently added", "أضيف حديثا", "اتضاف جديد")) }
        if (chip == 0) item { SongRow(newest, s, null) }
        if (mixes.isNotEmpty() && chip != 1) {
            item { SectionTitle(tr("Made for you", "مختارة لك", "متظبطة ليك")) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(mixes.size) { i -> MixCard(mixes[i], s, i) { onOpen(mixes[i]) } }
                }
            }
        }
        if (recent.isNotEmpty() && chip == 0) {
            item { SectionTitle(tr("Jump back in", "كمّل من حيث توقفت", "كمّل من اللي وقفت عنده")) }
            item { SongRow(recent, s, null) }
        }
        if (chip == 0) item { SectionTitle(tr("Your most played", "الأكثر استماعا", "أكتر حاجة بتسمعها")) }
        if (chip == 0) item {
            if (most.isEmpty()) Text(
                tr("Play a few songs and your favorites will show up here.", "شغّل بعض الأغاني وستظهر مفضلاتك هنا.", "شغّل كام أغنية وهتلاقي المفضلة بتاعتك هنا."),
                Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant
            ) else SongRow(most, s, true)
        }
        if (artists.isNotEmpty() && chip == 0) {
            item { SectionTitle(tr("Your top artists", "فنانوك المفضلون", "فنانينك المفضلين")) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(artists.size) { i ->
                        val e = artists[i]
                        Column(Modifier.width(112.dp).clickable {
                            onOpen(Shelf(e.key, songsLabel(ctx, e.value.size), e.value, Mixes.gradients[i % 6].first, Mixes.gradients[i % 6].second))
                        }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(112.dp).clip(CircleShape)) { Artwork(e.value.first(), Modifier.fillMaxSize(), 300, false) }
                            Spacer(Modifier.height(8.dp))
                            Text(e.key, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        if (chip == 0) item {
            val albums = remember(all) { all.groupBy { it.album }.entries.filter { it.key.isNotBlank() && !it.key.equals("Unknown", true) }.sortedByDescending { e -> e.value.maxOf { it.dateAdded } }.take(12) }
            if (albums.isNotEmpty()) Column {
                SectionHeader(tr("Albums", "الألبومات", "الألبومات"), tr("From your library", "من مكتبتك", "من مكتبتك"))
                LazyRow(contentPadding = PaddingValues(horizontal = Space.margin), horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    items(albums.size) { i ->
                        val e = albums[i]
                        Column(Modifier.width(120.dp).pressable { Player.play(e.value, 0) }) {
                            Artwork(e.value.first(), Modifier.size(120.dp).clip(RoundedCornerShape(Radius.feature)), 300, false)
                            Spacer(Modifier.height(Space.s))
                            Text(e.key, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(e.value.first().artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (chip == 2) {
            item { SectionTitle(tr("Your playlists", "قوائمك", "قوائمك")) }
            item { Box(Modifier.heightIn(max = 600.dp)) { PlaylistsPane(s) { onOpen(Shelf("", "", emptyList(), Color.Transparent, Color.Transparent, it)) } } }
        }
        if (chip != 2) {
            item {
                var menu by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("All songs", "كل الأغاني", "كل الأغاني"), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text(tr("${all.size} songs", "${all.size} أغنية", "${all.size} أغنية"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box {
                        AssistChip({ menu = true }, label = { Text(sortNames[s.homeSort.coerceIn(0, 6)], maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Rounded.SwapVert, null, Modifier.size(18.dp)) }, shape = RoundedCornerShape(50))
                        DropdownMenu(menu, { menu = false }) {
                            sortNames.forEachIndexed { i, n ->
                                DropdownMenuItem({ Text(n) }, { menu = false; scope.launch { Prefs.setHomeSort(i) } },
                                    leadingIcon = { if (s.homeSort == i) Icon(Icons.Rounded.Check, null) })
                            }
                        }
                    }
                }
            }
            itemsIndexed(sortedAll, key = { _, song -> "all${song.id}" }) { i, song ->
                val playing = Player.current?.id == song.id
                var rowMenu by remember { mutableStateOf(false) }
                val rowCtx = androidx.compose.ui.platform.LocalContext.current
                val noSpotifyMsg = tr("Spotify is not installed", "سبوتيفاي مش متسطب", "سبوتيفاي مش متسطب")
                val shareTitle = tr("Share track", "شارك الأغنية", "شير الأغنية")
                Box {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(Radius.art))
                            .background(androidx.compose.animation.animateColorAsState(if (playing) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent, androidx.compose.animation.core.tween(300), label = "rowBg").value)
                            .combinedClickable(onClick = { Player.play(sortedAll, i) }, onLongClick = { rowMenu = true }).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (s.artInLists) { Artwork(song, Modifier.size(52.dp), 128, s.roundArt); Spacer(Modifier.width(12.dp)) }
                        Column(Modifier.weight(1f)) {
                            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp,
                                color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground)
                            Text("${song.artist} · ${song.album}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (s.homeSort == 3) tr("${History.counts[song.id] ?: 0} plays", "${History.counts[song.id] ?: 0} مرة", "${History.counts[song.id] ?: 0} مرة")
                            else "%d:%02d".format(song.durationMs / 60000, song.durationMs / 1000 % 60),
                            fontSize = 12.sp, maxLines = 1, softWrap = false, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(rowMenu, { rowMenu = false }, Modifier.align(Alignment.TopEnd)) {
                        DropdownMenuItem({ Text(tr("Open in Spotify", "افتح في سبوتيفاي", "افتح في سبوتيفاي")) }, { rowMenu = false; SpotifyBridge.openSong(rowCtx, song, noSpotifyMsg) }, leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) })
                        DropdownMenuItem({ Text(tr("Share track", "شارك الأغنية", "شير الأغنية")) }, { rowMenu = false; SpotifyBridge.shareSong(rowCtx, song, shareTitle) }, leadingIcon = { Icon(Icons.Rounded.Share, null) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SongRow(list: List<Song>, s: Settings, rank: Boolean?) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(list) { i, song ->
            Column(Modifier.width(144.dp).clip(RoundedCornerShape(10.dp)).pressable { Player.play(list, i) }) {
                Box {
                    Artwork(song, Modifier.size(144.dp), 400, s.roundArt)
                    if (rank == true) {
                        Text(
                            "${i + 1}", Modifier.padding(8.dp).clip(CircleShape).background(Color(0xCC000000)).padding(horizontal = 9.dp, vertical = 3.dp),
                            color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (rank == true) tr("${History.counts[song.id] ?: 0} plays", "${History.counts[song.id] ?: 0} مرة", "${History.counts[song.id] ?: 0} مرة") else song.artist,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MixCard(c: Shelf, s: Settings, index: Int, onClick: () -> Unit) {
    Column(Modifier.width(160.dp).pressable(onClick)) {
        Box(Modifier.size(160.dp).clip(RoundedCornerShape(Radius.feature)).background(Brush.linearGradient(listOf(c.c1, c.c2)))) {
            Artwork(c.songs.first(), Modifier.fillMaxSize(), 400, false)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))))
            Text(String.format(java.util.Locale.US, "%02d", index + 1), Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 8.dp), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(Space.s))
        Text(c.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
        Text(
            c.songs.map { it.artist }.distinct().take(3).joinToString(", "),
            maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SongList(s: Settings, list: List<Song>, header: (@Composable () -> Unit)? = null) {
    var addFor by remember { mutableStateOf<Long?>(null) }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        if (header != null) item { header() }
        itemsIndexed(list, key = { _, it -> it.id }) { i, song ->
            val playing = Player.current?.id == song.id
            ListItem(
                headlineContent = {
                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground)
                },
                supportingContent = { Text("${song.artist} · ${fmt(song.durationMs)}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingContent = { if (s.artInLists) Artwork(song, Modifier.size(52.dp), 128, s.roundArt) },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LikeButton(song.id)
                        IconButton({ addFor = song.id }) { Icon(Icons.Rounded.PlaylistAdd, tr("Add to playlist", "إضافة إلى قائمة", "ضيف لقائمة"), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.background(androidx.compose.animation.animateColorAsState(if (playing) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent, androidx.compose.animation.core.tween(300), label = "rowBg").value).clickable { Player.play(list, i) },
            )
        }
    }
    addFor?.let { AddToPlaylistDialog(it) { addFor = null } }
}

@Composable
fun DetailScreen(s: Settings, c: Shelf, onBack: () -> Unit) {
    SongList(s, c.songs) {
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.c1.copy(alpha = 0.9f), Color.Transparent)))) {
            Column(Modifier.statusBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth()) {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White) }
                }
                Artwork(c.songs.first(), Modifier.size(200.dp).shadowCompat(), 500, s.roundArt)
                Spacer(Modifier.height(16.dp))
                Text(c.title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
                if (c.subtitle.isNotBlank()) Text(c.subtitle, color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ Player.play(c.songs, 0) }) {
                        Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text(tr("Play", "تشغيل", "شغّل"))
                    }
                    FilledTonalButton({ Player.play(c.songs.shuffled(), 0) }) {
                        Icon(Icons.Rounded.Shuffle, null); Spacer(Modifier.width(6.dp)); Text(tr("Shuffle", "عشوائي", "عشوائي"))
                    }
                }
            }
        }
    }
}

fun Modifier.shadowCompat(): Modifier = this.shadow(20.dp, RoundedCornerShape(14.dp))

@Composable
fun SearchTab(s: Settings) {
    var q by remember { mutableStateOf("") }
    val res = remember(q, Library.songs) {
        if (q.isBlank()) emptyList() else Library.songs.filter { it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true) }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(tr("Search", "بحث", "بحث"), Modifier.padding(start = Space.margin, top = Space.xl, bottom = Space.m), style = MaterialTheme.typography.displayMedium)
        OutlinedTextField(
            q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            placeholder = { Text(tr("Songs, artists, albums", "أغاني، فنانون، ألبومات", "أغاني، فنانين، ألبومات")) },
            shape = RoundedCornerShape(Radius.feature),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color.Transparent, focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                unfocusedContainerColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f), focusedContainerColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f),
            ),
        )
        Spacer(Modifier.height(8.dp))
        if (q.isBlank()) {
            val albums = remember(Library.songs) { Library.songs.groupBy { it.album }.entries.toList().take(40) }
            LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(Space.margin), horizontalArrangement = Arrangement.spacedBy(Space.l), verticalArrangement = Arrangement.spacedBy(Space.l)) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) { Text(tr("Browse albums", "تصفح الألبومات", "تصفح الألبومات").uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(albums.size) { i ->
                    val e = albums[i]
                    Column(Modifier.clickable { Player.play(e.value, 0) }) {
                        Artwork(e.value.first(), Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(Radius.feature)), 400, false)
                        Spacer(Modifier.height(Space.s))
                        Text(e.key, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(e.value.first().artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else if (res.isEmpty()) {
            EmptyState(AI.Search, tr("Nothing found", "لا توجد نتائج", "ملقيناش حاجة"), tr("Try a different title, artist or album.", "جرّب عنوانا أو فنانا أو ألبوما آخر.", "جرّب اسم أغنية أو فنان أو ألبوم تاني."), Modifier.padding(top = 40.dp))
        } else SongList(s, res)
    }
}

@Composable
fun LibraryTab(s: Settings, onOpen: (Shelf) -> Unit) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var sortMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sorted = remember(Library.songs, s.sort) { Library.songs.sorted(s.sort) }
    val sortNames = listOf(tr("Title", "العنوان", "العنوان"), tr("Artist", "الفنان", "الفنان"), tr("Album", "الألبوم", "الألبوم"), tr("Recently added", "المضاف حديثا", "اللي اتضاف جديد"), tr("Longest", "الأطول", "الأطول"))
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Your Library", "مكتبتك", "مكتبتك"), Modifier.weight(1f), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Box {
                IconButton({ sortMenu = true }) { Icon(Icons.Rounded.SwapVert, null) }
                DropdownMenu(sortMenu, { sortMenu = false }) {
                    sortNames.forEachIndexed { i, n ->
                        DropdownMenuItem({ Text(n) }, { sortMenu = false; scope.launch { Prefs.setSort(i) } },
                            leadingIcon = { if (s.sort == i) Icon(Icons.Rounded.Check, null) })
                    }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextTabs(listOf(tr("Playlists", "القوائم", "القوائم"), tr("Songs", "الأغاني", "الأغاني"), tr("Albums", "الألبومات", "الألبومات"), tr("Artists", "الفنانون", "الفنانين")), tab, { tab = it }, Modifier.padding(vertical = 4.dp))
        }
        when (tab) {
            0 -> PlaylistsPane(s) { onOpen(Shelf("", "", emptyList(), Color.Transparent, Color.Transparent, it)) }
            1 -> SongList(s, sorted) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ Player.play(sorted, 0) }, Modifier.weight(1f)) { Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text(tr("Play", "تشغيل", "شغّل"), maxLines = 1, softWrap = false) }
                    FilledTonalButton({ Player.play(sorted.shuffled(), 0) }, Modifier.weight(1f)) { Icon(Icons.Rounded.Shuffle, null); Spacer(Modifier.width(6.dp)); Text(tr("Shuffle", "عشوائي", "عشوائي"), maxLines = 1, softWrap = false) }
                }
            }
            2 -> {
                val albums = remember(sorted) { sorted.groupBy { it.album }.entries.toList() }
                LazyVerticalGrid(
                    GridCells.Fixed(s.gridColumns), contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(albums.size) { i ->
                        val e = albums[i]
                        val g = Mixes.gradients[i % 6]
                        Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                            onOpen(Shelf(e.key, e.value.first().artist, e.value, g.first, g.second))
                        }) {
                            Artwork(e.value.first(), Modifier.fillMaxWidth().aspectRatio(1f), 400, s.roundArt)
                            Spacer(Modifier.height(6.dp))
                            Text(e.key, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text("${e.value.first().artist} · ${e.value.size}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            else -> {
                val artists = remember(sorted) { sorted.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() } }
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(artists.size) { i ->
                        val e = artists[i]
                        val g = Mixes.gradients[i % 6]
                        ListItem(
                            headlineContent = { Text(e.key, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(tr("${e.value.size} songs", "${e.value.size} أغنية", "${e.value.size} أغنية")) },
                            leadingContent = { Box(Modifier.size(56.dp).clip(CircleShape)) { Artwork(e.value.first(), Modifier.fillMaxSize(), 128, false) } },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onOpen(Shelf(e.key, songsLabel(ctx, e.value.size), e.value, g.first, g.second)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiniPlayer(s: Settings, onOpen: () -> Unit) {
    val song = Player.current ?: return
    val tint by rememberArtColor(song, MaterialTheme.colorScheme.surfaceVariant)
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(song.id) { while (true) { pos = Player.position(); kotlinx.coroutines.delay(500) } }
    val dur = Player.durationMs.coerceAtLeast(1L)
    val shape = RoundedCornerShape(14.dp)
    val bg = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surfaceVariant, tint, 0.22f)
    val fg = MaterialTheme.colorScheme.onBackground
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).shadow(8.dp, shape).clip(shape)
            .background(bg).clickable(onClick = onOpen)
            .pointerInput(song.id) {
                var dx = 0f
                detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = {
                    if (dx < -120f) Player.next() else if (dx > 120f) Player.previous()
                }) { _, d -> dx += d }
            }
    ) {
        Row(Modifier.padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(song, Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)), 128, false)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = fg)
                Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LikeButton(song.id, MaterialTheme.colorScheme.primary, 22)
            IconPill(if (Player.isPlaying) AI.Pause else AI.Play, { Player.toggle() }, tint = fg, size = 28.dp, box = 46.dp)
            IconPill(AI.Next, { Player.next() }, tint = fg, size = 26.dp, box = 44.dp)
        }
        Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp, vertical = 4.dp).fillMaxWidth().height(2.dp).clip(RoundedCornerShape(2.dp)).background(fg.copy(alpha = 0.12f))) {
            Box(Modifier.fillMaxWidth((pos.toFloat() / dur).coerceIn(0f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
        }
    }
}

private class Feat(val label: String, val title: String, val sub: String, val art: Song, val onClick: () -> Unit)

@Composable
private fun FeatCard(f: Feat, width: androidx.compose.ui.unit.Dp) {
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.width(width).height(width * 1.12f).clip(shape).pressable(f.onClick)) {
        Artwork(f.art, Modifier.fillMaxSize(), 700, false)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xE6000000))))
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            Text(f.label, color = Color.White.copy(alpha = 0.78f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(f.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp, lineHeight = 28.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(f.sub, color = Color.White.copy(alpha = 0.78f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RecentRow(song: Song, s: Settings, onPlay: () -> Unit) {
    val playing = Player.current?.id == song.id
    var menu by remember { mutableStateOf(false) }
    val rowCtx = LocalContext.current
    val noSpotifyMsg = tr("Spotify is not installed", "سبوتيفاي مش متسطب", "سبوتيفاي مش متسطب")
    val shareTitle = tr("Share track", "شارك الأغنية", "شير الأغنية")
    Box {
        Row(Modifier.fillMaxWidth().pressable(onPlay).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(song, Modifier.size(58.dp).clip(RoundedCornerShape(Radius.art)), 160, false)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground)
                Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconPill(AI.More, { menu = true }, tint = MaterialTheme.colorScheme.onSurfaceVariant, box = 40.dp, size = 20.dp)
        }
        DropdownMenu(menu, { menu = false }, Modifier.align(Alignment.TopEnd)) {
            DropdownMenuItem({ Text(tr("Open in Spotify", "افتح في سبوتيفاي", "افتح في سبوتيفاي")) }, { menu = false; SpotifyBridge.openSong(rowCtx, song, noSpotifyMsg) }, leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) })
            DropdownMenuItem({ Text(tr("Share track", "شارك الأغنية", "شير الأغنية")) }, { menu = false; SpotifyBridge.shareSong(rowCtx, song, shareTitle) }, leadingIcon = { Icon(Icons.Rounded.Share, null) })
        }
    }
}

@Composable
fun AriaNavBar(tab: Int, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
        val items = listOf(
            Triple(tr("Home", "الرئيسية", "الرئيسية"), Icons.Rounded.Home, 0),
            Triple(tr("Search", "بحث", "بحث"), Icons.Rounded.Search, 1),
            Triple(tr("Library", "المكتبة", "مكتبتي"), Icons.Rounded.LibraryMusic, 2),
            Triple(tr("Settings", "الإعدادات", "الإعدادات"), Icons.Rounded.Settings, 3),
        )
        items.forEach { (label, icon, i) ->
            NavigationBarItem(tab == i, { onSelect(i) }, icon = { Icon(icon, null) }, label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
        }
    }
}

fun songsLabel(ctx: android.content.Context, n: Int) = tr0(ctx, "$n songs", "$n أغنية")
