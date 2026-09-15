package dev.yunuskorkmaz.evtile.mobile.entities

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.editor.DevicesState
import dev.yunuskorkmaz.evtile.mobile.ui.haErrorText
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TileRow
import dev.yunuskorkmaz.evtile.shared.ha.Device
import dev.yunuskorkmaz.evtile.shared.ha.DeviceEntity

// HA cihazı seçilir; açılan sayfada değer ve düğme olarak eklenecek entity'ler
// işaretlenir. Onayda üretilen satırlar onAdd ile editöre döner.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicePickerScreen(
    devices: DevicesState,
    onAdd: (List<TileRow>) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<Device?>(null) }
    // Gösterilebilir değeri ya da aksiyonu olmayan cihazlar (yedekleme, eklenti vb.) listelenmez.
    val all = remember(devices) {
        (devices as? DevicesState.Loaded)?.devices.orEmpty().filter {
            val candidates = DeviceSuggestion.candidates(it)
            candidates.values.isNotEmpty() || candidates.buttons.isNotEmpty()
        }
    }
    val filtered = remember(all, query) {
        val terms = EntitySearch.normalize(query).split(' ').filter { it.isNotEmpty() }
        all.filter { device ->
            val haystack = EntitySearch.normalize(device.name + " " + device.area.orEmpty())
            terms.all { it in haystack }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.devices_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.picker_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).imePadding()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.devices_search)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.screenPadding, vertical = Dimens.inlineSpacing),
            )
            when (devices) {
                DevicesState.Idle, DevicesState.Loading -> Centered {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing)) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.devices_loading))
                    }
                }
                is DevicesState.Failed -> Centered {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.devices_failed, haErrorText(devices.error)))
                        TextButton(onClick = onRetry) { Text(stringResource(R.string.editor_retry)) }
                    }
                }
                is DevicesState.Loaded -> if (filtered.isEmpty()) {
                    Centered { Text(stringResource(R.string.picker_empty)) }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(filtered, key = { it.id }) { device ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.listRowMinHeight)
                                    .clickable { selected = device }
                                    .padding(horizontal = Dimens.screenPadding, vertical = Dimens.inlineSpacing),
                            ) {
                                Text(device.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(device.area, pluralStringResource(R.plurals.devices_entity_count, device.entities.size, device.entities.size))
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { device ->
        DeviceAddSheet(
            device = device,
            onConfirm = { rows ->
                selected = null
                onAdd(rows)
            },
            onDismiss = { selected = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceAddSheet(device: Device, onConfirm: (List<TileRow>) -> Unit, onDismiss: () -> Unit) {
    val candidates = remember(device) { DeviceSuggestion.candidates(device) }
    var label by remember(device) { mutableStateOf(candidates.label) }
    val values = remember(device) { mutableStateListOf(*candidates.defaultValues.toTypedArray()) }
    val buttons = remember(device) { mutableStateListOf(*candidates.defaultButtons.toTypedArray()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.screenPadding, vertical = Dimens.inlineSpacing),
            verticalArrangement = Arrangement.spacedBy(Dimens.inlineSpacing),
        ) {
            Text(device.name, style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(stringResource(R.string.row_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (candidates.values.isNotEmpty()) {
                Text(stringResource(R.string.devices_values_section), style = MaterialTheme.typography.titleSmall)
                candidates.values.forEach { EntityCheck(it, device, values) }
            }
            if (candidates.buttons.isNotEmpty()) {
                Text(stringResource(R.string.devices_buttons_section), style = MaterialTheme.typography.titleSmall)
                candidates.buttons.forEach { EntityCheck(it, device, buttons) }
            }
            if (candidates.values.isEmpty() && candidates.buttons.isEmpty()) {
                Text(stringResource(R.string.devices_nothing_usable), style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = { onConfirm(DeviceSuggestion.rows(device, label.trim(), values.toList(), buttons.toList())) },
                enabled = values.isNotEmpty() || buttons.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.devices_add_rows)) }
        }
    }
}

// En fazla 3 seçilebilir; seçim sırası satırdaki sırayı belirler.
@Composable
private fun EntityCheck(entity: DeviceEntity, device: Device, selection: MutableList<String>) {
    val id = entity.state.entityId
    val checked = id in selection
    val enabled = checked || selection.size < TileConfig.MAX_ROW_ITEMS
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { if (checked) selection.remove(id) else selection.add(id) },
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column(Modifier.weight(1f).padding(start = Dimens.inlineSpacing)) {
            Text(DeviceSuggestion.shortName(entity.state, device), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(id, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val unit = entity.state.unitOfMeasurement?.let { " $it" }.orEmpty()
        Text(entity.state.state + unit, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = Dimens.inlineSpacing))
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(Dimens.screenPadding), contentAlignment = Alignment.Center) { content() }
}
