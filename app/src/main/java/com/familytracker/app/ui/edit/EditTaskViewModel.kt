package com.familytracker.app.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.familytracker.app.data.model.DONE_STATUS_NAME
import com.familytracker.app.data.model.Group
import com.familytracker.app.data.model.Recurrence
import com.familytracker.app.data.model.RecurrenceUnit
import com.familytracker.app.data.model.Status
import com.familytracker.app.data.model.Task
import com.familytracker.app.data.model.recurrenceUnitMillis
import com.familytracker.app.data.model.remindBeforeMillis
import com.familytracker.app.data.remote.AuthRepository
import com.familytracker.app.data.remote.GroupRepository
import com.familytracker.app.data.remote.StatusRepository
import com.familytracker.app.data.remote.TaskRepository
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class RelatedMode { CREATE_NEW, SELECT_EXISTING }

data class EditTaskUiState(
    val taskId: String? = null,
    val title: String = "",
    val group: String = "",
    val notes: String = "",
    val important: Boolean = false,
    val personal: Boolean = false,
    val isRecurring: Boolean = false,
    val recurrenceAmount: Int = 1,
    val recurrenceUnit: RecurrenceUnit = RecurrenceUnit.DAY,
    val reminderHour: Int = 10,
    val reminderMinute: Int = 0,
    // За какое время до срока напомнить (0 — в момент срока).
    val remindBeforeAmount: Int = 0,
    val remindBeforeUnit: RecurrenceUnit = RecurrenceUnit.DAY,
    val dueAtMillis: Long? = null,
    // Справочник групп и статусов: выбираются, но не создаются на экране дела.
    val availableGroups: List<Group> = emptyList(),
    val relatedEnabled: Boolean = false,
    val relatedMode: RelatedMode = RelatedMode.CREATE_NEW,
    val relatedTitle: String = "",
    val relatedGroup: String = "",
    val linkableTasks: List<Task> = emptyList(),
    val relatedSearchQuery: String = "",
    val selectedExistingTaskId: String? = null,
    val linkedTaskId: String? = null,
    val linkedTaskTitle: String? = null,
    val availableStatuses: List<Status> = emptyList(),
    val statusName: String = "",
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val error: String? = null,
) {
    val isEditing: Boolean get() = taskId != null
}

class EditTaskViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val taskRepository: TaskRepository = TaskRepository(),
    private val statusRepository: StatusRepository = StatusRepository(),
    private val groupRepository: GroupRepository = GroupRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditTaskUiState())
    val uiState: StateFlow<EditTaskUiState> = _uiState.asStateFlow()

    private var original: Task? = null
    private var loadedFor: String? = null
    private var hasLoaded = false

    fun load(taskId: String?) {
        if (hasLoaded && loadedFor == taskId) return
        hasLoaded = true
        loadedFor = taskId
        viewModelScope.launch {
            val groups = runCatching { groupRepository.listGroups() }.getOrDefault(emptyList())
            runCatching { statusRepository.ensureDoneStatus() }
            val statuses = runCatching { statusRepository.listStatuses() }.getOrDefault(emptyList())
                .filter { !it.isDone }
            val linkable = runCatching { taskRepository.listLinkableTasks(taskId) }.getOrDefault(emptyList())
            if (taskId == null) {
                _uiState.value = EditTaskUiState(availableGroups = groups, availableStatuses = statuses, linkableTasks = linkable)
                return@launch
            }
            val task = taskRepository.getTask(taskId)
            if (task == null) {
                _uiState.value = EditTaskUiState(availableGroups = groups, availableStatuses = statuses, linkableTasks = linkable, error = "Дело не найдено")
                return@launch
            }
            original = task
            val linkedTitle = task.linkedTaskId?.let { id -> runCatching { taskRepository.getTask(id)?.title }.getOrNull() }
            _uiState.value = EditTaskUiState(
                taskId = task.id,
                title = task.title,
                group = task.group,
                notes = task.notes,
                important = task.important,
                personal = task.personal,
                isRecurring = task.isRecurring,
                recurrenceAmount = task.recurrence?.amount ?: 1,
                recurrenceUnit = task.recurrence?.unit ?: RecurrenceUnit.DAY,
                reminderHour = task.recurrence?.reminderHour ?: 10,
                reminderMinute = task.recurrence?.reminderMinute ?: 0,
                remindBeforeAmount = task.recurrence?.remindBeforeAmount ?: 0,
                remindBeforeUnit = task.recurrence?.remindBeforeUnit ?: RecurrenceUnit.DAY,
                dueAtMillis = if (!task.isRecurring) task.dueAtMillis else null,
                availableGroups = groups,
                linkableTasks = linkable,
                linkedTaskId = task.linkedTaskId,
                linkedTaskTitle = linkedTitle,
                availableStatuses = statuses,
                statusName = task.statusName,
            )
        }
    }

    fun setTitle(value: String) = update { it.copy(title = value, error = null) }
    fun setGroup(value: String) = update { it.copy(group = value, error = null) }
    fun setNotes(value: String) = update { it.copy(notes = value) }
    fun setImportant(value: Boolean) = update { it.copy(important = value) }
    fun setPersonal(value: Boolean) = update { it.copy(personal = value) }
    fun setRecurring(value: Boolean) = update { it.copy(isRecurring = value) }
    fun setRecurrenceAmount(value: Int) = update { it.copy(recurrenceAmount = value.coerceIn(1, 365)) }
    fun setRecurrenceUnit(value: RecurrenceUnit) = update { it.copy(recurrenceUnit = value) }
    fun setReminderTime(hour: Int, minute: Int) = update { it.copy(reminderHour = hour, reminderMinute = minute) }
    /** Сдвиг "напомнить за": 0 — в момент срока. */
    fun setRemindBeforeAmount(value: Int) = update { it.copy(remindBeforeAmount = value.coerceIn(0, 365)) }
    fun setRemindBeforeUnit(value: RecurrenceUnit) = update { it.copy(remindBeforeUnit = value) }
    fun setDueDate(millis: Long?) = update { it.copy(dueAtMillis = millis) }
    fun setRelatedEnabled(value: Boolean) = update { it.copy(relatedEnabled = value) }
    fun setRelatedMode(value: RelatedMode) = update { it.copy(relatedMode = value, error = null) }
    fun setRelatedTitle(value: String) = update { it.copy(relatedTitle = value, error = null) }
    fun setRelatedGroup(value: String) = update { it.copy(relatedGroup = value) }
    fun setRelatedSearchQuery(value: String) = update { it.copy(relatedSearchQuery = value) }
    fun selectExistingTask(taskId: String) = update { it.copy(selectedExistingTaskId = taskId, error = null) }
    /** Выбор статуса из справочника (пустая строка — без статуса). */
    fun setStatusName(value: String) = update { it.copy(statusName = value, error = null) }

    private fun update(block: (EditTaskUiState) -> EditTaskUiState) {
        _uiState.value = block(_uiState.value)
    }

    fun save() {
        val state = _uiState.value
        if (state.title.isBlank()) {
            _uiState.value = state.copy(error = "Введите название дела")
            return
        }
        if (state.relatedEnabled && state.relatedMode == RelatedMode.CREATE_NEW && state.relatedTitle.isBlank()) {
            _uiState.value = state.copy(error = "Введите название связанного дела")
            return
        }
        if (state.relatedEnabled && state.relatedMode == RelatedMode.SELECT_EXISTING && state.selectedExistingTaskId == null) {
            _uiState.value = state.copy(error = "Выберите дело для связывания")
            return
        }
        val statusChangedFromOriginal = !state.statusName.trim().equals(original?.statusName ?: "", ignoreCase = true)
        if (statusChangedFromOriginal && state.statusName.trim().equals(DONE_STATUS_NAME, ignoreCase = true)) {
            _uiState.value = state.copy(error = "Чтобы отметить дело выполненным, используйте статус на карточке дела в ленте")
            return
        }
        // Группа и статус выбираются только из справочников — свободного ввода нет.
        // Группу, которая уже стоит у дела, оставляем даже если её нет в справочнике.
        val groupName = state.group.trim()
        val groupAllowed = groupName.isBlank() || groupName == original?.group ||
            state.availableGroups.any { it.name == groupName }
        if (!groupAllowed) {
            _uiState.value = state.copy(error = "Выберите группу из справочника групп")
            return
        }
        val relatedGroupName = state.relatedGroup.trim()
        if (state.relatedEnabled && state.relatedMode == RelatedMode.CREATE_NEW && relatedGroupName.isNotBlank() &&
            state.availableGroups.none { it.name == relatedGroupName }
        ) {
            _uiState.value = state.copy(error = "Выберите группу связанного дела из справочника групп")
            return
        }
        if (statusChangedFromOriginal && state.statusName.isNotBlank() &&
            state.availableStatuses.none { it.name.equals(state.statusName.trim(), ignoreCase = true) }
        ) {
            _uiState.value = state.copy(error = "Выберите статус из справочника статусов")
            return
        }
        val user = authRepository.currentUser
        if (user == null) {
            _uiState.value = state.copy(error = "Сессия истекла, войдите заново")
            return
        }
        val name = authRepository.displayName(user)

        val recurrence = if (state.isRecurring) {
            Recurrence(
                amount = state.recurrenceAmount,
                unit = state.recurrenceUnit,
                reminderHour = state.reminderHour,
                reminderMinute = state.reminderMinute,
                remindBeforeAmount = state.remindBeforeAmount,
                remindBeforeUnit = state.remindBeforeUnit,
            )
        } else null

        val dueAtMillis = if (recurrence != null) {
            firstDueAtMillis(recurrence)
        } else {
            state.dueAtMillis
        }

        _uiState.value = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            try {
                val existing = original
                // Статус берём из справочника; если он не менялся — поля дела не трогаем.
                val resolvedStatus: Status? = when {
                    state.statusName.isBlank() -> null
                    !statusChangedFromOriginal && existing != null -> null // статус не трогаем, поля ниже не используются
                    else -> state.availableStatuses.firstOrNull { it.name.equals(state.statusName.trim(), ignoreCase = true) }
                }

                if (existing == null) {
                    val mainTask = taskRepository.createTask(
                        title = state.title.trim(),
                        group = groupName,
                        notes = state.notes.trim(),
                        recurrence = recurrence,
                        dueAtMillis = dueAtMillis,
                        createdByUid = user.uid,
                        createdByName = name,
                        statusId = resolvedStatus?.id,
                        statusName = resolvedStatus?.name ?: "",
                        statusColor = resolvedStatus?.colorHex ?: "",
                        important = state.important,
                        personal = state.personal,
                    )
                    if (state.relatedEnabled) {
                        val linkedChild = when (state.relatedMode) {
                            RelatedMode.CREATE_NEW -> createRelatedTask(state, mainTask.id, user.uid, name)
                            RelatedMode.SELECT_EXISTING -> state.selectedExistingTaskId?.let { linkExistingAsChild(mainTask.id, it) }
                        }
                        if (linkedChild != null) {
                            taskRepository.updateTask(mainTask.copy(linkedTaskId = linkedChild.id))
                        }
                    }
                } else {
                    val chainId = when {
                        recurrence == null -> null
                        existing.recurringChainId != null -> existing.recurringChainId
                        else -> existing.id
                    }
                    val updatedExisting = existing.copy(
                        title = state.title.trim(),
                        group = groupName,
                        notes = state.notes.trim(),
                        important = state.important,
                        personal = state.personal,
                        recurrence = recurrence,
                        dueAtMillis = dueAtMillis,
                        recurringChainId = chainId,
                        statusId = if (statusChangedFromOriginal) resolvedStatus?.id else existing.statusId,
                        statusName = if (statusChangedFromOriginal) (resolvedStatus?.name ?: "") else existing.statusName,
                        statusColor = if (statusChangedFromOriginal) (resolvedStatus?.colorHex ?: "") else existing.statusColor,
                    )
                    if (existing.linkedTaskId == null && state.relatedEnabled) {
                        val linkedChild = when (state.relatedMode) {
                            RelatedMode.CREATE_NEW -> createRelatedTask(state, existing.id, user.uid, name)
                            RelatedMode.SELECT_EXISTING -> state.selectedExistingTaskId?.let { linkExistingAsChild(existing.id, it) }
                        }
                        taskRepository.updateTask(
                            if (linkedChild != null) updatedExisting.copy(linkedTaskId = linkedChild.id) else updatedExisting
                        )
                    } else {
                        taskRepository.updateTask(updatedExisting)
                    }
                }
                _uiState.value = _uiState.value.copy(isLoading = false, isSaved = true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = e.message ?: "Не удалось сохранить")
            }
        }
    }

    private suspend fun createRelatedTask(state: EditTaskUiState, parentId: String, uid: String, name: String): Task =
        taskRepository.createTask(
            title = state.relatedTitle.trim(),
            group = state.relatedGroup.trim(),
            notes = "",
            recurrence = null,
            dueAtMillis = null,
            createdByUid = uid,
            createdByName = name,
            linkedTaskId = parentId,
            parentTaskId = parentId,
        )

    /** Связывает уже существующее дело как "нижнее" с делом [parentId]. */
    private suspend fun linkExistingAsChild(parentId: String, childId: String): Task? {
        val child = taskRepository.getTask(childId) ?: return null
        val updatedChild = child.copy(linkedTaskId = parentId, parentTaskId = parentId)
        taskRepository.updateTask(updatedChild)
        return updatedChild
    }

    /** Снимает связь с другим делом по обе стороны (сама пара дел не удаляется). */
    fun unlinkRelated() {
        val existing = original ?: return
        val linkedId = existing.linkedTaskId ?: return
        viewModelScope.launch {
            try {
                val updated = existing.copy(linkedTaskId = null)
                taskRepository.updateTask(updated)
                taskRepository.getTask(linkedId)?.let { taskRepository.updateTask(it.copy(linkedTaskId = null)) }
                original = updated
                _uiState.value = _uiState.value.copy(linkedTaskId = null, linkedTaskTitle = null)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = e.message ?: "Не удалось отвязать")
            }
        }
    }

    fun delete() {
        val taskId = original?.id ?: return
        viewModelScope.launch {
            try {
                taskRepository.deleteTask(taskId)
                _uiState.value = _uiState.value.copy(isDeleted = true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = e.message ?: "Не удалось удалить")
            }
        }
    }

    /** Следующее время today/tomorrow в hour:minute (для первого напоминания нового периодичного дела). */
    private fun nextOccurrenceMillis(hour: Int, minute: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }
        return calendar.timeInMillis
    }

    /**
     * Первый срок периодичного дела: ближайшее время hour:minute, сдвинутое
     * вперёд на целые интервалы повторения, пока момент напоминания
     * (срок минус "напомнить за") не окажется в будущем. Иначе при сдвиге
     * больше интервала напоминание о первом сроке было бы уже в прошлом.
     */
    private fun firstDueAtMillis(recurrence: Recurrence): Long {
        val now = System.currentTimeMillis()
        var due = nextOccurrenceMillis(recurrence.reminderHour, recurrence.reminderMinute)
        val lead = recurrence.remindBeforeMillis()
        val step = recurrenceUnitMillis(recurrence.unit, recurrence.amount)
        if (step <= 0L) return due
        while (due - lead <= now) {
            due += step
        }
        return due
    }
}
