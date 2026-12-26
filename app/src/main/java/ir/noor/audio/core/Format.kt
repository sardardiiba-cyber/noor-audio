package ir.noor.audio.core

import java.util.Locale

/** Pure Persian formatting helpers (unit-tested, no Android dependencies). */
object Format {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun digits(value: String): String = buildString(value.length) {
        value.forEach { c -> append(if (c in '0'..'9') persianDigits[c - '0'] else c) }
    }

    fun number(value: Int): String = digits(value.toString())

    /** 03:07 or 1:02:09, in Persian digits. */
    fun time(ms: Long): String {
        val total = (ms.coerceAtLeast(0L)) / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        val text = if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
        return digits(text)
    }

    fun size(bytes: Long): String {
        if (bytes <= 0L) return digits("0") + " کیلوبایت"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        val (value, unit) = when {
            gb >= 1 -> String.format(Locale.US, "%.2f", gb) to "گیگابایت"
            mb >= 1 -> String.format(Locale.US, "%.1f", mb) to "مگابایت"
            else -> String.format(Locale.US, "%.0f", kb.coerceAtLeast(1.0)) to "کیلوبایت"
        }
        return digits(value).replace('.', '٫') + " " + unit
    }

    fun percent(done: Long, total: Long): Int =
        if (total <= 0L) 0 else ((done.coerceIn(0L, total) * 100) / total).toInt()

    fun speed(rate: Float): String {
        val text = if (rate % 1f == 0f) rate.toInt().toString() else rate.toString()
        return digits(text).replace('.', '٫') + "×"
    }

    /** Arabic/Persian letter variants unified so search finds both spellings. */
    fun searchKey(value: String): String = buildString(value.length) {
        value.lowercase().forEach { c ->
            when (c) {
                'ي', 'ى' -> append('ی')
                'ك' -> append('ک')
                'ة' -> append('ه')
                'أ', 'إ', 'آ' -> append('ا')
                '\u200c' -> append(' ')
                in '\u064B'..'\u065F', '\u0670' -> Unit // harakat
                in '۰'..'۹' -> append('0' + (c - '۰'))
                in '٠'..'٩' -> append('0' + (c - '٠'))
                else -> append(c)
            }
        }
    }.trim()
}
