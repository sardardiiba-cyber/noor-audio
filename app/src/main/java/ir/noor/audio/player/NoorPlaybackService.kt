package ir.noor.audio.player

import android.app.PendingIntent
import android.content.Intent
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import ir.noor.audio.MainActivity
import ir.noor.audio.NoorApplication
import ir.noor.audio.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The only player in the app. It lives in a media-session foreground service, so audio
 * keeps playing with the screen off and is controllable from the notification,
 * lock screen, headset and car.
 */
@OptIn(UnstableApi::class)
class NoorPlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var store: PlaybackStore
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var positionSaver: Job? = null
    private var restored = false

    override fun onCreate() {
        super.onCreate()
        store = PlaybackStore(this)
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                /* handleAudioFocus = */ true // pauses for calls and other apps
            )
            .setHandleAudioBecomingNoisy(true) // pauses when headphones are unplugged
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(SEEK_STEP_MS)
            .setSeekForwardIncrementMs(SEEK_STEP_MS)
            .build()

        val openPlayer = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_PLAYER, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openPlayer)
            .setCallback(SessionCallback())
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(R.drawable.ic_stat_noor)
            }
        )

        player.addListener(PlayerEvents())
        restoreLastSession()
        observeSleepTimer()
    }

    private fun restoreLastSession() {
        scope.launch {
            val snapshot = store.load()
            // The UI may already have started something while we were reading.
            if (player.mediaItemCount == 0 && snapshot.queue.isNotEmpty()) {
                player.shuffleModeEnabled = snapshot.shuffle
                player.repeatMode = snapshot.repeatMode
                player.setPlaybackSpeed(snapshot.speed)
                val index = snapshot.index.coerceIn(0, snapshot.queue.lastIndex)
                player.setMediaItems(snapshot.queue.map { it.toMediaItem() }, index, snapshot.positionMs)
                // Local files are prepared so their length is known; online audio waits for "play".
                if (!snapshot.queue[index].uri.startsWith("http")) player.prepare()
            } else if (player.mediaItemCount == 0) {
                player.shuffleModeEnabled = snapshot.shuffle
                player.repeatMode = snapshot.repeatMode
                player.setPlaybackSpeed(snapshot.speed)
            }
            restored = true
        }
    }

    private fun snapshot() = PlaybackSnapshot(
        queue = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).toQueueItem() },
        index = player.currentMediaItemIndex,
        positionMs = player.currentPosition.coerceAtLeast(0L),
        shuffle = player.shuffleModeEnabled,
        repeatMode = player.repeatMode,
        speed = player.playbackParameters.speed
    )

    private fun persist() {
        if (!restored) return
        val current = snapshot()
        (application as NoorApplication).appScope.launch { store.save(current) }
    }

    private inner class PlayerEvents : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_POSITION_DISCONTINUITY,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED,
                    Player.EVENT_PLAYBACK_PARAMETERS_CHANGED
                )
            ) persist()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            positionSaver?.cancel()
            if (isPlaying) {
                positionSaver = scope.launch {
                    while (isActive) {
                        delay(5_000)
                        persist()
                    }
                }
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) SleepTimer.cancel()
        }
    }

    private fun observeSleepTimer() {
        scope.launch {
            SleepTimer.state.collectLatest { state ->
                player.volume = 1f
                player.pauseAtEndOfMediaItems = state is SleepTimer.State.EndOfTrack
                if (state is SleepTimer.State.Countdown) {
                    while (true) {
                        val remaining = state.endsAtElapsed - SystemClock.elapsedRealtime()
                        if (remaining <= 0L) break
                        // Gentle fade during the last ten seconds.
                        player.volume = (remaining / FADE_MS.toFloat()).coerceIn(0.05f, 1f)
                        delay(remaining.coerceAtMost(250L))
                    }
                    player.pause()
                    player.volume = 1f
                    SleepTimer.cancel()
                }
            }
        }
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            // Only this app may choose what is played; other apps can only control playback.
            if (controller.packageName != packageName) {
                return Futures.immediateFailedFuture(UnsupportedOperationException())
            }
            val resolved = mediaItems.map { item ->
                val uri = item.requestMetadata.mediaUri
                if (item.localConfiguration == null && uri != null) item.buildUpon().setUri(uri).build() else item
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val result = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            scope.launch {
                val snapshot = store.load()
                if (snapshot.queue.isEmpty()) {
                    result.setException(UnsupportedOperationException("Nothing to resume"))
                } else {
                    result.set(
                        MediaSession.MediaItemsWithStartPosition(
                            snapshot.queue.map { it.toMediaItem() },
                            snapshot.index.coerceIn(0, snapshot.queue.lastIndex),
                            snapshot.positionMs
                        )
                    )
                }
            }
            return result
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep playing if audio is running; otherwise don't linger in the background.
        if (!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        persist()
        SleepTimer.cancel()
        scope.cancel()
        session?.release()
        session = null
        player.release()
        super.onDestroy()
    }

    private companion object {
        const val SEEK_STEP_MS = 10_000L
        const val FADE_MS = 10_000L
    }
}
