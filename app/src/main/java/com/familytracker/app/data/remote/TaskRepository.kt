package com.familytracker.app.data.remote

import com.familytracker.app.data.model.Recurrence
import com.familytracker.app.data.model.Status
import com.familytracker.app.data.model.Task
import com.familytracker.app.data.model.TaskStatus
import com.familytracker.app.data.model.recurrenceUnitMillis
import com.familytracker.app.data.model.reminderAtMillis
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Доступ к общей коллекции "tasks" в Firestore. Коллекция плоская и общая для
 * обоих пользователей — отдельного понятия "семьи"/приглашений нет, доступ
 * ограничен двумя аккаунтами, которые заводятся вручную в консоли Firebase.
 */
class TaskRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    private val tasks = db.collection("tasks")

    fun activeTasksFlow(): Flow<List<Task>> = queryFlow(
        tasks.whereEqualTo("status", TaskStatus.ACTIVE.name)
            .orderBy("dueAtMillis", Query.Direction.ASCENDING)
    )

    fun archivedTasksFlow(): Flow<List<Task>> = queryFlow(
        tasks.whereEqualTo("status", TaskStatus.DONE.name)
            .orderBy("completedAtMillis", Query.Direction.DESCENDING)
    )

    private fun queryFlow(query: Query): Flow<List<Task>> = callbackFlow {
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val items = snapshot?.documents?.mapNotNull { it.toObject(Task::class.java) } ?: emptyList()
            trySend(items)
        }
        awaitClose { registration.remove() }
    }

    suspend fun createTask(
        title: String,
        group: String,
        notes: String,
        recurrence: Recurrence?,
        dueAtMillis: Long?,
        createdByUid: String,
        createdByName: String,
        linkedTaskId: String? = null,
        parentTaskId: String? = null,
        statusId: String? = null,
        statusName: String = "",
        statusColor: String = "",
        important: Boolean = false,
        personal: Boolean = false,
    ): Task {
        val id = UUID.randomUUID().toString()
        val task = Task(
            id = id,
            title = title,
            group = group,
            notes = notes,
            recurrence = recurrence,
            dueAtMillis = dueAtMillis,
            status = TaskStatus.ACTIVE,
            createdBy = createdByUid,
            createdByName = createdByName,
            createdAtMillis = System.currentTimeMillis(),
            recurringChainId = if (recurrence != null) id else null,
            linkedTaskId = linkedTaskId,
            parentTaskId = parentTaskId,
            statusId = statusId,
            statusName = statusName,
            statusColor = statusColor,
            acknowledged = false,
            important = important,
            personal = personal,
        )
        tasks.document(id).set(task).await()
        return task
    }

    suspend fun updateTask(task: Task) {
        tasks.document(task.id).set(task).await()
    }

    suspend fun getTask(taskId: String): Task? {
        val snapshot = tasks.document(taskId).get().await()
        return snapshot.toObject(Task::class.java)
    }

    /** Разовый (не realtime) снимок групп, которые реально стоят у дел — для переноса в справочник групп. */
    suspend fun distinctGroups(): List<String> {
        val snapshot = tasks.get().await()
        return snapshot.documents
            .mapNotNull { it.toObject(Task::class.java)?.group }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    /** Сколько дел (активных и архивных) сейчас использует группу — чтобы не удалить используемую группу. */
    suspend fun countTasksInGroup(groupName: String): Int {
        val snapshot = tasks.whereEqualTo("group", groupName).get().await()
        return snapshot.size()
    }

    suspend fun deleteTask(taskId: String) {
        tasks.document(taskId).delete().await()
    }

    /** Помечает дело увиденным/принятым (снимает его из блока "новые дела" в ленте). */
    suspend fun acknowledgeTask(taskId: String) {
        tasks.document(taskId).update("acknowledged", true).await()
    }

    /** Активные дела без уже установленной связи — кандидаты для "Связать с существующим делом". */
    suspend fun listLinkableTasks(excludeTaskId: String?): List<Task> {
        val snapshot = tasks.whereEqualTo("status", TaskStatus.ACTIVE.name).get().await()
        return snapshot.documents.mapNotNull { it.toObject(Task::class.java) }
            .filter { it.linkedTaskId == null && it.id != excludeTaskId }
            .sortedBy { it.title }
    }

    /**
     * Назначает делу статус. Для обычного статуса — просто обновляет поле.
     * Для статуса "Выполнено" (priority == 0):
     * - периодичное дело не архивируется: тот же документ получает статус
     *   "Выполнено", запоминает прежний статус (чтобы вернуть его позже) и
     *   сразу считает следующий срок;
     * - разовое дело уходит в архив, и если это "верхнее" дело (у него нет
     *   parentTaskId) — все его "нижние" связанные дела архивируются вместе
     *   с ним. Если выполняется само "нижнее" дело — архивируется только оно.
     */
    /** Кто/принят ли последний изменивший статус дела — не считая автора самого дела. */
    private fun statusChangeFields(task: Task, actingUid: String, actingName: String): Triple<String, String, Boolean> {
        val isOther = task.createdBy.isNotBlank() && actingUid != task.createdBy
        return if (isOther) Triple(actingUid, actingName, false) else Triple("", "", true)
    }

    suspend fun setStatus(task: Task, newStatus: Status, actingUid: String, actingName: String) {
        val (changeByUid, changeByName, changeAck) = statusChangeFields(task, actingUid, actingName)

        if (!newStatus.isDone) {
            tasks.document(task.id).set(
                task.copy(
                    statusId = newStatus.id,
                    statusName = newStatus.name,
                    statusColor = newStatus.colorHex,
                    lastStatusChangeByUid = changeByUid,
                    lastStatusChangeByName = changeByName,
                    statusChangeAcknowledged = changeAck,
                )
            ).await()
            return
        }

        val now = System.currentTimeMillis()
        val recurrence = task.recurrence
        if (recurrence != null) {
            tasks.document(task.id).set(
                task.copy(
                    status = TaskStatus.DONE,
                    statusId = newStatus.id,
                    statusName = newStatus.name,
                    statusColor = newStatus.colorHex,
                    previousStatusId = task.statusId,
                    previousStatusName = task.statusName,
                    previousStatusColor = task.statusColor,
                    dueAtMillis = nextDueAtMillis(now, recurrence),
                    completedBy = actingUid,
                    completedByName = actingName,
                    completedAtMillis = now,
                    lastStatusChangeByUid = changeByUid,
                    lastStatusChangeByName = changeByName,
                    statusChangeAcknowledged = changeAck,
                )
            ).await()
            return
        }

        tasks.document(task.id).set(
            task.copy(
                status = TaskStatus.DONE,
                statusId = newStatus.id,
                statusName = newStatus.name,
                statusColor = newStatus.colorHex,
                completedBy = actingUid,
                completedByName = actingName,
                completedAtMillis = now,
                lastStatusChangeByUid = changeByUid,
                lastStatusChangeByName = changeByName,
                statusChangeAcknowledged = changeAck,
            )
        ).await()

        if (task.parentTaskId == null) {
            val children = tasks.whereEqualTo("parentTaskId", task.id).get().await()
                .documents.mapNotNull { it.toObject(Task::class.java) }
                .filter { it.status == TaskStatus.ACTIVE }
            children.forEach { child ->
                val (childByUid, childByName, childAck) = statusChangeFields(child, actingUid, actingName)
                tasks.document(child.id).set(
                    child.copy(
                        status = TaskStatus.DONE,
                        statusId = newStatus.id,
                        statusName = newStatus.name,
                        statusColor = newStatus.colorHex,
                        completedBy = actingUid,
                        completedByName = actingName,
                        completedAtMillis = now,
                        lastStatusChangeByUid = childByUid,
                        lastStatusChangeByName = childByName,
                        statusChangeAcknowledged = childAck,
                    )
                ).await()
            }
        }
    }

    /** Автор дела принял чужое изменение статуса — снимает подсветку/уведомление. */
    suspend fun acknowledgeStatusChange(taskId: String) {
        tasks.document(taskId).update("statusChangeAcknowledged", true).await()
    }

    /** Возвращает архивное дело в активную ленту без статуса (как только созданное). */
    suspend fun restoreFromArchive(task: Task) {
        tasks.document(task.id).set(
            task.copy(
                status = TaskStatus.ACTIVE,
                statusId = null,
                statusName = "",
                statusColor = "",
                completedBy = null,
                completedByName = null,
                completedAtMillis = null,
                previousStatusId = null,
                previousStatusName = "",
                previousStatusColor = "",
                lastStatusChangeByUid = "",
                lastStatusChangeByName = "",
                statusChangeAcknowledged = true,
            )
        ).await()
    }

    /** Возвращает периодичному делу статус, который был до отметки "Выполнено", и возвращает его из архива в активную ленту. */
    suspend fun revertDoneStatus(task: Task) {
        tasks.document(task.id).set(
            task.copy(
                status = TaskStatus.ACTIVE,
                statusId = task.previousStatusId,
                statusName = task.previousStatusName,
                statusColor = task.previousStatusColor,
                previousStatusId = null,
                previousStatusName = "",
                previousStatusColor = "",
                completedBy = null,
                completedByName = null,
                completedAtMillis = null,
            )
        ).await()
    }

    /**
     * У периодичных дел со статусом "Выполнено" — как только наступает момент
     * напоминания (срок минус "напомнить за" из правила повторения), снимает
     * "Выполнено" и возвращает прежний статус (например "План"), чтобы дело
     * снова попало в работу. Вызывается при каждой загрузке активной ленты и
     * после перезагрузки устройства (локально, без сервера).
     */
    suspend fun revertApproachingDoneStatuses(candidates: List<Task>) {
        val now = System.currentTimeMillis()
        candidates
            .filter { it.isRecurring && it.previousStatusId != null }
            .filter { task ->
                val remindAt = reminderAtMillis(task)
                remindAt != null && remindAt <= now
            }
            .forEach { revertDoneStatus(it) }
    }

    private fun nextDueAtMillis(fromMillis: Long, recurrence: Recurrence): Long =
        fromMillis + recurrenceIntervalMillis(recurrence)

    private fun recurrenceIntervalMillis(recurrence: Recurrence): Long =
        recurrenceUnitMillis(recurrence.unit, recurrence.amount)

    /** Сколько раз выполнено периодичное дело (для счётчика в архиве). */
    suspend fun countCompletedInChain(chainId: String): Int {
        val snapshot = tasks
            .whereEqualTo("recurringChainId", chainId)
            .whereEqualTo("status", TaskStatus.DONE.name)
            .get()
            .await()
        return snapshot.size()
    }
}
