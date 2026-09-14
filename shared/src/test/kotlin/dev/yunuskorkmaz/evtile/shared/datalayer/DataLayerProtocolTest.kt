package dev.yunuskorkmaz.evtile.shared.datalayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DataLayerProtocolTest {

    @Test
    fun `ack round trips sentAt`() {
        val sentAt = 1_789_423_880_123L
        assertEquals(sentAt, DataLayerProtocol.decodeAck(DataLayerProtocol.encodeAck(sentAt)))
    }

    @Test
    fun `malformed ack is null`() {
        assertNull(DataLayerProtocol.decodeAck("abc".toByteArray()))
        assertNull(DataLayerProtocol.decodeAck(ByteArray(0)))
    }
}
