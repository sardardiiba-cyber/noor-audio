package ir.noor.audio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import ir.noor.audio.catalog.CatalogItem
import ir.noor.audio.catalog.ContentType
import ir.noor.audio.download.DownloadStatus
import ir.noor.audio.ui.theme.Noor

@Composable
fun ContentScreen(viewModel: NoorViewModel, nav: NavHostController, id: String) {
    val state by viewModel.catalog.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val download = rememberDownloader(viewModel)
    val context = LocalContext.current
    val c = Noor.colors

    val profile = state.catalog?.profile?.takeIf { id == PROFILE_ID }
    val item: CatalogItem? = if (profile != null) null else state.catalog?.items?.firstOrNull { it.id == id }
    val title = profile?.title?.ifBlank { "معرفی شخصیت" } ?: item?.title
    val image = profile?.image ?: item?.image.orEmpty()
    val body = profile?.body ?: item?.content.orEmpty()

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(item?.type?.label ?: "دنیای نور", onBack = { nav.popBackStack() }) {
            if (body.isNotBlank()) {
                IconButton(onClick = { viewModel.setReaderScale(settings.readerScale - 0.15f) }) {
                    Icon(Icons.Rounded.TextDecrease, "قلم کوچک‌تر", tint = c.gold)
                }
                IconButton(onClick = { viewModel.setReaderScale(settings.readerScale + 0.15f) }) {
                    Icon(Icons.Rounded.TextIncrease, "قلم بزرگ‌تر", tint = c.gold)
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (title == null) {
                EmptyState(Icons.Rounded.ErrorOutline, "محتوا در دسترس نیست", "ممکن است از فهرست حذف شده باشد.")
                return@Column
            }
            if (image.isNotBlank()) {
                AsyncImage(
                    image, null,
                    Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(CardShape),
                    contentScale = ContentScale.Crop
                )
            }
            Text(title, style = MaterialTheme.typography.headlineMedium, color = c.gold, modifier = Modifier.padding(top = 14.dp))
            val meta = listOf(profile?.subtitle.orEmpty(), item?.category.orEmpty(), item?.publishedAt?.let { persianDate(it) }.orEmpty())
                .filter { it.isNotBlank() }.joinToString(" • ")
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            StarDivider(Modifier.padding(vertical = 10.dp))
            item?.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = c.textMuted)
            }

            if (item != null) {
                val saved = downloads.firstOrNull {
                    it.sourceId == item.id && it.status == DownloadStatus.COMPLETED &&
                        it.url == item.url && it.revision == item.revision
                } ?: downloads.firstOrNull { it.sourceId == item.id && it.status == DownloadStatus.COMPLETED }
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (item.type) {
                        ContentType.AUDIO -> {
                            GoldButton("پخش", {
                                viewModel.playOnline(state.catalog?.items.orEmpty().filter { it.category == item.category }, item.id)
                                nav.navigate("now") { launchSingleTop = true }
                            }, Modifier.weight(1f), Icons.Rounded.PlayArrow)
                        }
                        ContentType.PDF -> {
                            if (saved != null) {
                                GoldButton("مطالعه", { nav.navigate("pdf/${saved.id}") }, Modifier.weight(1f), Icons.AutoMirrored.Rounded.MenuBook)
                            } else {
                                GoldButton("دانلود برای مطالعه", { download(item) }, Modifier.weight(1f), Icons.Rounded.Download)
                            }
                        }
                        ContentType.FILE -> {
                            if (saved != null) {
                                GoldButton("باز کردن فایل", {
                                    openFile(context, saved) { viewModel.message("برنامه‌ای برای باز کردن این فایل پیدا نشد.") }
                                }, Modifier.weight(1f), Icons.AutoMirrored.Rounded.OpenInNew)
                            } else {
                                GoldButton("دانلود", { download(item) }, Modifier.weight(1f), Icons.Rounded.Download)
                            }
                        }
                        ContentType.LINK -> {
                            GoldButton("باز کردن پیوند", {
                                openLink(context, item.url) { viewModel.message("مرورگری پیدا نشد.") }
                            }, Modifier.weight(1f), Icons.AutoMirrored.Rounded.OpenInNew)
                        }
                        else -> Unit
                    }
                    if (item.type.downloadable) {
                        DownloadButton(item, downloads, viewModel, { download(item) }) {
                            viewModel.message("این فایل در حافظهٔ گوشی ذخیره شده است.")
                        }
                    }
                }
            }

            if (body.isNotBlank()) {
                val style = MaterialTheme.typography.bodyLarge
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        body.split("\n").filter { it.isNotBlank() }.forEach { paragraph ->
                            Text(
                                paragraph.trim(),
                                style = style.copy(
                                    fontSize = style.fontSize * settings.readerScale,
                                    lineHeight = style.lineHeight * settings.readerScale * 1.1f,
                                    textAlign = TextAlign.Start
                                ),
                                color = c.text
                            )
                        }
                    }
                }
            }
            item?.tags?.takeIf { it.isNotEmpty() }?.let { tags ->
                Text(tags.joinToString("  ") { "#$it" }, style = MaterialTheme.typography.labelMedium, color = c.emeraldBright, modifier = Modifier.padding(top = 14.dp))
            }
            Text(" ", modifier = Modifier.padding(bottom = 16.dp))
        }
        MiniPlayer(viewModel) { nav.navigate("now") { launchSingleTop = true } }
    }
}
