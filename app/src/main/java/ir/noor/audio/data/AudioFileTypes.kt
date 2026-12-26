package ir.noor.audio.data

/** MIME-first audio detection with a safe extension fallback for document providers. */
object AudioFileTypes {
    private val extensions = setOf(
        "mp3", "m4a", "m4b", "aac", "wav", "flac", "ogg", "oga", "opus",
        "amr", "3gp", "wma", "aiff", "aif", "ape", "alac"
    )

    fun isAudio(mimeType: String, displayName: String): Boolean {
        if (mimeType.trim().lowercase().startsWith("audio/")) return true
        val extension = displayName.substringAfterLast('.', "").lowercase()
        return extension in extensions
    }
}
