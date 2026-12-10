package com.familytracker.app.ui.navigation

object Routes {
    const val LOGIN = "login"
    const val FEED = "feed"
    const val ARCHIVE = "archive"
    const val EDIT = "edit"
    const val EDIT_TASK_ID_ARG = "taskId"
    const val PROFILE = "profile"
    const val STATUSES = "statuses"
    const val GROUPS = "groups"
    const val DETAIL = "detail"
    const val DETAIL_TASK_ID_ARG = "taskId"

    fun editNew() = EDIT
    fun editTask(taskId: String) = "$EDIT?$EDIT_TASK_ID_ARG=$taskId"
    fun detailTask(taskId: String) = "$DETAIL/$taskId"
}
