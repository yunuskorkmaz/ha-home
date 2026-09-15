package dev.yunuskorkmaz.evtile.mobile.editor

import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionStore
import dev.yunuskorkmaz.evtile.mobile.datalayer.SendResult
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySlot
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.ha.AddressKind
import dev.yunuskorkmaz.evtile.shared.ha.EntityState
import dev.yunuskorkmaz.evtile.shared.ha.HaError
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class FakeLayoutStore(var saved: TileConfig = LayoutRepository.emptyLayout()) : LayoutStore {
        override suspend fun load() = saved
        override suspend fun save(layout: TileConfig) {
            saved = layout
        }
    }

    private class FakeConnectionStore(var connection: Connection) : ConnectionStore {
        override suspend fun load() = connection
        override suspend fun save(connection: Connection) = true
    }

    private val valid = Connection("http://192.168.1.10:8123", "https://ha.example.com", "token")
    private val lamp = EntityState("light.floor", "on", buildJsonObject { put("friendly_name", "Lambader salon") })

    private fun vm(
        layoutStore: LayoutStore = FakeLayoutStore(),
        connection: Connection = valid,
        entities: HaResult<List<EntityState>> = HaResult.Success(listOf(lamp), AddressKind.INTERNAL),
        sent: MutableList<TileConfig> = mutableListOf(),
    ) = EditorViewModel(
        layoutStore = layoutStore,
        connectionStore = FakeConnectionStore(connection),
        entitySource = { entities },
        sender = { sent += it; SendResult.DELIVERED },
    )

    @Test
    fun `picked entity is added with friendly name and opens its dialog`() = runTest(dispatcher) {
        val store = FakeLayoutStore()
        val vm = vm(layoutStore = store)
        advanceUntilIdle()

        vm.onEntityPicked(EntitySlot.BUTTON, lamp)
        advanceUntilIdle()

        assertEquals(listOf(ButtonItem("light.floor", "Lambader salon")), vm.state.value.layout.buttons)
        assertEquals(EditTarget.Button(0), vm.state.value.editing)
        assertEquals(vm.state.value.layout, store.saved)
    }

    @Test
    fun `entities load when shown and feed preview values`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onShown()
        advanceUntilIdle()

        assertTrue(vm.state.value.entities is EntitiesState.Loaded)
        assertEquals("on", vm.state.value.values["light.floor"]?.state)
    }

    @Test
    fun `missing connection is reported instead of loading`() = runTest(dispatcher) {
        val vm = vm(connection = Connection("", "", ""))
        advanceUntilIdle()

        vm.onShown()
        advanceUntilIdle()

        assertEquals(EntitiesState.NoConnection, vm.state.value.entities)
    }

    @Test
    fun `load failure is shown`() = runTest(dispatcher) {
        val vm = vm(entities = HaResult.Failure(HaError.Unauthorized))
        advanceUntilIdle()

        vm.onShown()
        advanceUntilIdle()

        assertEquals(EntitiesState.Failed(HaError.Unauthorized), vm.state.value.entities)
    }

    @Test
    fun `send merges saved connection into the layout`() = runTest(dispatcher) {
        val sent = mutableListOf<TileConfig>()
        val vm = vm(sent = sent)
        advanceUntilIdle()
        vm.onEntityPicked(EntitySlot.BUTTON, lamp)
        vm.onAccentSelect("#1565C0")

        vm.onSend()
        advanceUntilIdle()

        assertEquals(SendState.DELIVERED, vm.state.value.sendState)
        assertEquals(valid, sent.single().connection)
        assertEquals("#1565C0", sent.single().accentColor)
        assertEquals(1, sent.single().buttons.size)
    }

    @Test
    fun `send without connection does not call sender`() = runTest(dispatcher) {
        val sent = mutableListOf<TileConfig>()
        val vm = vm(connection = Connection("", "", ""), sent = sent)
        advanceUntilIdle()

        vm.onSend()
        advanceUntilIdle()

        assertEquals(SendState.NO_CONNECTION, vm.state.value.sendState)
        assertTrue(sent.isEmpty())
    }

    @Test
    fun `editing after send resets send state`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onSend()
        advanceUntilIdle()

        vm.onAccentSelect("#2E7D32")

        assertEquals(SendState.IDLE, vm.state.value.sendState)
    }

    @Test
    fun `saved layout is restored`() = runTest(dispatcher) {
        val saved = LayoutRepository.emptyLayout().copy(buttons = listOf(ButtonItem("light.floor", "Lamba")))
        val vm = vm(layoutStore = FakeLayoutStore(saved))
        advanceUntilIdle()

        assertEquals(saved, vm.state.value.layout)
    }
}
