package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping

// Düğmenin "açık" (vurgu rengiyle dolu) çizilip çizilmeyeceği.
// scene/button gibi durumsuz domain'ler hiçbir zaman açık görünmez.
object ActiveState {

    private val onStates: Map<String, Set<String>> = mapOf(
        "light" to setOf("on"),
        "switch" to setOf("on"),
        "fan" to setOf("on"),
        "input_boolean" to setOf("on"),
        "script" to setOf("on"),
        "cover" to setOf("open", "opening"),
    )

    fun hasOnOffState(entityId: String): Boolean =
        ServiceMapping.domainOf(entityId)?.let { it in onStates } == true

    fun isActive(entityId: String, state: String?): Boolean {
        val domain = ServiceMapping.domainOf(entityId) ?: return false
        return state != null && state in onStates[domain].orEmpty()
    }
}
