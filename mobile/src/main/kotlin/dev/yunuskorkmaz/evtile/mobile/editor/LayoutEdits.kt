package dev.yunuskorkmaz.evtile.mobile.editor

import dev.yunuskorkmaz.evtile.shared.config.AppConfig
import dev.yunuskorkmaz.evtile.shared.config.BigValueRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TileRow
import dev.yunuskorkmaz.evtile.shared.config.TitleRow
import dev.yunuskorkmaz.evtile.shared.config.ValueItem
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.ha.EntityState

// Editörde bir entity'nin atanacağı yer: tile, satır ve (çok öğeli satırda) öğe sırası.
// item == satırdaki öğe sayısı ise yeni öğe eklenir.
// detail: satır, tile düzeninde değil detay ekranında.
data class PickTarget(val tile: Int, val row: Int, val item: Int = 0, val detail: Boolean = false)

// Düzen üzerindeki saf değişiklikler. Geçersiz sıra ya da sınır aşımında düzen değişmez.
object LayoutEdits {

    fun addTile(config: AppConfig, tile: TileConfig): AppConfig =
        if (config.tiles.size >= AppConfig.MAX_TILES) config else config.copy(tiles = config.tiles + tile)

    // En az bir tile kalır.
    fun removeTile(config: AppConfig, index: Int): AppConfig =
        if (config.tiles.size <= 1 || index !in config.tiles.indices) config
        else config.copy(tiles = config.tiles.filterIndexed { i, _ -> i != index })

    fun updateTile(config: AppConfig, index: Int, transform: (TileConfig) -> TileConfig): AppConfig =
        if (index !in config.tiles.indices) config
        else config.copy(tiles = config.tiles.replaceAt(index, transform(config.tiles[index])))

    fun addRow(tile: TileConfig, row: TileRow): TileConfig = tile.copy(rows = tile.rows + row)

    fun updateRow(tile: TileConfig, index: Int, row: TileRow): TileConfig = tile.copy(rows = tile.rows.replaceAt(index, row))

    fun removeRow(tile: TileConfig, index: Int): TileConfig = tile.copy(rows = tile.rows.filterIndexed { i, _ -> i != index })

    fun moveRow(tile: TileConfig, from: Int, to: Int): TileConfig {
        if (from !in tile.rows.indices || to !in tile.rows.indices || from == to) return tile
        return tile.copy(rows = tile.rows.toMutableList().apply { add(to, removeAt(from)) })
    }

    // Yeni satır tipleri boş yer tutucularla gelir; kullanıcı entity seçer.
    fun newRow(type: RowType): TileRow = when (type) {
        RowType.TITLE -> TitleRow("")
        RowType.VALUES -> ValueRow("", listOf(ValueItem()))
        RowType.BIG_VALUE -> BigValueRow("", ValueItem())
        RowType.BUTTONS -> ButtonRow(listOf(ButtonItem()))
        RowType.TEXT -> TextRow()
    }

    // Seçilen entity'yi hedef satıra yazar. Değer satırında "%" gibi tam sayı
    // birimlerde ondalık 0 önerilir; düğmede etiket entity adından kısaltılır.
    fun assignEntity(tile: TileConfig, target: PickTarget, entity: EntityState): TileConfig {
        val row = tile.rows.getOrNull(target.row) ?: return tile
        val updated: TileRow = when (row) {
            is ValueRow -> {
                // Boş yer tutucuya ya da yeni öğeye ondalık önerisi uygulanır; dolu öğenin ayarı korunur.
                val existing = row.values.getOrNull(target.item)
                val item = if (existing != null && existing.entityId.isNotEmpty()) {
                    existing.copy(entityId = entity.entityId)
                } else {
                    (existing ?: ValueItem()).copy(entityId = entity.entityId, decimals = suggestedDecimals(entity))
                }
                row.copy(values = row.values.setOrAppend(target.item, item, TileConfig.MAX_ROW_ITEMS) ?: return tile)
            }
            is BigValueRow -> row.copy(value = row.value.copy(entityId = entity.entityId, decimals = suggestedDecimals(entity)))
            is ButtonRow -> {
                val label = suggestButtonLabel(entity)
                val item = row.buttons.getOrNull(target.item)?.copy(entityId = entity.entityId, label = label)
                    ?: ButtonItem(entity.entityId, label)
                row.copy(buttons = row.buttons.setOrAppend(target.item, item, TileConfig.MAX_ROW_ITEMS) ?: return tile)
            }
            is TextRow -> row.copy(entityId = entity.entityId)
            is TitleRow -> return tile
        }
        return updateRow(tile, target.row, updated)
    }

    fun suggestedDecimals(entity: EntityState): Int =
        if (entity.unitOfMeasurement == "%" || entity.state.toDoubleOrNull()?.let { it % 1.0 == 0.0 } == true) 0 else 1

    // Uzun adda sondan kelime düşülür: "Çalışma odası lamba" → "Çalışma odası".
    fun suggestButtonLabel(entity: EntityState): String {
        val name = (entity.friendlyName?.trim()?.takeIf { it.isNotEmpty() } ?: entity.objectId)
        val words = name.split(' ').filter { it.isNotEmpty() }.toMutableList()
        while (words.size > 1 && isButtonLabelTooLong(words.joinToString(" "))) words.removeAt(words.lastIndex)
        return words.joinToString(" ")
    }

    fun isButtonLabelTooLong(label: String): Boolean =
        label.length > TileConfig.BUTTON_LABEL_MAX_LENGTH ||
            label.split(' ').any { it.length > TileConfig.LABEL_MAX_WORD_LENGTH }

    fun isRowLabelTooLong(label: String): Boolean = label.length > TileConfig.ROW_LABEL_MAX_LENGTH

    private fun <T> List<T>.replaceAt(index: Int, value: T): List<T> =
        if (index !in indices) this else toMutableList().apply { set(index, value) }

    // index == size ise ekler (sınır aşılırsa null).
    private fun <T> List<T>.setOrAppend(index: Int, value: T, max: Int): List<T>? = when {
        index in indices -> replaceAt(index, value)
        index == size && size < max -> this + value
        else -> null
    }
}

enum class RowType { TITLE, VALUES, BIG_VALUE, BUTTONS, TEXT }
