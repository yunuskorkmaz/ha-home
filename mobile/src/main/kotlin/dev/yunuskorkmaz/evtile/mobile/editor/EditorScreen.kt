package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySearch
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySlot
import dev.yunuskorkmaz.evtile.mobile.ui.haErrorText
import dev.yunuskorkmaz.evtile.mobile.ui.theme.AccentPresets
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.tile.ColorHex
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.ValueFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onOpenConnection: () -> Unit,
    onPickEntity: (EntitySlot) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val layout = state.layout
    val values = state.values
    val content = remember(layout, values) { TileContent.from(layout, values) }
    val canPick = state.entities is EntitiesState.Loaded
    var confirmDeleteIndex by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.editor_title)) },
                actions = {
                    TextButton(onClick = onOpenConnection) { Text(stringResource(R.string.editor_connection)) }
                },
            )
        },
    ) { innerPadding ->
        if (!state.loaded) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing),
        ) {
            TilePreview(content, Modifier.align(Alignment.CenterHorizontally))

            EntitiesStatus(state.entities, onOpenConnection, viewModel::onRefreshEntities)

            // Üst satır
            Section(
                title = stringResource(R.string.editor_section_header),
                canAdd = canPick && layout.header.size < TileConfig.MAX_HEADER_ITEMS,
                onAdd = { onPickEntity(EntitySlot.HEADER) },
            ) {
                layout.header.forEachIndexed { index, item ->
                    ItemRow(
                        title = item.label,
                        subtitle = item.entityId,
                        trailing = content.header.getOrNull(index)?.value,
                        onClick = { viewModel.onEdit(EditTarget.Header(index)) },
                    )
                }
            }

            // Düğmeler
            Section(
                title = stringResource(R.string.editor_section_buttons),
                canAdd = canPick && layout.buttons.size < TileConfig.MAX_BUTTONS,
                onAdd = { onPickEntity(EntitySlot.BUTTON) },
            ) {
                if (layout.buttons.size > 1) {
                    Text(
                        stringResource(R.string.editor_buttons_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ReorderableButtonList(
                    buttons = layout.buttons,
                    rowContent = { modifier, item ->
                        ItemRow(
                            title = item.label,
                            subtitle = "${item.entityId} · ${actionName(item.action)}",
                            trailing = values[item.entityId]?.state,
                            modifier = modifier,
                        )
                    },
                    onClick = { viewModel.onEdit(EditTarget.Button(it)) },
                    onLongClick = { confirmDeleteIndex = it },
                    onMove = viewModel::onMoveButton,
                )
            }

            // Alt satır
            Section(
                title = stringResource(R.string.editor_section_footer),
                canAdd = canPick && layout.footer == null,
                onAdd = { onPickEntity(EntitySlot.FOOTER) },
            ) {
                layout.footer?.let { footer ->
                    ItemRow(
                        title = content.footer.orEmpty(),
                        subtitle = footer.entityId,
                        trailing = null,
                        onClick = { viewModel.onEdit(EditTarget.Footer) },
                    )
                }
            }

            // Vurgu rengi
            Text(stringResource(R.string.editor_section_accent), style = MaterialTheme.typography.titleSmall)
            AccentPicker(selected = layout.accentColor, onSelect = viewModel::onAccentSelect)

            HorizontalDivider()

            Button(
                onClick = viewModel::onSend,
                enabled = state.sendState != SendState.SENDING,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.send_to_watch))
            }
            SendStatus(state.sendState)
        }
    }

    EditDialogs(state, viewModel)

    confirmDeleteIndex?.let { index ->
        AlertDialog(
            onDismissRequest = { confirmDeleteIndex = null },
            title = { Text(stringResource(R.string.editor_delete_button_title)) },
            text = { Text(layout.buttons.getOrNull(index)?.label.orEmpty()) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onRemoveButton(index)
                    confirmDeleteIndex = null
                }) {
                    Text(stringResource(R.string.dialog_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteIndex = null }) { Text(stringResource(R.string.dialog_cancel)) }
            },
        )
    }
}

@Composable
private fun EditDialogs(state: EditorUiState, viewModel: EditorViewModel) {
    val layout = state.layout
    fun titleFor(entityId: String) = state.entity(entityId)?.let(EntitySearch::displayName) ?: entityId

    when (val target = state.editing) {
        is EditTarget.Header -> layout.header.getOrNull(target.index)?.let { item ->
            HeaderItemDialog(
                item = item,
                title = titleFor(item.entityId),
                onConfirm = {
                    viewModel.onHeaderChange(target.index, it)
                    viewModel.onDismissEdit()
                },
                onDelete = {
                    viewModel.onRemoveHeader(target.index)
                    viewModel.onDismissEdit()
                },
                onDismiss = viewModel::onDismissEdit,
            )
        }
        is EditTarget.Button -> layout.buttons.getOrNull(target.index)?.let { item ->
            ButtonItemDialog(
                item = item,
                title = titleFor(item.entityId),
                onConfirm = {
                    viewModel.onButtonChange(target.index, it)
                    viewModel.onDismissEdit()
                },
                onDelete = {
                    viewModel.onRemoveButton(target.index)
                    viewModel.onDismissEdit()
                },
                onDismiss = viewModel::onDismissEdit,
            )
        }
        EditTarget.Footer -> layout.footer?.let { item ->
            FooterItemDialog(
                item = item,
                title = titleFor(item.entityId),
                onConfirm = {
                    viewModel.onFooterChange(it)
                    viewModel.onDismissEdit()
                },
                onDelete = {
                    viewModel.onFooterChange(null)
                    viewModel.onDismissEdit()
                },
                onDismiss = viewModel::onDismissEdit,
            )
        }
        null -> Unit
    }
}

@Composable
private fun EntitiesStatus(entities: EntitiesState, onOpenConnection: () -> Unit, onRetry: () -> Unit) {
    when (entities) {
        is EntitiesState.Loaded -> Unit
        EntitiesState.Loading -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
        ) {
            CircularProgressIndicator(Modifier.size(Dimens.progressIndicatorSize), strokeWidth = Dimens.progressIndicatorStroke)
            Text(stringResource(R.string.editor_entities_loading), style = MaterialTheme.typography.bodyMedium)
        }
        EntitiesState.NoConnection -> StatusCard(
            text = stringResource(R.string.editor_no_connection),
            action = stringResource(R.string.editor_open_connection),
            onAction = onOpenConnection,
        )
        is EntitiesState.Failed -> StatusCard(
            text = stringResource(R.string.editor_entities_failed, haErrorText(entities.error)),
            action = stringResource(R.string.editor_retry),
            onAction = onRetry,
        )
    }
}

@Composable
private fun StatusCard(text: String, action: String, onAction: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.screenPadding), verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun Section(title: String, canAdd: Boolean, onAdd: () -> Unit, content: @Composable () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onAdd, enabled = canAdd) { Text(stringResource(R.string.editor_add)) }
        }
        content()
    }
}

@Composable
private fun ItemRow(
    title: String,
    subtitle: String,
    trailing: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.listRowMinHeight)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = Dimens.inlineSpacing))
        }
    }
}

@Composable
private fun AccentPicker(selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing)) {
        for (hex in AccentPresets) {
            val isSelected = hex.equals(selected, ignoreCase = true)
            val selectedLabel = stringResource(R.string.editor_selected)
            val description = stringResource(R.string.editor_accent_option, hex)
            Box(
                modifier = Modifier
                    .size(Dimens.swatchSize)
                    .then(
                        if (isSelected) {
                            Modifier.border(BorderStroke(Dimens.swatchSelectedBorder, MaterialTheme.colorScheme.onSurface), CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(Dimens.swatchSelectedBorder)
                    .background(Color(ColorHex.parse(hex) ?: 0), CircleShape)
                    .selectable(selected = isSelected, onClick = { onSelect(hex) }, role = Role.RadioButton)
                    .semantics {
                        contentDescription = description
                        if (isSelected) stateDescription = selectedLabel
                    },
            )
        }
    }
}

@Composable
private fun SendStatus(state: SendState) {
    val message = when (state) {
        SendState.IDLE -> null
        SendState.SENDING -> stringResource(R.string.send_sending)
        SendState.DELIVERED -> stringResource(R.string.send_delivered)
        SendState.QUEUED -> stringResource(R.string.send_queued)
        SendState.FAILED -> stringResource(R.string.send_failed)
        SendState.NO_CONNECTION -> stringResource(R.string.send_no_connection)
    } ?: return
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = when (state) {
            SendState.DELIVERED -> MaterialTheme.colorScheme.primary
            SendState.FAILED, SendState.NO_CONNECTION -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}
