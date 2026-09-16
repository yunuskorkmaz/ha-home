package dev.yunuskorkmaz.evtile.mobile.editor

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

// Seçili satırın ayarları. Her değişiklik satırın yeni hâliyle onChange'e gider.
@Composable
fun RowPanel(
    row: TileRow,
    rowIndex: Int,
    rowCount: Int,
    hiddenOnWatch: Boolean,
    truncated: Boolean,
    entity: (String) -> EntityState?,
    onChange: (TileRow) -> Unit,
    onPick: (item: Int, slot: EntitySlot) -> Unit,
    onMove: (delta: Int) -> Unit,
    onRemove: () -> Unit,
) {
    // Panel kendi çerçevesini çizmez; satır kartının içinde açılır.
    Column(
        Modifier.padding(horizontal = Dimens.fieldSpacing).padding(bottom = Dimens.fieldSpacing),
        verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing),
    ) {
        run {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(rowTypeName(row)), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.row_position, rowIndex + 1, rowCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val upLabel = stringResource(R.string.row_move_up)
                val downLabel = stringResource(R.string.row_move_down)
                IconButton(onClick = { onMove(-1) }, enabled = rowIndex > 0) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = upLabel)
                }
                IconButton(onClick = { onMove(1) }, enabled = rowIndex < rowCount - 1) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = downLabel)
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.row_delete), tint = MaterialTheme.colorScheme.error)
                }
            }
            if (hiddenOnWatch) Warning(R.string.row_hidden_on_watch)
            if (truncated) Warning(R.string.row_truncated)

            when (row) {
                is TitleRow -> {
                    LabelField(row.text, R.string.row_title_text, tooLong = false) { onChange(row.copy(text = it)) }
                    RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
                }

                is ValueRow -> {
                    LabelField(row.label, R.string.row_label, tooLong = LayoutEdits.isRowLabelTooLong(row.label)) {
                        onChange(row.copy(label = it))
                    }
                    RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
                    SwitchRow(R.string.row_card, row.card) { onChange(row.copy(card = it)) }
                    row.values.forEachIndexed { index, item ->
                        HorizontalDivider()
                        ValueItemEditor(
                            item = item,
                            entity = entity(item.entityId),
                            onPick = { onPick(index, EntitySlot.VALUE) },
                            onChange = { onChange(row.copy(values = row.values.toMutableList().apply { set(index, it) })) },
                            onRemove = if (row.values.size > 1) {
                                { onChange(row.copy(values = row.values.filterIndexed { i, _ -> i != index })) }
                            } else {
                                null
                            },
                        )
                    }
                    if (row.values.size < TileConfig.MAX_ROW_ITEMS) {
                        TextButton(onClick = { onChange(row.copy(values = row.values + ValueItem())) }) {
                            Text(stringResource(R.string.row_add_value))
                        }
                    }
                }

                is BigValueRow -> {
                    LabelField(row.label, R.string.row_label, tooLong = false) { onChange(row.copy(label = it)) }
                    RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
                    ValueItemEditor(
                        item = row.value,
                        entity = entity(row.value.entityId),
                        onPick = { onPick(0, EntitySlot.VALUE) },
                        onChange = { onChange(row.copy(value = it)) },
                        onRemove = null,
                    )
                }

                is ButtonRow -> {
                    Choice(
                        options = listOf(ButtonStyle.SQUARE to R.string.button_style_square, ButtonStyle.PILL to R.string.button_style_pill),
                        selected = row.style,
                    ) { onChange(row.copy(style = it)) }
                    Choice(
                        options = listOf(
                            IconPosition.TOP to R.string.icon_position_top,
                            IconPosition.START to R.string.icon_position_start,
                            IconPosition.ONLY to R.string.icon_position_only,
                        ),
                        selected = row.effectiveIconPosition,
                    ) { onChange(row.copy(iconPosition = it)) }
                    RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
                    row.buttons.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider()
                        ButtonItemEditor(
                            item = item,
                            entity = entity(item.entityId),
                            onPick = { onPick(index, EntitySlot.BUTTON) },
                            onChange = { onChange(row.copy(buttons = row.buttons.toMutableList().apply { set(index, it) })) },
                            onRemove = if (row.buttons.size > 1) {
                                { onChange(row.copy(buttons = row.buttons.filterIndexed { i, _ -> i != index })) }
                            } else {
                                null
                            },
                        )
                    }
                    if (row.buttons.size < TileConfig.MAX_ROW_ITEMS) {
                        TextButton(onClick = { onChange(row.copy(buttons = row.buttons + ButtonItem())) }) {
                            Text(stringResource(R.string.row_add_button))
                        }
                    }
                }

                is TextRow -> {
                    EntityChooser(row.entityId, entity(row.entityId)) { onPick(0, EntitySlot.TEXT) }
                    Choice(
                        options = listOf(TextMode.LAST_CHANGED to R.string.dialog_footer_last_changed, TextMode.STATE to R.string.dialog_footer_state),
                        selected = row.mode,
                    ) { onChange(row.copy(mode = it)) }
                    LabelField(row.prefix, R.string.dialog_footer_prefix, tooLong = false) { onChange(row.copy(prefix = it)) }
                    RowSize(row.textSize) { onChange(row.copy(textSize = it)) }
                }
            }
        }
    }
}

@Composable
private fun ValueItemEditor(
    item: ValueItem,
    entity: EntityState?,
    onPick: () -> Unit,
    onChange: (ValueItem) -> Unit,
    onRemove: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { EntityChooser(item.entityId, entity, onPick) }
            if (onRemove != null) RemoveButton(onRemove)
        }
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
    onRemove: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (item.action == ActionType.OPEN_DETAIL) {
                    Text(stringResource(R.string.action_open_detail), style = MaterialTheme.typography.bodyLarge)
                } else {
                    EntityChooser(item.entityId, entity, onPick)
                }
            }
            if (onRemove != null) RemoveButton(onRemove)
        }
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.listRowMinHeight)
            .clickable(onClick = onPick),
        verticalArrangement = Arrangement.Center,
    ) {
        if (entityId.isEmpty()) {
            Text(stringResource(R.string.row_choose_entity), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
        } else {
            val unit = entity?.unitOfMeasurement?.let { " $it" }.orEmpty()
            Text(
                entity?.let(EntitySearch::displayName) ?: entityId,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "$entityId · ${entity?.state.orEmpty()}$unit",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
