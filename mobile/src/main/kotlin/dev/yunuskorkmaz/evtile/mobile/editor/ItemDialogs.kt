package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.config.ActionType
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.FooterItem
import dev.yunuskorkmaz.evtile.shared.config.FooterMode
import dev.yunuskorkmaz.evtile.shared.config.HeaderItem
import dev.yunuskorkmaz.evtile.shared.ha.ServiceMapping

private const val MAX_DECIMALS = 3

@Composable
fun HeaderItemDialog(
    item: HeaderItem,
    title: String,
    onConfirm: (HeaderItem) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var label by remember(item) { mutableStateOf(item.label) }
    var decimals by remember(item) { mutableIntStateOf(item.decimals) }
    var showUnit by remember(item) { mutableStateOf(item.showUnit) }

    ItemDialog(
        title = title,
        subtitle = item.entityId,
        confirmEnabled = label.isNotBlank(),
        onConfirm = { onConfirm(item.copy(label = label.trim(), decimals = decimals, showUnit = showUnit)) },
        onDelete = onDelete,
        onDismiss = onDismiss,
    ) {
        LabelField(label, tooLong = LayoutEdits.isHeaderLabelTooLong(label), warning = R.string.dialog_header_label_too_long) {
            label = it
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.dialog_decimals), modifier = Modifier.weight(1f))
            val decreaseLabel = stringResource(R.string.dialog_decrease)
            val increaseLabel = stringResource(R.string.dialog_increase)
            TextButton(
                onClick = { decimals = (decimals - 1).coerceAtLeast(0) },
                enabled = decimals > 0,
                modifier = Modifier.semantics { contentDescription = decreaseLabel },
            ) {
                Text("−", style = MaterialTheme.typography.titleLarge)
            }
            Text(decimals.toString(), textAlign = TextAlign.Center, modifier = Modifier.width(Dimens.stepperValueWidth))
            TextButton(
                onClick = { decimals = (decimals + 1).coerceAtMost(MAX_DECIMALS) },
                enabled = decimals < MAX_DECIMALS,
                modifier = Modifier.semantics { contentDescription = increaseLabel },
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.dialog_show_unit), modifier = Modifier.weight(1f))
            Switch(checked = showUnit, onCheckedChange = { showUnit = it })
        }
    }
}

@Composable
fun ButtonItemDialog(
    item: ButtonItem,
    title: String,
    onConfirm: (ButtonItem) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var label by remember(item) { mutableStateOf(item.label) }
    var action by remember(item) { mutableStateOf(item.action) }
    val supported = remember(item.entityId) {
        ActionType.entries.filter { it in ServiceMapping.supportedActions(item.entityId) }
    }

    ItemDialog(
        title = title,
        subtitle = item.entityId,
        confirmEnabled = label.isNotBlank(),
        onConfirm = { onConfirm(item.copy(label = label.trim(), action = action)) },
        onDelete = onDelete,
        onDismiss = onDismiss,
    ) {
        LabelField(label, tooLong = LayoutEdits.isButtonLabelTooLong(label), warning = R.string.dialog_button_label_too_long) {
            label = it
        }
        if (supported.isEmpty()) {
            Text(
                stringResource(R.string.dialog_passive_entity),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(stringResource(R.string.dialog_action), style = MaterialTheme.typography.labelLarge)
            Column(Modifier.selectableGroup()) {
                for (option in supported) {
                    RadioRow(actionName(option), selected = action == option) { action = option }
                }
            }
        }
    }
}

@Composable
fun FooterItemDialog(
    item: FooterItem,
    title: String,
    onConfirm: (FooterItem) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember(item) { mutableStateOf(item.mode) }
    var prefix by remember(item) { mutableStateOf(item.prefix) }

    ItemDialog(
        title = title,
        subtitle = item.entityId,
        confirmEnabled = true,
        onConfirm = { onConfirm(item.copy(mode = mode, prefix = prefix)) },
        onDelete = onDelete,
        onDismiss = onDismiss,
    ) {
        Text(stringResource(R.string.dialog_footer_mode), style = MaterialTheme.typography.labelLarge)
        Column(Modifier.selectableGroup()) {
            RadioRow(stringResource(R.string.dialog_footer_last_changed), mode == FooterMode.LAST_CHANGED) {
                mode = FooterMode.LAST_CHANGED
            }
            RadioRow(stringResource(R.string.dialog_footer_state), mode == FooterMode.STATE) { mode = FooterMode.STATE }
        }
        OutlinedTextField(
            value = prefix,
            onValueChange = { prefix = it },
            label = { Text(stringResource(R.string.dialog_footer_prefix)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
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
    },
)

@Composable
private fun ItemDialog(
    title: String,
    subtitle: String,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(title)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing)) { content() }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text(stringResource(R.string.dialog_ok)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.dialog_delete), color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
            }
        },
    )
}

@Composable
private fun LabelField(value: String, tooLong: Boolean, @StringRes warning: Int, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.dialog_label)) },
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
private fun RadioRow(text: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text, modifier = Modifier.weight(1f))
    }
}
