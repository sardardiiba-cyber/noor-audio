package ir.noor.audio.catalog

import org.json.JSONArray
import org.json.JSONObject

enum class ContentType(val key: String, val label: String) {
    AUDIO("audio", "صوت"),
    PDF("pdf", "کتاب و PDF"),
    FILE("file", "فایل"),
    PAGE("page", "مقاله"),
    NEWS("news", "اطلاعیه"),
    LINK("link", "پیوند");

    val downloadable: Boolean get() = this == AUDIO || this == PDF || this == FILE
}

data class CatalogItem(
    val id: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val type: ContentType,
    val url: String = "",
    val fileName: String = "",
    val content: String = "",
    val image: String = "",
    val publishedAt: String = "",
    val order: Int = Int.MAX_VALUE,
    val tags: List<String> = emptyList(),
    val featured: Boolean = false,
    val revision: Int = 1
)

data class CatalogProfile(
    val title: String = "",
    val subtitle: String = "",
    val image: String = "",
    val body: String = ""
) {
    val isEmpty: Boolean get() = title.isBlank() && body.isBlank()
}

data class Catalog(
    val version: Int,
    val updatedAt: String,
    val categories: List<String>,
    val profile: CatalogProfile?,
    val items: List<CatalogItem>,
    val skipped: Int = 0
)

class CatalogException(message: String) : Exception(message)

/**
 * Parses the public, versioned catalog. Unknown fields are ignored so newer catalogs keep working
 * with older apps; a broken catalog throws, so the last good copy is kept.
 */
object CatalogParser {
    const val MAX_CHARS = 4 * 1024 * 1024
    private val HTTPS = Regex("^https://[^/?#\\s@]+([/?#]\\S*)?$", RegexOption.IGNORE_CASE)

    fun isHttps(url: String): Boolean = HTTPS.matches(url)

    fun parse(raw: String): Catalog {
        if (raw.length > MAX_CHARS) throw CatalogException("catalog too large")
        val root = try {
            JSONObject(raw.removePrefix("\uFEFF").trim())
        } catch (e: Exception) {
            throw CatalogException("not a JSON object")
        }
        val version = (root.opt("version") as? Number)?.toInt() ?: 0
        if (version < 1) throw CatalogException("missing version")
        val array = root.optJSONArray("items") ?: throw CatalogException("missing items")

        var skipped = 0
        val seen = HashSet<String>()
        val items = mutableListOf<CatalogItem>()
        val categoryNames = readCategories(root.optJSONArray("categories"))

        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i)
            // Drafts are intentionally hidden and not counted as errors.
            if (o != null && !o.optBoolean("published", true)) continue
            val item = o?.let { readItem(it, categoryNames) }
            if (item == null || !seen.add(item.id)) skipped++ else items += item
        }
        if (items.isEmpty() && skipped > 0) throw CatalogException("no valid items")

        val sorted = items.sortedBy { it.order }
        val categories = LinkedHashSet<String>()
        categories.addAll(categoryNames.values)
        sorted.forEach { if (it.category.isNotBlank()) categories.add(it.category) }

        return Catalog(
            version = version,
            updatedAt = root.text("updatedAt"),
            categories = categories.filter { name -> sorted.any { it.category == name } },
            profile = root.optJSONObject("profile")?.let {
                CatalogProfile(
                    title = it.text("title"),
                    subtitle = it.text("subtitle"),
                    image = it.text("image").takeIf(::isHttps).orEmpty(),
                    body = it.text("body")
                )
            }?.takeUnless { it.isEmpty },
            items = sorted,
            skipped = skipped
        )
    }

    /** id -> title, in display order. Categories may be plain strings or {id,title,order}. */
    private fun readCategories(array: JSONArray?): Map<String, String> {
        if (array == null) return emptyMap()
        val list = (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i)
            if (o != null) {
                val title = o.text("title")
                if (title.isBlank()) null
                else Triple(o.text("id").ifBlank { title }, title, o.optInt("order", i))
            } else {
                val name = (array.opt(i) as? String)?.trim().orEmpty()
                if (name.isBlank()) null else Triple(name, name, i)
            }
        }
        return list.sortedBy { it.third }.associate { it.first to it.second }
    }

    private fun readItem(o: JSONObject, categories: Map<String, String>): CatalogItem? {
        val id = o.text("id")
        val title = o.text("title")
        if (id.isBlank() || title.isBlank()) return null
        val typeKey = o.text("type").lowercase().ifBlank { "audio" }
        val type = ContentType.entries.firstOrNull { it.key == typeKey } ?: return null
        val url = o.text("url")
        val content = o.text("content")
        val description = o.text("description")
        when (type) {
            ContentType.PAGE -> if (content.isBlank()) return null
            ContentType.NEWS -> if (content.isBlank() && description.isBlank()) return null
            else -> if (!isHttps(url)) return null
        }
        val category = o.text("category")
        val tags = o.optJSONArray("tags")
        return CatalogItem(
            id = id,
            title = title,
            description = description,
            category = categories[category] ?: category,
            type = type,
            url = if (isHttps(url)) url else "",
            fileName = o.text("fileName"),
            content = content,
            image = o.text("image").takeIf(::isHttps).orEmpty(),
            publishedAt = o.text("publishedAt"),
            order = o.optInt("order", Int.MAX_VALUE),
            tags = if (tags == null) emptyList()
            else (0 until tags.length()).mapNotNull { (tags.opt(it) as? String)?.trim()?.ifBlank { null } },
            featured = o.optBoolean("featured", false),
            revision = o.optInt("revision", 1)
        )
    }

    private fun JSONObject.text(key: String): String =
        if (isNull(key)) "" else optString(key).trim()
}
