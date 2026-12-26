package ir.noor.audio.download

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import ir.noor.audio.MainActivity
import ir.noor.audio.NoorApplication
import ir.noor.audio.R
import ir.noor.audio.core.Format
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private class PermanentError(val error: DownloadError) : Exception(error.name)

/** Downloads one file with HTTP resume support, verifies it, then publishes it. */
class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val repo get() = (applicationContext as NoorApplication).downloads

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        return repo.lockFor(id).withLock { process(id) }
    }

    private suspend fun process(id: String): Result {
        val record = repo.get(id) ?: return Result.success()
        if (record.status == DownloadStatus.PAUSED || record.status == DownloadStatus.COMPLETED) return Result.success()

        // May be refused when the app is in the background; the transfer still runs and can resume.
        runCatching { setForeground(foregroundInfo(record, 0, true)) }
        repo.update(id) { it.copy(status = DownloadStatus.RUNNING, error = DownloadError.NONE) }

        return try {
            val part = repo.partFile(id)
            withContext(Dispatchers.IO) { transfer(record, part) }
            verify(record, part)
            val size = part.length()
            val uri = withContext(Dispatchers.IO) {
                try {
                    PublicStorage.publish(applicationContext, part, record.fileName, record.kind)
                } catch (e: Exception) {
                    throw PermanentError(DownloadError.STORAGE)
                }
            }
            part.delete()
            repo.update(id) {
                it.copy(
                    status = DownloadStatus.COMPLETED,
                    localUri = uri,
                    downloaded = size,
                    total = size,
                    completedAt = System.currentTimeMillis()
                )
            }
            repo.clearProgress(id)
            repo.removeSuperseded(id)
            Result.success()
        } catch (e: CancellationException) {
            // Stopped by the system (e.g. network lost): wait in the queue. A user pause stays paused.
            withContext(NonCancellable) {
                repo.update(id) {
                    if (it.status == DownloadStatus.RUNNING) it.copy(status = DownloadStatus.QUEUED) else it
                }
                repo.clearProgress(id)
            }
            throw e
        } catch (e: PermanentError) {
            fail(id, e.error)
        } catch (e: IOException) {
            if (runAttemptCount < MAX_ATTEMPTS) {
                keepProgress(id)
                repo.update(id) { it.copy(status = DownloadStatus.QUEUED) }
                Result.retry()
            } else {
                fail(id, DownloadError.NETWORK)
            }
        } catch (e: Exception) {
            fail(id, DownloadError.UNKNOWN)
        }
    }

    private suspend fun fail(id: String, error: DownloadError): Result {
        keepProgress(id)
        repo.update(id) { it.copy(status = DownloadStatus.FAILED, error = error) }
        return Result.failure()
    }

    private suspend fun keepProgress(id: String) {
        val length = repo.partFile(id).length()
        repo.update(id) { it.copy(downloaded = length) }
        repo.clearProgress(id)
    }

    private suspend fun transfer(record: DownloadRecord, part: File) {
        var existing = if (part.exists()) part.length() else 0L
        // Without a validator we cannot know the server file is unchanged, so start again.
        if (existing > 0 && record.validator.isBlank()) {
            part.delete()
            existing = 0L
        }
        val connection = URL(record.url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (existing > 0) {
                connection.setRequestProperty("Range", "bytes=$existing-")
                connection.setRequestProperty("If-Range", record.validator)
            }
            val code = connection.responseCode
            if (connection.url.protocol != "https") throw PermanentError(DownloadError.SERVER)
            val action = ResumeRules.decide(
                existing, code, connection.getHeaderField("Content-Range"), connection.contentLengthLong
            )
            val total: Long
            val append: Boolean
            when (action) {
                is ResumeRules.Action.Append -> {
                    total = action.total
                    append = true
                }
                is ResumeRules.Action.Restart -> {
                    total = action.total
                    append = false
                    existing = 0L
                }
                ResumeRules.Action.AlreadyComplete -> return
                ResumeRules.Action.Discard -> {
                    part.delete()
                    throw IOException("partial file discarded")
                }
                ResumeRules.Action.ServerError -> {
                    if (code >= 500 || code == 429) throw IOException("HTTP $code")
                    throw PermanentError(DownloadError.SERVER)
                }
            }
            val type = connection.contentType.orEmpty().lowercase()
            if (type.startsWith("text/html") && !record.fileName.endsWith(".html", true)) {
                throw PermanentError(DownloadError.NOT_DIRECT)
            }
            if (total > MAX_BYTES) throw PermanentError(DownloadError.INVALID_FILE)
            // Room for the partial file plus the published copy.
            val needed = if (total > 0) total * 2 - existing else MIN_FREE
            if (StatFs(applicationContext.filesDir.path).availableBytes < needed + MIN_FREE) {
                throw PermanentError(DownloadError.NO_SPACE)
            }

            val etag = connection.getHeaderField("ETag")?.takeUnless { it.startsWith("W/") }
            val validator = etag ?: connection.getHeaderField("Last-Modified").orEmpty()
            repo.update(record.id) { it.copy(validator = validator, total = total) }

            var done = existing
            var lastReport = 0L
            connection.inputStream.use { input ->
                FileOutputStream(part, append).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        currentCoroutineContext().ensureActive()
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (done > MAX_BYTES) throw PermanentError(DownloadError.INVALID_FILE)
                        val now = System.currentTimeMillis()
                        if (now - lastReport > 500) {
                            lastReport = now
                            repo.setProgress(record.id, done, total)
                            notify(record, Format.percent(done, total), total <= 0)
                        }
                    }
                }
            }
            if (total > 0 && done != total) throw IOException("incomplete: $done of $total")
        } finally {
            connection.disconnect()
        }
    }

    /** Rejects files that are obviously not what the catalog promised (e.g. a login page). */
    private fun verify(record: DownloadRecord, part: File) {
        // PDF readers permit the header to appear within the first 1024 bytes.
        val head = ByteArray(1024)
        val read = part.inputStream().use { it.read(head) }.coerceAtLeast(0)
        if (read == 0) {
            part.delete()
            throw PermanentError(DownloadError.INVALID_FILE)
        }
        val text = String(head, 0, read, Charsets.ISO_8859_1).trimStart().lowercase()
        val looksHtml = text.startsWith("<!doctype html") || text.startsWith("<html")
        if (looksHtml && !record.fileName.endsWith(".html", true)) {
            part.delete()
            throw PermanentError(DownloadError.NOT_DIRECT)
        }
        if (record.kind == DownloadKind.PDF && !text.contains("%pdf")) {
            part.delete()
            throw PermanentError(DownloadError.INVALID_FILE)
        }
    }

    private fun notification(record: DownloadRecord, percent: Int, indeterminate: Boolean): Notification {
        val open = PendingIntent.getActivity(
            applicationContext,
            1,
            Intent(applicationContext, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_DOWNLOADS, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(applicationContext, NoorApplication.DOWNLOAD_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_noor)
            .setContentTitle(record.title)
            .setContentText("در حال دانلود")
            .setProgress(100, percent, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
    }

    private fun notificationId(record: DownloadRecord) = 10_000 + (record.id.hashCode() and 0xFFFF)

    private fun foregroundInfo(record: DownloadRecord, percent: Int, indeterminate: Boolean): ForegroundInfo {
        val notification = notification(record, percent, indeterminate)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId(record), notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId(record), notification)
        }
    }

    private fun notify(record: DownloadRecord, percent: Int, indeterminate: Boolean) {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        runCatching { manager.notify(notificationId(record), notification(record, percent, indeterminate)) }
    }

    companion object {
        const val KEY_ID = "id"
        private const val MAX_ATTEMPTS = 5
        private const val MAX_BYTES = 2L * 1024 * 1024 * 1024
        private const val MIN_FREE = 50L * 1024 * 1024
    }
}
