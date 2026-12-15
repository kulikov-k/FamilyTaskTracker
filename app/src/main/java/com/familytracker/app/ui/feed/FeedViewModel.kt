package com.familytracker.app.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.familytracker.app.data.model.Status
import com.familytracker.app.data.model.Task
import com.familytracker.app.data.model.TaskStatus
import com.familytracker.app.data.remote.AuthRepository
import com.familytracker.app.data.remote.StatusRepository
import com.familytracker.app.data.remote.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FeedUiState(
    val groupedTasks: Map<String, List<Task>> = emptyMap(),
    val allGroups: List<String> = emptyList(),
    // Выбранные группы: пустое множество — без фильтра, иначе показываем дела
    // из любой из отмеченных групп (мультивыбор в выпадающем меню).
    val groupFilters: Set<String> = emptySet(),
    val statusFilters: Set<String> = emptySet(),
    val personalOnly: Boolean = false,
    val recurringActiveTasks: List<Task> = emptyList(),
    val recurringDoneCandidates: List<Task> = emptyList(),
    val availableStatuses: List<Status> = emptyList(),
    // Дела, созданные другим пользователем и ещё не "принятые" (см. блок
    // наверху ленты) — сгруппированы по имени автора.
    val newTasksByAuthor: Map<String, List<Task>> = emptyMap(),
    // Особо важные дела (и связанные с ними) — закреплены наверху ленты,
    // пока флаг "важное" не снят. Основное дело идёт перед связанным.
    val pinnedTasks: List<Task> = emptyList(),
    // Дела, которые не я создал, но статус которым поставил на "Выполнено"
    // не я — показываются отдельным блоком наверху, как новые дела, пока их
    // не "приняли". Сгруппированы по тому, кто выполнил.
    val doneTasksByActor: Map<String, List<Task>> = emptyMap(),
    // Остальные (не "Выполнено") чужие смены статуса моих дел, ещё не
    // принятые — подсвечиваются прямо в карточке на своём обычном месте.
    val statusChangeActorByTaskId: Map<String, String> = emptyMap(),
    val errorMessage: String? = null,
)

class FeedViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val taskRepository: TaskRepository = TaskRepository(),
    private val statusRepository: StatusRepository = StatusRepository(),
) : ViewModel() {

    private val groupFilters = MutableStateFlow<Set<String>>(emptySet())
    private val statusFilters = MutableStateFlow<Set<String>>(emptySet())
    private val personalOnly = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    // Ошибки слушателя Firestore (например, "нужен индекс") иначе падают как
    // необработанное исключение в корутине и крашат приложение — здесь они
    // перехватываются и превращаются в сообщение для UI вместо пустого списка.
    private val activeTasks = taskRepository.activeTasksFlow()
        .catch { e ->
            errorMessage.value = e.message
            emit(emptyList())
        }
    private val archivedTasks = taskRepository.archivedTasksFlow().catch { emit(emptyList()) }
    private val statuses = statusRepository.statusesFlow().catch { emit(emptyList()) }
    private val activeAndArchived = combine(activeTasks, archivedTasks) { active, archived -> active to archived }
    private val groupAndStatusFilters = combine(groupFilters, statusFilters) { groups, statuses -> groups to statuses }

    val uiState: StateFlow<FeedUiState> = combine(
        activeAndArchived,
        groupAndStatusFilters,
        personalOnly,
        errorMessage,
        statuses,
    ) { (rawTasks, rawArchived), (groupSelection, statusSelection), onlyPersonal, error, statusList ->
        val myUid = authRepository.currentUser?.uid
        val tasks = rawTasks.filter { !it.personal || it.createdBy == myUid }
        val archived = rawArchived.filter { !it.personal || it.createdBy == myUid }
        val statusById = statusList.associateBy { it.id }
        fun isDoneStatus(t: Task) = statusById[t.statusId]?.isDone == true
        fun isUnacknowledgedOtherChange(t: Task) =
            !t.statusChangeAcknowledged && t.createdBy == myUid &&
                t.lastStatusChangeByUid.isNotBlank() && t.lastStatusChangeByUid != myUid

        val newTasks = tasks.filter { !it.acknowledged && it.createdBy.isNotBlank() && it.createdBy != myUid }
        val newIds = newTasks.map { it.id }.toSet()
        val afterNew = tasks.filterNot { it.id in newIds }

        // Чужая смена статуса на "Выполнено" у моего дела — отдельное
        // уведомление сверху ленты, как при создании нового дела (архивные
        // одноразовые дела уже покинули активную ленту, поэтому их приходится
        // искать и там).
        val pendingDoneActive = afterNew.filter { isUnacknowledgedOtherChange(it) && isDoneStatus(it) }
        val pendingDoneArchived = archived.filter { isUnacknowledgedOtherChange(it) }
        val doneTasksByActor = (pendingDoneActive + pendingDoneArchived)
            .groupBy { it.lastStatusChangeByName.ifBlank { "Коллега" } }
        val doneActiveIds = pendingDoneActive.map { it.id }.toSet()
        val afterDone = afterNew.filterNot { it.id in doneActiveIds }

        // Прочая (не "Выполнено") чужая смена статуса моего дела — остаётся
        // на своём месте в ленте, но подсвечивается на карточке.
        val statusChangeActorByTaskId = afterDone
            .filter { isUnacknowledgedOtherChange(it) && !isDoneStatus(it) }
            .associate { it.id to it.lastStatusChangeByName.ifBlank { "Коллега" } }

        // Особо важные дела: важное дело + его связанное (основное — первым,
        // связанное — следом, как и везде в приложении).
        val byId = afterDone.associateBy { it.id }
        val pinnedOrdered = mutableListOf<Task>()
        val pinnedIds = mutableSetOf<String>()
        afterDone.filter { it.important }
            .sortedWith(compareByDescending<Task> { it.isOverdue }.thenBy { it.dueAtMillis ?: Long.MAX_VALUE })
            .forEach { important ->
                if (important.id in pinnedIds) return@forEach
                val isLower = important.parentTaskId != null
                val partner = if (isLower) byId[important.parentTaskId] else important.linkedTaskId?.let { byId[it] }
                if (isLower && partner != null) {
                    if (partner.id !in pinnedIds) {
                        pinnedOrdered.add(partner)
                        pinnedIds.add(partner.id)
                    }
                    pinnedOrdered.add(important)
                    pinnedIds.add(important.id)
                } else {
                    pinnedOrdered.add(important)
                    pinnedIds.add(important.id)
                    if (partner != null && partner.id !in pinnedIds) {
                        pinnedOrdered.add(partner)
                        pinnedIds.add(partner.id)
                    }
                }
            }
        val restTasks = afterDone.filterNot { it.id in pinnedIds }

        val includeDoneFromArchive = statusSelection.any { statusById[it]?.isDone == true }
        val pool = if (includeDoneFromArchive) restTasks + archived else restTasks

        val filtered = pool.filter { task ->
            (groupSelection.isEmpty() || task.group in groupSelection) &&
                (statusSelection.isEmpty() || task.statusId in statusSelection || (includeDoneFromArchive && task.status == TaskStatus.DONE)) &&
                (!onlyPersonal || task.personal)
        }
        val sorted = filtered.sortedWith(
            compareByDescending<Task> { it.isOverdue }.thenBy { it.dueAtMillis ?: Long.MAX_VALUE }
        )
        FeedUiState(
            groupedTasks = sorted.groupBy { it.group.ifBlank { "Без группы" } },
            allGroups = tasks.map { it.group }.filter { it.isNotBlank() }.distinct().sorted(),
            groupFilters = groupSelection,
            statusFilters = statusSelection,
            personalOnly = onlyPersonal,
            recurringActiveTasks = tasks.filter { it.isRecurring },
            recurringDoneCandidates = (tasks + archived).filter { it.isRecurring && it.previousStatusId != null },
            availableStatuses = statusList,
            newTasksByAuthor = newTasks.groupBy { it.createdByName.ifBlank { "Коллега" } },
            pinnedTasks = pinnedOrdered,
            doneTasksByActor = doneTasksByActor,
            statusChangeActorByTaskId = statusChangeActorByTaskId,
            errorMessage = error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FeedUiState())

    init {
        viewModelScope.launch { runCatching { statusRepository.ensureDoneStatus() } }
        // Периодичные дела со статусом "Выполнено": при приближении следующего
        // срока статус автоматически возвращается к прежнему (локально, при
        // каждом открытии ленты — как и остальные напоминания в приложении).
        viewModelScope.launch {
            uiState.collect { state ->
                if (state.recurringDoneCandidates.isNotEmpty()) {
                    runCatching { taskRepository.revertApproachingDoneStatuses(state.recurringDoneCandidates) }
                }
            }
        }
    }

    /** Отметить/снять группу в мультифильтре (пустое множество = без фильтра). */
    fun toggleGroupFilter(group: String) {
        groupFilters.value = groupFilters.value.let { current ->
            if (group in current) current - group else current + group
        }
    }

    fun clearGroupFilters() {
        groupFilters.value = emptySet()
    }

    /** Отметить/снять статус в мультифильтре (пустое множество = без фильтра). */
    fun toggleStatusFilter(statusId: String) {
        statusFilters.value = statusFilters.value.let { current ->
            if (statusId in current) current - statusId else current + statusId
        }
    }

    fun clearStatusFilters() {
        statusFilters.value = emptySet()
    }

    fun togglePersonalOnly() {
        personalOnly.value = !personalOnly.value
    }

    fun setStatus(task: Task, status: Status) {
        viewModelScope.launch {
            val uid = authRepository.currentUser?.uid ?: return@launch
            val name = authRepository.displayName(authRepository.currentUser)
            taskRepository.setStatus(task, status, uid, name)
        }
    }

    fun acknowledgeTask(task: Task) {
        viewModelScope.launch { runCatching { taskRepository.acknowledgeTask(task.id) } }
    }

    fun acknowledgeAll(tasks: List<Task>) {
        viewModelScope.launch {
            tasks.forEach { task -> runCatching { taskRepository.acknowledgeTask(task.id) } }
        }
    }

    fun acknowledgeStatusChange(task: Task) {
        viewModelScope.launch { runCatching { taskRepository.acknowledgeStatusChange(task.id) } }
    }

    fun acknowledgeAllStatusChanges(tasks: List<Task>) {
        viewModelScope.launch {
            tasks.forEach { task -> runCatching { taskRepository.acknowledgeStatusChange(task.id) } }
        }
    }

    fun signOut() {
        authRepository.signOut()
    }
}
