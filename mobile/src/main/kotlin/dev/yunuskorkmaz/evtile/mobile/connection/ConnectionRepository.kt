package dev.yunuskorkmaz.evtile.mobile.connection

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.secure.SecretStore
import kotlinx.coroutines.flow.first
import java.io.IOException

interface ConnectionStore {
    suspend fun load(): Connection
    suspend fun save(connection: Connection): Boolean
}

private val Context.connectionDataStore by preferencesDataStore(name = "connection")

// Adresler düz DataStore'da, token SecretStore'da (Tink). Token hiçbir
// zaman düz DataStore'a yazılmaz.
class ConnectionRepository(
    context: Context,
    private val secretStore: SecretStore,
) : ConnectionStore {

    private val appContext = context.applicationContext

    override suspend fun load(): Connection {
        val prefs = try {
            appContext.connectionDataStore.data.first()
        } catch (_: IOException) {
            null
        }
        return Connection(
            internalUrl = prefs?.get(INTERNAL_URL).orEmpty(),
            externalUrl = prefs?.get(EXTERNAL_URL).orEmpty(),
            token = secretStore.readToken().orEmpty(),
        )
    }

    override suspend fun save(connection: Connection): Boolean {
        if (!secretStore.writeToken(connection.token)) return false
        return try {
            appContext.connectionDataStore.edit {
                it[INTERNAL_URL] = connection.internalUrl
                it[EXTERNAL_URL] = connection.externalUrl
            }
            true
        } catch (_: IOException) {
            false
        }
    }

    private companion object {
        val INTERNAL_URL = stringPreferencesKey("internal_url")
        val EXTERNAL_URL = stringPreferencesKey("external_url")
    }
}
