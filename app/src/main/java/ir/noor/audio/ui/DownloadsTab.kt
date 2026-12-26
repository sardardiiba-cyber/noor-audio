package ir.noor.audio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import ir.noor.audio.catalog.ContentType
import ir.noor.audio.core.Format
import ir.noor.audio.download.DownloadKind
import ir.noor.audio.download.DownloadRecord
import ir.noor.audio.download.DownloadStatus
import ir.noor.audio.ui.theme.Noor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoilApi::class)
@Composable
fun DownloadsTab(viewModel: NoorViewModel, onReadPdf: (String) -> Unit) {
    val records by viewModel.downloads.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = Noor.colors
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var toDelete by remember { mutableStateOf<DownloadRecord?>(null) }
    var confirmCache by remember { mutableStateOf(false) }
    var cacheVersion by remember { mutableIntStateOf(0) }

    val cacheBytes by produceState(0L, cacheVersion) {
        value = withContext(Dispatchers.IO) {
            context.cacheDir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
        }
    }
    val savedBytes = records.filter { it.status == DownloadStatus.COMPLETED }.sumOf { it.total }
    val visible = when (filter) {
        1 -> records.filter { it.kind == DownloadKind.AUDIO }
        2 -> records.filter { it.kind == DownloadKind.PDF }
        3 -> records.filter { it.kind == DownloadKind.FILE }
        else -> records
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { TopBar("دانلودها", subtitle = "در پوشهٔ Download/NOOR گوشی") }
        item {
            NoorCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("فایل‌های دانلودشده: ${Format.size(savedBytes)}", style = MaterialTheme.typography.titleSmall, color = c.text)
                    Text("حافظهٔ موقت (تصویرها): ${Format.size(cacheBytes)}", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                    LineButton("پاک کردن حافظهٔ موقت", { confirmCache = true }, Modifier.padding(top = 10.dp), Icons.Rounded.CleaningServices)
                }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("همه", "صوتی", "PDF", "سایر").forEachIndexed { i, label -> Chip(label, filter == i) { filter = i } }
            }
        }
        items(visible, key = { it.id }) { record ->
            DownloadRow(
                record,
                onPause = { viewModel.pauseDownload(record.id) },
                onResume = { viewModel.resumeDownload(record.id) },
                onDelete = { toDelete = record },
                onOpen = {
                    when (record.kind) {
                        DownloadKind.AUDIO -> viewModel.playDownload(record)
                        DownloadKind.PDF -> onReadPdf(record.id)
                        DownloadKind.FILE -> openFile(context, record) {
                            viewModel.message("برنامه‌ای برای باز کردن این فایل پیدا نشد.")
                        }
                    }
                }
            )
        }
        if (visible.isEmpty()) {
            item {
                EmptyState(Icons.Rounded.DownloadForOffline, "هنوز چیزی دانلود نشده", "از «دنیای نور» فایل‌ها را دانلود کنید تا بدون اینترنت هم در دسترس باشند.")
            }
        }
    }

    toDelete?.let { record ->
        ConfirmDialog(
            title = "حذف دانلود",
            body = "«${record.title}» از حافظهٔ گوشی پاک می‌شود.",
            confirm = "حذف",
            onConfirm = { viewModel.deleteDownload(record) },
            onDismiss = { toDelete = null }
        )
    }
    if (confirmCache) {
        ConfirmDialog(
            title = "پاک کردن حافظهٔ موقت",
            body = "فقط تصویرهای ذخیره‌شدهٔ موقت پاک می‌شوند. فایل‌های دانلودشده و متن مقاله‌ها باقی می‌مانند.",
            confirm = "پاک کن",
            onConfirm = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        context.imageLoader.diskCache?.clear()
                        context.cacheDir.listFiles()?.forEach { if (it.name != "image_cache") it.deleteRecursively() }
                    }
                    context.imageLoader.memoryCache?.clear()
                    cacheVersion++
                    viewModel.message("حافظهٔ موقت پاک شد.")
                }
            },
            onDismiss = { confirmCache = false }
        )
    }
}

@Composable
private fun DownloadRow(
    record: DownloadRecord,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit
) {
    val c = Noor.colors
    val done = record.status == DownloadStatus.COMPLETED
    val percent = Format.percent(record.downloaded, record.total)
    val amount = if (record.total > 0) "${Format.size(record.downloaded)} از ${Format.size(record.total)}" else Format.size(record.downloaded)
    val status = when (record.status) {
        DownloadStatus.QUEUED -> "در صف؛ با وصل بودن اینترنت ادامه می‌یابد"
        DownloadStatus.RUNNING -> "${Format.number(percent)}٪ — $amount"
        DownloadStatus.PAUSED -> "متوقف شد — $amount"
        DownloadStatus.FAILED -> record.error.message
        DownloadStatus.COMPLETED -> "${Format.size(record.total)} • ${persianDate(record.completedAt)}"
    }
    val type = when (record.kind) {
        DownloadKind.AUDIO -> ContentType.AUDIO
        DownloadKind.PDF -> ContentType.PDF
        DownloadKind.FILE -> ContentType.FILE
    }
    NoorCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), onClick = if (done) onOpen else null) {
        Row(Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover("", icon(type), 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(record.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(status, style = MaterialTheme.typography.bodySmall, color = if (record.status == DownloadStatus.FAILED) c.danger else c.textMuted)
                if (!done && record.status != DownloadStatus.FAILED) {
                    if (record.status == DownloadStatus.RUNNING && record.total <= 0) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp), color = c.gold, trackColor = c.outline)
                    } else {
                        LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), color = c.gold, trackColor = c.outline)
                    }
                }
            }
            when (record.status) {
                DownloadStatus.QUEUED, DownloadStatus.RUNNING -> IconButton(onClick = onPause) { Icon(Icons.Rounded.Pause, "توقف", tint = c.gold) }
                DownloadStatus.PAUSED -> IconButton(onClick = onResume) { Icon(Icons.Rounded.PlayArrow, "ادامه", tint = c.gold) }
                DownloadStatus.FAILED -> IconButton(onClick = onResume) { Icon(Icons.Rounded.Refresh, "تلاش دوباره", tint = c.gold) }
                DownloadStatus.COMPLETED -> IconButton(onClick = onOpen) {
                    Icon(
                        when (record.kind) {
                            DownloadKind.AUDIO -> Icons.Rounded.PlayArrow
                            DownloadKind.PDF -> Icons.AutoMirrored.Rounded.MenuBook
                            DownloadKind.FILE -> Icons.AutoMirrored.Rounded.OpenInNew
                        },
                        "باز کردن", tint = c.gold
                    )
                }
            }
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, "حذف", tint = c.textMuted) }
        }
    }
}
