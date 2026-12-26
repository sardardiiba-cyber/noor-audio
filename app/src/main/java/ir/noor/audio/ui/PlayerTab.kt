package ir.noor.audio.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.noor.audio.R
import ir.noor.audio.core.Format
import ir.noor.audio.data.LocalTrack
import ir.noor.audio.ui.theme.Noor
import java.util.Calendar

@Composable
fun PlayerTab(viewModel: NoorViewModel, onSettings: () -> Unit) {
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val player by viewModel.player.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var onlyFavorites by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var toRemove by remember { mutableStateOf<LocalTrack?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var playlistName by rememberSaveable { mutableStateOf("") }
    var selectedPlaylistTracks by remember { mutableStateOf<Set<String>>(emptySet()) }
    var editingPlaylistId by remember { mutableStateOf<String?>(null) }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) viewModel.addFiles(it)
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        if (it != null) viewModel.addFolder(it)
    }

    val all = tracks.orEmpty()
    val visible = remember(all, favorites, query, onlyFavorites, sort) {
        val key = Format.searchKey(query)
        val filtered = all.filter {
            (!onlyFavorites || it.uri in favorites) &&
                (key.isEmpty() || Format.searchKey("${it.title} ${it.artist}").contains(key))
        }
        when (sort) {
            1 -> filtered.sortedBy { Format.searchKey(it.title) }
            2 -> filtered.sortedByDescending { it.addedAt }
            else -> filtered
        }
    }
    val queue = remember(visible) { visible.map { it.toQueueItem() } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { Hero(onSettings) }
        item {
            SectionTitle("فهرست‌های پخش من", Modifier.padding(horizontal = 16.dp)) {
                IconButton(onClick = { selectedPlaylistTracks = visible.map { it.uri }.toSet(); showCreatePlaylist = true }, enabled = visible.isNotEmpty()) {
                    Icon(Icons.Rounded.QueueMusic, "ساخت فهرست پخش", tint = Noor.colors.gold)
                }
            }
        }
        items(playlists, key = { "playlist-${it.id}" }) { playlist ->
            NoorCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.QueueMusic, null, tint = Noor.colors.gold, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(playlist.name, style = MaterialTheme.typography.titleSmall, color = Noor.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${Format.number(playlist.trackUris.size)} فایل صوتی", style = MaterialTheme.typography.bodySmall, color = Noor.colors.textMuted)
                    }
                    IconButton(onClick = { viewModel.playPlaylist(playlist) }) {
                        Icon(Icons.Rounded.PlayArrow, "پخش فهرست", tint = Noor.colors.gold)
                    }
                    IconButton(onClick = {
                        editingPlaylistId = playlist.id
                        playlistName = playlist.name
                        selectedPlaylistTracks = playlist.trackUris.toSet()
                        showCreatePlaylist = true
                    }) {
                        Icon(Icons.Rounded.Edit, "ویرایش فهرست", tint = Noor.colors.textMuted)
                    }
                    IconButton(onClick = { viewModel.deletePlaylist(playlist.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, "حذف فهرست", tint = Noor.colors.textMuted)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GoldButton("افزودن فایل", { pickFiles.launch(arrayOf("audio/*")) }, Modifier.weight(1f), Icons.Rounded.NoteAdd)
                LineButton("افزودن پوشه", { pickFolder.launch(null) }, Modifier.weight(1f), Icons.Rounded.CreateNewFolder)
            }
        }
        if (viewModel.importing) {
            item {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    NoorLoader(size = 22.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("در حال خواندن فایل‌ها…", color = Noor.colors.textMuted)
                }
            }
        }
        if (all.isNotEmpty()) {
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SearchField(query, { query = it }, "جست‌وجو در فایل‌های من")
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("همه ${Format.number(all.size)}", !onlyFavorites) { onlyFavorites = false }
                        Chip("علاقه‌مندی‌ها", onlyFavorites) { onlyFavorites = true }
                        Chip(listOf("ترتیب افزودن", "الفبا", "تازه‌ترین")[sort], false) { sort = (sort + 1) % 3 }
                    }
                    SectionTitle("فهرست پخش") {
                        IconButton(onClick = { viewModel.player.playQueue(queue, 0, shuffle = false) }, enabled = queue.isNotEmpty()) {
                            Icon(Icons.Rounded.PlayArrow, "پخش همه", tint = Noor.colors.gold)
                        }
                        IconButton(
                            onClick = { viewModel.player.playQueue(queue, queue.indices.random(), shuffle = true) },
                            enabled = queue.isNotEmpty()
                        ) { Icon(Icons.Rounded.Shuffle, "پخش تصادفی", tint = Noor.colors.gold) }
                    }
                }
            }
        }
        items(visible, key = { it.uri }) { track ->
            val current = player.current?.mediaId == track.uri
            TrackRow(
                track = track,
                current = current,
                playing = current && player.isPlaying,
                favorite = track.uri in favorites,
                onClick = {
                    if (current) viewModel.player.togglePlayPause()
                    else viewModel.player.playQueue(queue, visible.indexOf(track))
                },
                onFavorite = { viewModel.toggleFavorite(track.uri) },
                onPlayNext = { viewModel.player.playNext(track.toQueueItem()) },
                onAddToQueue = { viewModel.player.addToQueue(track.toQueueItem()) },
                onRemove = { toRemove = track }
            )
        }
        if (tracks == null) {
            item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { NoorLoader() } }
        } else if (visible.isEmpty()) {
            item {
                if (all.isEmpty()) {
                    EmptyState(
                        Icons.Rounded.LibraryMusic,
                        "فهرست شما خالی است",
                        "فایل‌ها یا یک پوشهٔ صوتی را از حافظهٔ گوشی اضافه کنید. بدون اینترنت هم پخش می‌شوند."
                    )
                } else {
                    EmptyState(Icons.Rounded.MusicNote, "نتیجه‌ای پیدا نشد", "عبارت یا صافی دیگری را امتحان کنید.")
                }
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false; editingPlaylistId = null; playlistName = "" },
            title = { Text(if (editingPlaylistId == null) "ساخت فهرست پخش" else "ویرایش فهرست پخش") },
            text = {
                Column {
                    Text(
                        if (editingPlaylistId == null) {
                            "آهنگ‌های موردنظرت را انتخاب کن تا یک فهرست پخش تازه ساخته شود."
                        } else {
                            "در حالت ویرایش، انتخاب‌های فعلی جایگزین محتوای قبلی فهرست می‌شوند."
                        }
                    )
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState())
                    ) {
                        all.forEach { track ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = track.uri in selectedPlaylistTracks,
                                    onCheckedChange = { checked ->
                                        selectedPlaylistTracks = if (checked) selectedPlaylistTracks + track.uri
                                        else selectedPlaylistTracks - track.uri
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(track.title, color = Noor.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (track.artist.isNotBlank()) Text(track.artist, color = Noor.colors.textMuted, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        val missing = selectedPlaylistTracks.filter { uri -> all.none { it.uri == uri } }
                        if (editingPlaylistId != null && missing.isNotEmpty()) {
                            Text(
                                "این فایل‌ها فعلاً در کتابخانه پیدا نمی‌شوند؛ می‌توانی آن‌ها را از فهرست کنار بگذاری:",
                                color = Noor.colors.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 8.dp, start = 8.dp, end = 8.dp)
                            )
                            missing.forEachIndexed { index, uri ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = uri in selectedPlaylistTracks,
                                        onCheckedChange = { checked ->
                                            selectedPlaylistTracks = if (checked) selectedPlaylistTracks + uri
                                            else selectedPlaylistTracks - uri
                                        }
                                    )
                                    Text(
                                        "فایل در دسترس نیست (${index + 1})",
                                        color = Noor.colors.textMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = playlistName,
                        onValueChange = { playlistName = it.take(60) },
                        singleLine = true,
                        label = { Text("نام فهرست") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = (
                            all.filter { it.uri in selectedPlaylistTracks }.map { it.uri } +
                                selectedPlaylistTracks.filter { uri -> all.none { it.uri == uri } }
                            ).distinct()
                        editingPlaylistId?.let { viewModel.updatePlaylist(it, playlistName, chosen) }
                            ?: viewModel.createPlaylist(playlistName, chosen)
                        playlistName = ""
                        editingPlaylistId = null
                        showCreatePlaylist = false
                    },
                    enabled = playlistName.isNotBlank() && selectedPlaylistTracks.isNotEmpty()
                ) { Text(if (editingPlaylistId == null) "ساخت" else "ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false; editingPlaylistId = null; playlistName = "" }) { Text("انصراف") }
            },
            containerColor = Noor.colors.surface,
            titleContentColor = Noor.colors.text,
            textContentColor = Noor.colors.textMuted
        )
    }

    toRemove?.let { track ->
        ConfirmDialog(
            title = "حذف از فهرست",
            body = "«${track.title}» فقط از فهرست نور حذف می‌شود و فایل روی گوشی باقی می‌ماند.",
            confirm = "حذف",
            onConfirm = { viewModel.removeTrack(track) },
            onDismiss = { toRemove = null }
        )
    }
}

@Composable
private fun Hero(onSettings: () -> Unit) {
    val c = Noor.colors
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 4..10 -> "صبحتان بخیر"
        in 11..15 -> "روزتان بخیر"
        in 16..19 -> "عصرتان بخیر"
        else -> "شبتان بخیر"
    }
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(176.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.emerald.copy(alpha = if (c.isDark) .55f else .16f), c.surface)))
            .starLattice(c.gold.copy(alpha = .09f), 52.dp)
            .border(1.dp, c.gold.copy(alpha = .35f), shape)
    ) {
        IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
            Icon(Icons.Rounded.Settings, "تنظیمات", tint = c.gold)
        }
        Column(Modifier.fillMaxWidth().align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.ic_noor_word), "نور",
                colorFilter = ColorFilter.tint(c.gold),
                modifier = Modifier.size(96.dp)
            )
            StarDivider(Modifier.width(170.dp))
            Text(greeting, style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun TrackRow(
    track: LocalTrack,
    current: Boolean,
    playing: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onRemove: () -> Unit
) {
    val c = Noor.colors
    var menu by remember { mutableStateOf(false) }
    NoorCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), onClick = onClick, highlighted = current) {
        Row(Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(track.artworkUri, Icons.Rounded.MusicNote, 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.titleSmall, color = if (current) c.gold else c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (current) PlayingBars(playing, Modifier.padding(end = 4.dp))
                    Text(
                        listOf(track.artist, if (track.durationMs > 0) Format.time(track.durationMs) else "")
                            .filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    "علاقه‌مندی",
                    tint = if (favorite) c.gold else c.textMuted
                )
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "گزینه‌ها", tint = c.textMuted) }
                DropdownMenu(menu, { menu = false }, containerColor = c.surfaceHigh) {
                    DropdownMenuItem({ Text("پخش بعدی") }, { menu = false; onPlayNext() })
                    DropdownMenuItem({ Text("افزودن به صف پخش") }, { menu = false; onAddToQueue() })
                    DropdownMenuItem({ Text("حذف از فهرست", color = c.danger) }, { menu = false; onRemove() })
                }
            }
        }
    }
}
