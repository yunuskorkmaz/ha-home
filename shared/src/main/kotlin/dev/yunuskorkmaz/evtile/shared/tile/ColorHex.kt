package dev.yunuskorkmaz.evtile.shared.tile

object ColorHex {
    // "#RRGGBB" veya "#AARRGGBB" → ARGB. Geçersizse null.
    fun parse(text: String): Int? {
        val hex = text.trim().removePrefix("#")
        val value = hex.toLongOrNull(16) ?: return null
        return when (hex.length) {
            6 -> (0xFF000000L or value).toInt()
            8 -> value.toInt()
            else -> null
        }
    }
}
