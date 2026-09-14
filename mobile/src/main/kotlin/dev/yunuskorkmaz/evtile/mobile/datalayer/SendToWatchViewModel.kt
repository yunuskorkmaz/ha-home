package dev.yunuskorkmaz.evtile.mobile.datalayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionStore
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionValidation
import dev.yunuskorkmaz.evtile.shared.config.TileConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SendState { IDLE, SENDING, DELIVERED, QUEUED, FAILED, NO_CONNECTION }

// 4. adım köprü testi: kayıtlı bağlantıyla, düzeni boş bir config gönderir.
// Düzen editörü (8. adım) gelince gönderilen config oradan üretilecek.
class SendToWatchViewModel(
    private val connectionStore: ConnectionStore,
    private val sender: ConfigSender,
) : ViewModel() {

    private val _state = MutableStateFlow(SendState.IDLE)
    val state: StateFlow<SendState> = _state.asStateFlow()

    fun onSend() {
        if (_state.value == SendState.SENDING) return
        _state.value = SendState.SENDING
        viewModelScope.launch {
            val connection = connectionStore.load()
            val valid = ConnectionValidation.of(connection.internalUrl, connection.externalUrl, connection.token).isValid
            _state.value = if (!valid) {
                SendState.NO_CONNECTION
            } else {
                when (sender.send(TileConfig(connection = connection))) {
                    SendResult.DELIVERED -> SendState.DELIVERED
                    SendResult.QUEUED -> SendState.QUEUED
                    SendResult.FAILED -> SendState.FAILED
                }
            }
        }
    }
}
