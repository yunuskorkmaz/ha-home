package dev.yunuskorkmaz.evtile.mobile.entities

import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.ha.EntityState
import dev.yunuskorkmaz.evtile.shared.ha.HaClient
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import okhttp3.OkHttpClient
import kotlin.time.Duration.Companion.seconds

fun interface EntitySource {
    suspend fun load(connection: Connection): HaResult<List<EntityState>>
}

// Telefonda tüm entity'ler /api/states ile çekilir (saatte yapılmaz).
// Telefon başka ağda olabileceği için iki adres de 6 sn bekler.
class HaEntitySource(private val httpClient: OkHttpClient) : EntitySource {

    override suspend fun load(connection: Connection): HaResult<List<EntityState>> =
        HaClient(
            connection = connection,
            baseClient = httpClient,
            internalTimeout = TIMEOUT,
            externalTimeout = TIMEOUT,
        ).states()

    private companion object {
        val TIMEOUT = 6.seconds
    }
}
