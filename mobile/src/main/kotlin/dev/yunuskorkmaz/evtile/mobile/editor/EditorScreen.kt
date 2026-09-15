package dev.yunuskorkmaz.evtile.mobile.editor

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySlot
import dev.yunuskorkmaz.evtile.mobile.ui.haErrorText
import dev.yunuskorkmaz.evtile.mobile.ui.theme.AccentPresets
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.config.AppConfig
import dev.yunuskorkmaz.evtile.shared.config.TextSize
import dev.yunuskorkmaz.evtile.shared.tile.ColorHex
import dev.yunuskorkmaz.evtile.shared.tile.ScreenShape
import dev.yunuskorkmaz.evtile.shared.tile.TileContent
import dev.yunuskorkmaz.evtile.shared.tile.TileGeometryFitter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onOpenConnection: () -> Unit,
    onAddFromDevice: () -> Unit,
    onPickEntity: (PickTarget, EntitySlot) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tile = state.tile
    val values = state.values
    val placeholder = stringResource(R.string.preview_placeholder)
    val content = remember(tile, values, placeholder) { TileContent.from(tile, values, placeholder = placeholder) }
    val geometry = remember(content) {
        TileGeometryFitter.fit(
            ScreenShape(Dimens.PREVIEW_WATCH_DIAMETER_DP, Dimens.PREVIEW_WATCH_DIAMETER_DP, isRound = true),
            content.rows,
            content.metrics,
        )
    }
    var templateSheet by remember { mutableStateOf<TemplateMode?>(null) }
    var confirmRemoveTile by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val shareTitle = stringResource(R.string.export_chooser_title)
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
                }
                viewModel.onImportFileRead(text)
            }
        }
    }
    val importedMessage = stringResource(R.string.import_done)
    val invalidMessage = stringResource(R.string.import_invalid)
    LaunchedEffect(state.importState) {
        when (state.importState) {
            ImportState.Imported -> snackbarHostState.showSnackbar(importedMessage)
            ImportState.Invalid -> snackbarHostState.showSnackbar(invalidMessage)
            else -> return@LaunchedEffect
        }
        viewModel.onDismissImport()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.editor_title)) },
                actions = {
                    TextButton(onClick = onOpenConnection) { Text(stringResource(R.string.editor_connection)) }
                    OverflowMenu(
                        onExport = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_TEXT, viewModel.exportJson())
                                putExtra(Intent.EXTRA_SUBJECT, EXPORT_SUBJECT)
                            }
                            context.startActivity(Intent.createChooser(send, shareTitle))
                        },
                        onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (!state.loaded) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }

        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            TileTabs(
                count = state.config.tiles.size,
                selected = state.selectedTile,
                onSelect = viewModel::onSelectTile,
                onAdd = { templateSheet = TemplateMode.NEW_TILE },
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.screenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing),
            ) {
                TilePreview(
                    content = content,
                    geometry = geometry,
                    selectedRow = state.selectedRow,
                    onRowClick = { viewModel.onSelectRow(if (state.selectedRow == it) null else it) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )

                EntitiesStatus(state.entities, onOpenConnection, viewModel::onRefreshEntities)

                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing), modifier = Modifier.fillMaxWidth()) {
                    AddRowButton(Modifier.weight(1f), viewModel::onAddRow, onAddFromDevice)
                    OutlinedButton(onClick = { templateSheet = TemplateMode.REPLACE }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.editor_templates))
                    }
                }

                // Satır listesi: önizlemede görünmeyen (sığmayan) satırlar da buradan seçilir.
                RowChips(state, content, geometry.visibleRows, onSelect = viewModel::onSelectRow)

                val row = state.row
                val rowIndex = state.selectedRow
                if (row != null && rowIndex != null) {
                    val contentIndex = content.rows.indexOfFirst { it.sourceRow == rowIndex }
                    RowPanel(
                        row = row,
                        rowIndex = rowIndex,
                        rowCount = tile.rows.size,
                        hiddenOnWatch = contentIndex >= geometry.visibleRows,
                        truncated = contentIndex in geometry.truncatedRows,
                        entity = state::entity,
                        onChange = viewModel::onUpdateRow,
                        onPick = { item, slot -> onPickEntity(PickTarget(state.selectedTile, rowIndex, item), slot) },
                        onMove = viewModel::onMoveRow,
                        onRemove = viewModel::onRemoveRow,
                    )
                } else if (tile.rows.isNotEmpty()) {
                    Text(
                        stringResource(R.string.editor_select_row_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(stringResource(R.string.editor_section_text_size), style = MaterialTheme.typography.titleSmall)
                TextSizePicker(selected = tile.textSize, onSelect = viewModel::onTextSizeSelect)

                Text(stringResource(R.string.editor_section_accent), style = MaterialTheme.typography.titleSmall)
                AccentPicker(selected = tile.accentColor, onSelect = viewModel::onAccentSelect)

                if (state.config.tiles.size > 1) {
                    TextButton(onClick = { confirmRemoveTile = true }) {
                        Text(stringResource(R.string.editor_remove_tile, state.selectedTile + 1), color = MaterialTheme.colorScheme.error)
                    }
                }

                HorizontalDivider()
                Button(onClick = viewModel::onSend, enabled = state.sendState != SendState.SENDING, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.send_to_watch))
                }
                SendStatus(state.sendState)
            }
        }
    }

    templateSheet?.let { mode ->
        TemplateSheet(
            mode = mode,
            onSelect = { template ->
                if (mode == TemplateMode.NEW_TILE) viewModel.onAddTile(template) else viewModel.onApplyTemplate(template)
                templateSheet = null
            },
            onDismiss = { templateSheet = null },
        )
    }

    (state.importState as? ImportState.Pending)?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::onDismissImport,
            title = { Text(stringResource(R.string.import_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.import_confirm_text,
                        pending.config.tiles.size,
                        pending.config.tiles.sumOf { it.rows.size },
                    ),
                )
            },
            confirmButton = { TextButton(onClick = viewModel::onConfirmImport) { Text(stringResource(R.string.import_confirm)) } },
            dismissButton = { TextButton(onClick = viewModel::onDismissImport) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }

    if (confirmRemoveTile) {
        AlertDialog(
            onDismissRequest = { confirmRemoveTile = false },
            title = { Text(stringResource(R.string.editor_remove_tile, state.selectedTile + 1)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onRemoveTile()
                    confirmRemoveTile = false
                }) { Text(stringResource(R.string.dialog_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmRemoveTile = false }) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }
}

private enum class TemplateMode { NEW_TILE, REPLACE }

private const val EXPORT_SUBJECT = "ev-tile.json"

@Composable
private fun OverflowMenu(onExport: () -> Unit, onImport: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.editor_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.export_layout)) }, onClick = {
                expanded = false
                onExport()
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.import_layout)) }, onClick = {
                expanded = false
                onImport()
            })
        }
    }
}

@Composable
private fun TileTabs(count: Int, selected: Int, onSelect: (Int) -> Unit, onAdd: () -> Unit) {
    PrimaryScrollableTabRow(selectedTabIndex = selected, edgePadding = Dimens.screenPadding) {
        repeat(count) { index ->
            Tab(selected = index == selected, onClick = { onSelect(index) }, text = { Text(tileName(index)) })
        }
        if (count < AppConfig.MAX_TILES) {
            Tab(selected = false, onClick = onAdd, text = { Text(stringResource(R.string.editor_add_tile)) })
        }
    }
}

@Composable
fun tileName(index: Int): String =
    if (index == 0) stringResource(R.string.tile_name_first) else stringResource(R.string.tile_name_numbered, index + 1)

@Composable
private fun AddRowButton(modifier: Modifier, onAdd: (RowType) -> Unit, onAddFromDevice: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.editor_add_row))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.editor_add_from_device)) }, onClick = {
                onAddFromDevice()
                expanded = false
            })
            HorizontalDivider()
            RowType.entries.forEach { type ->
                DropdownMenuItem(text = { Text(stringResource(rowTypeName(type))) }, onClick = {
                    onAdd(type)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun RowChips(state: EditorUiState, content: TileContent, visibleRows: Int, onSelect: (Int?) -> Unit) {
    val rows = state.tile.rows
    if (rows.isEmpty()) return
    val hidden = content.rows.drop(visibleRows).map { it.sourceRow }.toSet()
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
        rows.chunked(CHIPS_PER_LINE).forEachIndexed { chunkIndex, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
                chunk.forEachIndexed { offset, row ->
                    val index = chunkIndex * CHIPS_PER_LINE + offset
                    val name = stringResource(rowTypeName(row))
                    FilterChip(
                        selected = state.selectedRow == index,
                        onClick = { onSelect(if (state.selectedRow == index) null else index) },
                        label = { Text(if (index in hidden) "${index + 1}. $name ⚠" else "${index + 1}. $name") },
                    )
                }
            }
        }
    }
}

private const val CHIPS_PER_LINE = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplateSheet(mode: TemplateMode, onSelect: (TileTemplate) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.screenPadding, vertical = Dimens.inlineSpacing),
            verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
        ) {
            Text(
                stringResource(if (mode == TemplateMode.NEW_TILE) R.string.templates_new_tile else R.string.templates_replace),
                style = MaterialTheme.typography.titleMedium,
            )
            TileTemplate.entries.forEach { template ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.listRowMinHeight)
                        .clickable { onSelect(template) }
                        .padding(vertical = Dimens.inlineSpacing),
                ) {
                    Text(stringResource(template.title), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(template.description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun EntitiesStatus(entities: EntitiesState, onOpenConnection: () -> Unit, onRetry: () -> Unit) {
    when (entities) {
        is EntitiesState.Loaded -> Unit
        EntitiesState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
            CircularProgressIndicator(Modifier.size(Dimens.progressIndicatorSize), strokeWidth = Dimens.progressIndicatorStroke)
            Text(stringResource(R.string.editor_entities_loading), style = MaterialTheme.typography.bodyMedium)
        }
        EntitiesState.NoConnection -> StatusCard(stringResource(R.string.editor_no_connection), stringResource(R.string.editor_open_connection), onOpenConnection)
        is EntitiesState.Failed -> StatusCard(
            stringResource(R.string.editor_entities_failed, haErrorText(entities.error)),
            stringResource(R.string.editor_retry),
            onRetry,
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
private fun TextSizePicker(selected: TextSize, onSelect: (TextSize) -> Unit) {
    val options = listOf(
        TextSize.XSMALL to R.string.text_size_xsmall,
        TextSize.SMALL to R.string.text_size_small,
        TextSize.NORMAL to R.string.text_size_normal,
        TextSize.LARGE to R.string.text_size_large,
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (size, label) ->
            SegmentedButton(
                selected = size == selected,
                onClick = { onSelect(size) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(stringResource(label), maxLines = 1) }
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
                        if (isSelected) Modifier.border(BorderStroke(Dimens.swatchSelectedBorder, MaterialTheme.colorScheme.onSurface), CircleShape) else Modifier,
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
