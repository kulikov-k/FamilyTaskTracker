package com.familytracker.app.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.familytracker.app.data.model.Task
import com.familytracker.app.data.model.TaskStatus
import com.familytracker.app.data.remote.TaskRepository
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Перечитывает активные дела из Firestore и заново ставит будильники — нужно
 * после перезагрузки устройства. Заодно возвращает статус периодичным делам,
 * у которых уже наступил момент напоминания (иначе "Выполнено" висело бы до
 * первого открытия ленты).
 */
class RescheduleRemindersWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val snapshot = FirebaseFirestore.getInstance()
                .collection("tasks")
                .whereEqualTo("status", TaskStatus.ACTIVE.name)
                .get()
                .await()
            val activeTasks = snapshot.documents.mapNotNull { it.toObject(Task::class.java) }
            runCatching { TaskRepository().revertApproachingDoneStatuses(activeTasks) }
            activeTasks.filter { it.isRecurring }.forEach { ReminderScheduler.schedule(applicationContext, it) }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
