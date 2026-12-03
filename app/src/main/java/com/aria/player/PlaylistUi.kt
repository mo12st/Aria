package com.aria.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LikeButton(songId: Long, tint: Color = Color.Unspecified, size: Int = 24) {
    val liked = Playlists.liked.contains(songId)
    val sc by androidx.compose.animation.core.animateFloatAsState(if (liked) 1f else 0.92f, androidx.compose.animation.core.spring(0.35f, 400f), label = "like")
    IconPill(if (liked) AI.HeartFill else AI.Heart, { Playlists.toggleLike(songId) }, Modifier.graphicsLayer { scaleX = sc; scaleY = sc },
        tint = if (liked) Color(0xFFFF4D6D) else if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint, size = size.dp)
}

@Composable
fun AddToPlaylistDialog(songId: Long, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(Playlists.lists.isEmpty()) }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            if (creating) TextButton({ Playlists.create(name, songId); onDismiss() }) { Text(tr("Create", "إنشاء", "اعمل")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("Cancel", "إلغاء", "إلغاء")) } },
        title = { Text(tr("Add to playlist", "إضافة إلى قائمة", "ضيف لقائمة")) },
        text = {
            if (creating) OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(tr("Playlist name", "اسم القائمة", "اسم القائمة")) })
            else LazyColumn(Modifier.heightIn(max = 320.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().clickable { creating = true }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(12.dp))
                        Text(tr("New playlist", "قائمة جديدة", "قائمة جديدة"), fontWeight = FontWeight.SemiBold)
                    }
                }
                itemsIndexed(Playlists.lists.toList()) { _, p ->
                    val has = songId in p.ids
                    Row(Modifier.fillMaxWidth().clickable { Playlists.add(p.id, songId); onDismiss() }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.QueueMusic, null); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tr("${p.ids.size} songs", "${p.ids.size} أغنية", "${p.ids.size} أغنية"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (has) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
    )
}

@Composable
fun NewPlaylistDialog(onDismiss: () -> Unit, onCreated: (PL) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton({ onCreated(Playlists.create(name)); onDismiss() }) { Text(tr("Create", "إنشاء", "اعمل")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Cancel", "إلغاء", "إلغاء")) } },
        title = { Text(tr("New playlist", "قائمة جديدة", "قائمة جديدة")) },
        text = {
            OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(tr("Playlist name", "اسم القائمة", "اسم القائمة")) })
        },
    )
}

@Composable
fun PlaylistScreen(s: Settings, id: String, onBack: () -> Unit) {
    val isLiked = id == Playlists.LIKED
    val exists = isLiked || Playlists.lists.any { it.id == id }
    LaunchedEffect(exists) { if (!exists) onBack() }
    if (!exists) return
    val songs = Playlists.songs(id) // reads state lists, so edits recompose
    val title = if (isLiked) tr("Liked songs", "الأغاني المفضلة", "الأغاني اللي عجبتني") else Playlists.name(id) ?: ""
    var editing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf("") }
    val c1 = if (isLiked) Color(0xFFB0124A) else Mixes.gradients[Math.abs(id.hashCode()) % 6].first
    var addFor by remember { mutableStateOf<Long?>(null) }

    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c1.copy(alpha = 0.9f), Color.Transparent)))) {
                Column(Modifier.statusBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White) }
                        Spacer(Modifier.weight(1f))
                        if (songs.isNotEmpty() && !isLiked) IconButton({ editing = !editing }) {
                            Icon(if (editing) Icons.Rounded.Check else Icons.Rounded.Edit, null, tint = Color.White)
                        }
                        if (!isLiked) Box {
                            IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, null, tint = Color.White) }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem({ Text(tr("Rename", "إعادة تسمية", "غيّر الاسم")) }, { menu = false; dialog = "rename" }, leadingIcon = { Icon(Icons.Rounded.Edit, null) })
                                DropdownMenuItem({ Text(tr("Delete playlist", "حذف القائمة", "امسح القائمة")) }, { menu = false; dialog = "delete" }, leadingIcon = { Icon(Icons.Rounded.Delete, null) })
                            }
                        }
                    }
                    Box(Modifier.size(180.dp).shadow(20.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(c1, Color(0xFF1A1A22)))), contentAlignment = Alignment.Center) {
                        if (songs.isNotEmpty() && !isLiked) Artwork(songs.first(), Modifier.fillMaxSize(), 500, false)
                        else Icon(if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.QueueMusic, null, Modifier.size(72.dp), tint = Color.White)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
                    Text(tr("${songs.size} songs", "${songs.size} أغنية", "${songs.size} أغنية"), color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    if (songs.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button({ Player.play(songs, 0) }) { Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text(tr("Play", "تشغيل", "شغّل"), maxLines = 1, softWrap = false) }
                        FilledTonalButton({ Player.play(songs.shuffled(), 0) }) { Icon(Icons.Rounded.Shuffle, null); Spacer(Modifier.width(6.dp)); Text(tr("Shuffle", "عشوائي", "عشوائي"), maxLines = 1, softWrap = false) }
                    }
                }
            }
        }
        if (songs.isEmpty()) item {
            Text(
                if (isLiked) tr("Tap the heart on any song to save it here.", "اضغط على القلب في أي أغنية لتظهر هنا.", "دوس على القلب في أي أغنية وهتلاقيها هنا.")
                else tr("This playlist is empty. Add songs with the ⋮ menu or the playlist button in the player.", "القائمة فارغة. أضف أغاني من قائمة ⋮ أو من زر القوائم في المشغل.", "القائمة فاضية. ضيف أغاني من قائمة ⋮ أو من زرار القوائم في المشغل."),
                Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )
        }
        itemsIndexed(songs, key = { _, it -> it.id }) { i, song ->
            val playing = Player.current?.id == song.id
            ListItem(
                headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground) },
                supportingContent = { Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingContent = { if (s.artInLists) Artwork(song, Modifier.size(52.dp), 128, s.roundArt) },
                trailingContent = {
                    if (editing || isLiked) Row {
                        if (editing) {
                            IconButton({ Playlists.move(id, i, i - 1) }, enabled = i > 0) { Icon(Icons.Rounded.KeyboardArrowUp, null) }
                            IconButton({ Playlists.move(id, i, i + 1) }, enabled = i < songs.lastIndex) { Icon(Icons.Rounded.KeyboardArrowDown, null) }
                        }
                        IconButton({ Playlists.remove(id, song.id) }) { Icon(Icons.Rounded.RemoveCircleOutline, null, tint = MaterialTheme.colorScheme.error) }
                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                        LikeButton(song.id)
                        IconButton({ Playlists.remove(id, song.id) }) { Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.background(androidx.compose.animation.animateColorAsState(if (playing) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent, androidx.compose.animation.core.tween(300), label = "rowBg").value).clickable { Player.play(songs, i) },
            )
        }
    }
    when (dialog) {
        "rename" -> {
            var n by remember { mutableStateOf(Playlists.name(id) ?: "") }
            AlertDialog(
                onDismissRequest = { dialog = "" },
                confirmButton = { TextButton({ Playlists.rename(id, n); dialog = "" }) { Text(tr("Save", "حفظ", "احفظ")) } },
                dismissButton = { TextButton({ dialog = "" }) { Text(tr("Cancel", "إلغاء", "إلغاء")) } },
                title = { Text(tr("Rename playlist", "إعادة تسمية القائمة", "غيّر اسم القائمة")) },
                text = { OutlinedTextField(n, { n = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            )
        }
        "delete" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            confirmButton = { TextButton({ dialog = ""; Playlists.delete(id) }) { Text(tr("Delete", "حذف", "امسح"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ dialog = "" }) { Text(tr("Cancel", "إلغاء", "إلغاء")) } },
            title = { Text(tr("Delete this playlist?", "حذف هذه القائمة؟", "تمسح القائمة دي؟")) },
            text = { Text(tr("The songs stay on your device.", "تبقى الأغاني على جهازك.", "الأغاني هتفضل على موبايلك.")) },
        )
    }
}

@Composable
fun PlaylistsPane(s: Settings, onOpen: (String) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(Modifier.fillMaxWidth().clickable { creating = true }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(14.dp))
                Text(tr("New playlist", "قائمة جديدة", "قائمة جديدة"), fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clickable { onOpen(Playlists.LIKED) }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(listOf(Color(0xFFB0124A), Color(0xFF5B1FD0)))), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Favorite, null, tint = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(tr("Liked songs", "الأغاني المفضلة", "الأغاني اللي عجبتني"), fontWeight = FontWeight.SemiBold)
                    Text(tr("${Playlists.liked.size} songs", "${Playlists.liked.size} أغنية", "${Playlists.liked.size} أغنية"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        itemsIndexed(Playlists.lists.toList(), key = { _, p -> p.id }) { _, p ->
            val first = p.ids.firstNotNullOfOrNull { Library.byId[it] }
            Row(Modifier.fillMaxWidth().clickable { onOpen(p.id) }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                    if (first != null) Artwork(first, Modifier.fillMaxSize(), 128, false) else Icon(Icons.Rounded.QueueMusic, null)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(tr("${p.ids.size} songs", "${p.ids.size} أغنية", "${p.ids.size} أغنية"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (creating) NewPlaylistDialog({ creating = false }) { onOpen(it.id) }
}
