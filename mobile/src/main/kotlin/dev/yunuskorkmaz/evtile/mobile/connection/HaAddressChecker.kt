package dev.yunuskorkmaz.evtile.mobile.connection

import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.ha.AddressKind
import dev.yunuskorkmaz.evtile.shared.ha.HaClient
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import dev.yunuskorkmaz.evtile.shared.ha.InstanceInfo
import okhttp3.OkHttpClient
import kotlin.time.Duration.Companion.seconds

// Telefondaki test, saatin kısa iç adres süresini (1.2 sn) kullanmaz:
// telefon başka ağda olabilir ve ilk TLS el sıkışması uzun sürebilir;
// kısa süre yanıltıcı "zaman aşımı" üretir.
class HaAddressChecker(private val httpClient: OkHttpClient) : AddressChecker {

    override suspend fun check(connection: Connection, kind: AddressKind): HaResult<InstanceInfo> =
        HaClient(
            connection = connection,
            baseClient = httpClient,
            internalTimeout = CHECK_TIMEOUT,
            externalTimeout = CHECK_TIMEOUT,
        ).checkAddress(kind)

    private companion object {
        val CHECK_TIMEOUT = 6.seconds
    }
}
