package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.annotation.StringRes
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.shared.config.BigValueRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TextMode
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TileRow
import dev.yunuskorkmaz.evtile.shared.config.TitleRow
import dev.yunuskorkmaz.evtile.shared.config.ValueItem
import dev.yunuskorkmaz.evtile.shared.config.ValueRow

// Hazır başlangıç düzenleri (SPEC §7.5). Entity yerleri boştur; kullanıcı doldurur.
// Satır etiketleri örnektir, düzenlenebilir. Hepsi 226dp saate sığacak şekilde seçildi.
enum class TileTemplate(@StringRes val title: Int, @StringRes val description: Int, val rows: () -> List<TileRow>) {
    ROOM(R.string.template_room, R.string.template_room_desc, {
        listOf<TileRow>(TitleRow("Salon"), climateRow(), buttonRow(3), TextRow())
    }),
    CLIMATE(R.string.template_climate, R.string.template_climate_desc, {
        listOf<TileRow>(climateRow("Salon"), climateRow("Yatak"), climateRow("Mutfak"))
    }),
    CLIMATE_BUTTONS(R.string.template_climate_buttons, R.string.template_climate_buttons_desc, {
        listOf<TileRow>(climateRow("Salon"), climateRow("Yatak"), buttonRow(3), TextRow())
    }),
    LIGHTS(R.string.template_lights, R.string.template_lights_desc, {
        listOf<TileRow>(TitleRow("Işıklar"), buttonRow(3), buttonRow(3))
    }),
    OUTDOOR(R.string.template_outdoor, R.string.template_outdoor_desc, {
        listOf<TileRow>(TitleRow("Dışarısı"), BigValueRow("Sıcaklık", ValueItem()), climateRow(), TextRow(mode = TextMode.STATE))
    }),
    SECURITY(R.string.template_security, R.string.template_security_desc, {
        listOf<TileRow>(TextRow(prefix = "Kapı "), TextRow(mode = TextMode.STATE, prefix = "Alarm "), buttonRow(2))
    }),
    COVER(R.string.template_cover, R.string.template_cover_desc, {
        listOf<TileRow>(TitleRow("Garaj"), TextRow(mode = TextMode.STATE), buttonRow(3))
    }),
    SINGLE_SENSOR(R.string.template_single, R.string.template_single_desc, {
        listOf<TileRow>(BigValueRow("", ValueItem()), TextRow())
    }),
    EMPTY(R.string.template_empty, R.string.template_empty_desc, { emptyList() }),
    ;

    fun build(accentColor: String = TileConfig.DEFAULT_ACCENT) = TileConfig(rows(), accentColor)
}

private fun climateRow(label: String = "") = ValueRow(label, listOf(ValueItem(), ValueItem()))

private fun buttonRow(count: Int) = ButtonRow(List(count) { ButtonItem() })
