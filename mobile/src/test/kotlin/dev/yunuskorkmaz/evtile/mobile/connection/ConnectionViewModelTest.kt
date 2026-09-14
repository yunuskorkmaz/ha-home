package dev.yunuskorkmaz.evtile.mobile.connection

import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.ha.AddressKind
import dev.yunuskorkmaz.evtile.shared.ha.HaError
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import dev.yunuskorkmaz.evtile.shared.ha.InstanceInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectionViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class FakeStore(var stored: Connection = Connection("", "", ""), val succeed: Boolean = true) :
        ConnectionStore {
        var saveCount = 0
        override suspend fun load() = stored
        override suspend fun save(connection: Connection): Boolean {
            saveCount++
            if (succeed) stored = connection
            return succeed
        }
    }

    private val validConnection = Connection("http://192.168.1.10:8123", "https://ha.example.com", "token")

    private fun info(version: String) = InstanceInfo(version, "Ev", 10)

    @Test
    fun `loads saved connection`() = runTest(dispatcher) {
        val vm = ConnectionViewModel(FakeStore(validConnection)) { _, _ -> error("unused") }
        advanceUntilIdle()

        val state = vm.state.value
        assertTrue(state.loaded)
        assertEquals(validConnection.internalUrl, state.internalUrl)
        assertEquals(validConnection.token, state.token)
    }

    @Test
    fun `check reports each address separately`() = runTest(dispatcher) {
        val checked = mutableListOf<AddressKind>()
        val vm = ConnectionViewModel(FakeStore(validConnection)) { _, kind ->
            checked += kind
            if (kind == AddressKind.INTERNAL) {
                HaResult.Success(info("2026.9.1"), kind)
            } else {
                HaResult.Failure(HaError.Unauthorized)
            }
        }
        advanceUntilIdle()

        vm.onCheck()
        advanceUntilIdle()

        assertEquals(setOf(AddressKind.INTERNAL, AddressKind.EXTERNAL), checked.toSet())
        assertEquals(CheckState.Success("2026.9.1", 10), vm.state.value.internalCheck)
        assertEquals(CheckState.Failed(HaError.Unauthorized), vm.state.value.externalCheck)
    }

    @Test
    fun `blank address is skipped, not checked`() = runTest(dispatcher) {
        val checked = mutableListOf<AddressKind>()
        val vm = ConnectionViewModel(FakeStore(validConnection.copy(internalUrl = ""))) { _, kind ->
            checked += kind
            HaResult.Success(info("2026.9.1"), kind)
        }
        advanceUntilIdle()

        vm.onCheck()
        advanceUntilIdle()

        assertEquals(listOf(AddressKind.EXTERNAL), checked)
        assertEquals(CheckState.Skipped, vm.state.value.internalCheck)
    }

    @Test
    fun `check shows running state while waiting`() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val vm = ConnectionViewModel(FakeStore(validConnection)) { _, kind ->
            gate.await()
            HaResult.Success(info("x"), kind)
        }
        advanceUntilIdle()

        vm.onCheck()
        dispatcher.scheduler.runCurrent()
        assertTrue(vm.state.value.isChecking)

        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(!vm.state.value.isChecking)
    }

    @Test
    fun `invalid form is not checked or saved`() = runTest(dispatcher) {
        val store = FakeStore()
        var checks = 0
        val vm = ConnectionViewModel(store) { _, kind ->
            checks++
            HaResult.Success(info("x"), kind)
        }
        advanceUntilIdle()
        vm.onExternalUrlChange("http://ha.example.com")

        vm.onCheck()
        vm.onSave()
        advanceUntilIdle()

        assertEquals(0, checks)
        assertEquals(0, store.saveCount)
        assertEquals(UrlError.HTTPS_REQUIRED, vm.state.value.validation.externalUrlError)
        assertTrue(vm.state.value.validation.tokenMissing)
    }

    @Test
    fun `editing a field clears its error and check result`() = runTest(dispatcher) {
        val vm = ConnectionViewModel(FakeStore(validConnection)) { _, _ -> HaResult.Failure(HaError.Timeout) }
        advanceUntilIdle()
        vm.onCheck()
        advanceUntilIdle()
        vm.onExternalUrlChange("http://bad")
        vm.onSave()
        advanceUntilIdle()

        vm.onExternalUrlChange("https://ha.example.com")

        assertNull(vm.state.value.validation.externalUrlError)
        assertEquals(CheckState.Idle, vm.state.value.externalCheck)
        assertEquals(CheckState.Failed(HaError.Timeout), vm.state.value.internalCheck)
    }

    @Test
    fun `save trims and stores the connection`() = runTest(dispatcher) {
        val store = FakeStore()
        val vm = ConnectionViewModel(store) { _, _ -> error("unused") }
        advanceUntilIdle()
        vm.onInternalUrlChange(" http://192.168.1.10:8123 ")
        vm.onTokenChange(" token\n")

        vm.onSave()
        advanceUntilIdle()

        assertEquals(SaveState.SAVED, vm.state.value.saveState)
        assertEquals(Connection("http://192.168.1.10:8123", "", "token"), store.stored)
    }

    @Test
    fun `failed save is reported`() = runTest(dispatcher) {
        val vm = ConnectionViewModel(FakeStore(validConnection, succeed = false)) { _, _ -> error("unused") }
        advanceUntilIdle()

        vm.onSave()
        advanceUntilIdle()

        assertEquals(SaveState.FAILED, vm.state.value.saveState)
    }
}
