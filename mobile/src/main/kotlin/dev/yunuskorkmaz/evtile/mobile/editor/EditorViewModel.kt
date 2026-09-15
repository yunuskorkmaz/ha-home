package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionStore
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionValidation
import dev.yunuskorkmaz.evtile.mobile.datalayer.ConfigSender
import dev.yunuskorkmaz.evtile.mobile.datalayer.SendResult
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySearch
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySlot
import dev.yunuskorkmaz.evtile.mobile.entities.EntitySource
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.config.FooterItem
import dev.yunuskorkmaz.evtile.shared.config.FooterMode
import dev.yunuskorkmaz.evtile.shared.config.HeaderItem
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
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

// Açık olan düzenleme penceresi.
sealed interface EditTarget {
    data class Header(val index: Int) : EditTarget
    data class Button(val index: Int) : EditTarget
    data object Footer : EditTarget
}

enum class SendState { IDLE, SENDING, DELIVERED, QUEUED, FAILED, NO_CONNECTION }

data class EditorUiState(
    val loaded: Boolean = false,
    val layout: TileConfig = LayoutRepository.emptyLayout(),
    val entities: EntitiesState = EntitiesState.Loading,
    val editing: EditTarget? = null,
    val sendState: SendState = SendState.IDLE,
) {
    // Önizleme ve pencerelerdeki anlık değerler.
    val values: Map<String, EntityValue>
        get() = (entities as? EntitiesState.Loaded)?.entities.orEmpty().associate { it.entityId to it.toEntityValue() }

    fun entity(entityId: String): EntityState? =
        (entities as? EntitiesState.Loaded)?.entities?.firstOrNull { it.entityId == entityId }
}

class EditorViewModel(
    private val layoutStore: LayoutStore,
    private val connectionStore: ConnectionStore,
    private val entitySource: EntitySource,
    private val sender: ConfigSender,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private var entitiesJob: Job? = null
    private var loadedConnection: Connection? = null

    init {
        viewModelScope.launch {
            val layout = layoutStore.load()
            _state.update { it.copy(loaded = true, layout = layout) }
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

    // Seçiciden dönen entity slota eklenir ve etiketini düzenlemek için pencere açılır.
    fun onEntityPicked(slot: EntitySlot, entity: EntityState) {
        val label = EntitySearch.displayName(entity)
        val layout = _state.value.layout
        when (slot) {
            EntitySlot.HEADER -> LayoutEdits.addHeader(layout, HeaderItem(entity.entityId, label))
                ?.let { update(it, EditTarget.Header(it.header.lastIndex)) }
            EntitySlot.BUTTON -> LayoutEdits.addButton(layout, ButtonItem(entity.entityId, label))
                ?.let { update(it, EditTarget.Button(it.buttons.lastIndex)) }
            EntitySlot.FOOTER -> update(
                LayoutEdits.setFooter(layout, FooterItem(entity.entityId, FooterMode.LAST_CHANGED)),
                EditTarget.Footer,
            )
        }
    }

    fun onEdit(target: EditTarget) = _state.update { it.copy(editing = target) }

    fun onDismissEdit() = _state.update { it.copy(editing = null) }

    fun onHeaderChange(index: Int, item: HeaderItem) = update(LayoutEdits.updateHeader(_state.value.layout, index, item))

    fun onButtonChange(index: Int, item: ButtonItem) = update(LayoutEdits.updateButton(_state.value.layout, index, item))

    fun onFooterChange(item: FooterItem?) = update(LayoutEdits.setFooter(_state.value.layout, item))

    fun onRemoveHeader(index: Int) = update(LayoutEdits.removeHeader(_state.value.layout, index))

    fun onRemoveButton(index: Int) = update(LayoutEdits.removeButton(_state.value.layout, index))

    fun onMoveButton(from: Int, to: Int) = update(LayoutEdits.moveButton(_state.value.layout, from, to))

    fun onAccentSelect(hex: String) = update(_state.value.layout.copy(accentColor = hex))

    fun onSend() {
        if (_state.value.sendState == SendState.SENDING) return
        _state.update { it.copy(sendState = SendState.SENDING) }
        viewModelScope.launch {
            val connection = connectionStore.load()
            val result = if (!connection.isValid()) {
                SendState.NO_CONNECTION
            } else {
                when (sender.send(_state.value.layout.copy(connection = connection))) {
                    SendResult.DELIVERED -> SendState.DELIVERED
                    SendResult.QUEUED -> SendState.QUEUED
                    SendResult.FAILED -> SendState.FAILED
                }
            }
            _state.update { it.copy(sendState = result) }
        }
    }

    // Değişiklik anında kaydedilir; gönderim durumu sıfırlanır (gönderilen düzen artık eski).
    private fun update(layout: TileConfig, editing: EditTarget? = _state.value.editing) {
        _state.update { it.copy(layout = layout, editing = editing, sendState = SendState.IDLE) }
        viewModelScope.launch { layoutStore.save(layout) }
    }

    private fun Connection.isValid() = ConnectionValidation.of(internalUrl, externalUrl, token).isValid
}
