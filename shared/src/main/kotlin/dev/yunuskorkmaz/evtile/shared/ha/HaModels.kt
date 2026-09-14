package dev.yunuskorkmaz.evtile.shared.ha

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// GET /api/config yanıtının kullanılan kısmı.
@Serializable
data class InstanceConfig(
    val version: String,
    @SerialName("location_name") val locationName: String = "",
)

data class InstanceInfo(
    val version: String,
    val locationName: String,
    val latencyMs: Long,
)

// GET /api/states dizisinin bir elemanı.
@Serializable
data class EntityState(
    @SerialName("entity_id") val entityId: String,
    val state: String,
    val attributes: JsonObject = JsonObject(emptyMap()),
    @SerialName("last_changed") val lastChanged: String = "",
) {
    val friendlyName: String?
        get() = attributeString("friendly_name")

    val unitOfMeasurement: String?
        get() = attributeString("unit_of_measurement")

    private fun attributeString(key: String): String? =
        (attributes[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
}
