package com.familytracker.app.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.familytracker.app.data.model.Task
import com.familytracker.app.data.remote.TaskRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ArchiveUiState(
    val groupedTasks: Map<String, List<Task>> = emptyMap(),
    val chainCompletionCounts: Map<String, Int> = emptyMap(),
    val errorMessage: String? = null,
)

class ArchiveViewModel(
    private val taskRepository: TaskRepository = TaskRepository(),
) : ViewModel() {

    val uiState: StateFlow<ArchiveUiState> = taskRepository.archivedTasksFlow()
        .map { tasks ->
            val counts = tasks
                .mapNotNull { it.recurringChainId }
                .groupingBy { it }
                .eachCount()
            ArchiveUiState(
                groupedTasks = tasks.groupBy { it.group.ifBlank { "Без группы" } },
                chainCompletionCounts = counts,
            )
        }
        // Ошибки слушателя Firestore (например, "нужен индекс") иначе падают
        // как необработанное исключение в корутине и крашат приложение.
        .catch { e -> emit(ArchiveUiState(errorMessage = e.message)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ArchiveUiState())

    fun restore(task: Task) {
        viewModelScope.launch { runCatching { taskRepository.restoreFromArchive(task) } }
    }
}
