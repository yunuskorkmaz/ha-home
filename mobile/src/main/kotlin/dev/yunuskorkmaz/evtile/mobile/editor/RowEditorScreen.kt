package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySlot
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.config.TileRow
import dev.yunuskorkmaz.evtile.shared.ha.EntityState

// Tek bir satırın düzenleme ekranı. Üstte yalnızca o satırın işaretli olduğu
// önizleme, altında başlıklı ayar bölümleri. Satır listesiyle aynı ekranda
// yarışmadığı için ne düzenlediğin her an belli.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RowEditorScreen(
    state: EditorUiState,
    row: TileRow,
    rowIndex: Int,
    onChange: (TileRow) -> Unit,
    onPick: (item: Int, slot: EntitySlot) -> Unit,
    onMove: (delta: Int) -> Unit,
    onRemove: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var confirmRemove by remember { mutableStateOf(false) }
    val preview = rememberPreview(state)
    val fit = preview.fit(rowIndex, state.editingDetail)
    val rowCount = state.rows.size
    val entity: (String) -> EntityState? = state::entity

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = {
                    Column {
                        Text(stringResource(rowTypeName(row)), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.row_position, rowIndex + 1, rowCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onMove(-1) }, enabled = rowIndex > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.row_move_up))
                    }
                    IconButton(onClick = { onMove(1) }, enabled = rowIndex < rowCount - 1) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.row_move_down))
                    }
                    IconButton(onClick = { confirmRemove = true }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.row_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            // Düzenlenen satır önizlemede işaretli; hangi satır olduğu tartışmasız.
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = Dimens.fieldSpacing),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.fieldSpacing),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shadowElevation = PREVIEW_ELEVATION,
                    ) {
                        Box(Modifier.padding(Dimens.watchBezel), contentAlignment = Alignment.Center) {
                            if (state.editingDetail) {
                                DeviceDetailPreview(preview.content, rowIndex, {}, size = Dimens.rowEditorPreviewSize)
                            } else {
                                DeviceTilePreview(preview.content, rowIndex, {}, size = Dimens.rowEditorPreviewSize)
                            }
                        }
                    }
                    if (fit.hidden) FitBanner(R.string.row_hidden_on_watch)
                    if (fit.truncated) FitBanner(R.string.row_truncated)
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenPadding)
                    .padding(top = Dimens.sectionSpacing, bottom = Dimens.sectionSpacing),
            ) {
                RowSettings(row = row, entity = entity, onChange = onChange, onPick = onPick)
            }
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.row_delete)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    onRemove()
                    onBack()
                }) { Text(stringResource(R.string.dialog_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.dialog_cancel)) } },
        )
    }
}

@Composable
private fun FitBanner(titleRes: Int) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.screenPadding),
    ) {
        Row(
            Modifier.padding(Dimens.fieldSpacing),
            horizontalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
        ) {
            Icon(
                Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(Dimens.iconChoiceSize),
            )
            Text(
                stringResource(titleRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

private val PREVIEW_ELEVATION = 6.dp
