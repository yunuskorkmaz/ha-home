package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.filled.Add
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySearch
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySlot
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.config.ActionType
import dev.yunuskorkmaz.evtile.shared.config.BigValueRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonStyle
import dev.yunuskorkmaz.evtile.shared.config.IconPosition
import dev.yunuskorkmaz.evtile.shared.config.TextMode
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TextSize
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TileIcon
import dev.yunuskorkmaz.evtile.shared.config.TileRow
import dev.yunuskorkmaz.evtile.shared.config.TitleRow
import dev.yunuskorkmaz.evtile.shared.config.UnitStyle
import dev.yunuskorkmaz.evtile.shared.config.ValueItem
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
import dev.yunuskorkmaz.evtile.shared.ha.EntityState
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping
import dev.yunuskorkmaz.evtile.shared.tile.TileIcons

private const val MAX_DECIMALS = 3

// Satırın ayarları, başlıklı bölümler hâlinde. Ekran çerçevesi ve önizleme
// RowEditorScreen'de; burada yalnızca satır tipine göre değişen kısım var.
@Composable
fun RowSettings(
    row: TileRow,
    entity: (String) -> EntityState?,
    onChange: (TileRow) -> Unit,
    onPick: (item: Int, slot: EntitySlot) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.sectionSpacing)) {
        when (row) {
            is TitleRow -> SettingsGroup(R.string.section_appearance) {
                LabelField(row.text, R.string.row_title_text, tooLong = false) { onChange(row.copy(text = it)) }
                RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
            }

            is ValueRow -> {
                SettingsGroup(R.string.section_appearance) {
                    LabelField(row.label, R.string.row_label, tooLong = LayoutEdits.isRowLabelTooLong(row.label)) {
                        onChange(row.copy(label = it))
                    }
                    RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
                    SwitchRow(R.string.row_card, row.card) { onChange(row.copy(card = it)) }
                }
                ItemsGroup(
                    title = R.string.section_values,
                    count = row.values.size,
                    max = TileConfig.MAX_ROW_ITEMS,
                    addLabel = R.string.row_add_value,
                    onAdd = { onChange(row.copy(values = row.values + ValueItem())) },
                ) {
                    row.values.forEachIndexed { index, item ->
                        ItemCard(
                            title = entityTitle(item.entityId, entity(item.entityId)),
                            onRemove = if (row.values.size > 1) {
                                { onChange(row.copy(values = row.values.filterIndexed { i, _ -> i != index })) }
                            } else {
                                null
                            },
                        ) {
                            ValueItemEditor(
                                item = item,
                                entity = entity(item.entityId),
                                onPick = { onPick(index, EntitySlot.VALUE) },
                                onChange = { onChange(row.copy(values = row.values.toMutableList().apply { set(index, it) })) },
                            )
                        }
                    }
                }
            }

            is BigValueRow -> {
                SettingsGroup(R.string.section_appearance) {
                    LabelField(row.label, R.string.row_label, tooLong = false) { onChange(row.copy(label = it)) }
                    RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
                }
                ItemsGroup(R.string.section_values, 1, 1, R.string.row_add_value, {}) {
                    ItemCard(entityTitle(row.value.entityId, entity(row.value.entityId)), onRemove = null) {
                        ValueItemEditor(
                            item = row.value,
                            entity = entity(row.value.entityId),
                            onPick = { onPick(0, EntitySlot.VALUE) },
                            onChange = { onChange(row.copy(value = it)) },
                        )
                    }
                }
            }

            is ButtonRow -> {
                SettingsGroup(R.string.section_appearance) {
                    ChoiceRow(R.string.button_style) {
                        Choice(
                            options = listOf(ButtonStyle.SQUARE to R.string.button_style_square, ButtonStyle.PILL to R.string.button_style_pill),
                            selected = row.style,
                        ) { onChange(row.copy(style = it)) }
                    }
                    ChoiceRow(R.string.icon_position) {
                        Choice(
                            options = listOf(
                                IconPosition.TOP to R.string.icon_position_top,
                                IconPosition.START to R.string.icon_position_start,
                                IconPosition.ONLY to R.string.icon_position_only,
                            ),
                            selected = row.effectiveIconPosition,
                        ) { onChange(row.copy(iconPosition = it)) }
                    }
                    RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
                }
                ItemsGroup(
                    title = R.string.section_buttons,
                    count = row.buttons.size,
                    max = TileConfig.MAX_ROW_ITEMS,
                    addLabel = R.string.row_add_button,
                    onAdd = { onChange(row.copy(buttons = row.buttons + ButtonItem())) },
                ) {
                    row.buttons.forEachIndexed { index, item ->
                        ItemCard(
                            title = if (item.action == ActionType.OPEN_DETAIL) {
                                stringResource(R.string.action_open_detail)
                            } else {
                                entityTitle(item.entityId, entity(item.entityId))
                            },
                            onRemove = if (row.buttons.size > 1) {
                                { onChange(row.copy(buttons = row.buttons.filterIndexed { i, _ -> i != index })) }
                            } else {
                                null
                            },
                        ) {
                            ButtonItemEditor(
                                item = item,
                                entity = entity(item.entityId),
                                onPick = { onPick(index, EntitySlot.BUTTON) },
                                onChange = { onChange(row.copy(buttons = row.buttons.toMutableList().apply { set(index, it) })) },
                            )
                        }
                    }
                }
            }

            is TextRow -> {
                ItemsGroup(R.string.section_entity, 1, 1, R.string.row_add_value, {}) {
                    ItemCard(entityTitle(row.entityId, entity(row.entityId)), onRemove = null) {
                        EntityChooser(row.entityId, entity(row.entityId)) { onPick(0, EntitySlot.TEXT) }
                    }
                }
                SettingsGroup(R.string.section_appearance) {
                    ChoiceRow(R.string.dialog_footer_mode) {
                        Choice(
                            options = listOf(TextMode.LAST_CHANGED to R.string.dialog_footer_last_changed, TextMode.STATE to R.string.dialog_footer_state),
                            selected = row.mode,
                        ) { onChange(row.copy(mode = it)) }
                    }
                    LabelField(row.prefix, R.string.dialog_footer_prefix, tooLong = false) { onChange(row.copy(prefix = it)) }
                    RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
                }
            }
        }
    }
}

// Başlıklı ayar kartı: üstte küçük büyük harf başlık, altında tek kart.
@Composable
private fun SettingsGroup(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
        SectionTitle(title)
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(Dimens.cardBorder, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.padding(Dimens.fieldSpacing),
                verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing),
                content = content,
            )
        }
    }
}

// Öğe listesi bölümü: başlıkta sayaç, sonunda ekleme düğmesi.
@Composable
private fun ItemsGroup(
    @StringRes title: Int,
    count: Int,
    max: Int,
    @StringRes addLabel: Int,
    onAdd: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionTitle(title) }
            if (max > 1) {
                Text(
                    "$count / $max",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        content()
        if (count < max) {
            TextButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(Dimens.iconChoiceSize))
                Spacer(Modifier.width(Dimens.inlineSpacing))
                Text(stringResource(addLabel))
            }
        }
    }
}

@Composable
private fun SectionTitle(@StringRes title: Int) = Text(
    stringResource(title).uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.primary,
)

// Tek entity'nin kartı: başlıkta entity adı, içinde o entity'nin ayarları.
@Composable
private fun ItemCard(title: String, onRemove: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Dimens.fieldSpacing), verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (onRemove != null) RemoveButton(onRemove)
            }
            content()
        }
    }
}

@Composable
private fun entityTitle(entityId: String, entity: EntityState?): String = when {
    entityId.isEmpty() -> stringResource(R.string.row_choose_entity)
    else -> entity?.let(EntitySearch::displayName) ?: entityId
}

// Etiketi solda, seçenekleri altında duran seçim satırı.
@Composable
private fun ChoiceRow(@StringRes label: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
        content()
    }
}

@Composable
private fun ValueItemEditor(
    item: ValueItem,
    entity: EntityState?,
    onPick: () -> Unit,
    onChange: (ValueItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing)) {
        EntityChooser(item.entityId, entity, onPick)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.dialog_decimals), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Stepper(item.decimals, 0..MAX_DECIMALS) { onChange(item.copy(decimals = it)) }
        }
        Choice(
            options = listOf(UnitStyle.SHORT to R.string.unit_short, UnitStyle.FULL to R.string.unit_full, UnitStyle.NONE to R.string.unit_none),
            selected = item.unit,
        ) { onChange(item.copy(unit = it)) }
        ItemSize(item.textSize) { onChange(item.copy(textSize = it)) }
    }
}

@Composable
private fun ButtonItemEditor(
    item: ButtonItem,
    entity: EntityState?,
    onPick: () -> Unit,
    onChange: (ButtonItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing)) {
        if (item.action != ActionType.OPEN_DETAIL) EntityChooser(item.entityId, entity, onPick)
        if (item.entityId.isNotEmpty() || item.action == ActionType.OPEN_DETAIL) {
            LabelField(
                item.label,
                R.string.dialog_label,
                tooLong = LayoutEdits.isButtonLabelTooLong(item.label),
                warning = R.string.button_label_too_long,
            ) {
                onChange(item.copy(label = it))
            }
            ActionChooser(item) { onChange(item.copy(action = it)) }
            IconChooser(item) { onChange(item.copy(icon = it)) }
            ItemSize(item.textSize) { onChange(item.copy(textSize = it)) }
        }
    }
}

@Composable
private fun EntityChooser(entityId: String, entity: EntityState?, onPick: () -> Unit) {
    // Kartın başlığı zaten entity adı; burada yalnızca id, anlık değer ve değiştirme.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPick)
            .heightIn(min = Dimens.listRowMinHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
    ) {
        if (entityId.isEmpty()) {
            Text(
                stringResource(R.string.row_choose_entity),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
        } else {
            val unit = entity?.unitOfMeasurement?.let { " $it" }.orEmpty()
            Column(Modifier.weight(1f)) {
                Text(
                    entityId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${entity?.state.orEmpty()}$unit",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
        }
        Text(
            stringResource(R.string.entity_change),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ActionChooser(item: ButtonItem, onSelect: (ActionType) -> Unit) {
    // "Detayı aç" entity'ye bağlı değil; her düğmede seçilebilir.
    val supported = ActionType.entries.filter {
        it == ActionType.OPEN_DETAIL || it in ServiceMapping.supportedActions(item.entityId)
    }
    if (supported.size == 1 && item.action != ActionType.OPEN_DETAIL && item.entityId.isNotEmpty()) {
        Text(stringResource(R.string.dialog_passive_entity), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.dialog_action), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = { expanded = true }) { Text(actionName(item.action)) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            supported.forEach { option ->
                DropdownMenuItem(text = { Text(actionName(option)) }, onClick = {
                    onSelect(option)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun RowSize(value: TextSize?, onChange: (TextSize?) -> Unit) =
    TextSizeChooser(stringResource(R.string.text_size_row), value, stringResource(R.string.text_size_inherit_tile), onChange)

@Composable
private fun ItemSize(value: TextSize?, onChange: (TextSize?) -> Unit) =
    TextSizeChooser(stringResource(R.string.text_size_item), value, stringResource(R.string.text_size_inherit_row), onChange)

@Composable
private fun SwitchRow(@StringRes label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// AUTO: domain'e göre (önizlemede görünür), NONE: simgesiz, etiket iki satır.
@Composable
private fun IconChooser(item: ButtonItem, onSelect: (TileIcon) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val resolved = TileIcons.resolve(item.icon, item.entityId)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.row_icon), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = { expanded = true }) {
            TileIcons.drawable(resolved)?.let {
                Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(Dimens.iconChoiceSize))
                Spacer(Modifier.width(Dimens.inlineSpacing))
            }
            Text(iconName(item.icon))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (listOf(TileIcon.AUTO, TileIcon.NONE) + TileIcons.selectable).forEach { option ->
                DropdownMenuItem(
                    text = { Text(iconName(option)) },
                    leadingIcon = TileIcons.drawable(TileIcons.resolve(option, item.entityId).takeIf { option != TileIcon.NONE } ?: TileIcon.NONE)?.let {
                        { Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(Dimens.iconChoiceSize)) }
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun iconName(icon: TileIcon): String = stringResource(
    when (icon) {
        TileIcon.AUTO -> R.string.icon_auto
        TileIcon.NONE -> R.string.icon_none
        TileIcon.LIGHT -> R.string.icon_light
        TileIcon.FLOOR_LAMP -> R.string.icon_floor_lamp
        TileIcon.TABLE_LAMP -> R.string.icon_table_lamp
        TileIcon.CEILING_LIGHT -> R.string.icon_ceiling_light
        TileIcon.WALL_LIGHT -> R.string.icon_wall_light
        TileIcon.LED_STRIP -> R.string.icon_led_strip
        TileIcon.SPOTLIGHT -> R.string.icon_spotlight
        TileIcon.NIGHT_LIGHT -> R.string.icon_night_light
        TileIcon.POWER -> R.string.icon_power
        TileIcon.FAN -> R.string.icon_fan
        TileIcon.BLINDS -> R.string.icon_blinds
        TileIcon.LOCK -> R.string.icon_lock
        TileIcon.DOOR -> R.string.icon_door
        TileIcon.SCENE -> R.string.icon_scene
        TileIcon.PLAY -> R.string.icon_play
        TileIcon.TV -> R.string.icon_tv
        TileIcon.SPEAKER -> R.string.icon_speaker
        TileIcon.BUTTON -> R.string.icon_button
        TileIcon.HOME -> R.string.icon_home
    },
)

@Composable
private fun LabelField(
    value: String,
    @StringRes label: Int,
    tooLong: Boolean,
    @StringRes warning: Int = R.string.row_label_too_long,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.dialog_clear_label))
                }
            }
        } else {
            null
        },
        supportingText = if (tooLong) {
            { Text(stringResource(warning)) }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun <T> Choice(options: List<Pair<T, Int>>, selected: T, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(stringResource(label), maxLines = 1) }
        }
    }
}

@Composable
private fun Stepper(value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val decrease = stringResource(R.string.dialog_decrease)
    val increase = stringResource(R.string.dialog_increase)
    TextButton(onClick = { onChange(value - 1) }, enabled = value > range.first, modifier = Modifier.semantics { contentDescription = decrease }) {
        Text("−", style = MaterialTheme.typography.titleLarge)
    }
    Text(value.toString(), textAlign = TextAlign.Center, modifier = Modifier.width(Dimens.stepperValueWidth))
    TextButton(onClick = { onChange(value + 1) }, enabled = value < range.last, modifier = Modifier.semantics { contentDescription = increase }) {
        Text("+", style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun RemoveButton(onRemove: () -> Unit) {
    IconButton(onClick = onRemove) {
        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.row_remove_item))
    }
}

@Composable
private fun Warning(@StringRes text: Int) {
    // Düz kırmızı yazı yerine kendi zemininde bant: gövde metniyle karışmasın.
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.fieldSpacing),
            horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
        ) {
            Icon(
                Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(Dimens.iconChoiceSize),
            )
            Text(
                stringResource(text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
fun actionName(action: ActionType): String = stringResource(
    when (action) {
        ActionType.AUTO -> R.string.action_auto
        ActionType.TOGGLE -> R.string.action_toggle
        ActionType.TURN_ON -> R.string.action_turn_on
        ActionType.TURN_OFF -> R.string.action_turn_off
        ActionType.PRESS -> R.string.action_press
        ActionType.OPEN_DETAIL -> R.string.action_open_detail
    },
)

@StringRes
fun rowTypeName(row: TileRow): Int = when (row) {
    is TitleRow -> R.string.row_type_title
    is ValueRow -> R.string.row_type_values
    is BigValueRow -> R.string.row_type_big_value
    is ButtonRow -> R.string.row_type_buttons
    is TextRow -> R.string.row_type_text
}

@StringRes
fun rowTypeName(type: RowType): Int = when (type) {
    RowType.TITLE -> R.string.row_type_title
    RowType.VALUES -> R.string.row_type_values
    RowType.BIG_VALUE -> R.string.row_type_big_value
    RowType.BUTTONS -> R.string.row_type_buttons
    RowType.TEXT -> R.string.row_type_text
}
