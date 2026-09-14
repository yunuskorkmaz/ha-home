package dev.yunuskorkmaz.evtile.shared.ha

import dev.yunuskorkmaz.evtile.shared.config.Connection
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.ServerSocket
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class HaClientTest {

    private val internal = MockWebServer()
    private val external = MockWebServer()

    @Before
    fun setUp() {
        internal.start()
        external.start()
    }

    @After
    fun tearDown() {
        internal.close()
        external.close()
    }

    private fun client(
        internalUrl: String = internal.url("/").toString(),
        externalUrl: String = external.url("/").toString(),
        preference: AddressPreference = InMemoryAddressPreference(),
    ) = HaClient(
        connection = Connection(internalUrl, externalUrl, TOKEN),
        addressPreference = preference,
        internalTimeout = 300.milliseconds,
        externalTimeout = 2.seconds,
    )

    private fun ok(body: String) = MockResponse.Builder().code(200).body(body).build()

    private fun closedPortUrl(): String {
        val port = ServerSocket(0).use { it.localPort }
        return "http://127.0.0.1:$port/"
    }

    @Test
    fun `checkAddress returns version and sends bearer token`() = runTest {
        internal.enqueue(ok("""{"version":"2026.9.1","location_name":"Ev","unit_system":{}}"""))

        val result = client().checkAddress(AddressKind.INTERNAL)

        result as HaResult.Success
        assertEquals("2026.9.1", result.value.version)
        assertEquals("Ev", result.value.locationName)
        val request = internal.takeRequest()
        assertEquals("/api/config", request.url.encodedPath)
        assertEquals("Bearer $TOKEN", request.headers["Authorization"])
    }

    @Test
    fun `checkAddress does not fall back`() = runTest {
        val result = client(internalUrl = closedPortUrl()).checkAddress(AddressKind.INTERNAL)

        assertEquals(HaResult.Failure(HaError.Unreachable), result)
        assertEquals(0, external.requestCount)
    }

    @Test
    fun `401 maps to Unauthorized without fallback`() = runTest {
        internal.enqueue(MockResponse.Builder().code(401).build())

        assertEquals(HaResult.Failure(HaError.Unauthorized), client().states())
        assertEquals(0, external.requestCount)
    }

    @Test
    fun `server error does not fall back`() = runTest {
        internal.enqueue(MockResponse.Builder().code(500).build())

        assertEquals(HaResult.Failure(HaError.Http(500)), client().renderTemplate("{{ 1 }}"))
        assertEquals(0, external.requestCount)
    }

    @Test
    fun `unreachable internal falls back to external and is remembered`() = runTest {
        external.enqueue(ok("[]"))
        val preference = InMemoryAddressPreference()

        val result = client(internalUrl = closedPortUrl(), preference = preference).states()

        assertEquals(HaResult.Success(emptyList<EntityState>(), AddressKind.EXTERNAL), result)
        assertEquals(AddressKind.EXTERNAL, preference.get())
    }

    @Test
    fun `internal timeout falls back to external quickly`() = runTest {
        internal.enqueue(MockResponse.Builder().onRequestStart(SocketEffect.Stall).build())
        external.enqueue(ok("42"))
        val start = TimeSource.Monotonic.markNow()

        val result = client().renderTemplate("{{ 42 }}")

        assertEquals(HaResult.Success("42", AddressKind.EXTERNAL), result)
        assertTrue(start.elapsedNow() < 2.seconds)
    }

    @Test
    fun `remembered external address is tried first`() = runTest {
        external.enqueue(ok("[]"))

        client(preference = InMemoryAddressPreference(AddressKind.EXTERNAL)).states()

        assertEquals(0, internal.requestCount)
        assertEquals(1, external.requestCount)
    }

    @Test
    fun `blank internal address uses external only`() = runTest {
        external.enqueue(ok("[]"))

        val result = client(internalUrl = "  ").states()

        assertTrue(result is HaResult.Success && result.address == AddressKind.EXTERNAL)
    }

    @Test
    fun `no valid address is NotConfigured`() = runTest {
        assertEquals(
            HaResult.Failure(HaError.NotConfigured),
            client(internalUrl = "", externalUrl = "not a url").states(),
        )
    }

    @Test
    fun `all addresses unreachable returns last transport error`() = runTest {
        val result = client(internalUrl = closedPortUrl(), externalUrl = closedPortUrl()).states()

        assertEquals(HaResult.Failure(HaError.Unreachable), result)
    }

    @Test
    fun `states are parsed`() = runTest {
        internal.enqueue(
            ok(
                """[{"entity_id":"sensor.temp","state":"21.5",
                   "attributes":{"friendly_name":"Salon","unit_of_measurement":"°C"},
                   "last_changed":"2026-09-15T10:00:00+00:00","context":{}}]""",
            ),
        )

        val state = (client().states() as HaResult.Success).value.single()

        assertEquals("sensor.temp", state.entityId)
        assertEquals("21.5", state.state)
        assertEquals("Salon", state.friendlyName)
        assertEquals("°C", state.unitOfMeasurement)
        assertEquals("2026-09-15T10:00:00+00:00", state.lastChanged)
    }

    @Test
    fun `invalid json is InvalidResponse`() = runTest {
        internal.enqueue(ok("<html>"))

        assertEquals(HaResult.Failure(HaError.InvalidResponse), client().states())
    }

    @Test
    fun `renderTemplate posts the template`() = runTest {
        internal.enqueue(ok("""{"a":1}"""))

        val result = client().renderTemplate("""{{ states("sensor.temp") }}""")

        assertEquals(HaResult.Success("""{"a":1}""", AddressKind.INTERNAL), result)
        val request = internal.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/template", request.url.encodedPath)
        assertEquals("""{"template":"{{ states(\"sensor.temp\") }}"}""", request.body?.utf8())
    }

    @Test
    fun `callService posts entity id to the service path`() = runTest {
        internal.enqueue(ok("[]"))

        val result = client().callService(ServiceCall("light", "toggle", "light.kitchen"))

        assertEquals(HaResult.Success(Unit, AddressKind.INTERNAL), result)
        val request = internal.takeRequest()
        assertEquals("/api/services/light/toggle", request.url.encodedPath)
        assertEquals("""{"entity_id":"light.kitchen"}""", request.body?.utf8())
    }

    @Test
    fun `base url with or without trailing slash resolves the same path`() = runTest {
        internal.enqueue(ok("[]"))
        internal.enqueue(ok("[]"))
        val base = internal.url("/").toString()

        client(internalUrl = base).states()
        client(internalUrl = base.trimEnd('/')).states()

        assertEquals("/api/states", internal.takeRequest().url.encodedPath)
        assertEquals("/api/states", internal.takeRequest().url.encodedPath)
    }

    private companion object {
        const val TOKEN = "test-token"
    }
}
