package ir.noor.audio.player

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.playbackDataStore by preferencesDataStore(name = "noor_playback")

/** Remembers the queue, position and playback modes across app restarts. */
class PlaybackStore(private val context: Context) {
    private val queueKey = stringPreferencesKey("queue")
    private val indexKey = intPreferencesKey("index")
    private val positionKey = longPreferencesKey("position")
    private val shuffleKey = booleanPreferencesKey("shuffle")
    private val repeatKey = intPreferencesKey("repeat")
    private val speedKey = floatPreferencesKey("speed")

    suspend fun load(): PlaybackSnapshot {
        val p = context.playbackDataStore.data.first()
        return PlaybackSnapshot(
            queue = QueueCodec.decode(p[queueKey]),
            index = p[indexKey] ?: 0,
            positionMs = p[positionKey] ?: 0L,
            shuffle = p[shuffleKey] ?: false,
            repeatMode = p[repeatKey] ?: 0,
            speed = p[speedKey] ?: 1f
        )
    }

    suspend fun save(snapshot: PlaybackSnapshot) {
        context.playbackDataStore.edit { p ->
            p[queueKey] = QueueCodec.encode(snapshot.queue)
            p[indexKey] = snapshot.index
            p[positionKey] = snapshot.positionMs
            p[shuffleKey] = snapshot.shuffle
            p[repeatKey] = snapshot.repeatMode
            p[speedKey] = snapshot.speed
        }
    }
}
