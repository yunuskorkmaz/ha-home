package dev.yunuskorkmaz.evtile.shared.tile

import androidx.annotation.DrawableRes
import dev.yunuskorkmaz.evtile.shared.R
import dev.yunuskorkmaz.evtile.shared.config.TileIcon
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping

// Düğme simgeleri. Çizimler :shared kaynaklarında; saat (ProtoLayout resource)
// ve telefon önizlemesi aynı vektörleri kullanır.
object TileIcons {

    private val autoByDomain = mapOf(
        "light" to TileIcon.LIGHT,
        "switch" to TileIcon.POWER,
        "input_boolean" to TileIcon.POWER,
        "fan" to TileIcon.FAN,
        "cover" to TileIcon.BLINDS,
        "lock" to TileIcon.LOCK,
        "scene" to TileIcon.SCENE,
        "script" to TileIcon.PLAY,
        "button" to TileIcon.BUTTON,
        "input_button" to TileIcon.BUTTON,
        "media_player" to TileIcon.TV,
    )

    // AUTO → domain'e göre simge (bilinmeyen domain: NONE).
    fun resolve(icon: TileIcon, entityId: String): TileIcon =
        if (icon != TileIcon.AUTO) icon
        else ServiceMapping.domainOf(entityId)?.let { autoByDomain[it] } ?: TileIcon.NONE

    // Seçilebilir simgeler (editör listesi).
    val selectable: List<TileIcon> = TileIcon.entries.filter { it != TileIcon.AUTO && it != TileIcon.NONE }

    @DrawableRes
    fun drawable(icon: TileIcon): Int? = when (icon) {
        TileIcon.AUTO, TileIcon.NONE -> null
        TileIcon.LIGHT -> R.drawable.ic_tile_light
        TileIcon.FLOOR_LAMP -> R.drawable.ic_tile_floor_lamp
        TileIcon.TABLE_LAMP -> R.drawable.ic_tile_table_lamp
        TileIcon.CEILING_LIGHT -> R.drawable.ic_tile_ceiling_light
        TileIcon.WALL_LIGHT -> R.drawable.ic_tile_wall_light
        TileIcon.LED_STRIP -> R.drawable.ic_tile_led_strip
        TileIcon.SPOTLIGHT -> R.drawable.ic_tile_spotlight
        TileIcon.NIGHT_LIGHT -> R.drawable.ic_tile_night_light
        TileIcon.POWER -> R.drawable.ic_tile_power
        TileIcon.FAN -> R.drawable.ic_tile_fan
        TileIcon.BLINDS -> R.drawable.ic_tile_blinds
        TileIcon.LOCK -> R.drawable.ic_tile_lock
        TileIcon.DOOR -> R.drawable.ic_tile_door
        TileIcon.SCENE -> R.drawable.ic_tile_scene
        TileIcon.PLAY -> R.drawable.ic_tile_play
        TileIcon.TV -> R.drawable.ic_tile_tv
        TileIcon.SPEAKER -> R.drawable.ic_tile_speaker
        TileIcon.BUTTON -> R.drawable.ic_tile_button
        TileIcon.HOME -> R.drawable.ic_tile_home
    }

    // ProtoLayout resource kimliği.
    fun resourceId(icon: TileIcon): String = "icon_" + icon.name.lowercase()
}
