package com.aria.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

fun fmt(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(t / 60, t % 60)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(s: Settings, perm: Boolean, onSettings: () -> Unit, onOpenNow: () -> Unit, onGrant: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var filterType by remember { mutableIntStateOf(0) } // 0 none, 1 album, 2 artist
    var filterValue by remember { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val all = Library.songs
    val base = remember(all, s.sort) { all.sorted(s.sort) }
    val shown = remember(base, query, filterType, filterValue) {
        base.filter {
            (filterType == 0 || (filterType == 1 && it.album == filterValue) || (filterType == 2 && it.artist == filterValue)) &&
                (query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true))
        }
    }
    val sortNames = listOf(tr("Title", "العنوان"), tr("Artist", "الفنان"), tr("Album", "الألبوم"), tr("Recently added", "المضاف حديثا"), tr("Longest", "الأطول"))

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    if (searching) OutlinedTextField(
                        query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(tr("Search songs, artists, albums", "ابحث عن أغنية أو فنان أو ألبوم")) },
                        shape = RoundedCornerShape(28.dp),
                    ) else if (filterType != 0) Text(filterValue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    else Text("Aria", fontSize = 26.sp)
                },
                navigationIcon = {
                    if (filterType != 0) IconButton({ filterType = 0 }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) }
                },
                actions = {
                    IconButton({ searching = !searching; if (!searching) query = "" }) {
                        Icon(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, null)
                    }
                    Box {
                        IconButton({ sortMenu = true }) { Icon(Icons.Rounded.Sort, null) }
                        DropdownMenu(sortMenu, { sortMenu = false }) {
                            sortNames.forEachIndexed { i, n ->
                                DropdownMenuItem(
                                    text = { Text(n) },
                                    leadingIcon = { if (s.sort == i) Icon(Icons.Rounded.Check, null) },
                                    onClick = { sortMenu = false; scope.launch { Prefs.setSort(i) } })
                            }
                        }
                    }
                    IconButton(onSettings) { Icon(Icons.Rounded.Settings, null) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = { if (Player.current != null) MiniPlayer(s, onOpenNow) },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            if (!perm) {
                Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tr("Aria needs access to your music files.", "يحتاج أريا إلى الوصول لملفات الموسيقى."), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(16.dp))
                    Button(onGrant) { Text(tr("Allow access", "السماح بالوصول")) }
                }
                return@Column
            }
            if (filterType == 0) {
                TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                    listOf(tr("Songs", "الأغاني"), tr("Albums", "الألبومات"), tr("Artists", "الفنانون")).forEachIndexed { i, n ->
                        Tab(tab == i, { tab = i }, text = { Text(n) })
                    }
                }
            }
            when {
                !Library.loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                all.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(tr("No music found on this device.", "لا توجد موسيقى على هذا الجهاز."))
                }
                filterType != 0 || tab == 0 -> SongList(s, shown, showShuffle = filterType == 0 && query.isBlank())
                tab == 1 -> {
                    val albums = remember(shown) { shown.groupBy { it.album } }
                    LazyVerticalGrid(
                        GridCells.Fixed(s.gridColumns), contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(albums.entries.toList()) { e ->
                            Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable { filterType = 1; filterValue = e.key }) {
                                Artwork(e.value.first(), Modifier.fillMaxWidth().aspectRatio(1f), 400, s.roundArt)
                                Spacer(Modifier.height(6.dp))
                                Text(e.key, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                Text("${e.value.first().artist} · ${e.value.size}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                else -> {
                    val artists = remember(shown) { shown.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() } }
                    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
                        items(artists.size) { i ->
                            val e = artists[i]
                            ListItem(
                                headlineContent = { Text(e.key, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(tr("${e.value.size} songs", "${e.value.size} أغنية", "${e.value.size} أغنية")) },
                                leadingContent = { if (s.artInLists) Artwork(e.value.first(), Modifier.size(52.dp), 128, s.roundArt) },
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                                modifier = Modifier.clickable { filterType = 2; filterValue = e.key },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SongList(s: Settings, list: List<Song>, showShuffle: Boolean) {
    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
        if (showShuffle && list.isNotEmpty()) item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button({ Player.play(list, 0) }, Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text(tr("Play", "تشغيل"))
                }
                FilledTonalButton({ Player.play(list.shuffled(), 0) }, Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Shuffle, null); Spacer(Modifier.width(6.dp)); Text(tr("Shuffle", "عشوائي"))
                }
            }
        }
        itemsIndexed(list, key = { _, it -> it.id }) { i, song ->
            val playing = Player.current?.id == song.id
            ListItem(
                headlineContent = {
                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground)
                },
                supportingContent = { Text("${song.artist} · ${song.album}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingContent = { if (s.artInLists) Artwork(song, Modifier.size(52.dp), 128, s.roundArt) },
                trailingContent = { Text(fmt(song.durationMs), style = MaterialTheme.typography.bodySmall) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                modifier = Modifier.clickable { Player.play(list, i) },
            )
        }
    }
}

@Composable
fun MiniPlayer(s: Settings, onOpen: () -> Unit) {
    val song = Player.current ?: return
    Surface(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onOpen),
        color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 4.dp,
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(song, Modifier.size(48.dp), 128, s.roundArt)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
            IconButton({ Player.previous() }) { Icon(Icons.Rounded.SkipPrevious, null) }
            FilledIconButton({ Player.toggle() }) { Icon(if (Player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null) }
            IconButton({ Player.next() }) { Icon(Icons.Rounded.SkipNext, null) }
        }
    }
}
