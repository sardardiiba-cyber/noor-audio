package ir.noor.audio.player

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

fun QueueItem.toMediaItem(): MediaItem {
    val parsed = Uri.parse(uri)
    return MediaItem.Builder()
        .setMediaId(mediaId)
        .setUri(parsed)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(parsed).build())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist.ifBlank { null })
                .setArtworkUri(artworkUri.ifBlank { null }?.let(Uri::parse))
                .build()
        )
        .build()
}

fun MediaItem.toQueueItem(): QueueItem {
    val source = requestMetadata.mediaUri ?: localConfiguration?.uri
    return QueueItem(
        mediaId = mediaId,
        uri = source?.toString().orEmpty(),
        title = mediaMetadata.title?.toString().orEmpty(),
        artist = mediaMetadata.artist?.toString().orEmpty(),
        artworkUri = mediaMetadata.artworkUri?.toString().orEmpty()
    )
}
