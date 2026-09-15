package dev.yunuskorkmaz.evtile.mobile.editor

import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.FooterItem
import dev.yunuskorkmaz.evtile.shared.config.HeaderItem
import dev.yunuskorkmaz.evtile.shared.config.TileConfig

// Düzen üzerindeki saf değişiklikler. Sınır aşan ekleme null döner.
object LayoutEdits {

    fun addHeader(layout: TileConfig, item: HeaderItem): TileConfig? =
        if (layout.header.size >= TileConfig.MAX_HEADER_ITEMS) null else layout.copy(header = layout.header + item)

    fun addButton(layout: TileConfig, item: ButtonItem): TileConfig? =
        if (layout.buttons.size >= TileConfig.MAX_BUTTONS) null else layout.copy(buttons = layout.buttons + item)

    fun updateHeader(layout: TileConfig, index: Int, item: HeaderItem): TileConfig =
        layout.copy(header = layout.header.replaceAt(index, item))

    fun updateButton(layout: TileConfig, index: Int, item: ButtonItem): TileConfig =
        layout.copy(buttons = layout.buttons.replaceAt(index, item))

    fun removeHeader(layout: TileConfig, index: Int): TileConfig =
        layout.copy(header = layout.header.filterIndexed { i, _ -> i != index })

    fun removeButton(layout: TileConfig, index: Int): TileConfig =
        layout.copy(buttons = layout.buttons.filterIndexed { i, _ -> i != index })

    fun moveButton(layout: TileConfig, from: Int, to: Int): TileConfig {
        val buttons = layout.buttons
        if (from !in buttons.indices || to !in buttons.indices || from == to) return layout
        val reordered = buttons.toMutableList().apply { add(to, removeAt(from)) }
        return layout.copy(buttons = reordered)
    }

    fun setFooter(layout: TileConfig, footer: FooterItem?): TileConfig = layout.copy(footer = footer)

    fun isButtonLabelTooLong(label: String): Boolean =
        label.length > TileConfig.BUTTON_LABEL_MAX_LENGTH ||
            label.split(' ').any { it.length > TileConfig.LABEL_MAX_WORD_LENGTH }

    fun isHeaderLabelTooLong(label: String): Boolean = label.length > TileConfig.HEADER_LABEL_MAX_LENGTH

    private fun <T> List<T>.replaceAt(index: Int, value: T): List<T> =
        if (index !in indices) this else toMutableList().apply { set(index, value) }
}
