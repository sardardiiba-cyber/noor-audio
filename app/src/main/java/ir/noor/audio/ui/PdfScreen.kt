package ir.noor.audio.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.noor.audio.NoorApplication
import ir.noor.audio.core.Format
import ir.noor.audio.ui.theme.Noor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** PdfRenderer is not thread-safe, so all access goes through one lock. */
private class Document(private val file: ParcelFileDescriptor) {
    private val renderer = PdfRenderer(file)
    private val lock = Mutex()
    private var closed = false
    val pageCount = renderer.pageCount

    suspend fun render(index: Int, width: Int): Bitmap? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (closed) return@withLock null
            runCatching {
                renderer.openPage(index).use { page ->
                    val height = (width.toLong() * page.height / page.width).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }.getOrNull()
        }
    }

    suspend fun close() = lock.withLock {
        if (!closed) {
            closed = true
            renderer.close()
            file.close()
        }
    }
}

@Composable
fun PdfScreen(viewModel: NoorViewModel, recordId: String, onBack: () -> Unit) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val record = downloads.firstOrNull { it.id == recordId }
    val context = LocalContext.current
    val c = Noor.colors
    var zoom by remember { mutableFloatStateOf(1f) }
    val list = rememberLazyListState()

    val document = remember(record?.localUri) {
        record?.localUri?.takeIf { it.isNotBlank() }?.let { uri ->
            runCatching {
                context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.let(::Document)
            }.getOrNull()
        }
    }
    DisposableEffect(document) {
        onDispose {
            val scope = (context.applicationContext as NoorApplication).appScope
            scope.launch { document?.close() }
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(
            record?.title ?: "مطالعه",
            subtitle = document?.let { "صفحهٔ ${Format.number(list.firstVisibleItemIndex + 1)} از ${Format.number(it.pageCount)}" },
            onBack = onBack
        ) {
            IconButton(onClick = { zoom = (zoom - 0.5f).coerceAtLeast(1f) }, enabled = zoom > 1f) {
                Icon(Icons.Rounded.ZoomOut, "کوچک‌نمایی", tint = c.gold)
            }
            IconButton(onClick = { zoom = (zoom + 0.5f).coerceAtMost(2.5f) }, enabled = zoom < 2.5f) {
                Icon(Icons.Rounded.ZoomIn, "بزرگ‌نمایی", tint = c.gold)
            }
        }
        if (document == null) {
            EmptyState(Icons.Rounded.ErrorOutline, "باز کردن فایل ممکن نشد", "فایل حذف شده یا آسیب دیده است.")
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val pageWidth = maxWidth * zoom
                val pixels = with(LocalDensity.current) { pageWidth.roundToPx() }.coerceIn(1, 2200)
                Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    LazyColumn(
                        state = list,
                        modifier = Modifier.width(pageWidth).fillMaxHeight(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(document.pageCount) { index -> PdfPage(document, index, pixels) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(document: Document, index: Int, width: Int) {
    val bitmap by produceState<Bitmap?>(null, document, index, width) {
        value = document.render(index, width)
    }
    val page = bitmap
    if (page == null) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.72f).background(Color.White), contentAlignment = Alignment.Center) { NoorLoader() }
    } else {
        Image(page.asImageBitmap(), "صفحهٔ ${index + 1}", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
    }
}
