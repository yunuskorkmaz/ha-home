package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionStore
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionValidation
import dev.yunuskorkmaz.evtile.mobile.datalayer.ConfigSender
import dev.yunuskorkmaz.evtile.mobile.datalayer.SendResult
import dev.yunuskorkmaz.evtile.mobile.entities.DeviceSource
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySource
import dev.yunuskorkmaz.evtile.shared.config.AppConfig
import dev.yunuskorkmaz.evtile.shared.config.ConfigJson
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.TextSize
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import dev.yunuskorkmaz.evtile.shared.config.TileRow
import dev.yunuskorkmaz.evtile.shared.ha.Device
import dev.yunuskorkmaz.evtile.shared.ha.DeviceCatalog
import dev.yunuskorkmaz.evtile.shared.ha.EntityState
import dev.yunuskorkmaz.evtile.shared.ha.HaError
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import dev.yunuskorkmaz.evtile.shared.tile.EntityValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface EntitiesState {
    data object Loading : EntitiesState
    data object NoConnection : EntitiesState
    data class Loaded(val entities: List<EntityState>) : EntitiesState
    data class Failed(val error: HaError) : EntitiesState
}

sealed interface DevicesState {
    data object Idle : DevicesState
    data object Loading : DevicesState
    data class Loaded(val devices: List<Device>) : DevicesState
    data class Failed(val error: HaError) : DevicesState
}

enum class SendState { IDLE, SENDING, DELIVERED, QUEUED, FAILED, NO_CONNECTION }

sealed interface ImportState {
    data object Idle : ImportState

    // Dosya okundu; kullanıcı onayı bekleniyor (mevcut düzen değişecek).
    data class Pending(val config: AppConfig) : ImportState
    data object Imported : ImportState
    data object Invalid : ImportState
}

data class EditorUiState(
    val loaded: Boolean = false,
    val config: AppConfig = LayoutRepository.emptyLayout(),
    val selectedTile: Int = 0,
    // false: tile düzeni, true: tile'a dokununca açılan kaydırmalı detay ekranı.
    val editingDetail: Boolean = false,
    // Paneli açık satır (düzenlenen yüzey içinde).
    val selectedRow: Int? = null,
    val entities: EntitiesState = EntitiesState.Loading,
    // Cihaz listesi yalnızca "Cihazdan ekle" açılınca çekilir.
    val devices: DevicesState = DevicesState.Idle,
    val sendState: SendState = SendState.IDLE,
    val importState: ImportState = ImportState.Idle,
) {
    val tile: TileConfig
        get() = config.tiles.getOrElse(selectedTile) { TileConfig() }

    // Düzenlenen yüzeyin satırları: tile düzeni ya da detay ekranı.
    val rows: List<TileRow>
        get() = if (editingDetail) tile.detail else tile.rows

    val row: TileRow?
        get() = selectedRow?.let { rows.getOrNull(it) }

    val values: Map<String, EntityValue>
        get() = loadedEntities.associate { it.entityId to it.toEntityValue() }

    val loadedEntities: List<EntityState>
        get() = (entities as? EntitiesState.Loaded)?.entities.orEmpty()

    fun entity(entityId: String): EntityState? = loadedEntities.firstOrNull { it.entityId == entityId }
}

class EditorViewModel(
    private val layoutStore: LayoutStore,
    private val connectionStore: ConnectionStore,
    private val entitySource: EntitySource,
    private val deviceSource: DeviceSource,
    private val sender: ConfigSender,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private var entitiesJob: Job? = null
    private var loadedConnection: Connection? = null

    init {
        viewModelScope.launch {
            val config = layoutStore.load()
            _state.update { it.copy(loaded = true, config = config) }
        }
    }

    // Editör her göründüğünde: bağlantı değiştiyse ya da liste yoksa entity'leri yeniden çek.
    fun onShown() {
        viewModelScope.launch {
            val connection = connectionStore.load()
            val current = _state.value.entities
            if (connection != loadedConnection || current is EntitiesState.Failed || current is EntitiesState.NoConnection) {
                loadEntities(connection)
            }
        }
    }

    fun onRefreshEntities() {
        viewModelScope.launch { loadEntities(connectionStore.load()) }
    }

    private fun loadEntities(connection: Connection) {
        entitiesJob?.cancel()
        loadedConnection = connection
        if (!connection.isValid()) {
            _state.update { it.copy(entities = EntitiesState.NoConnection) }
            return
        }
        _state.update { it.copy(entities = EntitiesState.Loading) }
        entitiesJob = viewModelScope.launch {
            val result = when (val outcome = entitySource.load(connection)) {
                is HaResult.Success -> EntitiesState.Loaded(outcome.value)
                is HaResult.Failure -> EntitiesState.Failed(outcome.error)
            }
            _state.update { it.copy(entities = result) }
        }
    }

    // --- Cihazlar

    // Entity listesi gerektiğinden önce onu, sonra cihaz bağlantılarını ister.
    fun onLoadDevices(force: Boolean = false) {
        val current = _state.value
        if (!force && (current.devices is DevicesState.Loaded || current.devices is DevicesState.Loading)) return
        _state.update { it.copy(devices = DevicesState.Loading) }
        viewModelScope.launch {
            val connection = connectionStore.load()
            if (!connection.isValid()) {
                _state.update { it.copy(devices = DevicesState.Failed(HaError.NotConfigured)) }
                return@launch
            }
            val states = (_state.value.entities as? EntitiesState.Loaded)?.entities
                ?: when (val outcome = entitySource.load(connection)) {
                    is HaResult.Success -> outcome.value.also { list -> _state.update { it.copy(entities = EntitiesState.Loaded(list)) } }
                    is HaResult.Failure -> {
                        _state.update { it.copy(devices = DevicesState.Failed(outcome.error)) }
                        return@launch
                    }
                }
            val devices = when (val outcome = deviceSource.load(connection)) {
                is HaResult.Success -> DevicesState.Loaded(DeviceCatalog.devices(outcome.value, states))
                is HaResult.Failure -> DevicesState.Failed(outcome.error)
            }
            _state.update { it.copy(devices = devices) }
        }
    }

    // Cihazdan üretilen satırlar düzenlenen yüzeyin sonuna eklenir; ilki seçilir.
    fun onAddRows(rows: List<TileRow>) {
        if (rows.isEmpty()) return
        val firstNew = _state.value.rows.size
        editRows(selectedRow = firstNew) { tile -> rows.fold(tile) { acc, row -> LayoutEdits.addRow(acc, row) } }
    }

    // --- Tile'lar

    fun onSelectTile(index: Int) = _state.update {
        if (index in it.config.tiles.indices) it.copy(selectedTile = index, selectedRow = null) else it
    }

    fun onAddTile(template: TileTemplate) {
        val config = _state.value.config
        if (config.tiles.size >= AppConfig.MAX_TILES) return
        save(LayoutEdits.addTile(config, template.build()), selectedTile = config.tiles.size, selectedRow = null)
    }

    fun onRemoveTile() {
        val current = _state.value
        val config = LayoutEdits.removeTile(current.config, current.selectedTile)
        save(config, selectedTile = (current.selectedTile).coerceAtMost(config.tiles.lastIndex), selectedRow = null)
    }

    // Seçili tile'ın düzenini şablonla değiştirir (vurgu rengi ve yazı boyutu korunur).
    fun onApplyTemplate(template: TileTemplate) =
        editTile(selectedRow = null) { template.build(it.accentColor).copy(textSize = it.textSize) }

    fun onAccentSelect(hex: String) = editTile { it.copy(accentColor = hex) }

    fun onTextSizeSelect(size: TextSize) = editTile { it.copy(textSize = size) }

    // --- Satırlar

    fun onSelectRow(index: Int?) = _state.update { it.copy(selectedRow = index) }

    // Tile düzeni ile detay ekranı arasında geçiş; seçim sıfırlanır.
    fun onSelectSurface(detail: Boolean) = _state.update { it.copy(editingDetail = detail, selectedRow = null) }

    fun onAddRow(type: RowType) {
        val size = _state.value.rows.size
        editRows(selectedRow = size) { LayoutEdits.addRow(it, LayoutEdits.newRow(type)) }
    }

    fun onUpdateRow(row: TileRow) {
        val index = _state.value.selectedRow ?: return
        editRows { LayoutEdits.updateRow(it, index, row) }
    }

    fun onMoveRow(delta: Int) {
        val index = _state.value.selectedRow ?: return
        val target = (index + delta).coerceIn(0, _state.value.rows.lastIndex)
        editRows(selectedRow = target) { LayoutEdits.moveRow(it, index, target) }
    }

    fun onRemoveRow() {
        val index = _state.value.selectedRow ?: return
        editRows(selectedRow = null) { LayoutEdits.removeRow(it, index) }
    }

    fun onEntityPicked(target: PickTarget, entity: EntityState) {
        val current = _state.value
        val config = LayoutEdits.updateTile(current.config, target.tile) { tile ->
            onSurface(tile, target.detail) { LayoutEdits.assignEntity(it, target, entity) }
        }
        save(config, selectedTile = target.tile, selectedRow = target.row)
    }

    // --- Dışa / içe aktarma

    // Paylaşılacak JSON; bağlantı (ve token) hiçbir zaman içinde değildir.
    fun exportJson(): String = ConfigJson.encodeForExport(_state.value.config.copy(connection = LayoutRepository.EMPTY_CONNECTION))

    fun onImportFileRead(text: String?) {
        val config = text?.let { ConfigJson.decode(it) }?.takeIf { it.tiles.isNotEmpty() }
        _state.update { it.copy(importState = if (config == null) ImportState.Invalid else ImportState.Pending(config)) }
    }

    // Dosyadaki bağlantı yok sayılır; telefonda kayıtlı bağlantı kullanılmaya devam eder.
    fun onConfirmImport() {
        val pending = _state.value.importState as? ImportState.Pending ?: return
        val imported = pending.config.copy(
            connection = LayoutRepository.EMPTY_CONNECTION,
            tiles = pending.config.tiles.take(AppConfig.MAX_TILES),
        )
        save(imported, selectedTile = 0, selectedRow = null)
        _state.update { it.copy(importState = ImportState.Imported) }
    }

    fun onDismissImport() = _state.update { it.copy(importState = ImportState.Idle) }

    // --- Gönderme

    fun onSend() {
        if (_state.value.sendState == SendState.SENDING) return
        _state.update { it.copy(sendState = SendState.SENDING) }
        viewModelScope.launch {
            val connection = connectionStore.load()
            val result = if (!connection.isValid()) {
                SendState.NO_CONNECTION
            } else {
                when (sender.send(_state.value.config.copy(connection = connection))) {
                    SendResult.DELIVERED -> SendState.DELIVERED
                    SendResult.QUEUED -> SendState.QUEUED
                    SendResult.FAILED -> SendState.FAILED
                }
            }
            _state.update { it.copy(sendState = result) }
        }
    }

    // Satır düzenlemeleri her iki yüzeyde de aynı LayoutEdits ile yapılır; detay
    // ekranında satırlar geçici olarak rows'a taşınır, sonuç detail'e geri yazılır.
    private fun editRows(selectedRow: Int? = _state.value.selectedRow, transform: (TileConfig) -> TileConfig) {
        val detail = _state.value.editingDetail
        editTile(selectedRow) { onSurface(it, detail, transform) }
    }

    private fun onSurface(tile: TileConfig, detail: Boolean, transform: (TileConfig) -> TileConfig): TileConfig =
        if (detail) tile.copy(detail = transform(tile.copy(rows = tile.detail)).rows) else transform(tile)

    private fun editTile(selectedRow: Int? = _state.value.selectedRow, transform: (TileConfig) -> TileConfig) {
        val current = _state.value
        save(LayoutEdits.updateTile(current.config, current.selectedTile, transform), current.selectedTile, selectedRow)
    }

    // Değişiklik anında kaydedilir; gönderim durumu sıfırlanır (gönderilen düzen artık eski).
    private fun save(config: AppConfig, selectedTile: Int, selectedRow: Int?) {
        _state.update {
            it.copy(config = config, selectedTile = selectedTile, selectedRow = selectedRow, sendState = SendState.IDLE)
        }
        viewModelScope.launch { layoutStore.save(config) }
    }

    private fun Connection.isValid() = ConnectionValidation.of(internalUrl, externalUrl, token).isValid
}
