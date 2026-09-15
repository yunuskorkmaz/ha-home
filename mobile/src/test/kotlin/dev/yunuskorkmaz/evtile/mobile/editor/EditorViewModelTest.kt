package dev.yunuskorkmaz.evtile.mobile.editor

import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionStore
import dev.yunuskorkmaz.evtile.mobile.datalayer.SendResult
import dev.yunuskorkmaz.evtile.shared.config.AppConfig
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TitleRow
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.ha.AddressKind
import dev.yunuskorkmaz.evtile.shared.ha.DeviceCatalog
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
import org.junit.Assert.assertNull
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

    private class FakeLayoutStore(var saved: AppConfig = LayoutRepository.emptyLayout()) : LayoutStore {
        override suspend fun load() = saved
        override suspend fun save(layout: AppConfig) {
            saved = layout
        }
    }

    private class FakeConnectionStore(val connection: Connection) : ConnectionStore {
        override suspend fun load() = connection
        override suspend fun save(connection: Connection) = true
    }

    private val valid = Connection("http://192.168.1.10:8123", "https://ha.example.com", "token")
    private val lamp = EntityState("light.floor", "on", buildJsonObject { put("friendly_name", "Lambader") })

    private fun vm(
        store: FakeLayoutStore = FakeLayoutStore(),
        connection: Connection = valid,
        entities: HaResult<List<EntityState>> = HaResult.Success(listOf(lamp), AddressKind.INTERNAL),
        sent: MutableList<AppConfig> = mutableListOf(),
        links: HaResult<List<DeviceCatalog.EntityLink>> = HaResult.Success(
            listOf(DeviceCatalog.EntityLink("light.floor", "d1", "Lambader", "Salon")),
            AddressKind.INTERNAL,
        ),
    ) = EditorViewModel(store, FakeConnectionStore(connection), { entities }, { links }, { sent += it; SendResult.DELIVERED })

    @Test
    fun `add row selects it and saves`() = runTest(dispatcher) {
        val store = FakeLayoutStore()
        val vm = vm(store)
        advanceUntilIdle()

        vm.onAddRow(RowType.BUTTONS)
        advanceUntilIdle()

        assertEquals(0, vm.state.value.selectedRow)
        assertTrue(vm.state.value.row is ButtonRow)
        assertEquals(vm.state.value.config, store.saved)
    }

    @Test
    fun `picked entity is written to the target and row stays selected`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onAddRow(RowType.BUTTONS)

        vm.onEntityPicked(PickTarget(0, 0, 0), lamp)

        val row = vm.state.value.tile.rows.single() as ButtonRow
        assertEquals("light.floor", row.buttons.single().entityId)
        assertEquals("Lambader", row.buttons.single().label)
        assertEquals(0, vm.state.value.selectedRow)
    }

    @Test
    fun `move and remove operate on selected row`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onAddRow(RowType.TITLE)
        vm.onAddRow(RowType.VALUES)

        vm.onMoveRow(-1)
        assertEquals(0, vm.state.value.selectedRow)
        assertTrue(vm.state.value.tile.rows.first() is ValueRow)

        vm.onRemoveRow()
        assertNull(vm.state.value.selectedRow)
        assertTrue(vm.state.value.tile.rows.single() is TitleRow)
    }

    @Test
    fun `new tile from template is selected and limited to three`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onAddTile(TileTemplate.LIGHTS)
        assertEquals(1, vm.state.value.selectedTile)
        assertEquals(TileTemplate.LIGHTS.build().rows, vm.state.value.tile.rows)

        repeat(3) { vm.onAddTile(TileTemplate.EMPTY) }
        assertEquals(AppConfig.MAX_TILES, vm.state.value.config.tiles.size)

        vm.onRemoveTile()
        assertEquals(2, vm.state.value.config.tiles.size)
        assertEquals(1, vm.state.value.selectedTile)
    }

    @Test
    fun `text size is stored per tile`() = runTest(dispatcher) {
        val store = FakeLayoutStore()
        val vm = vm(store)
        advanceUntilIdle()
        vm.onAddTile(TileTemplate.LIGHTS)

        vm.onTextSizeSelect(dev.yunuskorkmaz.evtile.shared.config.TextSize.XSMALL)
        advanceUntilIdle()

        assertEquals(dev.yunuskorkmaz.evtile.shared.config.TextSize.NORMAL, store.saved.tiles[0].textSize)
        assertEquals(dev.yunuskorkmaz.evtile.shared.config.TextSize.XSMALL, store.saved.tiles[1].textSize)
    }

    @Test
    fun `applying template keeps accent color`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onAccentSelect("#1565C0")

        vm.onApplyTemplate(TileTemplate.CLIMATE)

        assertEquals("#1565C0", vm.state.value.tile.accentColor)
        assertEquals(3, vm.state.value.tile.rows.size)
    }

    @Test
    fun `send merges saved connection with all tiles`() = runTest(dispatcher) {
        val sent = mutableListOf<AppConfig>()
        val vm = vm(sent = sent)
        advanceUntilIdle()
        vm.onAddTile(TileTemplate.LIGHTS)

        vm.onSend()
        advanceUntilIdle()

        assertEquals(SendState.DELIVERED, vm.state.value.sendState)
        assertEquals(valid, sent.single().connection)
        assertEquals(2, sent.single().tiles.size)
    }

    @Test
    fun `send without connection does not call sender`() = runTest(dispatcher) {
        val sent = mutableListOf<AppConfig>()
        val vm = vm(connection = Connection("", "", ""), sent = sent)
        advanceUntilIdle()

        vm.onSend()
        advanceUntilIdle()

        assertEquals(SendState.NO_CONNECTION, vm.state.value.sendState)
        assertTrue(sent.isEmpty())
    }

    @Test
    fun `entities load when shown and failures are reported`() = runTest(dispatcher) {
        val ok = vm()
        advanceUntilIdle()
        ok.onShown()
        advanceUntilIdle()
        assertEquals("on", ok.state.value.values["light.floor"]?.state)

        val failing = vm(entities = HaResult.Failure(HaError.Unauthorized))
        advanceUntilIdle()
        failing.onShown()
        advanceUntilIdle()
        assertEquals(EntitiesState.Failed(HaError.Unauthorized), failing.state.value.entities)
    }

    @Test
    fun `devices load after entities and rows from a device are appended`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onAddRow(RowType.TITLE)

        vm.onLoadDevices()
        advanceUntilIdle()

        val devices = (vm.state.value.devices as DevicesState.Loaded).devices
        assertEquals("Salon", devices.single().area)

        vm.onAddRows(listOf(ValueRow("Salon"), ButtonRow()))
        assertEquals(3, vm.state.value.tile.rows.size)
        assertEquals(1, vm.state.value.selectedRow)
    }

    @Test
    fun `device load failure is reported`() = runTest(dispatcher) {
        val vm = vm(links = HaResult.Failure(HaError.InvalidResponse))
        advanceUntilIdle()

        vm.onLoadDevices()
        advanceUntilIdle()

        assertEquals(DevicesState.Failed(HaError.InvalidResponse), vm.state.value.devices)
    }

    @Test
    fun `export never contains connection and import replaces tiles after confirm`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onAddTile(TileTemplate.LIGHTS)
        val exported = vm.exportJson()
        assertTrue(!exported.contains("token\":\"token"))

        val other = vm()
        advanceUntilIdle()
        // Dosyada token olsa bile bağlantı alınmaz
        other.onImportFileRead(exported.replace("\"token\":\"\"", "\"token\":\"leaked\""))
        assertTrue(other.state.value.importState is ImportState.Pending)
        assertEquals(1, other.state.value.config.tiles.size)

        other.onConfirmImport()
        assertEquals(2, other.state.value.config.tiles.size)
        assertEquals("", other.state.value.config.connection.token)
        assertEquals(ImportState.Imported, other.state.value.importState)
    }

    @Test
    fun `invalid import file is reported`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onImportFileRead("not json")
        assertEquals(ImportState.Invalid, vm.state.value.importState)
        vm.onImportFileRead(null)
        assertEquals(ImportState.Invalid, vm.state.value.importState)
    }

    @Test
    fun `saved layout is restored`() = runTest(dispatcher) {
        val saved = LayoutRepository.emptyLayout().copy(tiles = listOf(TileConfig(listOf(TitleRow("Salon")))))
        val vm = vm(FakeLayoutStore(saved))
        advanceUntilIdle()

        assertEquals(saved, vm.state.value.config)
    }
}
