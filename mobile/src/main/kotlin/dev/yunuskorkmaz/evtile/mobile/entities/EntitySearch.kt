package dev.yunuskorkmaz.evtile.mobile.entities

import dev.yunuskorkmaz.evtile.shared.ha.EntityState
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping

// Seçilen entity'nin gideceği öğe tipi; seçicideki sıralamayı belirler.
enum class EntitySlot { VALUE, BUTTON, TEXT }

data class EntityGroup(val domain: String, val entities: List<EntityState>)

// Entity seçicideki arama ve sıralama. Slot tipine uygun entity'ler gizlenmez,
// öne alınır: değerde sayısal sensörler, düğmede aksiyon alabilen domain'ler.
object EntitySearch {

    private val buttonDomainOrder = listOf(
        "light", "switch", "fan", "cover", "input_boolean", "scene", "script", "button", "input_button",
    )

    fun groups(all: List<EntityState>, query: String, slot: EntitySlot): List<EntityGroup> {
        val terms = normalize(query).split(' ').filter { it.isNotEmpty() }
        val matching = all.filter { entity ->
            val haystack = normalize(entity.entityId + " " + entity.friendlyName.orEmpty())
            terms.all { it in haystack }
        }
        return matching
            .groupBy { it.domain }
            .map { (domain, entities) -> EntityGroup(domain, sortWithinGroup(entities, slot)) }
            .sortedWith(compareBy<EntityGroup> { domainRank(it.domain, slot) }.thenBy { it.domain })
    }

    fun isNumeric(entity: EntityState): Boolean = entity.state.toDoubleOrNull() != null

    fun displayName(entity: EntityState): String =
        entity.friendlyName?.trim()?.takeIf { it.isNotEmpty() } ?: entity.objectId

    private fun domainRank(domain: String, slot: EntitySlot): Int = when (slot) {
        EntitySlot.VALUE -> if (domain == "sensor") 0 else 1
        EntitySlot.BUTTON -> buttonDomainOrder.indexOf(domain).takeIf { it >= 0 }
            ?: if (ServiceMapping.supportedActions("$domain.x").isNotEmpty()) buttonDomainOrder.size else Int.MAX_VALUE
        EntitySlot.TEXT -> 0
    }

    private fun sortWithinGroup(entities: List<EntityState>, slot: EntitySlot): List<EntityState> {
        val byName = compareBy<EntityState> { normalize(displayName(it)) }
        val comparator = if (slot == EntitySlot.VALUE) {
            compareBy<EntityState> { if (isNumeric(it)) 0 else 1 }.then(byName)
        } else {
            byName
        }
        return entities.sortedWith(comparator)
    }

    // "Çalışma" araması "calisma" ile de bulunsun; büyük/küçük harf ve Türkçe
    // karakter farkı yok sayılır.
    internal fun normalize(text: String): String = buildString(text.length) {
        for (char in text) {
            append(
                when (char) {
                    'ı', 'I', 'İ', 'i' -> 'i'
                    'ş', 'Ş' -> 's'
                    'ğ', 'Ğ' -> 'g'
                    'ü', 'Ü' -> 'u'
                    'ö', 'Ö' -> 'o'
                    'ç', 'Ç' -> 'c'
                    '_', '.' -> ' '
                    else -> char.lowercaseChar()
                },
            )
        }
    }
}
