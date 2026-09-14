package dev.yunuskorkmaz.evtile.mobile.connection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionValidationTest {

    @Test
    fun `internal http and external https are valid`() {
        val result = ConnectionValidation.of("http://192.168.1.10:8123", "https://ha.example.com", "t")
        assertTrue(result.isValid)
    }

    @Test
    fun `external http is rejected`() {
        val result = ConnectionValidation.of("", "http://ha.example.com", "t")
        assertEquals(UrlError.HTTPS_REQUIRED, result.externalUrlError)
        assertFalse(result.isValid)
    }

    @Test
    fun `internal https is allowed`() {
        assertNull(ConnectionValidation.urlError("https://homeassistant.local:8123", httpsOnly = false))
    }

    @Test
    fun `malformed urls are invalid`() {
        assertEquals(UrlError.INVALID, ConnectionValidation.urlError("192.168.1.10:8123", httpsOnly = false))
        assertEquals(UrlError.INVALID, ConnectionValidation.urlError("ftp://nas", httpsOnly = false))
        assertEquals(UrlError.INVALID, ConnectionValidation.urlError("http://", httpsOnly = false))
    }

    @Test
    fun `one address is enough`() {
        assertTrue(ConnectionValidation.of("http://192.168.1.10:8123", "", "t").isValid)
        assertTrue(ConnectionValidation.of("  ", "https://ha.example.com", "t").isValid)
    }

    @Test
    fun `no address and blank token are reported`() {
        val result = ConnectionValidation.of(" ", "", "  ")
        assertTrue(result.noAddress)
        assertTrue(result.tokenMissing)
        assertFalse(result.isValid)
    }
}
