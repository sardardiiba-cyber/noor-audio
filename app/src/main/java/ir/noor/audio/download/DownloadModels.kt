package ir.noor.audio.download

import org.json.JSONArray
import org.json.JSONObject

enum class DownloadKind(val folder: String) { AUDIO("Audio"), PDF("PDF"), FILE("Files") }

enum class DownloadStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED }

enum class DownloadError(val message: String) {
    NONE(""),
    NETWORK("اتصال برقرار نشد. اینترنت را بررسی و دوباره تلاش کنید."),
    SERVER("سرور فایل را ارسال نکرد. نشانی فایل را بررسی کنید."),
    NOT_DIRECT("این نشانی لینک مستقیم فایل نیست."),
    INVALID_FILE("فایل دریافت‌شده سالم نیست."),
    NO_SPACE("فضای خالی گوشی کافی نیست."),
    STORAGE("ذخیرهٔ فایل ممکن نشد. اجازهٔ دسترسی به حافظه را بررسی کنید."),
    UNKNOWN("دانلود ناموفق بود.")
}

data class DownloadRecord(
    val id: String,
    val sourceId: String,
    val url: String,
    val title: String,
    val kind: DownloadKind,
    val fileName: String,
    val revision: Int = 1,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val downloaded: Long = 0L,
    val total: Long = 0L,
    /** ETag or Last-Modified of the partial file, used to resume safely. */
    val validator: String = "",
    val error: DownloadError = DownloadError.NONE,
    val createdAt: Long = 0L,
    val completedAt: Long = 0L,
    val localUri: String = ""
)

object DownloadCodec {
    fun encode(records: List<DownloadRecord>): String = JSONArray().apply {
        records.forEach { r ->
            put(
                JSONObject()
                    .put("id", r.id)
                    .put("source", r.sourceId)
                    .put("url", r.url)
                    .put("title", r.title)
                    .put("kind", r.kind.name)
                    .put("fileName", r.fileName)
                    .put("revision", r.revision)
                    .put("status", r.status.name)
                    .put("downloaded", r.downloaded)
                    .put("total", r.total)
                    .put("validator", r.validator)
                    .put("error", r.error.name)
                    .put("created", r.createdAt)
                    .put("completed", r.completedAt)
                    .put("localUri", r.localUri)
            )
        }
    }.toString()

    fun decode(raw: String?): List<DownloadRecord> = runCatching {
        val array = JSONArray(raw ?: return emptyList())
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            runCatching {
                DownloadRecord(
                    id = o.getString("id"),
                    sourceId = o.optString("source"),
                    url = o.getString("url"),
                    title = o.optString("title"),
                    kind = DownloadKind.valueOf(o.getString("kind")),
                    fileName = o.getString("fileName"),
                    revision = o.optInt("revision", 1),
                    status = DownloadStatus.valueOf(o.getString("status")),
                    downloaded = o.optLong("downloaded"),
                    total = o.optLong("total"),
                    validator = o.optString("validator"),
                    error = DownloadError.entries.firstOrNull { it.name == o.optString("error") } ?: DownloadError.NONE,
                    createdAt = o.optLong("created"),
                    completedAt = o.optLong("completed"),
                    localUri = o.optString("localUri")
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())
}
