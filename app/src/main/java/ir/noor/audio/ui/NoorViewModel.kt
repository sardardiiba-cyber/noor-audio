package ir.noor.audio.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.noor.audio.NoorApplication
import ir.noor.audio.catalog.CatalogItem
import ir.noor.audio.catalog.ContentType
import ir.noor.audio.core.Format
import ir.noor.audio.data.LocalTrack
import ir.noor.audio.data.NoorPlaylist
import ir.noor.audio.data.Settings
import ir.noor.audio.data.ThemeChoice
import ir.noor.audio.download.DownloadKind
import ir.noor.audio.download.DownloadRecord
import ir.noor.audio.download.DownloadRequest
import ir.noor.audio.download.DownloadStatus
import ir.noor.audio.player.PlayerConnection
import ir.noor.audio.player.QueueItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NoorViewModel(app: Application) : AndroidViewModel(app) {
    private val noor = app as NoorApplication
    val player = PlayerConnection(app, viewModelScope)

    /** null while loading. */
    val tracks: StateFlow<List<LocalTrack>?> =
        noor.library.tracks.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val favorites: StateFlow<Set<String>> =
        noor.library.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val playlists: StateFlow<List<NoorPlaylist>> =
        noor.playlists.playlists.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val catalog = noor.catalog.state
    val downloads: StateFlow<List<DownloadRecord>> =
        noor.downloads.records.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val settings: StateFlow<Settings> =
        noor.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private val mutableMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = mutableMessages

    var importing by mutableStateOf(false)
        private set

    init {
        refreshCatalog(force = false)
    }

    fun message(text: String) {
        mutableMessages.tryEmit(text)
    }

    fun addFiles(uris: List<Uri>) = import { noor.library.addFiles(uris) }

    fun addFolder(tree: Uri) = import { noor.library.addFolder(tree) }

    private fun import(block: suspend () -> Int) {
        viewModelScope.launch {
            importing = true
            val added = runCatching { block() }.getOrNull()
            importing = false
            message(
                when {
                    added == null -> "افزودن فایل‌ها ممکن نشد."
                    added == 0 -> "فایل صوتی تازه‌ای پیدا نشد."
                    else -> "${Format.number(added)} فایل به فهرست اضافه شد."
                }
            )
        }
    }

    fun removeTrack(track: LocalTrack) {
        player.removeFromQueue(track.uri)
        viewModelScope.launch { noor.library.remove(track.uri) }
    }

    fun toggleFavorite(mediaId: String) {
        viewModelScope.launch { noor.library.toggleFavorite(mediaId) }
    }

    fun createPlaylist(name: String, trackUris: List<String>) {
        viewModelScope.launch {
            val created = runCatching { noor.playlists.create(name, trackUris) }.getOrDefault(false)
            message(
                when {
                    name.isBlank() -> "نام فهرست را وارد کنید."
                    trackUris.isEmpty() -> "برای ساخت فهرست، ابتدا فایل صوتی اضافه کنید."
                    created -> "فهرست پخش ساخته شد."
                    else -> "این نام قبلاً استفاده شده یا ساخت فهرست ممکن نشد."
                }
            )
        }
    }

    fun updatePlaylist(id: String, name: String, trackUris: List<String>) {
        viewModelScope.launch {
            val updated = runCatching { noor.playlists.update(id, name, trackUris) }.getOrDefault(false)
            message(
                when {
                    name.isBlank() -> "نام فهرست را وارد کنید."
                    trackUris.isEmpty() -> "حداقل یک فایل صوتی انتخاب کنید."
                    updated -> "فهرست پخش ویرایش شد."
                    else -> "نام تکراری است یا ویرایش فهرست ممکن نشد."
                }
            )
        }
    }
    fun deletePlaylist(id: String) {
        viewModelScope.launch { noor.playlists.delete(id) }
    }

    fun playPlaylist(playlist: NoorPlaylist) {
        val available = tracks.value.orEmpty().associateBy { it.uri }
        val queue = playlist.trackUris.mapNotNull { available[it]?.toQueueItem() }
        if (queue.isEmpty()) {
            message("فایل‌های این فهرست دیگر در کتابخانه موجود نیستند.")
        } else {
            player.playQueue(queue, 0)
        }
    }

    fun refreshCatalog(force: Boolean) {
        viewModelScope.launch { runCatching { noor.catalog.refresh(force) } }
    }

    fun download(item: CatalogItem) {
        val kind = when (item.type) {
            ContentType.AUDIO -> DownloadKind.AUDIO
            ContentType.PDF -> DownloadKind.PDF
            ContentType.FILE -> DownloadKind.FILE
            else -> return
        }
        viewModelScope.launch {
            val started = runCatching {
                noor.downloads.enqueue(
                    DownloadRequest(item.id, item.url, item.title, kind, item.fileName, item.revision)
                )
            }.getOrDefault(false)
            message(if (started) "دانلود آغاز شد." else "این فایل قبلاً دانلود شده یا در صف است.")
        }
    }

    fun pauseDownload(id: String) {
        viewModelScope.launch { noor.downloads.pause(id) }
    }

    fun resumeDownload(id: String) {
        viewModelScope.launch { noor.downloads.resume(id) }
    }

    fun deleteDownload(record: DownloadRecord) {
        player.removeFromQueue("download:${record.id}")
        viewModelScope.launch { noor.downloads.delete(record.id) }
    }

    fun setTheme(theme: ThemeChoice) {
        viewModelScope.launch { noor.settings.setTheme(theme) }
    }

    fun setReaderScale(scale: Float) {
        viewModelScope.launch { noor.settings.setReaderScale(scale) }
    }

    /** Streams an online item, or uses the downloaded copy of the same version. */
    private fun queueItem(item: CatalogItem): QueueItem {
        val local = downloads.value.firstOrNull {
            it.sourceId == item.id && it.status == DownloadStatus.COMPLETED &&
                it.url == item.url && it.revision == item.revision
        }
        return QueueItem(
            mediaId = "online:${item.id}",
            uri = local?.localUri ?: item.url,
            title = item.title,
            artist = item.category,
            artworkUri = item.image
        )
    }

    fun playOnline(list: List<CatalogItem>, startId: String) {
        val audio = list.filter { it.type == ContentType.AUDIO }
        val index = audio.indexOfFirst { it.id == startId }
        if (index >= 0) player.playQueue(audio.map(::queueItem), index)
    }

    fun playDownload(record: DownloadRecord) {
        val audio = downloads.value.filter { it.kind == DownloadKind.AUDIO && it.status == DownloadStatus.COMPLETED }
        val index = audio.indexOfFirst { it.id == record.id }
        if (index >= 0) {
            player.playQueue(
                audio.map { QueueItem("download:${it.id}", it.localUri, it.title, "دانلودشده") },
                index
            )
        }
    }

    override fun onCleared() {
        player.release()
    }
}
