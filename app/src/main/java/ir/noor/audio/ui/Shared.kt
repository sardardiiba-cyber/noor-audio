package ir.noor.audio.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import ir.noor.audio.catalog.CatalogItem
import ir.noor.audio.catalog.ContentType
import ir.noor.audio.download.DownloadRecord
import ir.noor.audio.download.PublicStorage
import java.util.Date
import java.util.Locale

private val persianLocale = ULocale("fa_IR@calendar=persian")

fun persianDate(millis: Long): String =
    if (millis <= 0L) "" else SimpleDateFormat("d MMMM y", persianLocale).format(Date(millis))

/** "2026-12-26" -> the matching Solar Hijri date; other text is shown unchanged. */
fun persianDate(iso: String): String {
    val parsed = runCatching {
        java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso.take(10))
    }.getOrNull() ?: return iso
    return persianDate(parsed.time + 12 * 60 * 60 * 1000L)
}

fun icon(type: ContentType): ImageVector = when (type) {
    ContentType.AUDIO -> Icons.Rounded.Headphones
    ContentType.PDF -> Icons.Rounded.PictureAsPdf
    ContentType.FILE -> Icons.Rounded.InsertDriveFile
    ContentType.PAGE -> Icons.AutoMirrored.Rounded.Article
    ContentType.NEWS -> Icons.Rounded.Campaign
    ContentType.LINK -> Icons.Rounded.Link
}

fun openLink(context: Context, url: String, onFail: () -> Unit) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        onFail()
    }
}

fun openFile(context: Context, record: DownloadRecord, onFail: () -> Unit) {
    try {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(PublicStorage.shareableUri(context, record.localUri), PublicStorage.mimeType(record.fileName))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(intent)
    } catch (e: Exception) {
        onFail()
    }
}

/** Asks for the permissions a download needs, then starts it. */
@Composable
fun rememberDownloader(viewModel: NoorViewModel): (CatalogItem) -> Unit {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<CatalogItem?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val item = waiting
        waiting = null
        if (result[Manifest.permission.WRITE_EXTERNAL_STORAGE] == false) {
            viewModel.message("بدون اجازهٔ دسترسی به حافظه، دانلود ممکن نیست.")
        } else if (item != null) {
            viewModel.download(item) // a refused notification permission does not block downloading
        }
    }
    return { item ->
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT <= 28) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isEmpty()) {
            viewModel.download(item)
        } else {
            waiting = item
            launcher.launch(needed.toTypedArray())
        }
    }
}
