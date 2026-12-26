package ir.noor.audio.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.noor.audio.player.PlaybackSnapshot
import ir.noor.audio.player.PlaybackStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.security.MessageDigest

private val Context.libraryDataStore by preferencesDataStore(name = "noor_library_v2")

/** The user's local audio library. Files stay where they are; only their links are stored. */
class LibraryRepository(private val context: Context) {
    private val tracksKey = stringPreferencesKey("tracks")
    private val favoritesKey = stringSetPreferencesKey("favorites")
    private val migratedKey = booleanPreferencesKey("legacy_migrated")

    val tracks: Flow<List<LocalTrack>> = context.libraryDataStore.data
        .map { it[tracksKey] }
        .distinctUntilChanged()
        .map { TrackCodec.decode(it) }

    val favorites: Flow<Set<String>> = context.libraryDataStore.data
        .map { it[favoritesKey] ?: emptySet() }
        .distinctUntilChanged()

    /** Adds files picked one by one. Returns how many new tracks were added. */
    suspend fun addFiles(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        add(uris)
    }

    /** Adds every audio file inside a folder (one permission covers them all). */
    suspend fun addFolder(tree: Uri): Int = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        add(listAudio(tree))
    }

    private suspend fun add(uris: List<Uri>): Int {
        val known = tracks.first().map { it.uri }.toHashSet()
        val now = System.currentTimeMillis()
        val fresh = uris.distinct()
            .filter { it.toString() !in known }
            .mapIndexed { i, uri -> read(uri, now + i) }
        if (fresh.isNotEmpty()) {
            context.libraryDataStore.edit { p ->
                val current = TrackCodec.decode(p[tracksKey])
                val existing = current.map { it.uri }.toHashSet()
                p[tracksKey] = TrackCodec.encode(current + fresh.filter { it.uri !in existing })
            }
        }
        return fresh.size
    }

    private fun listAudio(tree: Uri): List<Uri> {
        val found = mutableListOf<Pair<String, Uri>>()
        val folders = ArrayDeque<String>()
        folders.add(DocumentsContract.getTreeDocumentId(tree))
        var visited = 0
        while (folders.isNotEmpty() && found.size < MAX_FOLDER_FILES && visited < MAX_FOLDERS) {
            val parent = folders.removeFirst()
            visited++
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
            runCatching {
                context.contentResolver.query(
                    children,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME
                    ),
                    null, null, null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0) ?: continue
                        val mime = cursor.getString(1).orEmpty()
                        val name = cursor.getString(2).orEmpty()
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            folders.add(id)
                        } else if (
                            found.size < MAX_FOLDER_FILES && AudioFileTypes.isAudio(mime, name)
                        ) {
                            found += name to DocumentsContract.buildDocumentUriUsingTree(tree, id)
                        }
                    }
                }
            }
        }
        return found.sortedBy { it.first.lowercase() }.map { it.second }
    }

    private fun read(uri: Uri, addedAt: Long): LocalTrack {
        var name = ""
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null
            )?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0).orEmpty()
                    size = if (c.isNull(1)) 0L else c.getLong(1)
                }
            }
        }
        if (name.isBlank()) name = uri.lastPathSegment?.substringAfterLast('/').orEmpty()

        var title = ""
        var artist = ""
        var duration = 0L
        var artwork = ""
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            retriever.embeddedPicture?.let { artwork = saveArtwork(uri, it) }
        } catch (_: Exception) {
            // Unreadable tags are fine; the file name is used instead.
        } finally {
            runCatching { retriever.release() }
        }
        return LocalTrack(
            uri = uri.toString(),
            title = title.ifBlank { name.substringBeforeLast('.').ifBlank { "فایل صوتی" } },
            artist = artist,
            durationMs = duration,
            sizeBytes = size,
            addedAt = addedAt,
            artworkUri = artwork
        )
    }

    private fun saveArtwork(source: Uri, data: ByteArray): String = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > ART_SIZE * 2 || bounds.outHeight / sample > ART_SIZE * 2) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(
            data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return ""
        val folder = File(context.filesDir, "artwork").apply { mkdirs() }
        val key = MessageDigest.getInstance("SHA-1").digest(source.toString().toByteArray())
            .joinToString("") { "%02x".format(it) }
        val file = File(folder, "$key.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bitmap.recycle()
        Uri.fromFile(file).toString()
    }.getOrDefault("")

    /** Removes from the list only; the file on the phone is never deleted. */
    suspend fun remove(uri: String) = withContext(Dispatchers.IO) {
        var removed: LocalTrack? = null
        context.libraryDataStore.edit { p ->
            val current = TrackCodec.decode(p[tracksKey])
            removed = current.firstOrNull { it.uri == uri }
            p[tracksKey] = TrackCodec.encode(current.filterNot { it.uri == uri })
            p[favoritesKey] = (p[favoritesKey] ?: emptySet()) - uri
        }
        removed?.artworkUri?.takeIf { it.isNotBlank() }?.let { art ->
            Uri.parse(art).path?.let { File(it).delete() }
        }
        runCatching {
            context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Unit
    }

    suspend fun toggleFavorite(mediaId: String) {
        context.libraryDataStore.edit { p ->
            val set = p[favoritesKey] ?: emptySet()
            p[favoritesKey] = if (mediaId in set) set - mediaId else set + mediaId
        }
    }

    /** Carries over the list, favourites and playback modes saved by version 1.0. */
    suspend fun migrateLegacy(playback: PlaybackStore) = withContext(Dispatchers.IO) {
        if (context.libraryDataStore.data.first()[migratedKey] == true) return@withContext
        val old = context.getSharedPreferences("noor_library", Context.MODE_PRIVATE)
        val ordered: List<String> = old.getString("track_uris_ordered", null)?.let { raw ->
            runCatching { JSONArray(raw).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrNull()
        } ?: old.getStringSet("track_uris", emptySet()).orEmpty().sorted()

        if (ordered.isNotEmpty()) {
            add(ordered.map(Uri::parse))
            val library = tracks.first().associateBy { it.uri }
            val queue = ordered.mapNotNull { library[it]?.toQueueItem() }
            playback.save(
                PlaybackSnapshot(
                    queue = queue,
                    index = old.getInt("current_index", 0).coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
                    shuffle = old.getBoolean("shuffle_enabled", false),
                    repeatMode = old.getInt("repeat_mode", 0),
                    speed = old.getFloat("playback_speed", 1f)
                )
            )
        }
        context.libraryDataStore.edit { p ->
            p[favoritesKey] = (p[favoritesKey] ?: emptySet()) + old.getStringSet("favorite_uris", emptySet()).orEmpty()
            p[migratedKey] = true
        }
    }

    private companion object {
        const val MAX_FOLDER_FILES = 2_000
        const val MAX_FOLDERS = 500
        const val ART_SIZE = 384
    }
}
