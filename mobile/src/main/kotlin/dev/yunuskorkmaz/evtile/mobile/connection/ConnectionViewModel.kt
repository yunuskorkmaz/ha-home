package dev.yunuskorkmaz.evtile.mobile.connection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.yunuskorkmaz.evtile.shared.config.Connection
import dev.yunuskorkmaz.evtile.shared.ha.AddressKind
import dev.yunuskorkmaz.evtile.shared.ha.HaError
import dev.yunuskorkmaz.evtile.shared.ha.HaResult
import dev.yunuskorkmaz.evtile.shared.ha.InstanceInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Tek adresi fallback'siz dener. Uygulamada HaClient.checkAddress, testlerde sahte.
fun interface AddressChecker {
    suspend fun check(connection: Connection, kind: AddressKind): HaResult<InstanceInfo>
}

sealed interface CheckState {
    data object Idle : CheckState
    data object Running : CheckState
    data object Skipped : CheckState
    data class Success(val version: String, val latencyMs: Long) : CheckState
    data class Failed(val error: HaError) : CheckState
}

enum class SaveState { IDLE, SAVING, SAVED, FAILED }

data class ConnectionUiState(
    val loaded: Boolean = false,
    val internalUrl: String = "",
    val externalUrl: String = "",
    val token: String = "",
    val tokenVisible: Boolean = false,
    // Hatalar kullanıcı test veya kaydet dediğinde gösterilir, yazarken değil.
    val validation: ConnectionValidation = ConnectionValidation(),
    val internalCheck: CheckState = CheckState.Idle,
    val externalCheck: CheckState = CheckState.Idle,
    val saveState: SaveState = SaveState.IDLE,
) {
    val isChecking: Boolean
        get() = internalCheck == CheckState.Running || externalCheck == CheckState.Running
}

class ConnectionViewModel(
    private val store: ConnectionStore,
    private val checker: AddressChecker,
) : ViewModel() {

    private val _state = MutableStateFlow(ConnectionUiState())
    val state: StateFlow<ConnectionUiState> = _state.asStateFlow()

    private var checkJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = store.load()
            _state.update {
                it.copy(
                    loaded = true,
                    internalUrl = saved.internalUrl,
                    externalUrl = saved.externalUrl,
                    token = saved.token,
                )
            }
        }
    }

    fun onInternalUrlChange(value: String) = _state.update {
        it.copy(
            internalUrl = value,
            validation = it.validation.copy(internalUrlError = null, noAddress = false),
            internalCheck = CheckState.Idle,
            saveState = SaveState.IDLE,
        )
    }

    fun onExternalUrlChange(value: String) = _state.update {
        it.copy(
            externalUrl = value,
            validation = it.validation.copy(externalUrlError = null, noAddress = false),
            externalCheck = CheckState.Idle,
            saveState = SaveState.IDLE,
        )
    }

    // Token değişince iki adresin test sonucu da geçersiz olur.
    fun onTokenChange(value: String) = _state.update {
        it.copy(
            token = value,
            validation = it.validation.copy(tokenMissing = false),
            internalCheck = CheckState.Idle,
            externalCheck = CheckState.Idle,
            saveState = SaveState.IDLE,
        )
    }

    fun onTokenVisibilityToggle() = _state.update { it.copy(tokenVisible = !it.tokenVisible) }

    fun onCheck() {
        val current = _state.value
        val validation = validate(current)
        _state.update { it.copy(validation = validation) }
        if (!validation.isValid) return

        val connection = current.toConnection()
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            // İki adres paralel denenir; sonuçlar ayrı ayrı gösterilir.
            launch { runCheck(connection, AddressKind.INTERNAL) }
            launch { runCheck(connection, AddressKind.EXTERNAL) }
        }
    }

    fun onSave() {
        val current = _state.value
        val validation = validate(current)
        _state.update { it.copy(validation = validation) }
        if (!validation.isValid || current.saveState == SaveState.SAVING) return

        _state.update { it.copy(saveState = SaveState.SAVING) }
        viewModelScope.launch {
            val saved = store.save(current.toConnection())
            _state.update { it.copy(saveState = if (saved) SaveState.SAVED else SaveState.FAILED) }
        }
    }

    private suspend fun runCheck(connection: Connection, kind: AddressKind) {
        val url = if (kind == AddressKind.INTERNAL) connection.internalUrl else connection.externalUrl
        if (url.isEmpty()) {
            setCheck(kind, CheckState.Skipped)
            return
        }
        setCheck(kind, CheckState.Running)
        val result = when (val outcome = checker.check(connection, kind)) {
            is HaResult.Success -> CheckState.Success(outcome.value.version, outcome.value.latencyMs)
            is HaResult.Failure -> CheckState.Failed(outcome.error)
        }
        setCheck(kind, result)
    }

    private fun setCheck(kind: AddressKind, check: CheckState) = _state.update {
        if (kind == AddressKind.INTERNAL) it.copy(internalCheck = check) else it.copy(externalCheck = check)
    }

    private fun validate(state: ConnectionUiState) =
        ConnectionValidation.of(state.internalUrl, state.externalUrl, state.token)

    private fun ConnectionUiState.toConnection() = Connection(
        internalUrl = internalUrl.trim(),
        externalUrl = externalUrl.trim(),
        token = token.trim(),
    )
}
