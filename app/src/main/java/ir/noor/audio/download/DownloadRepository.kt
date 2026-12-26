package ir.noor.audio.download

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private val Context.downloadDataStore by preferencesDataStore(name = "noor_downloads_v2")

data class DownloadRequest(
    val sourceId: String,
    val url: String,
    val title: String,
    val kind: DownloadKind,
    val fileName: String,
    val revision: Int
)

class DownloadRepository(private val context: Context) {
    private val key = stringPreferencesKey("records")
    private val liveProgress = MutableStateFlow<Map<String, Pair<Long, Long>>>(emptyMap())
    private val locks = ConcurrentHashMap<String, Mutex>()

    private val stored: Flow<List<DownloadRecord>> = context.downloadDataStore.data
        .map { it[key] }
        .distinctUntilChanged()
        .map { DownloadCodec.decode(it) }

    /** Saved records merged with in-memory progress of running transfers, newest first. */
    val records: Flow<List<DownloadRecord>> = combine(stored, liveProgress) { list, live ->
        list.map { r ->
            val p = live[r.id]
            if (p != null && r.status == DownloadStatus.RUNNING) r.copy(downloaded = p.first, total = p.second) else r
        }.sortedByDescending { it.createdAt }
    }

    /** One transfer per record at a time, even while a cancelled one is still winding down. */
    fun lockFor(id: String): Mutex = locks.getOrPut(id) { Mutex() }

    fun partFile(id: String): File = File(File(context.filesDir, "partial").apply { mkdirs() }, "$id.part")

    suspend fun get(id: String): DownloadRecord? = stored.first().firstOrNull { it.id == id }

    private suspend fun edit(block: (List<DownloadRecord>) -> List<DownloadRecord>) {
        context.downloadDataStore.edit { p -> p[key] = DownloadCodec.encode(block(DownloadCodec.decode(p[key]))) }
    }

    suspend fun update(id: String, transform: (DownloadRecord) -> DownloadRecord) =
        edit { list -> list.map { if (it.id == id) transform(it) else it } }

    fun setProgress(id: String, downloaded: Long, total: Long) {
        liveProgress.update { it + (id to (downloaded to total)) }
    }

    fun clearProgress(id: String) {
        liveProgress.update { it - id }
    }

    /**
     * Starts a download unless the same version is already there. An older version of the same
     * item is kept until the new one has been downloaded and verified.
     */
    suspend fun enqueue(request: DownloadRequest): Boolean {
        require(request.url.startsWith("https://", ignoreCase = true)) { "HTTPS only" }
        var startId: String? = null
        edit { list ->
            val same = list.firstOrNull {
                it.sourceId == request.sourceId && it.url == request.url && it.revision == request.revision
            }
            if (same != null) {
                if (same.status == DownloadStatus.FAILED || same.status == DownloadStatus.PAUSED) startId = same.id
                list
            } else {
                val name = FileNames.unique(
                    FileNames.forDownload(request.fileName, request.title, request.url, request.kind),
                    list.filter { it.kind == request.kind }.map { it.fileName }
                )
                val record = DownloadRecord(
                    id = UUID.randomUUID().toString(),
                    sourceId = request.sourceId,
                    url = request.url,
                    title = request.title,
                    kind = request.kind,
                    fileName = name,
                    revision = request.revision,
                    createdAt = System.currentTimeMillis()
                )
                startId = record.id
                list + record
            }
        }
        startId?.let { resume(it) }
        return startId != null
    }

    suspend fun resume(id: String) {
        update(id) { it.copy(status = DownloadStatus.QUEUED, error = DownloadError.NONE) }
        schedule(id, ExistingWorkPolicy.REPLACE)
    }

    suspend fun pause(id: String) {
        val progress = liveProgress.value[id]
        update(id) {
            if (it.status == DownloadStatus.COMPLETED) it
            else it.copy(
                status = DownloadStatus.PAUSED,
                downloaded = progress?.first ?: it.downloaded,
                total = progress?.second ?: it.total
            )
        }
        WorkManager.getInstance(context).cancelUniqueWork(workName(id))
        clearProgress(id)
    }

    /** Deletes the record together with its file. */
    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(id))
        val record = get(id)
        edit { list -> list.filterNot { it.id == id } }
        record?.let { PublicStorage.delete(context, it.localUri) }
        partFile(id).delete()
        clearProgress(id)
    }

    /** Called after a newer version finished successfully. */
    suspend fun removeSuperseded(finishedId: String) {
        val finished = get(finishedId) ?: return
        stored.first()
            .filter { it.id != finishedId && it.sourceId == finished.sourceId && it.createdAt <= finished.createdAt }
            .forEach { delete(it.id) }
    }

    /** Fixes up state after a restart: restarts lost jobs and notices files removed by the user. */
    suspend fun reconcile() = withContext(Dispatchers.IO) {
        stored.first().forEach { r ->
            when (r.status) {
                DownloadStatus.QUEUED, DownloadStatus.RUNNING -> schedule(r.id, ExistingWorkPolicy.KEEP)
                DownloadStatus.COMPLETED ->
                    if (!PublicStorage.exists(context, r.localUri)) {
                        update(r.id) {
                            it.copy(status = DownloadStatus.FAILED, error = DownloadError.STORAGE, localUri = "", downloaded = 0L)
                        }
                    }
                else -> Unit
            }
        }
    }

    private fun schedule(id: String, policy: ExistingWorkPolicy) {
        val work = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_ID to id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(id), policy, work)
    }

    private fun workName(id: String) = "noor-download-$id"
}
