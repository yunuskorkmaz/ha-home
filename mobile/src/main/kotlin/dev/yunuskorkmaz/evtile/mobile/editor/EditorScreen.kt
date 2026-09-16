package dev.yunuskorkmaz.evtile.mobile.editor

import android.content.Intent
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import dev.yunuskorkmaz.evtile.shared.config.BigValueRow
import dev.yunuskorkmaz.evtile.shared.config.ButtonRow
import dev.yunuskorkmaz.evtile.shared.config.TextRow
import dev.yunuskorkmaz.evtile.shared.config.TextSize
import dev.yunuskorkmaz.evtile.shared.config.TileRow
import dev.yunuskorkmaz.evtile.shared.config.TitleRow
import dev.yunuskorkmaz.evtile.shared.config.ValueRow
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
    // Düzenlenen yüzey: tile düzeni ya da detay ekranı. İkisi de aynı içerik üreticisinden geçer.
    val surface = remember(tile, state.editingDetail) { if (state.editingDetail) tile.asDetailTile() else tile }
    val content = remember(surface, values, placeholder) { TileContent.from(surface, values, placeholder = placeholder) }
    val geometry = remember(content) {
        TileGeometryFitter.fit(
            ScreenShape(Dimens.PREVIEW_WATCH_DIAMETER_DP, Dimens.PREVIEW_WATCH_DIAMETER_DP, isRound = true),
            content.rows,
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

            // Tuval kendi yüzeyinde ve sabit: satır ayarları kaydırılırken
            // önizleme hep görünür kalır.
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(Dimens.fieldSpacing),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing),
                ) {
                    val onRowClick: (Int) -> Unit = { viewModel.onSelectRow(if (state.selectedRow == it) null else it) }
                    WatchFrame {
                        if (state.editingDetail) {
                            DeviceDetailPreview(content, state.selectedRow, onRowClick)
                        } else {
                            DeviceTilePreview(content, state.selectedRow, onRowClick)
                        }
                    }
                    // Satırlar saatteki sırayla, yukarıdan aşağı; önizlemenin yanında.
                    Column(
                        modifier = Modifier.weight(1f).height(Dimens.canvasHeight),
                        verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
                        ) {
                            SurfacePicker(state.editingDetail, viewModel::onSelectSurface, Modifier.weight(1f))
                            AddMenu(viewModel::onAddRow, onAddFromDevice) { templateSheet = TemplateMode.REPLACE }
                        }
                        RowList(
                            state = state,
                            content = content,
                            visibleRows = geometry.visibleRows,
                            onSelect = viewModel::onSelectRow,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.screenPadding)
                    .padding(top = Dimens.fieldSpacing, bottom = Dimens.sectionSpacing),
                verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing),
            ) {
                EntitiesStatus(state.entities, onOpenConnection, viewModel::onRefreshEntities)

                val row = state.row
                val rowIndex = state.selectedRow
                if (row != null && rowIndex != null) {
                    val contentIndex = content.rows.indexOfFirst { it.sourceRow == rowIndex }
                    RowPanel(
                        row = row,
                        rowIndex = rowIndex,
                        rowCount = state.rows.size,
                        // Detay ekranı kaydırıldığı için sığma uyarısı yalnızca tile'da anlamlı.
                        hiddenOnWatch = !state.editingDetail && contentIndex >= geometry.visibleRows,
                        truncated = !state.editingDetail && contentIndex in geometry.truncatedRows,
                        entity = state::entity,
                        onChange = viewModel::onUpdateRow,
                        onPick = { item, slot -> onPickEntity(PickTarget(state.selectedTile, rowIndex, item, state.editingDetail), slot) },
                        onMove = viewModel::onMoveRow,
                        onRemove = viewModel::onRemoveRow,
                    )
                } else {
                    EmptyInspector(
                        when {
                            state.rows.isNotEmpty() -> R.string.editor_select_row_hint
                            state.editingDetail -> R.string.editor_empty_detail_hint
                            else -> R.string.editor_empty_hint
                        },
                    )
                }

                TileSettings(
                    tile = tile,
                    canRemoveTile = state.config.tiles.size > 1,
                    tileNumber = state.selectedTile + 1,
                    onTextSize = viewModel::onTextSizeSelect,
                    onAccent = viewModel::onAccentSelect,
                    onRemoveTile = { confirmRemoveTile = true },
                )
            }

            SendBar(state.sendState, onSend = viewModel::onSend)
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
    Row(verticalAlignment = Alignment.CenterVertically) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selected,
            edgePadding = Dimens.screenPadding,
            modifier = Modifier.weight(1f),
            divider = {},
        ) {
            repeat(count) { index ->
                Tab(selected = index == selected, onClick = { onSelect(index) }, text = { Text(tileName(index)) })
            }
        }
        // Yeni tile bir sekme değil, eylem: sekme şeridinin dışında durur.
        if (count < AppConfig.MAX_TILES) {
            IconButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.editor_add_tile))
            }
        }
    }
    HorizontalDivider()
}

// Önizlemeyi saat gövdesi gibi çerçeveler; siyah daire zeminde yüzmesin.
@Composable
private fun WatchFrame(content: @Composable () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = WATCH_FRAME_ELEVATION,
    ) {
        Box(Modifier.padding(Dimens.watchBezel), contentAlignment = Alignment.Center) { content() }
    }
}

private val WATCH_FRAME_ELEVATION = 6.dp

@Composable
private fun EmptyInspector(@StringRes hint: Int) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.sectionSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing),
    ) {
        Icon(
            Icons.Filled.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(Dimens.emptyStateIcon),
        )
        Text(
            stringResource(hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun tileName(index: Int): String =
    if (index == 0) stringResource(R.string.tile_name_first) else stringResource(R.string.tile_name_numbered, index + 1)

// Tile düzeni ile detay ekranı arasında geçiş. Detay ekranı tile'a dokununca açılır.
@Composable
private fun SurfacePicker(editingDetail: Boolean, onSelect: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier) {
        SegmentedButton(
            selected = !editingDetail,
            onClick = { onSelect(false) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
        ) { Text(stringResource(R.string.editor_surface_tile)) }
        SegmentedButton(
            selected = editingDetail,
            onClick = { onSelect(true) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
        ) { Text(stringResource(R.string.editor_surface_detail)) }
    }
}

// Önizlemenin yanındaki satır listesi. Sıra saatteki sırayla aynı: en üstteki
// satır tile'ın en üstündeki satırdır. Saate sığmayanlar uyarı ikonu alır.
// Satırlar Surface(onClick) değil clickable ile çizilir; Material'ın 48dp
// dokunma hedefi zorlaması listeyi tuvale sığmayacak kadar uzatıyor.
@Composable
private fun RowList(
    state: EditorUiState,
    content: TileContent,
    visibleRows: Int,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hidden = content.rows.drop(visibleRows).map { it.sourceRow }.toSet()
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Dimens.rowListSpacing),
    ) {
        state.rows.forEachIndexed { index, row ->
            val selected = state.selectedRow == index
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    )
                    .clickable { onSelect(if (selected) null else index) }
                    .heightIn(min = Dimens.rowListItemHeight)
                    .padding(horizontal = Dimens.inlineSpacing),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
            ) {
                Text(
                    rowChipLabel(row),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (index in hidden) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = stringResource(R.string.editor_row_hidden),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(Dimens.iconChoiceSize),
                    )
                }
            }
        }
    }
}

@Composable
private fun AddMenu(onAddRow: (RowType) -> Unit, onAddFromDevice: () -> Unit, onTemplates: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.editor_add_short))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.editor_add_from_device)) }, onClick = {
                onAddFromDevice()
                expanded = false
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.editor_templates)) }, onClick = {
                onTemplates()
                expanded = false
            })
            HorizontalDivider()
            RowType.entries.forEach { type ->
                DropdownMenuItem(text = { Text(stringResource(rowTypeName(type))) }, onClick = {
                    onAddRow(type)
                    expanded = false
                })
            }
        }
    }
}

// Tile geneli ayarlar; satır ayarlarının altında, katlanabilir.
@Composable
private fun TileSettings(
    tile: dev.yunuskorkmaz.evtile.shared.config.TileConfig,
    canRemoveTile: Boolean,
    tileNumber: Int,
    onTextSize: (TextSize) -> Unit,
    onAccent: (String) -> Unit,
    onRemoveTile: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
        ) {
            Text(stringResource(R.string.editor_tile_settings), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
            )
        }
        if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing), modifier = Modifier.padding(top = Dimens.inlineSpacing)) {
                TextSizePicker(tile.textSize, onTextSize)
                AccentPicker(tile.accentColor, onAccent)
                if (canRemoveTile) {
                    TextButton(onClick = onRemoveTile) {
                        Text(stringResource(R.string.editor_remove_tile, tileNumber), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun SendBar(state: SendState, onSend: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = SEND_BAR_ELEVATION) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
        ) {
            SendStatus(state)
            Button(
                onClick = onSend,
                enabled = state != SendState.SENDING,
                modifier = Modifier.fillMaxWidth().height(Dimens.primaryButtonHeight),
            ) {
                if (state == SendState.SENDING) {
                    CircularProgressIndicator(
                        Modifier.size(Dimens.progressIndicatorSize),
                        strokeWidth = Dimens.progressIndicatorStroke,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(Dimens.iconChoiceSize))
                }
                Spacer(Modifier.width(Dimens.inlineSpacing))
                Text(stringResource(R.string.send_to_watch))
            }
        }
    }
}

// Çipte tipin adı yerine satırın kendi içeriği; düzen tek bakışta okunur.
@Composable
private fun rowChipLabel(row: TileRow): String {
    val fallback = stringResource(rowTypeName(row))
    val text = when (row) {
        is TitleRow -> row.text
        is ValueRow -> row.label
        is BigValueRow -> row.label
        is TextRow -> row.prefix
        is ButtonRow -> row.buttons.firstOrNull { it.label.isNotBlank() }?.label
            ?.let { first -> if (row.buttons.size > 1) "$first +${row.buttons.size - 1}" else first }
    }
    return text?.trim()?.takeIf { it.isNotEmpty() } ?: fallback
}

private val SEND_BAR_ELEVATION = 3.dp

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
    TextSizeChooser(
        label = stringResource(R.string.text_size_tile_hint),
        selected = selected,
        inheritLabel = null,
        onSelect = { it?.let(onSelect) },
    )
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
