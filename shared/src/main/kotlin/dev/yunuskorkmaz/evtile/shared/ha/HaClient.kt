package dev.yunuskorkmaz.evtile.shared.ha

import dev.yunuskorkmaz.evtile.shared.config.Connection
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

// Home Assistant REST istemcisi. İç/dış adres fallback'i burada:
// önce hatırlanan adres, sonra diğeri. Yalnızca ulaşılamama ve zaman
// aşımı fallback'i tetikler; HTTP yanıtı sunucuya ulaşıldığı anlamına gelir.
class HaClient(
    private val connection: Connection,
    private val addressPreference: AddressPreference = InMemoryAddressPreference(),
    baseClient: OkHttpClient = OkHttpClient(),
    internalTimeout: Duration = DEFAULT_INTERNAL_TIMEOUT,
    externalTimeout: Duration = DEFAULT_EXTERNAL_TIMEOUT,
) {

    private val internalClient = baseClient.withCallTimeout(internalTimeout)
    private val externalClient = baseClient.withCallTimeout(externalTimeout)

    private val json = Json { ignoreUnknownKeys = true }

    // Tek adresi fallback'siz dener; bağlantı ekranındaki test için.
    suspend fun checkAddress(kind: AddressKind): HaResult<InstanceInfo> {
        val base = baseUrl(kind) ?: return HaResult.Failure(HaError.NotConfigured)
        val start = TimeSource.Monotonic.markNow()
        return when (val raw = execute(kind, get(base, "api/config"))) {
            is RawResult.Error -> HaResult.Failure(raw.error)
            is RawResult.Body -> {
                val latencyMs = start.elapsedNow().inWholeMilliseconds
                decode(raw.text, InstanceConfig.serializer())
                    ?.let { HaResult.Success(InstanceInfo(it.version, it.locationName, latencyMs), kind) }
                    ?: HaResult.Failure(HaError.InvalidResponse)
            }
        }
    }

    suspend fun states(): HaResult<List<EntityState>> =
        withFallback { base -> get(base, "api/states") }
            .parse { decode(it, ListSerializer(EntityState.serializer())) }

    suspend fun renderTemplate(template: String): HaResult<String> =
        withFallback { base ->
            post(base, "api/template", buildJsonObject { put("template", template) }.toString())
        }.parse { it }

    suspend fun callService(call: ServiceCall): HaResult<Unit> =
        withFallback { base ->
            post(
                base,
                "api/services/${call.domain}/${call.service}",
                buildJsonObject { put("entity_id", call.entityId) }.toString(),
            )
        }.parse { }

    private suspend fun withFallback(buildRequest: (HttpUrl) -> Request): Attempt {
        val preferred = addressPreference.get() ?: AddressKind.INTERNAL
        val order = listOf(preferred, preferred.other())

        var lastError: HaError = HaError.NotConfigured
        for (kind in order) {
            val base = baseUrl(kind) ?: continue
            when (val raw = execute(kind, buildRequest(base))) {
                is RawResult.Body -> {
                    if (kind != preferred) addressPreference.set(kind)
                    return Attempt.Done(raw.text, kind)
                }
                is RawResult.Error -> {
                    lastError = raw.error
                    if (!raw.error.allowsFallback()) return Attempt.Failed(raw.error)
                }
            }
        }
        return Attempt.Failed(lastError)
    }

    private suspend fun execute(kind: AddressKind, request: Request): RawResult {
        val client = if (kind == AddressKind.INTERNAL) internalClient else externalClient
        return try {
            client.newCall(request).await()
        } catch (_: InterruptedIOException) {
            RawResult.Error(HaError.Timeout)
        } catch (_: IOException) {
            RawResult.Error(HaError.Unreachable)
        }
    }

    private fun baseUrl(kind: AddressKind): HttpUrl? {
        val raw = if (kind == AddressKind.INTERNAL) connection.internalUrl else connection.externalUrl
        return raw.trim().takeIf { it.isNotEmpty() }?.toHttpUrlOrNull()
    }

    private fun get(base: HttpUrl, path: String): Request =
        authorized(base.resolvePath(path)).get().build()

    private fun post(base: HttpUrl, path: String, jsonBody: String): Request =
        authorized(base.resolvePath(path)).post(jsonBody.toJsonBody()).build()

    private fun authorized(url: HttpUrl): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${connection.token}")

    private fun <T> decode(text: String, deserializer: kotlinx.serialization.DeserializationStrategy<T>): T? =
        try {
            json.decodeFromString(deserializer, text)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private sealed interface Attempt {
        data class Done(val text: String, val address: AddressKind) : Attempt
        data class Failed(val error: HaError) : Attempt
    }

    private inline fun <T> Attempt.parse(transform: (String) -> T?): HaResult<T> = when (this) {
        is Attempt.Failed -> HaResult.Failure(error)
        is Attempt.Done -> transform(text)
            ?.let { HaResult.Success(it, address) }
            ?: HaResult.Failure(HaError.InvalidResponse)
    }

    companion object {
        val DEFAULT_INTERNAL_TIMEOUT: Duration = 1200.milliseconds
        val DEFAULT_EXTERNAL_TIMEOUT: Duration = 6.seconds
    }
}

private sealed interface RawResult {
    data class Body(val text: String) : RawResult
    data class Error(val error: HaError) : RawResult
}

private fun AddressKind.other(): AddressKind =
    if (this == AddressKind.INTERNAL) AddressKind.EXTERNAL else AddressKind.INTERNAL

private fun HaError.allowsFallback(): Boolean =
    this == HaError.Timeout || this == HaError.Unreachable

private fun OkHttpClient.withCallTimeout(timeout: Duration): OkHttpClient =
    newBuilder().callTimeout(timeout.inWholeMilliseconds, TimeUnit.MILLISECONDS).build()

// "http://host:8123/" ve "http://host:8123" aynı sonucu versin.
private fun HttpUrl.resolvePath(path: String): HttpUrl {
    val builder = newBuilder()
    if (pathSegments.lastOrNull() == "") builder.removePathSegment(pathSegments.size - 1)
    return builder.addPathSegments(path).build()
}

private val JSON_MEDIA_TYPE = "application/json".toMediaType()

private fun String.toJsonBody(): RequestBody = toRequestBody(JSON_MEDIA_TYPE)

// Gövde OkHttp'nin kendi thread'inde okunur; çağıranın dispatcher'ı bloklanmaz.
private suspend fun Call.await(): RawResult = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            val result = try {
                response.use { it.toRawResult() }
            } catch (e: IOException) {
                continuation.resumeWithException(e)
                return
            }
            continuation.resume(result)
        }
    })
}

private fun Response.toRawResult(): RawResult = when {
    isSuccessful -> RawResult.Body(body.string())
    code == 401 -> RawResult.Error(HaError.Unauthorized)
    else -> RawResult.Error(HaError.Http(code))
}
