package com.familytracker.app.data.model

import com.google.firebase.firestore.DocumentId

enum class RecurrenceUnit { DAY, WEEK, MONTH }

enum class TaskStatus { ACTIVE, DONE }

/** Длительность [amount] единиц [unit] в миллисекундах (месяц считается как 30 дней). */
fun recurrenceUnitMillis(unit: RecurrenceUnit, amount: Int): Long {
    val dayMs = 24L * 60 * 60 * 1000
    return when (unit) {
        RecurrenceUnit.DAY -> amount * dayMs
        RecurrenceUnit.WEEK -> amount * 7L * dayMs
        RecurrenceUnit.MONTH -> amount * 30L * dayMs
    }
}

/**
 * Правило повторения дела. `amount` задаётся в единицах `unit`
 * (например amount=1, unit=MONTH -> раз в месяц). Все поля var и класс
 * имеет пустой конструктор — так Firestore надёжно десериализует вложенный объект.
 *
 * `remindBeforeAmount`/`remindBeforeUnit` — за какое время до срока напомнить
 * (0 — в момент срока). В этот же момент статус "Выполнено" возвращается к
 * прежнему, чтобы дело снова попало в работу.
 */
data class Recurrence(
    var amount: Int = 1,
    var unit: RecurrenceUnit = RecurrenceUnit.DAY,
    var reminderHour: Int = 10,
    var reminderMinute: Int = 0,
    var remindBeforeAmount: Int = 0,
    var remindBeforeUnit: RecurrenceUnit = RecurrenceUnit.DAY,
) {
    constructor() : this(1, RecurrenceUnit.DAY, 10, 0, 0, RecurrenceUnit.DAY)
}

/**
 * Сдвиг "напомнить за" в миллисекундах. Функция, а не свойство класса:
 * Firestore-маппер сериализует bean-геттеры, а производные значения в
 * документе хранить незачем.
 */
fun Recurrence.remindBeforeMillis(): Long = recurrenceUnitMillis(remindBeforeUnit, remindBeforeAmount)

/**
 * Когда показать напоминание о деле: срок минус "напомнить за".
 * `null` — у дела нет срока, напоминать не о чем.
 */
fun reminderAtMillis(task: Task): Long? {
    val due = task.dueAtMillis ?: return null
    return due - (task.recurrence?.remindBeforeMillis() ?: 0L)
}


/**
 * Дело в общей ленте. При status=DONE хранится в архиве; `recurringChainId`
 * связывает все выполненные экземпляры одного периодичного дела между собой
 * (для счётчика "выполнено N раз" и истории — только для дел, созданных до
 * появления статусов).
 *
 * `statusId/statusName/statusColor` — текущий пользовательский статус дела
 * (справочник см. [Status]); денормализован на деле так же, как `group`.
 * `parentTaskId` — для "нижнего" связанного дела указывает на "верхнее":
 * при выполнении верхнего дела нижнее тоже уходит в архив, а при выполнении
 * нижнего — только оно само. `previousStatus*` хранит статус до отметки
 * "Выполнено" у периодичного дела — чтобы вернуть его при приближении
 * следующего срока (периодичные дела не архивируются, а переключают статус).
 * `acknowledged` — false только у новых дел, пока их не увидел тот, кто их
 * не создавал (блок "N создал(а) дел" в начале ленты); по умолчанию true,
 * чтобы дела, созданные до появления этого поля, не считались новыми.
 * `important` — "особо важное дело": пока флаг установлен, дело и его
 * связанное дело закреплены наверху ленты, карточка отмечена красным кружком.
 * `lastStatusChangeByUid/Name` и `statusChangeAcknowledged` — кто последним
 * поменял статус дела и принял ли это изменение автор дела: если статус
 * поменял не автор, `statusChangeAcknowledged` становится false, карточка
 * подсвечивается в ленте у автора, а смена на "Выполнено" показывается как
 * отдельное уведомление сверху ленты (как при создании нового дела).
 */
data class Task(
    @DocumentId
    var id: String = "",
    var title: String = "",
    var group: String = "",
    var notes: String = "",
    var recurrence: Recurrence? = null,
    var dueAtMillis: Long? = null,
    var status: TaskStatus = TaskStatus.ACTIVE,
    var createdBy: String = "",
    var createdByName: String = "",
    var createdAtMillis: Long = 0L,
    var completedBy: String? = null,
    var completedByName: String? = null,
    var completedAtMillis: Long? = null,
    var recurringChainId: String? = null,
    var linkedTaskId: String? = null,
    var parentTaskId: String? = null,
    var statusId: String? = null,
    var statusName: String = "",
    var statusColor: String = "",
    var previousStatusId: String? = null,
    var previousStatusName: String = "",
    var previousStatusColor: String = "",
    var acknowledged: Boolean = true,
    var important: Boolean = false,
    var personal: Boolean = false,
    var lastStatusChangeByUid: String = "",
    var lastStatusChangeByName: String = "",
    var statusChangeAcknowledged: Boolean = true,
) {
    constructor() : this(id = "")

    val isRecurring: Boolean get() = recurrence != null
    val isOverdue: Boolean
        get() = status == TaskStatus.ACTIVE && dueAtMillis != null && dueAtMillis!! < System.currentTimeMillis()
}
