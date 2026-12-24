package com.vexora.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.Session
import com.vexora.app.data.repository.InventoryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InventoryUiState(
    val items: List<InventoryItem> = emptyList(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val error: String? = null,
    val canManage: Boolean = false
)

/** MVVM for the Inventory module; all data work goes through the repository. */
class InventoryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = InventoryRepository(application)
    private val _state = MutableStateFlow(InventoryUiState())
    val state: StateFlow<InventoryUiState> = _state.asStateFlow()

    private var session: Session? = null
    private var observeJob: Job? = null

    /** Starts (or restarts for a different tenant/mode) the real-time item list. */
    fun start(session: Session) {
        val current = this.session
        if (current?.tenant?.id == session.tenant.id && current.mode == session.mode &&
            observeJob?.isActive == true
        ) return
        this.session = session
        _state.update {
            it.copy(
                loading = true, error = null,
                canManage = RolePermissions.has(
                    session.profile.role, Permission.MANAGE_INVENTORY
                )
            )
        }
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repository.observeItems(session)
                .catch { e ->
                    _state.update {
                        it.copy(
                            loading = false,
                            error = e.message ?: "Could not load inventory. Please try again."
                        )
                    }
                }
                .collect { items ->
                    _state.update { it.copy(items = items, loading = false) }
                }
        }
    }

    fun itemById(id: String): InventoryItem? = _state.value.items.firstOrNull { it.id == id }

    fun saveItem(item: InventoryItem, onDone: () -> Unit) {
        val active = session ?: return
        if (!_state.value.canManage || _state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = null) }
            runCatching { repository.saveItem(active, item) }
                .onSuccess {
                    _state.update { it.copy(saving = false) }
                    onDone()
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(saving = false, error = e.message ?: "Could not save item.")
                    }
                }
        }
    }

    fun deleteItem(itemId: String, onDone: () -> Unit) {
        val active = session ?: return
        if (!_state.value.canManage || _state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = null) }
            runCatching { repository.deleteItem(active, itemId) }
                .onSuccess {
                    _state.update { it.copy(saving = false) }
                    onDone()
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(saving = false, error = e.message ?: "Could not delete item.")
                    }
                }
        }
    }

    fun adjustStock(itemId: String, delta: Double) {
        val active = session ?: return
        if (!_state.value.canManage || delta == 0.0) return
        viewModelScope.launch {
            runCatching { repository.adjustStock(active, itemId, delta) }
                .onFailure { e ->
                    _state.update {
                        it.copy(error = e.message ?: "Could not adjust stock.")
                    }
                }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }
}
