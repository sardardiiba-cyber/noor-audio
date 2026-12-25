package ir.noor.audio

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Stores user-requested online media outside the APK in Downloads/NOOR.
 * DownloadManager writes the completed file to its final destination only
 * after the transfer finishes, and exposes progress/status through its ID.
 */
object NoorDownloadManager {
    private const val PREFS_NAME = "noor_downloads"
    private const val IDS_KEY = "download_ids"

    fun trackedIds(context: Context): Set<Long> {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(IDS_KEY, emptySet())
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()
    }

    fun forget(context: Context, id: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = prefs.getStringSet(IDS_KEY, emptySet()).orEmpty().toMutableSet()
        updated.remove(id.toString())
        prefs.edit().putStringSet(IDS_KEY, updated).apply()
    }

    enum class Kind(val folder: String) { AUDIO("Audio"), PDF("PDF"), OTHER("Files") }

    fun enqueue(context: Context, url: String, displayName: String, kind: Kind): Long {
        require(url.startsWith("https://", ignoreCase = true)) { "Only HTTPS downloads are allowed" }
        val cleanName = sanitize(displayName.ifBlank { "noor_download" })
        val dot = cleanName.lastIndexOf('.')
        val uniqueName = if (dot > 0) {
            cleanName.substring(0, dot) + "_" + System.currentTimeMillis() + cleanName.substring(dot)
        } else {
            cleanName + "_" + System.currentTimeMillis()
        }
        val safeName = uniqueName
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(safeName)
            .setDescription("دانلود در کتابخانهٔ آفلاین نور")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                "NOOR/${kind.folder}/$safeName"
            )
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = manager.enqueue(request)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ids = prefs.getStringSet(IDS_KEY, emptySet()).orEmpty().toMutableSet()
        ids.add(id.toString())
        prefs.edit().putStringSet(IDS_KEY, ids).apply()
        return id
    }

    private fun sanitize(value: String): String {
        val decoded = runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)
        return decoded.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
            .trim().take(120).ifBlank { "noor_download" }
    }
}
