package ir.noor.audio

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val NOOR_CATALOG_URL = "https://sardardiiba-cyber.github.io/noor-audio/catalog.json"
private const val NOOR_CATALOG_PREFS = "noor_online_catalog"
private const val NOOR_CATALOG_KEY = "cached_catalog_json"

private data class NoorCatalogItem(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val type: String,
    val url: String,
    val fileName: String,
    val content: String
)

private data class NoorCatalog(
    val version: Int,
    val updatedAt: String,
    val items: List<NoorCatalogItem>
)

private fun parseNoorCatalog(raw: String): NoorCatalog {
    val root = JSONObject(raw)
    val array = root.optJSONArray("items") ?: org.json.JSONArray()
    val parsed = buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val url = item.optString("url").trim()
            val type = item.optString("type", "audio").lowercase()
            val content = item.optString("content").trim()
            if (type !in setOf("audio", "pdf", "file", "page")) continue
            if (type == "page") { if (content.isBlank()) continue } else if (!url.startsWith("https://", true)) continue
            val id = item.optString("id").trim()
            val title = item.optString("title").trim()
            if (id.isBlank() || title.isBlank()) continue
            add(
                NoorCatalogItem(
                    id = id,
                    title = title,
                    description = item.optString("description"),
                    category = item.optString("category", "عمومی"),
                    type = type,
                    url = url,
                    fileName = item.optString("fileName").ifBlank { title + if (type == "pdf") ".pdf" else ".mp3" },
                    content = content
                )
            )
        }
    }
    return NoorCatalog(
        version = root.optInt("version", 1),
        updatedAt = root.optString("updatedAt"),
        items = parsed
    )
}

private suspend fun fetchNoorCatalog(): String = withContext(Dispatchers.IO) {
    val connection = (URL(NOOR_CATALOG_URL).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10000
        readTimeout = 10000
        requestMethod = "GET"
        setRequestProperty("Accept", "application/json")
    }
    try {
        if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

@Composable
fun NoorCatalogScreen(player: Player) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(NOOR_CATALOG_PREFS, Context.MODE_PRIVATE) }
    var catalog by remember {
        mutableStateOf(
            runCatching { prefs.getString(NOOR_CATALOG_KEY, null)?.let(::parseNoorCatalog) }.getOrNull()
        )
    }
    var loading by remember { mutableStateOf(false) }
    var selectedPage by remember { mutableStateOf<NoorCatalogItem?>(null) }
    var message by remember { mutableStateOf(if (catalog == null) "برای دریافت محتوای تازه، اتصال اینترنت را بررسی کنید." else "نمایش آخرین فهرست ذخیره‌شده") }

    fun refreshCatalog() {
        if (loading) return
        loading = true
        scope.launch {
            try {
                val raw = fetchNoorCatalog()
                val fresh = parseNoorCatalog(raw)
                prefs.edit().putString(NOOR_CATALOG_KEY, raw).apply()
                catalog = fresh
                message = "فهرست به‌روز شد · نسخه ${fresh.version}"
            } catch (_: Exception) {
                message = if (catalog == null) "دریافت کاتالوگ ممکن نشد. بعداً دوباره تلاش کنید." else "اینترنت در دسترس نیست؛ آخرین فهرست ذخیره‌شده نمایش داده می‌شود."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { refreshCatalog() }

    Column(Modifier.fillMaxSize().padding(top = 8.dp, bottom = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text("دنیای نور", color = androidx.compose.ui.graphics.Color(0xFFC9A66B), style = MaterialTheme.typography.titleLarge)
                Text(message, color = androidx.compose.ui.graphics.Color(0xFFF2E8D4).copy(alpha = .7f), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { refreshCatalog() }, enabled = !loading) {
                Icon(Icons.Rounded.Refresh, contentDescription = "به‌روزرسانی", tint = androidx.compose.ui.graphics.Color(0xFFC9A66B))
            }
        }

        if (loading) {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = androidx.compose.ui.graphics.Color(0xFFC9A66B))
            }
        }

        val catalogItems = catalog?.items.orEmpty()
        if (catalogItems.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (catalog == null) "فعلاً محتوایی دریافت نشده است." else "کاتالوگ هنوز محتوایی ندارد.",
                    color = androidx.compose.ui.graphics.Color(0xFFF2E8D4)
                )
                Text(
                    "با افزودن موارد به فایل catalog.json، محتوا در این صفحه نمایش داده می‌شود.",
                    color = androidx.compose.ui.graphics.Color(0xFFF2E8D4).copy(alpha = .65f),
                    modifier = Modifier.padding(top = 8.dp)
                )
                Button(onClick = { refreshCatalog() }, enabled = !loading, modifier = Modifier.padding(top = 12.dp)) {
                    Text("تلاش دوباره")
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(catalogItems, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color(0xFF1D3828))
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(item.title, color = androidx.compose.ui.graphics.Color(0xFFF2E8D4), style = MaterialTheme.typography.titleMedium)
                            Text("${item.category} · ${when (item.type) { "audio" -> "صوتی"; "pdf" -> "PDF"; "page" -> "صفحه"; else -> "فایل" }}", color = androidx.compose.ui.graphics.Color(0xFFC9A66B), style = MaterialTheme.typography.labelSmall)
                            if (item.description.isNotBlank()) {
                                Text(item.description, color = androidx.compose.ui.graphics.Color(0xFFF2E8D4).copy(alpha = .72f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (item.type == "page") {
                                    IconButton(onClick = { selectedPage = item }) {
                                        Icon(Icons.Rounded.MenuBook, contentDescription = "مطالعهٔ صفحه", tint = androidx.compose.ui.graphics.Color(0xFFC9A66B))
                                    }
                                }
                                if (item.type == "audio") {
                                    IconButton(onClick = {
                                        val metadata = MediaMetadata.Builder().setTitle(item.title).build()
                                        player.setMediaItem(MediaItem.Builder().setUri(item.url).setMediaMetadata(metadata).build())
                                        player.prepare()
                                        player.play()
                                    }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "پخش آنلاین", tint = androidx.compose.ui.graphics.Color(0xFFC9A66B))
                                    }
                                }
                                if (item.type != "page") IconButton(onClick = {
                                    val kind = when (item.type) {
                                        "audio" -> NoorDownloadManager.Kind.AUDIO
                                        "pdf" -> NoorDownloadManager.Kind.PDF
                                        else -> NoorDownloadManager.Kind.OTHER
                                    }
                                    runCatching { NoorDownloadManager.enqueue(context, item.url, item.fileName, kind) }
                                        .onSuccess { message = "دانلود «${item.title}» به صف اضافه شد." }
                                        .onFailure { message = "شروع دانلود ممکن نشد؛ لینک فایل را بررسی کنید." }
                                }) {
                                    Icon(Icons.Rounded.Download, contentDescription = "دانلود", tint = androidx.compose.ui.graphics.Color(0xFFC9A66B))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    selectedPage?.let { page ->
        AlertDialog(
            onDismissRequest = { selectedPage = null },
            title = { Text(page.title) },
            text = { Text(page.content) },
            confirmButton = { TextButton(onClick = { selectedPage = null }) { Text("بستن") } }
        )
    }
}
