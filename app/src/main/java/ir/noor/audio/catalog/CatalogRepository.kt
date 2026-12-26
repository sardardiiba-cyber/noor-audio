package ir.noor.audio.catalog

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import ir.noor.audio.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class CatalogError { OFFLINE, SERVER, INVALID }

data class CatalogState(
    val catalog: Catalog? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val lastSync: Long = 0L,
    val error: CatalogError? = null
)

/** Keeps the last valid catalog on disk so the online library also works offline. */
class CatalogRepository(private val context: Context) {
    private val folder = File(context.filesDir, "catalog")
    private val file = File(folder, "catalog.json")
    private val prefs = context.getSharedPreferences("noor_catalog_sync", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    private val mutableState = MutableStateFlow(CatalogState())
    val state: StateFlow<CatalogState> = mutableState.asStateFlow()

    suspend fun refresh(force: Boolean) = mutex.withLock {
        if (mutableState.value.loading) loadCache()
        val last = prefs.getLong(KEY_SYNC, 0L)
        val fresh = System.currentTimeMillis() - last < MIN_REFRESH_MS
        if (!force && fresh && mutableState.value.catalog != null) return@withLock

        mutableState.update { it.copy(refreshing = true) }
        val error = withContext(Dispatchers.IO) { download() }
        mutableState.update {
            it.copy(refreshing = false, error = error, lastSync = prefs.getLong(KEY_SYNC, 0L))
        }
    }

    private suspend fun loadCache() {
        val cached = withContext(Dispatchers.IO) {
            val raw = if (file.exists()) runCatching { file.readText() }.getOrNull()
            else context.getSharedPreferences("noor_online_catalog", Context.MODE_PRIVATE)
                .getString("cached_catalog_json", null) // saved by version 1.0
            raw?.let { runCatching { CatalogParser.parse(it) }.getOrNull() }
        }
        mutableState.update { it.copy(catalog = cached, loading = false, lastSync = prefs.getLong(KEY_SYNC, 0L)) }
    }

    /** Returns null on success. The cache is replaced only by a catalog that parses correctly. */
    private fun download(): CatalogError? {
        var failure = CatalogError.SERVER
        for (address in listOf(BuildConfig.CATALOG_URL, BuildConfig.CATALOG_MIRROR_URL)) {
            try {
                val tagKey = "etag:$address"
                val connection = URL(address).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 15_000
                    connection.setRequestProperty("Accept", "application/json")
                    val etag = prefs.getString(tagKey, null)
                    if (etag != null && file.exists() && mutableState.value.catalog != null) {
                        connection.setRequestProperty("If-None-Match", etag)
                    }
                    val code = connection.responseCode
                    if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                        prefs.edit().putLong(KEY_SYNC, System.currentTimeMillis()).apply()
                        return null
                    }
                    if (code !in 200..299) {
                        failure = CatalogError.SERVER
                        continue
                    }
                    val raw = readLimited(connection)
                    val parsed = try {
                        CatalogParser.parse(raw)
                    } catch (e: CatalogException) {
                        return CatalogError.INVALID
                    }
                    save(raw)
                    // Only the address that produced the cached copy may answer "not modified".
                    val editor = prefs.edit()
                    prefs.all.keys.filter { it.startsWith("etag:") }.forEach { editor.remove(it) }
                    connection.getHeaderField("ETag")?.let { editor.putString(tagKey, it) }
                    editor.putLong(KEY_SYNC, System.currentTimeMillis()).apply()
                    mutableState.update { it.copy(catalog = parsed) }
                    return null
                } finally {
                    connection.disconnect()
                }
            } catch (e: IOException) {
                failure = if (isOnline()) CatalogError.SERVER else CatalogError.OFFLINE
            }
        }
        return failure
    }

    private fun readLimited(connection: HttpURLConnection): String {
        val out = ByteArrayOutputStream()
        connection.inputStream.use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > CatalogParser.MAX_CHARS) throw IOException("catalog too large")
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun save(raw: String) {
        folder.mkdirs()
        val temp = File(folder, "catalog.tmp")
        temp.writeText(raw)
        if (!temp.renameTo(file)) throw IOException("could not save catalog")
    }

    private fun isOnline(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private companion object {
        const val KEY_SYNC = "last_sync"
        const val MIN_REFRESH_MS = 10 * 60 * 1000L
    }
}
