package ir.noor.audio.ui

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.min
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import ir.noor.audio.R
import ir.noor.audio.core.Format
import ir.noor.audio.player.PlayerUiState
import ir.noor.audio.player.SleepTimer
import ir.noor.audio.ui.theme.Noor
import kotlinx.coroutines.delay

private enum class Sheet { NONE, SPEED, SLEEP, QUEUE }

@Composable
fun NowPlayingScreen(viewModel: NoorViewModel, onClose: () -> Unit) {
    val state by viewModel.player.state.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val timer by SleepTimer.state.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf(Sheet.NONE) }
    val c = Noor.colors
    val item = state.current

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.emerald.copy(alpha = if (c.isDark) .45f else .14f), c.night, c.night)))
            .background(Brush.verticalGradient(listOf(c.night.copy(alpha = 0f), c.night.copy(alpha = .2f))))
            .starLattice(c.gold.copy(alpha = .045f))
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val artWidth = min(maxWidth * 0.72f, maxHeight * 0.34f)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "بستن", tint = c.gold) }
                    Text("در حال پخش", style = MaterialTheme.typography.titleMedium, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    IconButton(onClick = { sheet = Sheet.QUEUE }) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "صف پخش", tint = c.gold) }
                }

                if (item == null) {
                    EmptyState(Icons.Rounded.PlayArrow, "چیزی در حال پخش نیست", "یک فایل صوتی را از فهرست انتخاب کنید.")
                } else {
                    Artwork(item.artworkUri, state.isPlaying, Modifier.padding(vertical = 10.dp).size(artWidth, artWidth * 1.18f))
                    Text(item.title, style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (item.artist.isNotBlank()) {
                        Text(item.artist, style = MaterialTheme.typography.bodyMedium, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    state.error?.let { Banner(Icons.Rounded.Close, it, Modifier.padding(top = 10.dp), isError = true, action = "تلاش دوباره", onAction = viewModel.player::togglePlayPause) }
                    if (state.buffering) Text("در حال دریافت…", style = MaterialTheme.typography.bodySmall, color = c.gold)
                    SeekBar(viewModel)
                    Transport(viewModel, state)
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(Icons.Rounded.Speed, "سرعت ${Format.speed(state.speed)}", state.speed != 1f, Modifier.weight(1f)) { sheet = Sheet.SPEED }
                        Pill(Icons.Rounded.Bedtime, sleepLabel(timer), timer != SleepTimer.State.Off, Modifier.weight(1f)) { sheet = Sheet.SLEEP }
                        val liked = item.mediaId in favorites
                        Pill(
                            if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            "علاقه‌مندی", liked, Modifier.weight(1f)
                        ) { viewModel.toggleFavorite(item.mediaId) }
                    }
                }
            }
        }
    }

    when (sheet) {
        Sheet.SPEED -> OptionsSheet("سرعت پخش", { sheet = Sheet.NONE }) {
            listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                SheetRow(Format.speed(speed), state.speed == speed) {
                    viewModel.player.setSpeed(speed)
                    sheet = Sheet.NONE
                }
            }
        }
        Sheet.SLEEP -> OptionsSheet("تایمر خواب", { sheet = Sheet.NONE }) {
            listOf(15, 30, 45, 60).forEach { minutes ->
                SheetRow("${Format.number(minutes)} دقیقه", false) {
                    SleepTimer.startMinutes(minutes)
                    sheet = Sheet.NONE
                }
            }
            SheetRow("پایان همین صوت", timer == SleepTimer.State.EndOfTrack) {
                SleepTimer.endOfTrack()
                sheet = Sheet.NONE
            }
            if (timer != SleepTimer.State.Off) {
                SheetRow("خاموش کردن تایمر", false) {
                    SleepTimer.cancel()
                    sheet = Sheet.NONE
                }
            }
        }
        Sheet.QUEUE -> QueueSheet(viewModel, state) { sheet = Sheet.NONE }
        Sheet.NONE -> Unit
    }
}

@Composable
private fun sleepLabel(timer: SleepTimer.State): String {
    val text by produceState("تایمر خواب", timer) {
        when (timer) {
            SleepTimer.State.Off -> value = "تایمر خواب"
            SleepTimer.State.EndOfTrack -> value = "پایان صوت"
            is SleepTimer.State.Countdown -> while (true) {
                value = Format.time((timer.endsAtElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                delay(1_000)
            }
        }
    }
    return text
}

@Composable
private fun Artwork(uri: String, playing: Boolean, modifier: Modifier) {
    val c = Noor.colors
    val shape = ArchShape()
    Box(
        modifier.shadow(18.dp, shape, ambientColor = c.gold, spotColor = c.gold)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.emerald.copy(alpha = if (c.isDark) .8f else .2f), c.surface)))
            .border(1.5.dp, c.gold.copy(alpha = .7f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (uri.isNotBlank()) {
            AsyncImage(uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Medallion(Modifier.fillMaxSize().padding(22.dp), spinning = playing)
            Image(
                painterResource(R.drawable.ic_noor_word), null,
                colorFilter = ColorFilter.tint(c.gold),
                modifier = Modifier.fillMaxSize(0.34f)
            )
        }
    }
}

@Composable
private fun SeekBar(viewModel: NoorViewModel) {
    val progress by viewModel.player.progress.collectAsStateWithLifecycle()
    var drag by remember { mutableStateOf<Float?>(null) }
    val c = Noor.colors
    val duration = progress.durationMs.toFloat()
    val value = drag ?: progress.positionMs.toFloat().coerceIn(0f, duration.coerceAtLeast(0f))
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Slider(
                value = value,
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    drag?.let { viewModel.player.seekTo(it.toLong()) }
                    drag = null
                },
                enabled = duration > 0f,
                valueRange = 0f..duration.coerceAtLeast(1f),
                colors = SliderDefaults.colors(thumbColor = c.gold, activeTrackColor = c.gold, inactiveTrackColor = c.surfaceHigh)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(Format.time(value.toLong()), style = MaterialTheme.typography.labelMedium, color = c.textMuted)
                val remaining = if (duration > 0f) "−" + Format.time((duration - value).toLong()) else "--:--"
                Text(remaining, style = MaterialTheme.typography.labelMedium, color = c.textMuted)
            }
        }
    }
}

@Composable
private fun Transport(viewModel: NoorViewModel, state: PlayerUiState) {
    val c = Noor.colors
    val player = viewModel.player
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = player::toggleShuffle) {
                Icon(Icons.Rounded.Shuffle, "پخش تصادفی", tint = if (state.shuffle) c.gold else c.textMuted)
            }
            IconButton(onClick = player::previous) { Icon(Icons.Rounded.SkipPrevious, "قبلی", tint = c.text, modifier = Modifier.size(30.dp)) }
            IconButton(onClick = player::seekBack) { Icon(Icons.Rounded.Replay10, "ده ثانیه عقب", tint = c.text) }
            Box(
                Modifier.size(70.dp)
                    .shadow(14.dp, CircleShape, ambientColor = c.gold, spotColor = c.gold)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(c.goldSoft.takeIf { c.isDark } ?: c.goldDeep, c.gold)))
                    .clickable(onClick = player::togglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (state.showPause) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (state.showPause) "توقف" else "پخش",
                    tint = c.onGold,
                    modifier = Modifier.size(40.dp)
                )
            }
            IconButton(onClick = player::seekForward) { Icon(Icons.Rounded.Forward10, "ده ثانیه جلو", tint = c.text) }
            IconButton(onClick = player::next) { Icon(Icons.Rounded.SkipNext, "بعدی", tint = c.text, modifier = Modifier.size(30.dp)) }
            IconButton(onClick = player::cycleRepeat) {
                Icon(
                    if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    "تکرار",
                    tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) c.textMuted else c.gold
                )
            }
        }
    }
}

@Composable
private fun Pill(icon: ImageVector, label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Noor.colors
    NoorCard(modifier, onClick = onClick, highlighted = active) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = if (active) c.gold else c.textMuted)
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) c.gold else c.textMuted, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionsSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Noor.colors.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            SectionTitle(title)
            content()
        }
    }
}

@Composable
private fun SheetRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = Noor.colors
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        color = if (selected) c.gold else c.text,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(CardShape).clickable(onClick = onClick).padding(vertical = 12.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(viewModel: NoorViewModel, state: PlayerUiState, onDismiss: () -> Unit) {
    val c = Noor.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        SectionTitle("صف پخش (${Format.number(state.queue.size)})", Modifier.padding(horizontal = 16.dp))
        LazyColumn(Modifier.heightIn(max = 480.dp).padding(bottom = 16.dp)) {
            itemsIndexed(state.queue) { i, entry ->
                val current = i == state.index
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (current) c.surfaceHigh else c.surface)
                        .clickable { viewModel.player.playAt(i) }
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(entry.title, color = if (current) c.gold else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.player.move(i, i - 1) }, enabled = i > 0) {
                        Icon(Icons.Rounded.KeyboardArrowUp, "بالا", tint = c.textMuted)
                    }
                    IconButton(onClick = { viewModel.player.move(i, i + 1) }, enabled = i < state.queue.lastIndex) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "پایین", tint = c.textMuted)
                    }
                    IconButton(onClick = { viewModel.player.removeAt(i) }) { Icon(Icons.Rounded.Close, "حذف از صف", tint = c.textMuted) }
                }
            }
        }
    }
}
