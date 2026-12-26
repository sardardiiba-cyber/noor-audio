package ir.noor.audio.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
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
        if (playlists.first().any { it.name.equals(clean, ignoreCase = true) }) return false
        context.playlistsDataStore.edit { prefs ->
            val current = decode(prefs[key])
            if (current.none { it.name.equals(clean, ignoreCase = true) }) {
                prefs[key] = encode(current + NoorPlaylist(UUID.randomUUID().toString(), clean, trackUris.distinct(), System.currentTimeMillis()))
            }
        }
        return playlists.first().any { it.name == clean }
    }

    suspend fun update(id: String, name: String, trackUris: List<String>): Boolean {
        val clean = name.trim().take(60)
        val tracks = trackUris.distinct()
        if (clean.isBlank() || tracks.isEmpty()) return false
        var updated = false
        context.playlistsDataStore.edit { prefs ->
            val current = decode(prefs[key])
            val target = current.firstOrNull { it.id == id } ?: return@edit
            if (current.any { it.id != id && it.name.equals(clean, ignoreCase = true) }) return@edit
            prefs[key] = encode(current.map {
                if (it.id == id) target.copy(name = clean, trackUris = tracks, updatedAt = System.currentTimeMillis())
                else it
            })
            updated = true
        }
        return updated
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
