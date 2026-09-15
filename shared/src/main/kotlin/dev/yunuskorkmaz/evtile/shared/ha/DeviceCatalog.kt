package dev.yunuskorkmaz.evtile.shared.ha

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.text.Collator
import java.util.Locale

// HA cihaz ve alan bilgisi REST'te yok; telefonda tek POST /api/template ile
// her entity için cihaz kimliği, cihaz adı, alan adı ve device_class alınır.
// Cihaza bağlı olmayan entity'ler listeye girmez.
object DeviceCatalog {

    const val TEMPLATE = """{%- set ns = namespace(items=[]) -%}
{%- for s in states -%}
{%- set d = device_id(s.entity_id) -%}
{%- if d -%}
{%- set ns.items = ns.items + [{"e": s.entity_id, "d": d, "n": device_attr(d, "name_by_user") or device_attr(d, "name"), "a": area_name(s.entity_id), "c": s.attributes.get("device_class")}] -%}
{%- endif -%}
{%- endfor -%}
{{ ns.items | tojson }}"""

    @Serializable
    data class EntityLink(
        @SerialName("e") val entityId: String,
        @SerialName("d") val deviceId: String,
        @SerialName("n") val deviceName: String? = null,
        @SerialName("a") val areaName: String? = null,
        @SerialName("c") val deviceClass: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }

    // Bozuk yanıtta null.
    fun parse(rendered: String): List<EntityLink>? =
        try {
            json.decodeFromString(ListSerializer(EntityLink.serializer()), rendered)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    // Entity bağlantılarını cihaz başına toplar; yalnızca /api/states'te olan
    // entity'ler kalır. Sıra: alanı olanlar önce, alan adı, sonra cihaz adı (Türkçe alfabe).
    fun devices(links: List<EntityLink>, states: List<EntityState>, locale: Locale = TURKISH): List<Device> {
        val byId = states.associateBy { it.entityId }
        val collator = Collator.getInstance(locale)
        return links
            .filter { it.entityId in byId }
            .groupBy { it.deviceId }
            .map { (deviceId, group) ->
                val entities = group.map { DeviceEntity(byId.getValue(it.entityId), it.deviceClass) }
                Device(
                    id = deviceId,
                    name = readableName(group.first().deviceName, deviceId, entities),
                    area = group.firstNotNullOfOrNull { it.areaName?.takeIf { name -> name.isNotBlank() } },
                    entities = entities,
                )
            }
            .sortedWith(
                compareBy<Device> { it.area == null }
                    .thenComparator { a, b -> collator.compare(a.area.orEmpty(), b.area.orEmpty()) }
                    .thenComparator { a, b -> collator.compare(a.name, b.name) },
            )
    }

    // Zigbee gibi entegrasyonlarda cihaz adı adres olabilir ("0x14c1…"); o zaman
    // entity adlarının ortak kelime başı kullanılır ("Ekranlı Sıcaklık Sensörü").
    internal fun readableName(deviceName: String?, deviceId: String, entities: List<DeviceEntity>): String {
        val name = deviceName?.trim().orEmpty()
        if (name.isNotEmpty() && !MACHINE_NAME.matches(name)) return name
        val names = entities.mapNotNull { it.state.friendlyName?.trim()?.split(' ')?.filter { w -> w.isNotEmpty() } }
        val common = names.reduceOrNull { acc, words -> acc.zip(words).takeWhile { (a, b) -> a == b }.map { it.first } }
            ?.joinToString(" ")
            .orEmpty()
        return common.ifEmpty { name.ifEmpty { deviceId } }
    }

    private val MACHINE_NAME = Regex("^(0x)?[0-9a-fA-F:_-]{8,}$")
    private val TURKISH: Locale = Locale.forLanguageTag("tr-TR")
}

data class Device(
    val id: String,
    val name: String,
    val area: String?,
    val entities: List<DeviceEntity>,
)

data class DeviceEntity(val state: EntityState, val deviceClass: String?)
