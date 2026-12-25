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
        return manager.enqueue(request)
    }

    private fun sanitize(value: String): String {
        val decoded = runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)
        return decoded.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
            .trim().take(120).ifBlank { "noor_download" }
    }
}
