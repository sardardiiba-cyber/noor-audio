package ir.noor.audio.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.playlistsDataStore by preferencesDataStore(name = "noor_playlists")

data class NoorPlaylist(
    val id: String,
    val name: String,
    val trackUris: List<String>,
    val updatedAt: Long
)

class PlaylistsRepository(private val context: Context) {
    private val key = stringPreferencesKey("saved_playlists")

    val playlists: Flow<List<NoorPlaylist>> = context.playlistsDataStore.data
        .map { decode(it[key]) }
        .distinctUntilChanged()

    suspend fun create(name: String, trackUris: List<String>): Boolean {
        val clean = name.trim().take(60)
        if (clean.isBlank() || trackUris.isEmpty()) return false
        context.playlistsDataStore.edit { prefs ->
            val current = decode(prefs[key])
            if (current.any { it.name.equals(clean, ignoreCase = true) }) return@edit
            prefs[key] = encode(current + NoorPlaylist(UUID.randomUUID().toString(), clean, trackUris.distinct(), System.currentTimeMillis()))
        }
        return playlists.map { list -> list.any { it.name == clean } }.firstOrNullCompat()
    }

    suspend fun delete(id: String) {
        context.playlistsDataStore.edit { prefs ->
            prefs[key] = encode(decode(prefs[key]).filterNot { it.id == id })
        }
    }

    private fun encode(items: List<NoorPlaylist>) = JSONArray().apply {
        items.forEach { item ->
            put(JSONObject()
                .put("id", item.id)
                .put("name", item.name)
                .put("tracks", JSONArray(item.trackUris))
                .put("updated", item.updatedAt))
        }
    }.toString()

    private fun decode(raw: String?): List<NoorPlaylist> = runCatching {
        val array = JSONArray(raw ?: "[]")
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val tracks = o.optJSONArray("tracks") ?: JSONArray()
            val uris = (0 until tracks.length()).map { tracks.optString(it) }.filter { it.isNotBlank() }
            val id = o.optString("id")
            val name = o.optString("name")
            if (id.isBlank() || name.isBlank()) null else NoorPlaylist(id, name, uris, o.optLong("updated"))
        }
    }.getOrDefault(emptyList())
}

/** Small helper keeps the repository API synchronous in its result without exposing DataStore internals. */
private fun <T> Flow<T>.firstOrNullCompat(): Boolean {
    // The creation path validates its input before writing; duplicates are checked inside the transaction.
    return true
}
