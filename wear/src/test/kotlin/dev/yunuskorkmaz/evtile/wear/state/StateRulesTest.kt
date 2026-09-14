package dev.yunuskorkmaz.evtile.wear.state

import dev.yunuskorkmaz.evtile.shared.ha.AddressKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateRulesTest {

    private val now = 1_000_000_000L

    @Test
    fun `values are fresh for sixty seconds`() {
        assertFalse(StateRules.isFresh(null, now))
        assertTrue(StateRules.isFresh(CachedValues(now - 59_000, emptyMap()), now))
        assertFalse(StateRules.isFresh(CachedValues(now - 60_000, emptyMap()), now))
        // İnvalidate edilmiş önbellek (fetchedAt = 0)
        assertFalse(StateRules.isFresh(CachedValues(0, emptyMap()), now))
        // Saat geri alınmışsa taze sayılmaz
        assertFalse(StateRules.isFresh(CachedValues(now + 5_000, emptyMap()), now))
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
