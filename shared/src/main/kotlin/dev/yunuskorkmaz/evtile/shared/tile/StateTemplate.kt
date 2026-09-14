package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

// Saat, config'teki entity'lerin durumunu tek POST /api/template çağrısıyla
// okur (/api/states tüm entity'leri çeker; saatte kullanılmaz).
object StateTemplate {

    // HA entity id biçimi. Template metnine yalnızca buna uyan id'ler girer;
    // tırnak veya Jinja sözdizimi taşıyan bir id şablonu bozamaz.
    private val ENTITY_ID = Regex("^[a-z0-9_]+\\.[a-z0-9_]+$")

    fun entityIds(config: TileConfig): List<String> =
        (config.header.map { it.entityId } + config.buttons.map { it.entityId } + listOfNotNull(config.footer?.entityId))
            .filter { ENTITY_ID.matches(it) }
            .distinct()

    // Çıktı: {"<id>": {"s": durum, "u": birim|null, "c": last_changed|null}, ...}
    // last_changed UTC ISO olarak gelir; yerel saate çevirme ValueFormatter'da.
    fun build(entityIds: List<String>): String {
        val entries = entityIds.filter { ENTITY_ID.matches(it) }.joinToString(",\n") { id ->
            val (domain, objectId) = id.split('.', limit = 2)
            val stateObject = "states.$domain.$objectId"
            "\"$id\": {" +
                "\"s\": states('$id'), " +
                "\"u\": state_attr('$id', 'unit_of_measurement'), " +
                "\"c\": ($stateObject.last_changed.isoformat() if $stateObject else none)" +
                "}"
        }
        return "{{ {\n$entries\n} | tojson }}"
    }

    private val json = Json { ignoreUnknownKeys = true }

    // Bozuk yanıtta null.
    fun parse(rendered: String): Map<String, EntityValue>? {
        val root = try {
            json.parseToJsonElement(rendered) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return null

        return root.mapNotNull { (id, element) ->
            val fields = element as? JsonObject ?: return@mapNotNull null
            val state = fields.string("s") ?: return@mapNotNull null
            id to EntityValue(state = state, unit = fields.string("u"), lastChanged = fields.string("c"))
        }.toMap()
    }

    private fun JsonObject.string(key: String): String? =
        (this[key]?.takeUnless { it is JsonNull } as? JsonPrimitive)?.contentOrNull
}
