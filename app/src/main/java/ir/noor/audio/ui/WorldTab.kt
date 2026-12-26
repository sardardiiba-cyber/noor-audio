package ir.noor.audio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.noor.audio.R
import ir.noor.audio.catalog.CatalogError
import ir.noor.audio.catalog.CatalogItem
import ir.noor.audio.catalog.CatalogProfile
import ir.noor.audio.catalog.ContentType
import ir.noor.audio.core.Format
import ir.noor.audio.download.DownloadRecord
import ir.noor.audio.download.DownloadStatus
import ir.noor.audio.ui.theme.Noor

const val PROFILE_ID = "__profile"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldTab(viewModel: NoorViewModel, onOpen: (String) -> Unit) {
    val state by viewModel.catalog.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val download = rememberDownloader(viewModel)
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("") }
    val c = Noor.colors
    val catalog = state.catalog

    val items = remember(catalog, query, category, type) {
        val key = Format.searchKey(query)
        catalog?.items.orEmpty().filter {
            it.type != ContentType.NEWS && it.type != ContentType.LINK &&
                (category.isEmpty() || it.category == category) &&
                (type.isEmpty() || it.type.key == type) &&
                (key.isEmpty() || Format.searchKey("${it.title} ${it.description} ${it.tags.joinToString(" ")}").contains(key))
        }
    }
    val news = remember(catalog) { catalog?.items.orEmpty().filter { it.type == ContentType.NEWS } }
    val links = remember(catalog) { catalog?.items.orEmpty().filter { it.type == ContentType.LINK } }
    val featured = remember(catalog) { catalog?.items.orEmpty().filter { it.featured && it.type != ContentType.NEWS && it.type != ContentType.LINK } }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.refreshCatalog(true) },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
            item {
                TopBar(
                    "دنیای نور",
                    subtitle = if (state.lastSync > 0) "آخرین دریافت: ${persianDate(state.lastSync)}" else "کتابخانهٔ برخط"
                ) {
                    IconButton(onClick = { viewModel.refreshCatalog(true) }) { Icon(Icons.Rounded.Refresh, "به‌روزرسانی", tint = c.gold) }
                }
            }
            if (catalog != null && state.error != null) {
                item {
                    val text = when (state.error) {
                        CatalogError.OFFLINE -> "آفلاین هستید. نسخهٔ ذخیره‌شده نمایش داده می‌شود."
                        CatalogError.INVALID -> "فهرست تازهٔ سرور معتبر نبود؛ نسخهٔ سالم قبلی حفظ شد."
                        else -> "دریافت اطلاعات تازه ممکن نشد. نسخهٔ ذخیره‌شده نمایش داده می‌شود."
                    }
                    Banner(Icons.Rounded.CloudOff, text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }
            }
            if (catalog == null) {
                item {
                    if (state.loading || state.refreshing) {
                        Box(Modifier.fillMaxWidth().padding(60.dp), contentAlignment = Alignment.Center) { NoorLoader() }
                    } else {
                        EmptyState(
                            Icons.Rounded.CloudOff,
                            "محتوایی ذخیره نشده است",
                            if (state.error == CatalogError.OFFLINE) "برای دریافت محتوا به اینترنت نیاز است."
                            else "دریافت محتوا از سرور ممکن نشد. کمی بعد دوباره تلاش کنید.",
                            actionLabel = "تلاش دوباره",
                            onAction = { viewModel.refreshCatalog(true) }
                        )
                    }
                }
                return@LazyColumn
            }

            item { ProfileCard(catalog.profile) { onOpen(PROFILE_ID) } }

            if (news.isNotEmpty()) {
                item { SectionTitle("اخبار و اطلاعیه‌ها", Modifier.padding(horizontal = 16.dp)) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(news, key = { it.id }) { n ->
                            NoorCard(Modifier.width(250.dp), onClick = { onOpen(n.id) }) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall, color = c.gold, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(n.description.ifBlank { n.content }, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(persianDate(n.publishedAt), style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                                }
                            }
                        }
                    }
                }
            }

            if (featured.isNotEmpty()) {
                item { SectionTitle("برگزیده‌ها", Modifier.padding(horizontal = 16.dp)) }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(featured, key = { it.id }) { f ->
                            Column(Modifier.width(128.dp).clip(CardShape).clickable { onOpen(f.id) }) {
                                Cover(f.image, icon(f.type), 128.dp)
                                Text(f.title, style = MaterialTheme.typography.labelLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(4.dp))
                            }
                        }
                    }
                }
            }

            val hasLibrary = catalog.items.any { it.type != ContentType.NEWS && it.type != ContentType.LINK }
            if (hasLibrary) {
                item {
                    Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) {
                        SearchField(query, { query = it }, "جست‌وجو در دنیای نور")
                        if (catalog.categories.isNotEmpty()) {
                            LazyRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Chip("همهٔ موضوع‌ها", category.isEmpty()) { category = "" } }
                                items(catalog.categories) { name -> Chip(name, category == name) { category = name } }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { Chip("همه", type.isEmpty()) { type = "" } }
                            val present = ContentType.entries.filter { t ->
                                t != ContentType.NEWS && t != ContentType.LINK && catalog.items.any { it.type == t }
                            }
                            items(present) { t -> Chip(t.label, type == t.key) { type = t.key } }
                        }
                    }
                }
                items(items, key = { it.id }) { item ->
                    ContentRow(
                        item = item,
                        records = downloads,
                        onOpen = { onOpen(item.id) },
                        onPlay = { viewModel.playOnline(items, item.id) },
                        viewModel = viewModel,
                        onDownload = { download(item) }
                    )
                }
                if (items.isEmpty()) {
                    item { EmptyState(Icons.Rounded.AutoStories, "نتیجه‌ای پیدا نشد", "صافی یا عبارت دیگری را امتحان کنید.") }
                }
            } else if (news.isEmpty() && links.isEmpty()) {
                item {
                    EmptyState(Icons.Rounded.AutoStories, "هنوز محتوایی منتشر نشده", "صوت‌ها، کتاب‌ها و مقاله‌ها پس از انتشار همین‌جا دیده می‌شوند.")
                }
            }

            if (links.isNotEmpty()) {
                item { SectionTitle("پیوندهای مفید", Modifier.padding(horizontal = 16.dp)) }
                items(links, key = { it.id }) { link ->
                    ContentRow(link, downloads, onOpen = { onOpen(link.id) }, onPlay = {}, viewModel = viewModel, onDownload = {})
                }
            }
        }
    }
}

/** Dedicated section for the featured religious figure; filled only from the catalog. */
@Composable
private fun ProfileCard(profile: CatalogProfile?, onOpen: () -> Unit) {
    val c = Noor.colors
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.emerald.copy(alpha = if (c.isDark) .5f else .14f), c.surface)))
            .starLattice(c.gold.copy(alpha = .07f), 48.dp)
            .border(1.dp, c.gold.copy(alpha = .4f), shape)
            .then(if (profile != null) Modifier.clickable(onClick = onOpen) else Modifier)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(width = 76.dp, height = 96.dp)
                    .clip(ArchShape(12.dp))
                    .background(c.surfaceHigh)
                    .border(1.dp, c.gold.copy(alpha = .6f), ArchShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(painterResource(R.drawable.ic_noor_word), null, colorFilter = ColorFilter.tint(c.gold), modifier = Modifier.size(44.dp))
                if (!profile?.image.isNullOrBlank()) {
                    coil.compose.AsyncImage(profile?.image, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(profile?.title?.ifBlank { null } ?: "معرفی شخصیت", style = MaterialTheme.typography.headlineSmall, color = c.gold)
                Text(
                    if (profile == null) "این بخش پس از تکمیل اطلاعات نمایش داده می‌شود."
                    else profile.subtitle.ifBlank { "برای خواندن معرفی لمس کنید." },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted
                )
            }
        }
    }
}

@Composable
private fun ContentRow(
    item: CatalogItem,
    records: List<DownloadRecord>,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    viewModel: NoorViewModel,
    onDownload: () -> Unit
) {
    val c = Noor.colors
    NoorCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), onClick = onOpen) {
        Row(Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(item.image, icon(item.type), 58.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    listOf(item.type.label, item.category).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.gold
                )
            }
            if (item.type == ContentType.AUDIO) {
                IconButton(onClick = onPlay) { Icon(Icons.Rounded.PlayArrow, "پخش", tint = c.gold) }
            }
            if (item.type.downloadable) DownloadButton(item, records, viewModel, onDownload, onOpen)
        }
    }
}

/** One control that reflects the whole life of a download. */
@Composable
fun DownloadButton(
    item: CatalogItem,
    records: List<DownloadRecord>,
    viewModel: NoorViewModel,
    onDownload: () -> Unit,
    onOpenFile: () -> Unit
) {
    val c = Noor.colors
    val mine = records.filter { it.sourceId == item.id }
    val exact = mine.firstOrNull { it.url == item.url && it.revision == item.revision }
    when {
        exact == null && mine.any { it.status == DownloadStatus.COMPLETED } ->
            IconButton(onClick = onDownload) { Icon(Icons.Rounded.Update, "دریافت نسخهٔ تازه", tint = c.emeraldBright) }
        exact == null -> IconButton(onClick = onDownload) { Icon(Icons.Rounded.Download, "دانلود", tint = c.gold) }
        exact.status == DownloadStatus.COMPLETED ->
            IconButton(onClick = onOpenFile) { Icon(Icons.Rounded.DownloadDone, "دانلود شده", tint = c.emeraldBright) }
        exact.status == DownloadStatus.PAUSED ->
            IconButton(onClick = { viewModel.resumeDownload(exact.id) }) { Icon(Icons.Rounded.Download, "ادامهٔ دانلود", tint = c.textMuted) }
        exact.status == DownloadStatus.FAILED ->
            IconButton(onClick = { viewModel.resumeDownload(exact.id) }) { Icon(Icons.Rounded.ErrorOutline, "تلاش دوباره", tint = c.danger) }
        else -> IconButton(onClick = { viewModel.pauseDownload(exact.id) }) {
            Box(contentAlignment = Alignment.Center) {
                if (exact.total > 0) {
                    CircularProgressIndicator(
                        progress = { Format.percent(exact.downloaded, exact.total) / 100f },
                        modifier = Modifier.size(30.dp), color = c.gold, trackColor = c.outline, strokeWidth = 2.dp
                    )
                } else {
                    CircularProgressIndicator(Modifier.size(30.dp), color = c.gold, strokeWidth = 2.dp)
                }
                Icon(Icons.Rounded.Pause, "توقف دانلود", tint = c.gold, modifier = Modifier.size(16.dp))
            }
        }
    }
}
