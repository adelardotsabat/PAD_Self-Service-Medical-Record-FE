package com.example.selfmedicalrecord.ui.auth

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.selfmedicalrecord.R
import com.example.selfmedicalrecord.data.auth.AuthRepository
import com.example.selfmedicalrecord.data.ServiceLocator
import com.example.selfmedicalrecord.data.remote.ApiException
import com.example.selfmedicalrecord.data.remote.NetworkException
import com.example.selfmedicalrecord.utils.Validators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val isLoading: Boolean = false,
    @StringRes val emailError: Int? = null,
    @StringRes val passwordError: Int? = null,
    /** Error umum (mis. kredensial salah), ditampilkan di atas tombol Masuk. */
    @StringRes val formError: Int? = null,
    val isSuccess: Boolean = false
)

/**
 * Parameter repository punya nilai default supaya bisa dibuat lewat `by viewModels()`.
 * Saat API siap, ganti default ini (atau pakai ViewModelProvider.Factory / Hilt).
 */
class LoginViewModel(
    private val repository: AuthRepository = ServiceLocator.authRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    /** Dipanggil saat pengguna mengetik, supaya pesan error hilang. */
    fun onInputChanged() {
        _uiState.update { state ->
            state.copy(emailError = null, passwordError = null, formError = null)
        }
    }

    /** Pesan gagal dari langkah meminta token Google (dikerjakan Activity). */
    fun onGoogleFailed(@StringRes message: Int) {
        _uiState.update { it.copy(isLoading = false, formError = message) }
    }

    /** Menukar token ID Google dengan sesi dari backend. */
    fun loginWithGoogle(idToken: String) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, formError = null) }
        viewModelScope.launch {
            repository.loginWithGoogle(idToken)
                .onSuccess {
                    _uiState.update { state -> state.copy(isLoading = false, isSuccess = true) }
                }
                .onFailure { error ->
                    val message = when {
                        error is NetworkException -> R.string.error_network
                        error is ApiException && error.httpCode == 403 -> R.string.error_google_inactive
                        error is ApiException && error.httpCode == 409 -> R.string.error_google_conflict
                        error is ApiException && error.httpCode == 503 -> R.string.error_google_unavailable
                        else -> R.string.error_google_failed
                    }
                    _uiState.update { state -> state.copy(isLoading = false, formError = message) }
                }
        }
    }

    fun login(email: String, password: String) {
        if (_uiState.value.isLoading) return

        val emailError = Validators.email(email)
        val passwordError = Validators.password(password)
        if (emailError != null || passwordError != null) {
            _uiState.update { state ->
                state.copy(emailError = emailError, passwordError = passwordError, formError = null)
            }
            return
        }

        _uiState.update { state -> state.copy(isLoading = true, formError = null) }
        viewModelScope.launch {
            repository.login(email.trim(), password)
                .onSuccess {
                    _uiState.update { state -> state.copy(isLoading = false, isSuccess = true) }
                }
                .onFailure { error ->
                    val message = when {
                        error is NetworkException -> R.string.error_network
                        error is ApiException && error.httpCode == 403 -> R.string.error_email_not_verified
                        error is ApiException && error.httpCode == 429 -> R.string.error_too_many_attempts
                        else -> R.string.error_login_failed
                    }
                    _uiState.update { state -> state.copy(isLoading = false, formError = message) }
                }
        }
    }
}
