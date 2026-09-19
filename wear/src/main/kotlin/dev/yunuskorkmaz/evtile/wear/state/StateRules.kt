package dev.yunuskorkmaz.evtile.wear.state

import dev.yunuskorkmaz.evtile.shared.ha.AddressKind
import dev.yunuskorkmaz.evtile.shared.tile.EntityValue
import kotlinx.serialization.Serializable

// Tile'lar arasında paylaşılan değer önbelleği; tazelik entity başına tutulur
// (bir tile'ın yenilemesi diğer tile'ın entity'lerini taze saydırmasın).
@Serializable
data class CachedValues(val entries: Map<String, CachedEntity> = emptyMap()) {
    val values: Map<String, EntityValue>
        get() = entries.mapValues { it.value.value }
}

@Serializable
data class CachedEntity(val value: EntityValue, val fetchedAt: Long)

@Serializable
data class StoredAddress(val kind: AddressKind, val since: Long)

@Serializable
data class ActiveOverride(val active: Boolean, val at: Long)

// Saklanan tile durumunun ne zaman geçerli sayılacağı. Saf fonksiyonlar;
// saat dışarıdan verilir.
object StateRules {

    // Bu süre içinde tile açılırsa ağa çıkılmaz. Tile'a her bakışta
    // onTileEnterEvent yenileme istediği için bu değer aynı zamanda HA dışından
    // (fiziksel anahtar, otomasyon) gelen değişikliğin görünme gecikmesidir.
    const val VALUES_TTL_MS = 30_000L

    // Bu süreden eski değerler soluk çizilir (HA'ya uzun süredir ulaşılamıyor).
    const val STALE_AFTER_MS = 10 * 60_000L

    // Servis işi çalışmazsa (öldürüldü, kota) optimistik görünüm sonsuza kalmasın.
    const val OVERRIDE_TTL_MS = 15_000L

    // Dış adrese düşüldükten sonra iç adres bu aralıkla yeniden denenir;
    // aksi halde eve dönülünce dış adres (daha yavaş) kalıcı olur.
    const val INTERNAL_REPROBE_MS = 10 * 60_000L

    // Verilen entity'lerin hepsi önbellekte ve taze mi.
    fun isFresh(cached: CachedValues?, entityIds: Collection<String>, now: Long): Boolean =
        entityIds.all { id ->
            val entry = cached?.entries?.get(id)
            entry != null && now - entry.fetchedAt in 0 until VALUES_TTL_MS
        }

    // Önbellekte olup STALE_AFTER_MS'ten eski entity varsa true. Hiç okunmamış
    // entity ("--" gösterilir) soluk sayılmaz.
    fun isStale(cached: CachedValues?, entityIds: Collection<String>, now: Long): Boolean =
        entityIds.any { id ->
            val entry = cached?.entries?.get(id)
            entry != null && now - entry.fetchedAt >= STALE_AFTER_MS
        }

    fun liveOverrides(all: Map<String, ActiveOverride>, now: Long): Map<String, Boolean> =
        all.filterValues { now - it.at in 0 until OVERRIDE_TTL_MS }.mapValues { it.value.active }

    fun preferredAddress(stored: StoredAddress?, now: Long): AddressKind? = when {
        stored == null -> null
        stored.kind == AddressKind.EXTERNAL && now - stored.since >= INTERNAL_REPROBE_MS -> AddressKind.INTERNAL
        else -> stored.kind
    }
}
