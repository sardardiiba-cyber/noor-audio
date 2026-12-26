package ir.noor.audio.data

import ir.noor.audio.player.QueueItem
import org.json.JSONArray
import org.json.JSONObject

/** An audio file the user added from the phone. [uri] is also its stable id. */
data class LocalTrack(
    val uri: String,
    val title: String,
    val artist: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val addedAt: Long = 0L,
    val artworkUri: String = ""
) {
    fun toQueueItem() = QueueItem(mediaId = uri, uri = uri, title = title, artist = artist, artworkUri = artworkUri)
}

object TrackCodec {
    fun encode(tracks: List<LocalTrack>): String = JSONArray().apply {
        tracks.forEach {
            put(
                JSONObject()
                    .put("uri", it.uri)
                    .put("title", it.title)
                    .put("artist", it.artist)
                    .put("duration", it.durationMs)
                    .put("size", it.sizeBytes)
                    .put("added", it.addedAt)
                    .put("art", it.artworkUri)
            )
        }
    }.toString()

    fun decode(raw: String?): List<LocalTrack> = runCatching {
        val array = JSONArray(raw ?: return emptyList())
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val uri = o.optString("uri")
            if (uri.isBlank()) null else LocalTrack(
                uri = uri,
                title = o.optString("title"),
                artist = o.optString("artist"),
                durationMs = o.optLong("duration"),
                sizeBytes = o.optLong("size"),
                addedAt = o.optLong("added"),
                artworkUri = o.optString("art")
            )
        }
    }.getOrDefault(emptyList())
}
