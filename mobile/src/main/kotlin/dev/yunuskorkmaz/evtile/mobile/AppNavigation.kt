package dev.yunuskorkmaz.evtile.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionScreen
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionViewModel
import dev.yunuskorkmaz.evtile.mobile.connection.HaAddressChecker
import dev.yunuskorkmaz.evtile.mobile.datalayer.DataLayerConfigSender
import dev.yunuskorkmaz.evtile.mobile.editor.EditorScreen
import dev.yunuskorkmaz.evtile.mobile.editor.EditorViewModel
import dev.yunuskorkmaz.evtile.mobile.editor.LayoutRepository
import dev.yunuskorkmaz.evtile.mobile.editor.PickTarget
import dev.yunuskorkmaz.evtile.mobile.entities.DevicePickerScreen
import dev.yunuskorkmaz.evtile.mobile.entities.EntityPickerScreen
import dev.yunuskorkmaz.evtile.mobile.entities.HaDeviceSource
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySlot
import dev.yunuskorkmaz.evtile.mobile.entities.HaEntitySource

private enum class Route { EDITOR, CONNECTION, PICKER, DEVICES }

// Üç ekran: düzen editörü (başlangıç), bağlantı, entity seçici. ViewModel'ler
// aktivite kapsamında; seçici editörün entity listesini ve düzenini kullanır.
@Composable
fun AppNavigation(app: EvTileApp) {
    var route by rememberSaveable { mutableStateOf(Route.EDITOR) }
    var pickerSlot by rememberSaveable { mutableStateOf(EntitySlot.BUTTON) }
    // Seçici dönünce entity'nin yazılacağı yer (tile, satır, öğe).
    var pickerTarget by rememberSaveable { mutableStateOf(listOf(0, 0, 0)) }

    val editorViewModel: EditorViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                EditorViewModel(
                    layoutStore = LayoutRepository(app),
                    connectionStore = app.connectionRepository,
                    entitySource = HaEntitySource(app.httpClient),
                    deviceSource = HaDeviceSource(app.httpClient),
                    sender = DataLayerConfigSender(app),
                )
            }
        },
    )

    when (route) {
        Route.EDITOR -> {
            LaunchedEffect(Unit) { editorViewModel.onShown() }
            EditorScreen(
                viewModel = editorViewModel,
                onOpenConnection = { route = Route.CONNECTION },
                onAddFromDevice = {
                    editorViewModel.onLoadDevices()
                    route = Route.DEVICES
                },
                onPickEntity = { target, slot ->
                    pickerTarget = listOf(target.tile, target.row, target.item)
                    pickerSlot = slot
                    route = Route.PICKER
                },
            )
        }
        Route.DEVICES -> {
            BackHandler { route = Route.EDITOR }
            val editorState by editorViewModel.state.collectAsStateWithLifecycle()
            DevicePickerScreen(
                devices = editorState.devices,
                onAdd = { rows ->
                    editorViewModel.onAddRows(rows)
                    route = Route.EDITOR
                },
                onBack = { route = Route.EDITOR },
                onRetry = { editorViewModel.onLoadDevices(force = true) },
            )
        }
        Route.CONNECTION -> {
            BackHandler { route = Route.EDITOR }
            ConnectionScreen(
                viewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { ConnectionViewModel(app.connectionRepository, HaAddressChecker(app.httpClient)) }
                    },
                ),
                onBack = { route = Route.EDITOR },
            )
        }
        Route.PICKER -> {
            BackHandler { route = Route.EDITOR }
            val editorState by editorViewModel.state.collectAsStateWithLifecycle()
            EntityPickerScreen(
                slot = pickerSlot,
                entities = editorState.entities,
                onPick = { entity ->
                    editorViewModel.onEntityPicked(PickTarget(pickerTarget[0], pickerTarget[1], pickerTarget[2]), entity)
                    route = Route.EDITOR
                },
                onBack = { route = Route.EDITOR },
                onRetry = editorViewModel::onRefreshEntities,
            )
        }
    }
}
