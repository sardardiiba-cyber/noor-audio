package ir.noor.audio.download

import java.net.URLDecoder

/** File naming and resume rules, kept free of Android so they can be unit-tested. */
object FileNames {
    private const val MAX_LENGTH = 100
    private val ILLEGAL = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

    fun sanitize(value: String): String {
        val decoded = runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }.getOrDefault(value)
        val cleaned = decoded.substringAfterLast('/').substringAfterLast('\\')
            .replace(ILLEGAL, "_")
            .trim()
            .trim('.')
            .trim()
        if (cleaned.isEmpty()) return "noor_file"
        if (cleaned.length <= MAX_LENGTH) return cleaned
        val ext = extension(cleaned)
        return if (ext.isEmpty()) cleaned.take(MAX_LENGTH)
        else cleaned.take(MAX_LENGTH - ext.length - 1).trimEnd() + "." + ext
    }

    fun extension(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.length - 1) return ""
        val ext = name.substring(dot + 1)
        return if (ext.length <= 5 && ext.all { it.isLetterOrDigit() && it.code < 128 }) ext.lowercase() else ""
    }

    /** Picks the catalog file name, otherwise the URL's last segment, and ensures an extension. */
    fun forDownload(fileName: String, title: String, url: String, kind: DownloadKind): String {
        val fromUrl = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val urlExt = extension(sanitize(fromUrl))
        val base = sanitize(fileName.ifBlank { title })
        if (extension(base).isNotEmpty()) return base
        val ext = urlExt.ifEmpty {
            when (kind) {
                DownloadKind.AUDIO -> "mp3"
                DownloadKind.PDF -> "pdf"
                DownloadKind.FILE -> ""
            }
        }
        return if (ext.isEmpty()) base else "$base.$ext"
    }

    /** "name.mp3" -> "name (2).mp3" when the name is already used. */
    fun unique(name: String, taken: Collection<String>): String {
        val used = taken.map { it.lowercase() }.toHashSet()
        if (name.lowercase() !in used) return name
        val ext = extension(name)
        val stem = if (ext.isEmpty()) name else name.dropLast(ext.length + 1)
        val suffix = if (ext.isEmpty()) "" else ".$ext"
        var n = 2
        while ("$stem ($n)$suffix".lowercase() in used) n++
        return "$stem ($n)$suffix"
    }
}

object ResumeRules {
    sealed interface Action {
        /** Server continues from where the partial file ends. */
        data class Append(val total: Long) : Action
        /** Server sends the whole file; the partial file must be overwritten. */
        data class Restart(val total: Long) : Action
        data object AlreadyComplete : Action
        /** The partial file cannot be trusted; delete it and try again. */
        data object Discard : Action
        data object ServerError : Action
    }

    /** "bytes 100-999/1000" -> (100, 1000); "bytes * /1000" -> (null, 1000). Unknown total is 0. */
    fun parseContentRange(header: String?): Pair<Long?, Long> {
        if (header == null) return null to 0L
        val value = header.trim().removePrefix("bytes").trim()
        val range = value.substringBefore('/')
        val total = value.substringAfter('/', "").toLongOrNull() ?: 0L
        return range.substringBefore('-').toLongOrNull() to total
    }

    fun decide(existing: Long, code: Int, contentRange: String?, contentLength: Long): Action {
        val (start, total) = parseContentRange(contentRange)
        return when (code) {
            206 -> if (start == existing) {
                Action.Append(if (total > 0) total else if (contentLength >= 0) existing + contentLength else 0L)
            } else Action.Discard
            200 -> Action.Restart(contentLength.coerceAtLeast(0L))
            416 -> if (existing > 0 && existing == total) Action.AlreadyComplete else Action.Discard
            else -> Action.ServerError
        }
    }
}
