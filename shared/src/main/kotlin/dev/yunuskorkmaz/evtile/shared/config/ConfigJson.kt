package dev.yunuskorkmaz.evtile.shared.config

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

// AppConfig <-> JSON. Bozuk veya uyumsuz girdi exception değil null döner.
// v1 (header/buttons/footer) JSON'u okunurken v2'ye çevrilir.
object ConfigJson {

    private val json = Json {
        // Yeni sürümün eklediği alanlar eski uygulamayı bozmasın.
        ignoreUnknownKeys = true
        // Bilinmeyen enum değeri, varsayılanı olan alanda varsayılana düşer.
        coerceInputValues = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun encode(config: AppConfig): String = json.encodeToString(AppConfig.serializer(), config)

    fun encodeForExport(config: AppConfig): String = encode(config.withoutToken())

    fun decode(text: String): AppConfig? =
        try {
            val root = json.parseToJsonElement(text) as? JsonObject ?: return null
            val version = root["version"]?.jsonPrimitive?.intOrNull ?: 1
            if (version >= AppConfig.CURRENT_VERSION || "tiles" in root) {
                json.decodeFromJsonElement(AppConfig.serializer(), root)
            } else {
                json.decodeFromJsonElement(LegacyConfigV1.serializer(), root).toAppConfig()
            }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
}
