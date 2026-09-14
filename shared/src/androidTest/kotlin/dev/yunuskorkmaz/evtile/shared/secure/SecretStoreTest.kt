package dev.yunuskorkmaz.evtile.shared.secure

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SecretStoreTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun writeReadClear() = runTest {
        val store = SecretStore(context)

        assertTrue(store.writeToken(TOKEN))
        assertEquals(TOKEN, store.readToken())
        // Yeni örnek aynı anahtar setini Keystore'dan yükleyip çözebilmeli.
        assertEquals(TOKEN, SecretStore(context).readToken())

        assertTrue(store.clearToken())
        assertNull(store.readToken())
    }

    @Test
    fun tokenIsNotStoredInPlaintext() = runTest {
        val store = SecretStore(context)
        assertTrue(store.writeToken(TOKEN))

        val file = File(context.filesDir, "datastore/secrets.preferences_pb")
        assertTrue(file.exists())
        assertFalse(String(file.readBytes(), Charsets.ISO_8859_1).contains(TOKEN))

        store.clearToken()
    }

    private companion object {
        const val TOKEN = "eyJhbGciOiJIUzI1NiJ9.plaintext-marker"
    }
}
