package dev.yunuskorkmaz.evtile.shared.tile

// Tile'ın bir entity için gösterdiği ham veri. Saatte template çağrısından,
// telefonda /api/states'ten doldurulur.
data class EntityValue(
    val state: String,
    val unit: String? = null,
    // ISO-8601, saat dilimi ofsetli (HA'nın last_changed biçimi).
    val lastChanged: String? = null,
)
