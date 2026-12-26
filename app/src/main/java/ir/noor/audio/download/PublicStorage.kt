package ir.noor.audio.download

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

/** Writes finished downloads to Download/NOOR/{Audio,PDF,Files}. */
object PublicStorage {
    fun mimeType(fileName: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(FileNames.extension(fileName))
            ?: "application/octet-stream"

    /** Copies a fully verified file into public Downloads and returns its uri. */
    fun publish(context: Context, part: File, fileName: String, kind: DownloadKind): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) publishScoped(context, part, fileName, kind)
        else publishLegacy(context, part, fileName, kind)

    private fun publishScoped(context: Context, part: File, fileName: String, kind: DownloadKind): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) throw IOException("unsupported")
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType(fileName))
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NOOR/${kind.folder}")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("insert failed")
        try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("open failed")
            out.use { target -> part.inputStream().use { it.copyTo(target) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri.toString()
    }

    @Suppress("DEPRECATION")
    private fun publishLegacy(context: Context, part: File, fileName: String, kind: DownloadKind): String {
        val folder = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "NOOR/${kind.folder}"
        )
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("cannot create folder")
        val name = FileNames.unique(fileName, folder.list()?.toList().orEmpty())
        val temp = File(folder, ".$name.tmp")
        val target = File(folder, name)
        try {
            part.inputStream().use { input -> temp.outputStream().use { input.copyTo(it) } }
            if (!temp.renameTo(target)) throw IOException("rename failed")
        } finally {
            temp.delete()
        }
        MediaScannerConnection.scanFile(context, arrayOf(target.path), null, null)
        return Uri.fromFile(target).toString()
    }

    fun exists(context: Context, localUri: String): Boolean {
        if (localUri.isBlank()) return false
        val uri = Uri.parse(localUri)
        return if (uri.scheme == "file") {
            uri.path?.let { File(it).isFile } == true
        } else {
            runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { true } == true }
                .getOrDefault(false)
        }
    }

    fun delete(context: Context, localUri: String) {
        if (localUri.isBlank()) return
        val uri = Uri.parse(localUri)
        runCatching {
            if (uri.scheme == "file") uri.path?.let { File(it).delete() }
            else context.contentResolver.delete(uri, null, null)
        }
    }

    /** A uri that other apps may be allowed to read. */
    fun shareableUri(context: Context, localUri: String): Uri {
        val uri = Uri.parse(localUri)
        return if (uri.scheme == "file") {
            FileProvider.getUriForFile(context, "${context.packageName}.files", File(uri.path.orEmpty()))
        } else uri
    }
}
