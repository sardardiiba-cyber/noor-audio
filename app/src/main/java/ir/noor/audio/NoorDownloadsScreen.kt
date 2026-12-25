package ir.noor.audio

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val DownloadForestLight = androidx.compose.ui.graphics.Color(0xFF1D3828)
private val DownloadGold = androidx.compose.ui.graphics.Color(0xFFC9A66B)
private val DownloadCream = androidx.compose.ui.graphics.Color(0xFFF2E8D4)

private data class NoorDownloadEntry(
    val id: Long,
    val title: String,
    val status: Int,
    val downloaded: Long,
    val total: Long
)

private fun readNoorDownloads(context: Context): List<NoorDownloadEntry> {
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val result = mutableListOf<NoorDownloadEntry>()
    val ids = NoorDownloadManager.trackedIds(context)
    if (ids.isEmpty()) return result
    manager.query(DownloadManager.Query().setFilterById(*ids.toLongArray())).use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
        val titleCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)
        val statusCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
        val downloadedCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
        val totalCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
        while (cursor.moveToNext()) {
            result += NoorDownloadEntry(
                id = cursor.getLong(idCol),
                title = cursor.getString(titleCol) ?: "فایل نور",
                status = cursor.getInt(statusCol),
                downloaded = cursor.getLong(downloadedCol).coerceAtLeast(0L),
                total = cursor.getLong(totalCol).coerceAtLeast(0L)
            )
        }
    }
    return result
}

private fun formatDownloadSize(bytes: Long): String {
    if (bytes <= 0L) return "نامشخص"
    val mb = bytes / (1024f * 1024f)
    return if (mb >= 1f) String.format("%.1f مگابایت", mb)
    else String.format("%.0f کیلوبایت", bytes / 1024f)
}

private fun downloadStatus(status: Int): String = when (status) {
    DownloadManager.STATUS_PENDING -> "در صف دانلود"
    DownloadManager.STATUS_RUNNING -> "در حال دانلود"
    DownloadManager.STATUS_PAUSED -> "موقتاً متوقف"
    DownloadManager.STATUS_SUCCESSFUL -> "دانلود کامل شد"
    DownloadManager.STATUS_FAILED -> "دانلود ناموفق"
    else -> "وضعیت نامشخص"
}

@Composable
fun NoorDownloadsScreen() {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(emptyList<NoorDownloadEntry>()) }

    fun refresh() {
        entries = runCatching { readNoorDownloads(context) }.getOrDefault(emptyList())
    }

    LaunchedEffect(Unit) {
        while (true) {
            refresh()
            delay(1500)
        }
    }

    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text("دانلودها و محتوای آفلاین", color = DownloadGold, style = MaterialTheme.typography.titleLarge)
                Text("فایل‌ها خارج از APK در پوشهٔ دانلودهای گوشی ذخیره می‌شوند.", color = DownloadCream.copy(alpha = .7f), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { refresh() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "به‌روزرسانی", tint = DownloadGold)
            }
        }

        if (entries.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(bottom = 48.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = DownloadGold)
                Text("هنوز فایلی دانلود نشده است.", color = DownloadCream, modifier = Modifier.padding(top = 12.dp))
                Text("پس از اتصال کاتالوگ آنلاین، دکمهٔ دانلود کنار فایل‌ها نمایش داده می‌شود.", color = DownloadCream.copy(alpha = .65f), modifier = Modifier.padding(top = 6.dp))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(entries, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = DownloadForestLight)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(item.title, color = DownloadCream, style = MaterialTheme.typography.titleSmall)
                            Text(downloadStatus(item.status), color = DownloadGold, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                            Text(
                                "${formatDownloadSize(item.downloaded)} از ${formatDownloadSize(item.total)}",
                                color = DownloadCream.copy(alpha = .65f),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                            if (item.status == DownloadManager.STATUS_RUNNING || item.status == DownloadManager.STATUS_PENDING) {
                                val progress = if (item.total > 0L) item.downloaded.toFloat() / item.total.toFloat() else 0f
                                LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (item.status == DownloadManager.STATUS_SUCCESSFUL) {
                                    IconButton(onClick = {
                                        val uri: Uri? = (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).getUriForDownloadedFile(item.id)
                                        if (uri != null) {
                                            val mime = (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).getMimeTypeForDownloadedFile(item.id) ?: "*/*"
                                            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                            runCatching { context.startActivity(intent) }
                                        }
                                    }) { Icon(Icons.Rounded.OpenInNew, contentDescription = "بازکردن فایل", tint = DownloadGold) }
                                }
                                IconButton(onClick = {
                                    (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(item.id)
                                    NoorDownloadManager.forget(context, item.id)
                                    refresh()
                                }) { Icon(Icons.Rounded.Delete, contentDescription = "حذف دانلود", tint = DownloadCream.copy(alpha = .8f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
