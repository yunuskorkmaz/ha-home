package dev.yunuskorkmaz.evtile.wear.state

import dev.yunuskorkmaz.evtile.shared.ha.AddressKind
import dev.yunuskorkmaz.evtile.shared.tile.EntityValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateRulesTest {

    private val now = 1_000_000_000L

    private fun cache(vararg entries: Pair<String, Long>) =
        CachedValues(entries.associate { (id, at) -> id to CachedEntity(EntityValue("on"), at) })

    @Test
    fun `values are fresh for thirty seconds per entity`() {
        val ids = listOf("light.a", "sensor.b")
        assertFalse(StateRules.isFresh(null, ids, now))
        assertTrue(StateRules.isFresh(cache("light.a" to now - 29_000, "sensor.b" to now - 1_000), ids, now))
        assertFalse(StateRules.isFresh(cache("light.a" to now - 30_000, "sensor.b" to now), ids, now))
        // Entity önbellekte yok (başka tile'ın yenilemesi bu tile'ı taze saydırmaz)
        assertFalse(StateRules.isFresh(cache("light.a" to now), ids, now))
        // İnvalidate edilmiş (fetchedAt = 0) ve saat geri alınmış
        assertFalse(StateRules.isFresh(cache("light.a" to 0, "sensor.b" to now), ids, now))
        assertFalse(StateRules.isFresh(cache("light.a" to now + 5_000, "sensor.b" to now), ids, now))
    }

    @Test
    fun `values older than ten minutes are stale`() {
        val ids = listOf("light.a", "sensor.b")
        assertFalse(StateRules.isStale(null, ids, now))
        assertFalse(StateRules.isStale(cache("light.a" to now - 9 * 60_000), ids, now))
        assertTrue(StateRules.isStale(cache("light.a" to now - 1_000, "sensor.b" to now - 10 * 60_000), ids, now))
        // Yeniden okunmak üzere geçersiz kılınan (TTL kadar geriye çekilen) değer soluk değil
        assertFalse(StateRules.isStale(cache("light.a" to now - StateRules.VALUES_TTL_MS), ids, now))
    }

    @Test
    fun `expired overrides are dropped`() {
        val overrides = mapOf(
            "light.a" to ActiveOverride(active = true, at = now - 1_000),
            "light.b" to ActiveOverride(active = false, at = now - 16_000),
        )
        assertEquals(mapOf("light.a" to true), StateRules.liveOverrides(overrides, now))
    }

    @Test
    fun `external address is kept until reprobe interval`() {
        assertNull(StateRules.preferredAddress(null, now))
        assertEquals(
            AddressKind.EXTERNAL,
            StateRules.preferredAddress(StoredAddress(AddressKind.EXTERNAL, now - 60_000), now),
        )
        assertEquals(
            AddressKind.INTERNAL,
            StateRules.preferredAddress(StoredAddress(AddressKind.EXTERNAL, now - StateRules.INTERNAL_REPROBE_MS), now),
        )
        assertEquals(
            AddressKind.INTERNAL,
            StateRules.preferredAddress(StoredAddress(AddressKind.INTERNAL, 0), now),
        )
    }
}
