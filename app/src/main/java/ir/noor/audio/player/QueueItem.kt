package ir.noor.audio.player

import org.json.JSONArray
import org.json.JSONObject

/** One entry of the playback queue, independent of Android so it can be saved and tested. */
data class QueueItem(
    val mediaId: String,
    val uri: String,
    val title: String,
    val artist: String = "",
    val artworkUri: String = ""
)

data class PlaybackSnapshot(
    val queue: List<QueueItem> = emptyList(),
    val index: Int = 0,
    val positionMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
    val speed: Float = 1f
)

object QueueCodec {
    fun encode(items: List<QueueItem>): String = JSONArray().apply {
        items.forEach {
            put(
                JSONObject()
                    .put("id", it.mediaId)
                    .put("uri", it.uri)
                    .put("title", it.title)
                    .put("artist", it.artist)
                    .put("art", it.artworkUri)
            )
        }
    }.toString()

    fun decode(raw: String?): List<QueueItem> = runCatching {
        val array = JSONArray(raw ?: return emptyList())
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val uri = o.optString("uri")
            if (uri.isBlank()) null else QueueItem(
                mediaId = o.optString("id", uri),
                uri = uri,
                title = o.optString("title"),
                artist = o.optString("artist"),
                artworkUri = o.optString("art")
            )
        }
    }.getOrDefault(emptyList())
}
