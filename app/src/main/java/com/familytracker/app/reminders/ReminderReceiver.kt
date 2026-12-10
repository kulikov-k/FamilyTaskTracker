package com.familytracker.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: ""
        val group = intent.getStringExtra(EXTRA_GROUP) ?: ""
        val dueAtMillis = intent.getLongExtra(EXTRA_DUE_AT, 0L).takeIf { it > 0L }
        NotificationHelper.showReminder(context, taskId, title, group, dueAtMillis)
    }

    companion object {
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_GROUP = "group"
        const val EXTRA_DUE_AT = "due_at"
    }
}
