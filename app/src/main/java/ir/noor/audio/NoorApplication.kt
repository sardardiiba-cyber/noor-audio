package ir.noor.audio

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import ir.noor.audio.catalog.CatalogRepository
import ir.noor.audio.data.LibraryRepository
import ir.noor.audio.data.PlaylistsRepository
import ir.noor.audio.data.SettingsRepository
import ir.noor.audio.download.DownloadRepository
import ir.noor.audio.player.PlaybackStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the single instance of each repository. */
class NoorApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val library by lazy { LibraryRepository(this) }
    val playlists by lazy { PlaylistsRepository(this) }
    val settings by lazy { SettingsRepository(this) }
    val catalog by lazy { CatalogRepository(this) }
    val downloads by lazy { DownloadRepository(this) }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(DOWNLOAD_CHANNEL, "دانلودها", NotificationManager.IMPORTANCE_LOW)
        )
        appScope.launch { library.migrateLegacy(PlaybackStore(this@NoorApplication)) }
        appScope.launch { downloads.reconcile() }
    }

    companion object {
        const val DOWNLOAD_CHANNEL = "noor_downloads"
    }
}
