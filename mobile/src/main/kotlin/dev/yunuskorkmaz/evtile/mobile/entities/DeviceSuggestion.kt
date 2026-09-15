package dev.yunuskorkmaz.evtile.mobile.entities

import dev.yunuskorkmaz.evtile.mobile.editor.LayoutEdits
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TileRow
import dev.yunuskorkmaz.evtile.shared.config.ValueItem
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.ha.Device
import dev.yunuskorkmaz.evtile.shared.ha.DeviceEntity
import dev.yunuskorkmaz.evtile.shared.ha.EntityState
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping

// Seçilen HA cihazından satır önerisi: sayısal sensörler tek değer satırına,
// aksiyon alan entity'ler düğme satırına. Kullanıcı seçimi değiştirip onaylar.
object DeviceSuggestion {

    data class Candidates(
        val label: String,
        val values: List<DeviceEntity>,
        val buttons: List<DeviceEntity>,
        val defaultValues: List<String>,
        val defaultButtons: List<String>,
    )

    // Değer adaylarında öne alınan device_class'lar; sinyal gücü gibi teşhis değerleri sona.
    private val valueClassOrder = listOf(
        "temperature", "humidity", "carbon_dioxide", "pm25", "pm10", "power", "energy",
        "illuminance", "pressure", "voltage", "current", "battery",
    )
    private val defaultValueClasses = setOf("temperature", "humidity", "carbon_dioxide", "power")
    private val lowPriorityClasses = setOf("signal_strength", "duration", "timestamp")
    private val primaryButtonDomains = setOf("light", "fan", "cover")

    fun candidates(device: Device): Candidates {
        val values = device.entities
            .filter { it.state.state.toDoubleOrNull() != null && it.state.domain in setOf("sensor", "number", "input_number") }
            // number: çoğunlukla cihaz ayarı (geçiş süresi vb.); sensörlerden sonra.
            .sortedWith(compareBy<DeviceEntity>({ if (it.state.domain == "sensor") 0 else 1 }, { valueRank(it.deviceClass) }))
        val buttons = device.entities
            .filter { ServiceMapping.supportedActions(it.state.entityId).isNotEmpty() }
            .sortedBy { if (isPrimaryButton(it, device)) 0 else 1 }

        // Tanınan ölçüm yoksa ilk sensör önerilir; ama cihaz bir aç/kapa cihazıysa
        // (düğme adayı var) değer satırı hiç önerilmez.
        val defaultValues = values.filter { it.deviceClass in defaultValueClasses }
            .ifEmpty { if (buttons.isEmpty()) values.filter { it.state.domain == "sensor" }.take(1) else emptyList() }
            .take(TileConfig.MAX_ROW_ITEMS)
            .map { it.state.entityId }
        val defaultButtons = buttons.filter { isPrimaryButton(it, device) }
            .take(TileConfig.MAX_ROW_ITEMS)
            .map { it.state.entityId }

        return Candidates(rowLabel(device), values, buttons, defaultValues, defaultButtons)
    }

    // Seçim sırası korunur; her satır en fazla 3 öğe.
    fun rows(device: Device, label: String, valueIds: List<String>, buttonIds: List<String>): List<TileRow> {
        val byId = device.entities.associateBy { it.state.entityId }
        return buildList {
            val values = valueIds.mapNotNull { byId[it]?.state }.take(TileConfig.MAX_ROW_ITEMS)
            if (values.isNotEmpty()) {
                add(ValueRow(label, values.map { ValueItem(it.entityId, LayoutEdits.suggestedDecimals(it)) }))
            }
            val buttons = buttonIds.mapNotNull { byId[it]?.state }.take(TileConfig.MAX_ROW_ITEMS)
            if (buttons.isNotEmpty()) {
                add(ButtonRow(buttons.map { ButtonItem(it.entityId, buttonLabel(it, device)) }))
            }
        }
    }

    // Alan adı ("Salon"), yoksa cihaz adı; 9 karakteri aşarsa ilk kelime.
    fun rowLabel(device: Device): String {
        val name = device.area ?: device.name
        return if (LayoutEdits.isRowLabelTooLong(name)) name.split(' ').first() else name
    }

    // "Ekranlı Sıcaklık Sensörü Nem" (cihaz: "Ekranlı Sıcaklık Sensörü") → "Nem".
    fun shortName(entity: EntityState, device: Device): String {
        val full = EntitySearch.displayName(entity)
        val rest = full.removePrefix(device.name).trim()
        return if (rest.isEmpty() || rest == full) full else rest
    }

    private fun buttonLabel(entity: EntityState, device: Device): String {
        val short = shortName(entity, device)
        // Ad cihazla aynıysa (ana entity) etiket cihaz adından kısaltılır.
        val base = if (short == EntitySearch.displayName(entity)) device.name else short
        return LayoutEdits.suggestButtonLabel(entity.copyWithName(base))
    }

    private fun isPrimaryButton(entity: DeviceEntity, device: Device): Boolean =
        entity.state.domain in primaryButtonDomains || EntitySearch.displayName(entity.state) == device.name

    private fun valueRank(deviceClass: String?): Int = when {
        deviceClass in lowPriorityClasses -> Int.MAX_VALUE
        deviceClass == null -> valueClassOrder.size
        else -> valueClassOrder.indexOf(deviceClass).takeIf { it >= 0 } ?: valueClassOrder.size
    }

    private fun EntityState.copyWithName(name: String): EntityState =
        copy(attributes = kotlinx.serialization.json.JsonObject(attributes + ("friendly_name" to kotlinx.serialization.json.JsonPrimitive(name))))
}
