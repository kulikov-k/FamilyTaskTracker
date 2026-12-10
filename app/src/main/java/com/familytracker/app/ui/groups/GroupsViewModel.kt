package com.familytracker.app.ui.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.familytracker.app.data.model.Group
import com.familytracker.app.data.remote.GroupRepository
import com.familytracker.app.data.remote.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GroupsViewModel(
    private val groupRepository: GroupRepository = GroupRepository(),
    private val taskRepository: TaskRepository = TaskRepository(),
) : ViewModel() {

    val groups: StateFlow<List<Group>> = groupRepository.groupsFlow()
        .catch { e ->
            _error.value = e.message
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        // Группы, которые уже стоят у дел (появились до справочника), один раз
        // переносим в справочник — иначе выбирать их в деле было бы не из чего.
        viewModelScope.launch {
            runCatching {
                val used = taskRepository.distinctGroups()
                groupRepository.importMissing(used)
            }.onFailure { _error.value = it.message }
        }
    }

    fun create(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            _error.value = "Введите название группы"
            return
        }
        if (groups.value.any { it.name.equals(trimmed, ignoreCase = true) }) {
            _error.value = "Такая группа уже есть"
            return
        }
        viewModelScope.launch {
            runCatching { groupRepository.createGroup(trimmed) }
                .onFailure { _error.value = it.message }
        }
    }

    /** Удаляет группу из справочника, только если ни одно дело её не использует. */
    fun delete(group: Group) {
        viewModelScope.launch {
            runCatching {
                if (taskRepository.countTasksInGroup(group.name) > 0) {
                    _error.value = "Группа «${group.name}» используется в делах — сначала поменяйте группу у этих дел"
                } else {
                    groupRepository.deleteGroup(group.id)
                }
            }.onFailure { _error.value = it.message }
        }
    }

    fun clearError() {
        _error.value = null
    }
}
