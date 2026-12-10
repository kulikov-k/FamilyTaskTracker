package com.familytracker.app.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.familytracker.app.data.model.Task
import com.familytracker.app.data.model.reminderAtMillis

/**
 * Планирует локальные уведомления через AlarmManager на основе срока задачи
 * (dueAtMillis) и сдвига "напомнить за" из правила повторения. Работает
 * полностью на устройстве, без сервера — каждое устройство планирует
 * напоминания само при загрузке ленты.
 */
object ReminderScheduler {

    fun hasExactAlarmPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(AlarmManager::class.java)
        return manager.canScheduleExactAlarms()
    }

    fun schedule(context: Context, task: Task) {
        // Момент напоминания = срок минус "напомнить за" (0 — в момент срока).
        val remindAt = reminderAtMillis(task) ?: return
        if (remindAt <= System.currentTimeMillis()) return

        val manager = context.getSystemService(AlarmManager::class.java)
        val pendingIntent = buildPendingIntent(context, task)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, remindAt, pendingIntent)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, remindAt, pendingIntent)
            } else {
                manager.set(AlarmManager.RTC_WAKEUP, remindAt, pendingIntent)
            }
        } catch (_: SecurityException) {
            // Разрешение на точные будильники отозвали между проверкой и вызовом — просто не планируем.
        }
    }

    fun cancel(context: Context, taskId: String) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, taskId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.cancel(pendingIntent)
    }

    private fun buildPendingIntent(context: Context, task: Task): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TASK_ID, task.id)
            putExtra(ReminderReceiver.EXTRA_TITLE, task.title)
            putExtra(ReminderReceiver.EXTRA_GROUP, task.group)
            putExtra(ReminderReceiver.EXTRA_DUE_AT, task.dueAtMillis ?: 0L)
        }
        return PendingIntent.getBroadcast(
            context, task.id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
