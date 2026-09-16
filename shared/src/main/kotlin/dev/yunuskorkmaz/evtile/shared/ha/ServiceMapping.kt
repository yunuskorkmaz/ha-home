package dev.yunuskorkmaz.evtile.shared.ha

import dev.yunuskorkmaz.evtile.shared.config.ActionType

data class ServiceCall(val domain: String, val service: String, val entityId: String)

// Entity domain'inden servis türetimi. Lamba özelinde kod yok; yeni domain
// desteği yalnızca buradaki tabloya eklenir.
object ServiceMapping {

    private val toggleable = setOf(
        ActionType.AUTO, ActionType.TOGGLE, ActionType.TURN_ON, ActionType.TURN_OFF,
    )

    private val supported: Map<String, Set<ActionType>> = mapOf(
        "light" to toggleable,
        "switch" to toggleable,
        "fan" to toggleable,
        "input_boolean" to toggleable,
        // cover'da turn_on/turn_off yok (open_cover/close_cover), yalnızca toggle.
        "cover" to setOf(ActionType.AUTO, ActionType.TOGGLE),
        "scene" to setOf(ActionType.AUTO, ActionType.TURN_ON),
        "script" to toggleable,
        "button" to setOf(ActionType.AUTO, ActionType.PRESS),
        "input_button" to setOf(ActionType.AUTO, ActionType.PRESS),
    )

    private val autoAction: Map<String, ActionType> = mapOf(
        "light" to ActionType.TOGGLE,
        "switch" to ActionType.TOGGLE,
        "fan" to ActionType.TOGGLE,
        "input_boolean" to ActionType.TOGGLE,
        "cover" to ActionType.TOGGLE,
        "scene" to ActionType.TURN_ON,
        "script" to ActionType.TURN_ON,
        "button" to ActionType.PRESS,
        "input_button" to ActionType.PRESS,
    )

    fun domainOf(entityId: String): String? =
        entityId.substringBefore('.', missingDelimiterValue = "")
            .takeIf { it.isNotEmpty() && entityId.length > it.length + 1 }

    // Düğme slotunda seçilebilecek aksiyonlar. Boşsa entity aksiyon almaz.
    fun supportedActions(entityId: String): Set<ActionType> =
        domainOf(entityId)?.let { supported[it] }.orEmpty()

    // null: entity bu aksiyonu desteklemiyor, düğme pasif çizilir.
    fun resolve(entityId: String, action: ActionType): ServiceCall? {
        val domain = domainOf(entityId) ?: return null
        if (action !in supported[domain].orEmpty()) return null
        val concrete = if (action == ActionType.AUTO) autoAction.getValue(domain) else action
        return ServiceCall(domain, serviceName(concrete), entityId)
    }

    private fun serviceName(action: ActionType): String = when (action) {
        ActionType.TOGGLE -> "toggle"
        ActionType.TURN_ON -> "turn_on"
        ActionType.TURN_OFF -> "turn_off"
        ActionType.PRESS -> "press"
        ActionType.AUTO -> error("AUTO çözülmeden servis adına çevrilemez")
        ActionType.OPEN_DETAIL -> error("OPEN_DETAIL servis çağırmaz")
    }
}
