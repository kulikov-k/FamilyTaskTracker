package com.familytracker.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.familytracker.app.data.model.Status
import com.familytracker.app.data.model.Task
import com.familytracker.app.data.remote.AuthRepository
import com.familytracker.app.data.remote.StatusRepository
import com.familytracker.app.data.remote.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TaskDetailUiState(
    val mainTaskId: String? = null,
    val chain: List<Task> = emptyList(),
    val availableStatuses: List<Status> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

class TaskDetailViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val taskRepository: TaskRepository = TaskRepository(),
    private val statusRepository: StatusRepository = StatusRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(TaskDetailUiState())
    val uiState: StateFlow<TaskDetailUiState> = _uiState.asStateFlow()

    private var loadedFor: String? = null

    fun load(taskId: String) {
        if (loadedFor == taskId) return
        loadedFor = taskId
        _uiState.value = TaskDetailUiState(mainTaskId = taskId, isLoading = true)
        viewModelScope.launch {
            try {
                val statuses = runCatching { statusRepository.listStatuses() }.getOrDefault(emptyList())
                // Цепочка связанных дел: идём по linkedTaskId, пока не дойдём до
                // конца или не вернёмся к уже показанному делу (защита от цикла).
                val visited = linkedSetOf<String>()
                val chain = mutableListOf<Task>()
                var nextId: String? = taskId
                while (nextId != null && visited.add(nextId)) {
                    val task = taskRepository.getTask(nextId) ?: break
                    chain.add(task)
                    nextId = task.linkedTaskId
                }
                if (chain.isEmpty()) {
                    _uiState.value = TaskDetailUiState(
                        mainTaskId = taskId,
                        availableStatuses = statuses,
                        isLoading = false,
                        error = "Дело не найдено",
                    )
                    return@launch
                }
                val ordered = chain.sortedBy { if (it.parentTaskId == null) 0 else 1 }
                _uiState.value = TaskDetailUiState(
                    mainTaskId = taskId,
                    chain = ordered,
                    availableStatuses = statuses,
                    isLoading = false,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = e.message ?: "Не удалось загрузить дело")
            }
        }
    }

    fun setStatus(task: Task, newStatus: Status) {
        val user = authRepository.currentUser ?: return
        val actingName = authRepository.displayName(user)
        val currentMainId = _uiState.value.mainTaskId ?: task.id
        viewModelScope.launch {
            runCatching {
                taskRepository.setStatus(task, newStatus, user.uid, actingName)
            }.onSuccess {
                loadedFor = null
                load(currentMainId)
            }.onFailure {
                _uiState.value = _uiState.value.copy(error = it.message ?: "Не удалось сменить статус")
            }
        }
    }
}
