package ir.noor.audio.player

import android.content.ComponentName
import android.content.Context
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val connected: Boolean = false,
    val connectionFailed: Boolean = false,
    val queue: List<QueueItem> = emptyList(),
    val index: Int = 0,
    val current: QueueItem? = null,
    val isPlaying: Boolean = false,
    val showPause: Boolean = false,
    val buffering: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val speed: Float = 1f,
    val error: String? = null
)

data class Progress(val positionMs: Long = 0L, val durationMs: Long = 0L, val bufferedMs: Long = 0L)

/** UI-side handle to the playback service. Position updates are a separate flow to keep recomposition small. */
@OptIn(UnstableApi::class)
class PlayerConnection(context: Context, private val scope: CoroutineScope) {
    private val mutableState = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = mutableState.asStateFlow()
    private val mutableProgress = MutableStateFlow(Progress())
    val progress: StateFlow<Progress> = mutableProgress.asStateFlow()

    private var controller: MediaController? = null
    private val pending = mutableListOf<(MediaController) -> Unit>()
    private val future: ListenableFuture<MediaController> = MediaController.Builder(
        context,
        SessionToken(context, ComponentName(context, NoorPlaybackService::class.java))
    ).buildAsync()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
        }
    }

    init {
        future.addListener({
            runCatching { future.get() }
                .onSuccess { c ->
                    controller = c
                    c.addListener(listener)
                    publish(c)
                    pending.forEach { it(c) }
                    pending.clear()
                }
                .onFailure { mutableState.update { it.copy(connectionFailed = true) } }
        }, ContextCompat.getMainExecutor(context))

        scope.launch {
            while (isActive) {
                controller?.let(::publishProgress)
                delay(if (controller?.isPlaying == true) 400L else 1_000L)
            }
        }
    }

    private fun publishProgress(p: Player) {
        val duration = p.duration.takeIf { it > 0 } ?: 0L
        mutableProgress.value = Progress(
            positionMs = p.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            bufferedMs = p.bufferedPosition.coerceAtLeast(0L)
        )
    }

    private fun publish(p: Player) {
        val queue = (0 until p.mediaItemCount).map { p.getMediaItemAt(it).toQueueItem() }
        val index = p.currentMediaItemIndex
        mutableState.update {
            it.copy(
                connected = true,
                queue = queue,
                index = index,
                current = queue.getOrNull(index),
                isPlaying = p.isPlaying,
                showPause = !Util.shouldShowPlayButton(p),
                buffering = p.playbackState == Player.STATE_BUFFERING,
                shuffle = p.shuffleModeEnabled,
                repeatMode = p.repeatMode,
                speed = p.playbackParameters.speed,
                error = p.playerError?.let(::message)
            )
        }
        publishProgress(p)
    }

    private fun message(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
            "دسترسی به این فایل ممکن نیست. شاید جابه‌جا یا حذف شده باشد."
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            "اتصال اینترنت برقرار نیست. پس از اتصال دوباره تلاش کنید."
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            "فایل در سرور پیدا نشد یا در دسترس نیست."
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
            "این فایل صوتی قابل پخش نیست."
        else -> "پخش انجام نشد. دوباره تلاش کنید."
    }

    private fun run(action: (MediaController) -> Unit) {
        controller?.let(action) ?: pending.add(action)
    }

    fun playQueue(items: List<QueueItem>, startIndex: Int, shuffle: Boolean? = null) = run { c ->
        if (items.isEmpty()) return@run
        shuffle?.let { c.shuffleModeEnabled = it }
        c.setMediaItems(items.map { it.toMediaItem() }, startIndex.coerceIn(0, items.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun togglePlayPause() = run { c -> Util.handlePlayPauseButtonAction(c) }
    fun next() = run { it.seekToNext() }
    fun previous() = run { it.seekToPrevious() }
    fun seekBack() = run { it.seekBack() }
    fun seekForward() = run { it.seekForward() }
    fun seekTo(ms: Long) = run { it.seekTo(ms); publishProgress(it) }
    fun setSpeed(speed: Float) = run { it.setPlaybackSpeed(speed) }
    fun toggleShuffle() = run { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = run { c ->
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun playAt(index: Int) = run { c ->
        if (index in 0 until c.mediaItemCount) {
            c.seekTo(index, 0L)
            c.prepare()
            c.play()
        }
    }

    fun removeAt(index: Int) = run { c -> if (index in 0 until c.mediaItemCount) c.removeMediaItem(index) }

    fun move(from: Int, to: Int) = run { c ->
        if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount) c.moveMediaItem(from, to)
    }

    fun addToQueue(item: QueueItem) = run { c ->
        c.addMediaItem(item.toMediaItem())
        if (c.mediaItemCount == 1) c.prepare()
    }

    fun playNext(item: QueueItem) = run { c ->
        val at = if (c.mediaItemCount == 0) 0 else c.currentMediaItemIndex + 1
        c.addMediaItem(at, item.toMediaItem())
        if (c.mediaItemCount == 1) c.prepare()
    }

    /** Drops entries from the queue (e.g. a file removed from the library). */
    fun removeFromQueue(mediaId: String) = run { c ->
        for (i in c.mediaItemCount - 1 downTo 0) {
            if (c.getMediaItemAt(i).mediaId == mediaId) c.removeMediaItem(i)
        }
    }

    fun release() {
        controller?.removeListener(listener)
        MediaController.releaseFuture(future)
        controller = null
    }
}
