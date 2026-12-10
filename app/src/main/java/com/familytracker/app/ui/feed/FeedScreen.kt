package com.familytracker.app.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familytracker.app.data.model.Status
import com.familytracker.app.reminders.ReminderScheduler
import com.familytracker.app.ui.common.FirestoreErrorBanner

/** Русское словоизменение для "N дело/дела/дел". */
private fun taskCountLabel(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> "дел"
        mod10 == 1 -> "дело"
        mod10 in 2..4 -> "дела"
        else -> "дел"
    }
    return "$count $word"
}

/**
 * Выпадающий мультифильтр по группам: в кнопке-триггере подпись со счётчиком
 * отмеченных групп, в меню — чекбоксы по каждой группе и пункт «Сбросить».
 */
@Composable
private fun GroupFilterDropdown(
    groups: List<String>,
    selectedGroups: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = when (selectedGroups.size) {
        0 -> "Все группы"
        1 -> selectedGroups.first()
        else -> "Группы (${selectedGroups.size})"
    }

    Box {
        FilterChip(
            selected = selectedGroups.isNotEmpty(),
            onClick = { expanded = true },
            label = {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Выбрать группы",
                )
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 200.dp, max = 320.dp),
        ) {
            groups.forEach { group ->
                DropdownMenuItem(
                    text = { Text(group, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { onToggle(group) },
                    leadingIcon = {
                        Checkbox(
                            checked = group in selectedGroups,
                            onCheckedChange = null,
                        )
                    },
                )
            }
            if (selectedGroups.isNotEmpty()) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Сбросить") },
                    onClick = { onClear() },
                )
            }
        }
    }
}

/**
 * Выпадающий мультифильтр по статусам (включая «Выполнено» из архива).
 */
@Composable
private fun StatusFilterDropdown(
    statuses: List<Status>,
    selectedStatusIds: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedNames = statuses.filter { it.id in selectedStatusIds }.map { it.name }
    val label = when (selectedNames.size) {
        0 -> "Все статусы"
        1 -> selectedNames.first()
        else -> "Статусы (${selectedNames.size})"
    }

    Box {
        FilterChip(
            selected = selectedStatusIds.isNotEmpty(),
            onClick = { expanded = true },
            label = {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Выбрать статусы",
                )
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 200.dp, max = 320.dp),
        ) {
            statuses.forEach { status ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(parseStatusColor(status.colorHex)),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(status.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    onClick = { onToggle(status.id) },
                    leadingIcon = {
                        Checkbox(
                            checked = status.id in selectedStatusIds,
                            onCheckedChange = null,
                        )
                    },
                )
            }
            if (selectedStatusIds.isNotEmpty()) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Сбросить") },
                    onClick = { onClear() },
                )
            }
        }
    }
}

@Composable
fun FeedScreen(
    onOpenTask: (String) -> Unit,
    onEditTask: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FeedViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Переносим напоминания периодичных дел в AlarmManager: при изменении
    // активного списка (новое дело, выполнение -> пересоздание, удаление)
    // выставляем будильники заново и снимаем те, которых больше нет.
    val scheduledIds = remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(state.recurringActiveTasks) {
        val currentIds = state.recurringActiveTasks.map { it.id }.toSet()
        (scheduledIds.value - currentIds).forEach { ReminderScheduler.cancel(context, it) }
        state.recurringActiveTasks.forEach { ReminderScheduler.schedule(context, it) }
        scheduledIds.value = currentIds
    }

    var showExactAlarmBanner by remember { mutableStateOf(false) }
    LaunchedEffect(state.recurringActiveTasks.isNotEmpty()) {
        showExactAlarmBanner = state.recurringActiveTasks.isNotEmpty() && !ReminderScheduler.hasExactAlarmPermission(context)
    }

    Column(modifier = modifier.fillMaxSize()) {
        state.errorMessage?.let { FirestoreErrorBanner(message = it) }
        if (showExactAlarmBanner) {
            Card(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "Чтобы напоминания приходили точно в срок, разрешите приложению точные будильники.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
                            )
                        }
                        showExactAlarmBanner = false
                    }) { Text("Открыть настройки") }
                }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.allGroups.isNotEmpty()) {
                item(key = "group_filter_menu") {
                    GroupFilterDropdown(
                        groups = state.allGroups,
                        selectedGroups = state.groupFilters,
                        onToggle = viewModel::toggleGroupFilter,
                        onClear = viewModel::clearGroupFilters,
                    )
                }
            }
            if (state.availableStatuses.isNotEmpty()) {
                item(key = "status_filter_menu") {
                    StatusFilterDropdown(
                        statuses = state.availableStatuses,
                        selectedStatusIds = state.statusFilters,
                        onToggle = viewModel::toggleStatusFilter,
                        onClear = viewModel::clearStatusFilters,
                    )
                }
            }
            item(key = "personal_filter_chip") {
                FilterChip(
                    selected = state.personalOnly,
                    onClick = viewModel::togglePersonalOnly,
                    label = { Text("Личные") },
                )
            }
        }

        if (state.groupedTasks.isEmpty() && state.newTasksByAuthor.isEmpty() &&
            state.pinnedTasks.isEmpty() && state.doneTasksByActor.isEmpty()
        ) {
            Text(
                text = "Дел пока нет — добавьте первое кнопкой «+»",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            val listState = rememberLazyListState()
            LaunchedEffect(state.newTasksByAuthor.keys, state.doneTasksByActor.keys) {
                if (state.newTasksByAuthor.isNotEmpty() || state.doneTasksByActor.isNotEmpty()) {
                    listState.animateScrollToItem(0)
                }
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 4.dp),
            ) {
                state.newTasksByAuthor.forEach { (author, newTasks) ->
                    item(key = "new_$author") {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "$author создал(а) ${taskCountLabel(newTasks.size)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { viewModel.acknowledgeAll(newTasks) }) { Text("Принять всё") }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                newTasks.forEach { task ->
                                    TaskCard(
                                        task = task,
                                        availableStatuses = state.availableStatuses,
                                        onStatusChange = { status -> viewModel.setStatus(task, status) },
                                        onClick = {
                                            viewModel.acknowledgeTask(task)
                                            onOpenTask(task.id)
                                        },
                                        onLongClick = {
                                            viewModel.acknowledgeTask(task)
                                            onEditTask(task.id)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                state.doneTasksByActor.forEach { (actor, doneTasks) ->
                    item(key = "done_$actor") {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "$actor выполнил(а) ${taskCountLabel(doneTasks.size)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { viewModel.acknowledgeAllStatusChanges(doneTasks) }) { Text("Принять всё") }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                doneTasks.forEach { task ->
                                    TaskCard(
                                        task = task,
                                        availableStatuses = state.availableStatuses,
                                        onStatusChange = { status -> viewModel.setStatus(task, status) },
                                        onClick = {
                                            viewModel.acknowledgeStatusChange(task)
                                            onOpenTask(task.id)
                                        },
                                        onLongClick = {
                                            viewModel.acknowledgeStatusChange(task)
                                            onEditTask(task.id)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                if (state.pinnedTasks.isNotEmpty()) {
                    item(key = "pinned_header") {
                        Text(
                            text = "Особо важные дела",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                        )
                    }
                    items(state.pinnedTasks, key = { "pinned_${it.id}" }) { task ->
                        val changedBy = state.statusChangeActorByTaskId[task.id]
                        TaskCard(
                            task = task,
                            availableStatuses = state.availableStatuses,
                            onStatusChange = { status -> viewModel.setStatus(task, status) },
                            onClick = {
                                if (changedBy != null) viewModel.acknowledgeStatusChange(task)
                                onOpenTask(task.id)
                            },
                            onLongClick = {
                                if (changedBy != null) viewModel.acknowledgeStatusChange(task)
                                onEditTask(task.id)
                            },
                            statusChangedByName = changedBy,
                        )
                    }
                }
                state.groupedTasks.forEach { (group, tasks) ->
                    item {
                        Text(
                            text = group,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                        )
                    }
                    items(tasks, key = { it.id }) { task ->
                        val changedBy = state.statusChangeActorByTaskId[task.id]
                        TaskCard(
                            task = task,
                            availableStatuses = state.availableStatuses,
                            onStatusChange = { status -> viewModel.setStatus(task, status) },
                            onClick = {
                                if (changedBy != null) viewModel.acknowledgeStatusChange(task)
                                onOpenTask(task.id)
                            },
                            onLongClick = {
                                if (changedBy != null) viewModel.acknowledgeStatusChange(task)
                                onEditTask(task.id)
                            },
                            statusChangedByName = changedBy,
                        )
                    }
                }
            }
        }
    }
}
