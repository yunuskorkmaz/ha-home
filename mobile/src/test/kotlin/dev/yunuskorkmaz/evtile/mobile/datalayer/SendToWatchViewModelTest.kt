package dev.yunuskorkmaz.evtile.mobile.datalayer

import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionStore
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SendToWatchViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class FakeStore(private val connection: Connection) : ConnectionStore {
        override suspend fun load() = connection
        override suspend fun save(connection: Connection) = true
    }

    private val valid = Connection("http://192.168.1.10:8123", "https://ha.example.com", "token")

    @Test
    fun `sends saved connection and maps results`() = runTest(dispatcher) {
        for ((result, expected) in listOf(
            SendResult.DELIVERED to SendState.DELIVERED,
            SendResult.QUEUED to SendState.QUEUED,
            SendResult.FAILED to SendState.FAILED,
        )) {
            val sent = mutableListOf<TileConfig>()
            val vm = SendToWatchViewModel(FakeStore(valid)) { sent += it; result }

            vm.onSend()
            advanceUntilIdle()

            assertEquals(expected, vm.state.value)
            assertEquals(valid, sent.single().connection)
        }
    }

    @Test
    fun `missing connection is not sent`() = runTest(dispatcher) {
        var sends = 0
        val vm = SendToWatchViewModel(FakeStore(Connection("", "", ""))) { sends++; SendResult.DELIVERED }

        vm.onSend()
        advanceUntilIdle()

        assertEquals(SendState.NO_CONNECTION, vm.state.value)
        assertEquals(0, sends)
    }

    @Test
    fun `second tap while sending is ignored`() = runTest(dispatcher) {
        val gate = CompletableDeferred<SendResult>()
        var sends = 0
        val vm = SendToWatchViewModel(FakeStore(valid)) { sends++; gate.await() }

        vm.onSend()
        advanceUntilIdle()
        vm.onSend()
        gate.complete(SendResult.DELIVERED)
        advanceUntilIdle()

        assertEquals(1, sends)
        assertEquals(SendState.DELIVERED, vm.state.value)
    }
}
