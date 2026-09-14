package dev.yunuskorkmaz.evtile.shared.config

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

// TileConfig <-> JSON. Bozuk veya uyumsuz girdi exception değil null döner.
object ConfigJson {

    private val json = Json {
        // Yeni sürümün eklediği alanlar eski uygulamayı bozmasın.
        ignoreUnknownKeys = true
        // Bilinmeyen enum değeri, varsayılanı olan alanda varsayılana düşer.
        coerceInputValues = true
        encodeDefaults = true
    }

    fun encode(config: TileConfig): String = json.encodeToString(TileConfig.serializer(), config)

    fun encodeForExport(config: TileConfig): String = encode(config.withoutToken())

    fun decode(text: String): TileConfig? =
        try {
            json.decodeFromString(TileConfig.serializer(), text)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
}
