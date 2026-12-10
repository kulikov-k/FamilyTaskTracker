package com.familytracker.app.ui.statuses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.familytracker.app.data.model.Status
import com.familytracker.app.data.remote.StatusRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StatusesViewModel(
    private val statusRepository: StatusRepository = StatusRepository(),
) : ViewModel() {

    val statuses: StateFlow<List<Status>> = statusRepository.statusesFlow()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch { runCatching { statusRepository.ensureDoneStatus() } }
    }

    /** Переименовывает статус и/или меняет его цвет. У статуса «Выполнено» менять название нельзя. */
    fun update(status: Status, name: String, colorHex: String) {
        val newName = if (status.isDone) status.name else name.trim()
        if (newName.isBlank()) {
            _error.value = "Введите название статуса"
            return
        }
        viewModelScope.launch {
            runCatching { statusRepository.updateStatus(status.id, newName, colorHex) }
                .onFailure { _error.value = it.message }
        }
    }

    /** Создаёт статус с выбранным цветом; приоритет назначается по порядку создания. */
    fun create(name: String, colorHex: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            _error.value = "Введите название статуса"
            return
        }
        if (statuses.value.any { it.name.equals(trimmed, ignoreCase = true) }) {
            _error.value = "Такой статус уже есть"
            return
        }
        viewModelScope.launch {
            runCatching { statusRepository.createStatus(trimmed, colorHex) }
                .onFailure { _error.value = it.message }
        }
    }

    fun clearError() {
        _error.value = null
    }
}
