package ir.noor.audio

import android.net.Uri
import android.os.Bundle
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import org.json.JSONArray
import kotlinx.coroutines.delay

private val Forest = Color(0xFF102117)
private val ForestLight = Color(0xFF1D3828)
private val Gold = Color(0xFFC9A66B)
private val Cream = Color(0xFFF2E8D4)

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = SessionToken(this, ComponentName(this, NoorPlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { controller ->
                setContent { NoorApp(controller) }
            }.onFailure {
                setContent {
                    MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Forest)) {
                        Surface(color = Forest, modifier = Modifier.fillMaxSize()) {
                            Text("راه‌اندازی پخش‌کننده انجام نشد. برنامه را دوباره باز کنید.", color = Cream, modifier = Modifier.padding(24.dp))
                        }
                    }
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onDestroy()
    }
}

@Composable
private fun NoorApp(player: Player) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    val preferences = remember { context.getSharedPreferences("noor_library", android.content.Context.MODE_PRIVATE) }
    var tracks by remember {
        mutableStateOf(
            runCatching {
                val saved = preferences.getString("track_uris_ordered", null)
                if (saved != null) {
                    val array = JSONArray(saved)
                    (0 until array.length()).mapNotNull { index ->
                        runCatching { Uri.parse(array.getString(index)) }.getOrNull()
                    }
                } else {
                    preferences.getStringSet("track_uris", emptySet()).orEmpty()
                        .sorted().map { Uri.parse(it) }
                }
            }.getOrDefault(emptyList())
        )
    }
    var current by remember { mutableIntStateOf(preferences.getInt("current_index", -1)) }
    var playing by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("هنوز فایلی انتخاب نشده") }
    var duration by remember { mutableLongStateOf(0L) }
    var position by remember { mutableFloatStateOf(0f) }
    var favorites by remember { mutableStateOf(preferences.getStringSet("favorite_uris", emptySet()).orEmpty().toSet()) }
    var speedMenu by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(preferences.getFloat("playback_speed", 1f)) }
    var shuffleEnabled by remember { mutableStateOf(preferences.getBoolean("shuffle_enabled", false)) }
    var repeatMode by remember { mutableIntStateOf(preferences.getInt("repeat_mode", Player.REPEAT_MODE_OFF)) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var sleepDeadline by remember { mutableLongStateOf(0L) }

    LaunchedEffect(favorites) {
        preferences.edit().putStringSet("favorite_uris", favorites.toSet()).apply()
    }

    // Keep playback modes consistent with the saved controls after reopening the app.
    LaunchedEffect(player) {
        player.shuffleModeEnabled = shuffleEnabled
        player.repeatMode = repeatMode
        player.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(playbackSpeed, shuffleEnabled, repeatMode) {
        preferences.edit()
            .putFloat("playback_speed", playbackSpeed)
            .putBoolean("shuffle_enabled", shuffleEnabled)
            .putInt("repeat_mode", repeatMode)
            .apply()
    }

    // Pause playback when the selected sleep timer expires.
    LaunchedEffect(sleepDeadline) {
        if (sleepDeadline > 0L) {
            val remaining = (sleepDeadline - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(remaining)
            if (sleepDeadline > 0L && System.currentTimeMillis() >= sleepDeadline) {
                player.pause()
                sleepDeadline = 0L
            }
        }
    }

    // Persist the selected library and last item across app restarts.
    LaunchedEffect(tracks, current) {
        preferences.edit()
            .putString("track_uris_ordered", JSONArray(tracks.map { it.toString() }).toString())
            .remove("track_uris")
            .putInt("current_index", current)
            .apply()
    }

    // Restore the queue into the playback service when the app is opened again.
    LaunchedEffect(tracks) {
        if (tracks.isNotEmpty() && player.mediaItemCount == 0) {
            val safeIndex = current.coerceIn(0, tracks.lastIndex)
            player.setMediaItems(tracks.map { MediaItem.fromUri(it) }, safeIndex, 0L)
            player.prepare()
            current = safeIndex
            title = tracks[safeIndex].lastPathSegment ?: "فایل صوتی"
        }
    }

    LaunchedEffect(player) {
        while (true) {
            val total = player.duration.coerceAtLeast(0L)
            duration = total
            position = if (total > 0L) {
                (player.currentPosition.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            } else 0f
            delay(500)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { chosen ->
        val accepted = chosen.filter { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess
        }
        tracks = (tracks + accepted).distinct()
        if (current < 0 && tracks.isNotEmpty()) { current = 0; title = tracks[0].lastPathSegment ?: "فایل صوتی" }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(value: Boolean) { playing = value }
            override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                val transitionedUri = item?.localConfiguration?.uri
                if (transitionedUri != null && transitionedUri in tracks) {
                    current = tracks.indexOf(transitionedUri)
                }
                title = item?.mediaMetadata?.title?.toString()
                    ?: tracks.getOrNull(current)?.lastPathSegment
                    ?: "فایل صوتی"
            }
            override fun onPlaybackStateChanged(state: Int) { duration = player.duration.coerceAtLeast(0L) }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Gold, onPrimary = Forest, background = Forest, surface = ForestLight, onBackground = Cream, onSurface = Cream)) {
        Scaffold(containerColor = Forest, bottomBar = {
            NavigationBar(containerColor = Color(0xFF0B1710), contentColor = Cream) {
                NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Rounded.GraphicEq, null) }, label = { Text("پلیر گوشی") })
                NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Rounded.Wifi, null) }, label = { Text("دنیای نور") })
                NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Rounded.Download, null) }, label = { Text("دانلودها") })
            }
        }) { pad ->
            Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 18.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("NOOR", color = Gold, fontSize = 12.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Bold)
                        Text("نور", color = Cream, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("پلیر مستقل", color = Gold, fontSize = 11.sp)
                }
                when (tab) {
                    0 -> Column(Modifier.weight(1f)) {
                        Hero()
                        Text("پخش‌کنندهٔ شما", color = Gold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                        Surface(color = ForestLight, shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .25f))) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(116.dp).background(Brush.radialGradient(listOf(Color(0xFF476344), Forest)), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.MusicNote, null, tint = Gold, modifier = Modifier.size(58.dp))
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(title, color = Cream, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                Text("${tracks.size} فایل در کتابخانه", color = Cream.copy(alpha = .65f), fontSize = 11.sp)
                                if (duration > 0) Slider(value = position, onValueChange = { position = it }, onValueChangeFinished = { player.seekTo((position * duration).toLong()) }, valueRange = 0f..1f)
                                Button(onClick = { picker.launch(arrayOf("audio/*")) }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Forest)) {
                                    Icon(Icons.Rounded.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("افزودن فایل صوتی")
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { shuffleEnabled = !shuffleEnabled; player.shuffleModeEnabled = shuffleEnabled }) {
                                        Icon(Icons.Rounded.Shuffle, null, tint = if (shuffleEnabled) Gold else Cream)
                                    }
                                    IconButton(onClick = { player.seekTo((player.currentPosition - 15_000L).coerceAtLeast(0L)) }) { Icon(Icons.Rounded.Replay10, "۱۵ ثانیه عقب", tint = Cream) }
                                    IconButton(onClick = { if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() }) { Icon(Icons.Rounded.SkipPrevious, null, tint = Cream) }
                                    FilledIconButton(onClick = {
                                        if (tracks.isNotEmpty()) {
                                            val activeUri = player.currentMediaItem?.localConfiguration?.uri
                                            val localTrackIsActive = activeUri != null && tracks.contains(activeUri)
                                            if (!localTrackIsActive) {
                                                val safeIndex = current.coerceIn(0, tracks.lastIndex)
                                                player.setMediaItems(tracks.map { MediaItem.fromUri(it) }, safeIndex, 0L)
                                                player.prepare()
                                                player.play()
                                            } else if (player.isPlaying) {
                                                player.pause()
                                            } else {
                                                player.play()
                                            }
                                        }
                                    }, enabled = tracks.isNotEmpty(), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Gold, contentColor = Forest)) {
                                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                                    }
                                    IconButton(onClick = { if (player.hasNextMediaItem()) player.seekToNextMediaItem() }) { Icon(Icons.Rounded.SkipNext, null, tint = Cream) }
                                    IconButton(onClick = { player.seekTo((player.currentPosition + 15_000L).coerceAtMost(player.duration.coerceAtLeast(0L))) }) { Icon(Icons.Rounded.Forward10, "۱۵ ثانیه جلو", tint = Cream) }
                                    IconButton(onClick = {
                                        repeatMode = when (repeatMode) {
                                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                            else -> Player.REPEAT_MODE_OFF
                                        }
                                        player.repeatMode = repeatMode
                                    }) {
                                        Icon(Icons.Rounded.Repeat, null, tint = if (repeatMode == Player.REPEAT_MODE_OFF) Cream else Gold)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box {
                                        TextButton(onClick = { speedMenu = true }) { Text("${playbackSpeed}×", color = Gold) }
                                        DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                                            listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { rate ->
                                                DropdownMenuItem(text = { Text("${rate}×") }, onClick = {
                                                    playbackSpeed = rate
                                                    player.setPlaybackSpeed(rate)
                                                    speedMenu = false
                                                })
                                            }
                                        }
                                    }
                                    TextButton(onClick = { showSleepTimer = true }) {
                                        Icon(Icons.Rounded.Bedtime, null, tint = Gold)
                                        Text(if (sleepDeadline > 0L) "تایمر فعال" else "تایمر خواب", color = Gold)
                                    }
                                }
                            }
                        }
                        if (showSleepTimer) {
                            AlertDialog(
                                onDismissRequest = { showSleepTimer = false },
                                title = { Text("تایمر خواب", color = Cream) },
                                text = {
                                    Column {
                                        Text("پس از انتخاب زمان، پخش به‌صورت خودکار متوقف می‌شود.", color = Cream)
                                        listOf(15, 30, 45, 60).forEach { minutes ->
                                            TextButton(onClick = {
                                                sleepDeadline = System.currentTimeMillis() + minutes * 60_000L
                                                showSleepTimer = false
                                            }) { Text("$minutes دقیقه", color = Gold) }
                                        }
                                        TextButton(onClick = {
                                            sleepDeadline = 0L
                                            showSleepTimer = false
                                        }) { Text("لغو تایمر", color = Cream) }
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = { showSleepTimer = false }) { Text("بستن", color = Gold) }
                                },
                                containerColor = ForestLight
                            )
                        }
                        Text("کتابخانهٔ صوتی گوشی", color = Cream, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                        LazyColumn(Modifier.weight(1f)) {
                            itemsIndexed(tracks) { i, uri ->
                                Row(Modifier.fillMaxWidth().clickable {
                                    current = i
                                    player.setMediaItems(tracks.map { MediaItem.fromUri(it) }, i, 0L)
                                    player.prepare(); player.play()
                                }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AudioFile, null, tint = Gold)
                                    Spacer(Modifier.width(10.dp))
                                    Text(uri.lastPathSegment ?: "فایل صوتی ${i + 1}", color = Cream, modifier = Modifier.weight(1f), maxLines = 1)
                                    IconButton(onClick = {
                                        val key = uri.toString()
                                        favorites = if (key in favorites) favorites - key else favorites + key
                                    }) {
                                        Icon(
                                            if (uri.toString() in favorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = "علاقه‌مندی",
                                            tint = if (uri.toString() in favorites) Gold else Cream.copy(alpha = .65f)
                                        )
                                    }
                                    if (i == current) Icon(Icons.Rounded.GraphicEq, null, tint = Gold)
                                }
                                HorizontalDivider(color = Gold.copy(alpha = .15f))
                            }
                        }
                    }
                    1 -> NoorCatalogScreen(player)
                    else -> NoorDownloadsScreen()
                }
            }
        }
    }
}

@Composable
private fun Hero() {
    Surface(color = Color(0xFF14291D), shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .22f))) {
        Box(Modifier.fillMaxWidth().height(142.dp).background(Brush.horizontalGradient(listOf(Color(0xFF0E1D14), Color(0xFF203A29), Color(0xFF0E1D14))), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("۞", color = Gold, fontSize = 50.sp)
                Text("روایت روشنایی", color = Gold, fontSize = 11.sp, letterSpacing = 3.sp)
                Text("آرام · عمیق · ماندگار", color = Cream.copy(alpha = .65f), fontSize = 10.sp)
            }
        }
    }
}
