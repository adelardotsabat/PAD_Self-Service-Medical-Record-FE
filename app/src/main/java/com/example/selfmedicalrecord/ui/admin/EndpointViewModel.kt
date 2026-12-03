package com.example.selfmedicalrecord.ui.admin

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.selfmedicalrecord.R
import com.example.selfmedicalrecord.data.ServiceLocator
import com.example.selfmedicalrecord.data.admin.AdminRepository
import com.example.selfmedicalrecord.data.admin.EndpointConfig
import com.example.selfmedicalrecord.data.remote.ApiException
import com.example.selfmedicalrecord.data.remote.NetworkException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EndpointUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isPinging: Boolean = false,
    /** Nilai awal untuk mengisi form; null setelah ditampilkan ([EndpointViewModel.onConfigShown]). */
    val config: EndpointConfig? = null,
    @StringRes val urlError: Int? = null,
    @StringRes val usernameError: Int? = null,
    @StringRes val passwordError: Int? = null
) {
    val isBusy: Boolean get() = isLoading || isSaving || isPinging
}

/** Kejadian sekali tampil dari layar Atur Endpoint. */
sealed interface EndpointEvent {
    /** Pesan singkat (Snackbar), mis. gagal memuat atau gagal menyimpan. */
    data class Message(@StringRes val resId: Int) : EndpointEvent
    data object SaveSucceeded : EndpointEvent
    data object PingSucceeded : EndpointEvent
    data object PingFailed : EndpointEvent
}

class EndpointViewModel(
    private val repository: AdminRepository = ServiceLocator.adminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EndpointUiState())
    val uiState: StateFlow<EndpointUiState> = _uiState.asStateFlow()

    private val _events = Channel<EndpointEvent>(Channel.BUFFERED)
    val events: Flow<EndpointEvent> = _events.receiveAsFlow()

    /** True bila isi form berbeda dari yang tersimpan di server. Uji koneksi menguji yang tersimpan. */
    private var dirty = false

    init {
        viewModelScope.launch {
            repository.endpointConfig()
                .onSuccess { config ->
                    _uiState.update { it.copy(isLoading = false, config = config) }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoading = false) }
                    _events.send(EndpointEvent.Message(R.string.admin_error_load_failed))
                }
        }
    }

    fun onInputChanged() {
        dirty = true
        _uiState.update { it.copy(urlError = null, usernameError = null, passwordError = null) }
    }

    /** Dipanggil setelah nilai awal ditampilkan; form kembali "bersih" (sama dengan server). */
    fun onConfigShown() {
        dirty = false
        _uiState.update { it.copy(config = null) }
    }

    fun save(url: String, username: String, password: String, enabled: Boolean) {
        if (_uiState.value.isBusy) return
        val config = validated(url, username, password, enabled) ?: return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = repository.saveEndpointConfig(config)
            _uiState.update { it.copy(isSaving = false) }
            result
                .onSuccess {
                    dirty = false
                    _events.send(EndpointEvent.SaveSucceeded)
                }
                .onFailure { error -> handleSaveFailure(error) }
        }
    }

    /** Backend menguji konfigurasi tersimpan, jadi perubahan yang belum disimpan harus disimpan dulu. */
    fun ping() {
        if (_uiState.value.isBusy) return
        if (dirty) {
            _events.trySend(EndpointEvent.Message(R.string.admin_endpoint_save_first))
            return
        }
        _uiState.update { it.copy(isPinging = true) }
        viewModelScope.launch {
            val result = repository.pingEndpoint(
                EndpointConfig(serverUrl = "", username = "", password = "", enabled = true)
            )
            _uiState.update { it.copy(isPinging = false) }
            _events.send(
                if (result.isSuccess) EndpointEvent.PingSucceeded else EndpointEvent.PingFailed
            )
        }
    }

    private suspend fun handleSaveFailure(error: Throwable) {
        val urlRejected = error is ApiException && error.fieldErrors.containsKey("endpoint_url")
        if (urlRejected) {
            _uiState.update { it.copy(urlError = R.string.admin_error_url_rejected) }
            return
        }
        _events.send(
            EndpointEvent.Message(
                if (error is NetworkException) R.string.error_network
                else R.string.admin_error_save_failed
            )
        )
    }

    private fun validated(url: String, username: String, password: String, enabled: Boolean): EndpointConfig? {
        val urlError = AdminValidators.serverUrl(url)
        val usernameError = AdminValidators.username(username)
        val passwordError = AdminValidators.password(password)
        _uiState.update {
            it.copy(urlError = urlError, usernameError = usernameError, passwordError = passwordError)
        }
        if (urlError != null || usernameError != null || passwordError != null) return null
        return EndpointConfig(url.trim(), username.trim(), password, enabled)
    }
}
