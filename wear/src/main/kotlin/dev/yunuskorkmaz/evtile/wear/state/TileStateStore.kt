package dev.yunuskorkmaz.evtile.wear.state

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.yunuskorkmaz.evtile.shared.ha.AddressKind
import dev.yunuskorkmaz.evtile.shared.ha.AddressPreference
import dev.yunuskorkmaz.evtile.shared.tile.EntityValue
import kotlinx.coroutines.flow.first
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.tileStateDataStore by preferencesDataStore(name = "tile_state")

// İstekler arası tile durumu: değer önbelleği, optimistik görünüm, son
// başarılı adres. TileService ve servis işi aynı dosyayı kullanır.
// Okuma/yazma hataları exception değil boş değer olarak ele alınır.
class TileStateStore(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    private val dataStore = context.applicationContext.tileStateDataStore
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun cachedValues(): CachedValues? = read(VALUES, CachedValues.serializer())

    // Gelen değerler mevcut önbelleğe eklenir; diğer entity'ler olduğu gibi kalır.
    suspend fun saveValues(values: Map<String, EntityValue>) {
        val now = clock()
        val current = cachedValues()?.entries.orEmpty()
        write(VALUES, CachedValues.serializer(), CachedValues(current + values.mapValues { CachedEntity(it.value, now) }))
    }

    // Değerler "son bilinen" olarak kalır, yalnızca bayat (yeniden okunacak) işaretlenir.
    // Okunma zamanı soluk çizim kararı için korunur: yalnızca TTL kadar geriye çekilir.
    suspend fun invalidateValues() {
        val cached = cachedValues() ?: return
        val notFresh = clock() - StateRules.VALUES_TTL_MS
        write(
            VALUES,
            CachedValues.serializer(),
            CachedValues(cached.entries.mapValues { it.value.copy(fetchedAt = minOf(it.value.fetchedAt, notFresh)) }),
        )
    }

    // HA token'ı reddettiyse true; tile düğmeler yerine "token geçersiz" gösterir.
    suspend fun authRejected(): Boolean = read(AUTH_REJECTED, Boolean.serializer()) == true

    suspend fun setAuthRejected(rejected: Boolean) {
        if (authRejected() != rejected) write(AUTH_REJECTED, Boolean.serializer(), rejected)
    }

    suspend fun activeOverrides(): Map<String, Boolean> =
        StateRules.liveOverrides(read(OVERRIDES, overridesSerializer).orEmpty(), clock())

    suspend fun setOverride(entityId: String, active: Boolean) = editOverrides {
        it + (entityId to ActiveOverride(active, clock()))
    }

    suspend fun clearOverride(entityId: String) = editOverrides { it - entityId }

    val addressPreference: AddressPreference = object : AddressPreference {
        override suspend fun get(): AddressKind? =
            StateRules.preferredAddress(read(ADDRESS, StoredAddress.serializer()), clock())

        override suspend fun set(kind: AddressKind) =
            write(ADDRESS, StoredAddress.serializer(), StoredAddress(kind, clock()))
    }

    private suspend fun editOverrides(transform: (Map<String, ActiveOverride>) -> Map<String, ActiveOverride>) {
        try {
            dataStore.edit { prefs ->
                val current = prefs[OVERRIDES]?.let { decode(it, overridesSerializer) }.orEmpty()
                prefs[OVERRIDES] = json.encodeToString(overridesSerializer, transform(current))
            }
        } catch (_: IOException) {
            // Yazılamazsa optimistik görünüm yalnızca bu istekte kaybolur.
        }
    }

    private suspend fun <T> read(key: Preferences.Key<String>, serializer: KSerializer<T>): T? {
        val text = try {
            dataStore.data.first()[key]
        } catch (_: IOException) {
            null
        } ?: return null
        return decode(text, serializer)
    }

    private suspend fun <T> write(key: Preferences.Key<String>, serializer: KSerializer<T>, value: T) {
        try {
            dataStore.edit { it[key] = json.encodeToString(serializer, value) }
        } catch (_: IOException) {
            // Önbellek yazılamazsa bir sonraki istek ağa yeniden çıkar; tile çalışmaya devam eder.
        }
    }

    private fun <T> decode(text: String, serializer: KSerializer<T>): T? =
        try {
            json.decodeFromString(serializer, text)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private companion object {
        val VALUES = stringPreferencesKey("values")
        val OVERRIDES = stringPreferencesKey("overrides")
        val ADDRESS = stringPreferencesKey("address")
        val AUTH_REJECTED = stringPreferencesKey("auth_rejected")
        val overridesSerializer = MapSerializer(String.serializer(), ActiveOverride.serializer())
    }
}
