package com.vexora.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vexora.app.core.model.RegistrationDraft
import com.vexora.app.core.model.Session
import com.vexora.app.data.repository.VexoraRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppUiState(
    val session: Session? = null,
    val sessionChecked: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val firebaseConfigured: Boolean = false
)

/** MVVM: screens render [state]; all auth/tenant work goes through the repository. */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VexoraRepository(application)

    private val _state = MutableStateFlow(
        AppUiState(firebaseConfigured = repository.firebaseConfigured)
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = runCatching { repository.restoreSession() }.getOrNull()
            _state.update { it.copy(session = restored, sessionChecked = true) }
        }
    }

    fun googleWebClientId(): String = repository.googleWebClientId()

    fun login(email: String, password: String, onSuccess: () -> Unit) =
        runAuth(onSuccess) { repository.login(email, password) }

    fun loginWithGoogle(idToken: String, onSuccess: () -> Unit) =
        runAuth(onSuccess) { repository.loginWithGoogleIdToken(idToken) }

    fun registerCompany(draft: RegistrationDraft, onSuccess: () -> Unit) =
        runAuth(onSuccess) { repository.registerCompany(draft) }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _state.update { it.copy(error = "Enter your email above, then tap Forgot password.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, info = null) }
            runCatching { repository.sendPasswordReset(email) }
                .onSuccess {
                    _state.update {
                        it.copy(loading = false, info = "Password reset email sent to $email.")
                    }
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun signOut(onDone: () -> Unit) {
        viewModelScope.launch {
            try { repository.signOut() } catch (e: Exception) { /* local session still cleared below */ }
            _state.update { it.copy(session = null, error = null, info = null) }
            onDone()
        }
    }

    fun updateSessionTenant(tenant: com.vexora.app.core.model.Tenant) {
        _state.update { state ->
            state.copy(session = state.session?.copy(tenant = tenant))
        }
    }

    fun setError(message: String?) = _state.update { it.copy(error = message) }
    fun clearMessages() = _state.update { it.copy(error = null, info = null) }

    private fun runAuth(onSuccess: () -> Unit, block: suspend () -> Session) {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, info = null) }
            runCatching { block() }
                .onSuccess { session ->
                    _state.update { it.copy(loading = false, session = session) }
                    onSuccess()
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(loading = false, error = e.message ?: "Something went wrong. Please try again.")
                    }
                }
        }
    }
}
