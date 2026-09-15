package dev.yunuskorkmaz.evtile.mobile.entities

import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.ha.DeviceCatalog
import dev.yunuskorkmaz.evtile.shared.ha.HaClient
import dev.yunuskorkmaz.evtile.shared.ha.HaError
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import okhttp3.OkHttpClient
import kotlin.time.Duration.Companion.seconds

fun interface DeviceSource {
    suspend fun load(connection: Connection): HaResult<List<DeviceCatalog.EntityLink>>
}

// Cihaz/alan bilgisi tek template çağrısıyla (DeviceCatalog.TEMPLATE). Şablon tüm
// entity'leri dolaştığı için büyük kurulumlarda birkaç saniye sürebilir.
class HaDeviceSource(private val httpClient: OkHttpClient) : DeviceSource {

    override suspend fun load(connection: Connection): HaResult<List<DeviceCatalog.EntityLink>> =
        when (
            val result = HaClient(connection, baseClient = httpClient, internalTimeout = TIMEOUT, externalTimeout = TIMEOUT)
                .renderTemplate(DeviceCatalog.TEMPLATE)
        ) {
            is HaResult.Failure -> result
            is HaResult.Success -> DeviceCatalog.parse(result.value)
                ?.let { HaResult.Success(it, result.address) }
                ?: HaResult.Failure(HaError.InvalidResponse)
        }

    private companion object {
        val TIMEOUT = 15.seconds
    }
}
