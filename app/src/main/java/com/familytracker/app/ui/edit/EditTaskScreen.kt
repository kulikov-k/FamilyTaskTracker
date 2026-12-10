package com.familytracker.app.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familytracker.app.data.model.RecurrenceUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun unitLabel(unit: RecurrenceUnit): String = when (unit) {
    RecurrenceUnit.DAY -> "дней"
    RecurrenceUnit.WEEK -> "недель"
    RecurrenceUnit.MONTH -> "месяцев"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTaskScreen(
    taskId: String?,
    onDone: () -> Unit,
    viewModel: EditTaskViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(taskId) { viewModel.load(taskId) }
    LaunchedEffect(state.isSaved, state.isDeleted) {
        if (state.isSaved || state.isDeleted) onDone()
    }

    var showTimeDialog by remember { mutableStateOf(false) }
    var showDateDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditing) "Редактирование дела" else "Новое дело") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { innerPadding ->
    Column(
        modifier = Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        OutlinedTextField(
            value = state.title,
            onValueChange = viewModel::setTitle,
            label = { Text("Название") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))

        DictionaryDropdown(
            label = "Группа",
            emptyText = "Без группы",
            selectedName = state.group,
            options = state.availableGroups.map { it.name },
            onSelect = viewModel::setGroup,
            hint = if (state.availableGroups.isEmpty()) "Справочник групп пуст — добавьте группы в меню «Группы»" else null,
        )
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = state.notes,
            onValueChange = viewModel::setNotes,
            label = { Text("Заметка (необязательно)") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(16.dp))

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color.Red),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Особо важное дело", modifier = Modifier.weight(1f))
            Switch(checked = state.important, onCheckedChange = viewModel::setImportant)
        }
        if (state.important) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Пока флаг установлен, дело и связанное с ним дело закреплены наверху ленты",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(text = "Личное дело", modifier = Modifier.weight(1f))
            Switch(checked = state.personal, onCheckedChange = viewModel::setPersonal)
        }
        if (state.personal) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Видно только вам, второй пользователь его не увидит",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(16.dp))

        DictionaryDropdown(
            label = "Статус",
            emptyText = "Без статуса",
            selectedName = state.statusName,
            options = state.availableStatuses.map { it.name },
            onSelect = viewModel::setStatusName,
            hint = if (state.availableStatuses.isEmpty()) "Справочник статусов пуст — добавьте статусы в меню «Статусы»" else null,
        )
        Spacer(modifier = Modifier.height(16.dp))

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(text = "Периодичное дело", modifier = Modifier.weight(1f))
            Switch(checked = state.isRecurring, onCheckedChange = viewModel::setRecurring)
        }

        if (state.isRecurring) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Раз в")
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedTextField(
                    value = state.recurrenceAmount.toString(),
                    onValueChange = { text -> text.toIntOrNull()?.let(viewModel::setRecurrenceAmount) },
                    modifier = Modifier.width(52.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(modifier = Modifier.width(8.dp))
                RecurrenceUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = state.recurrenceUnit == unit,
                        onClick = { viewModel.setRecurrenceUnit(unit) },
                        label = { Text(unitLabel(unit)) },
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = { showTimeDialog = true }) {
                Text("Время напоминания: %02d:%02d".format(state.reminderHour, state.reminderMinute))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Напомнить заранее",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                Text("Напомнить за")
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedTextField(
                    value = state.remindBeforeAmount.toString(),
                    onValueChange = { text -> text.toIntOrNull()?.let(viewModel::setRemindBeforeAmount) },
                    modifier = Modifier.width(52.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(modifier = Modifier.width(8.dp))
                RecurrenceUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = state.remindBeforeUnit == unit,
                        onClick = { viewModel.setRemindBeforeUnit(unit) },
                        label = { Text(unitLabel(unit)) },
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Напоминание уйдёт за указанное время до срока, и в этот же момент статус " +
                    "«Выполнено» вернётся к прежнему (например, «План») — дело снова попадёт в работу. " +
                    "0 — напомнить в момент срока.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            val dateLabel = state.dueAtMillis?.let {
                SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(it))
            } ?: "Без срока"
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                OutlinedButton(onClick = { showDateDialog = true }) { Text("Срок: $dateLabel") }
                if (state.dueAtMillis != null) {
                    TextButton(onClick = { viewModel.setDueDate(null) }) { Text("Убрать срок") }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (state.linkedTaskId != null) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Связано с делом «${state.linkedTaskTitle ?: "…"}»",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = viewModel::unlinkRelated) { Text("Отвязать") }
            }
        } else {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    text = "Добавить связанное дело",
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = state.relatedEnabled, onCheckedChange = viewModel::setRelatedEnabled)
            }
            if (state.relatedEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.relatedMode == RelatedMode.CREATE_NEW,
                        onClick = { viewModel.setRelatedMode(RelatedMode.CREATE_NEW) },
                        label = { Text("Новое дело") },
                    )
                    FilterChip(
                        selected = state.relatedMode == RelatedMode.SELECT_EXISTING,
                        onClick = { viewModel.setRelatedMode(RelatedMode.SELECT_EXISTING) },
                        label = { Text("Существующее дело") },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (state.relatedMode == RelatedMode.CREATE_NEW) {
                    Text(
                        text = "Например: «Заменить лампочки в зале» → связанное «Купить лампочки в зал»",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.relatedTitle,
                        onValueChange = viewModel::setRelatedTitle,
                        label = { Text("Название связанного дела") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DictionaryDropdown(
                        label = "Группа связанного дела",
                        emptyText = "Без группы",
                        selectedName = state.relatedGroup,
                        options = state.availableGroups.map { it.name },
                        onSelect = viewModel::setRelatedGroup,
                    )
                } else {
                    OutlinedTextField(
                        value = state.relatedSearchQuery,
                        onValueChange = viewModel::setRelatedSearchQuery,
                        label = { Text("Поиск дела") },
                        placeholder = { Text("Начните вводить название") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val filtered = state.linkableTasks.filter {
                        state.relatedSearchQuery.isBlank() || it.title.contains(state.relatedSearchQuery.trim(), ignoreCase = true)
                    }
                    if (filtered.isEmpty()) {
                        Text(
                            text = "Подходящих дел не нашлось",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            filtered.forEach { candidate ->
                                val isSelected = state.selectedExistingTaskId == candidate.id
                                Row(
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectExistingTask(candidate.id) }
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                        )
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(candidate.title, style = MaterialTheme.typography.bodyMedium)
                                        if (candidate.group.isNotBlank()) {
                                            Text(
                                                candidate.group,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        state.error?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = it, color = MaterialTheme.colorScheme.error)
        }

        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = viewModel::save, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.isEditing) "Сохранить" else "Добавить дело")
        }
        if (state.isEditing) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = viewModel::delete, modifier = Modifier.fillMaxWidth()) {
                Text("Удалить дело")
            }
        }
    }
    }

    if (showTimeDialog) {
        val timeState = rememberTimePickerState(initialHour = state.reminderHour, initialMinute = state.reminderMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setReminderTime(timeState.hour, timeState.minute)
                    showTimeDialog = false
                }) { Text("ОК") }
            },
            dismissButton = { TextButton(onClick = { showTimeDialog = false }) { Text("Отмена") } },
            text = { TimePicker(state = timeState) },
        )
    }

    if (showDateDialog) {
        val datePickerState: DatePickerState = rememberDatePickerState(initialSelectedDateMillis = state.dueAtMillis)
        AlertDialog(
            onDismissRequest = { showDateDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setDueDate(datePickerState.selectedDateMillis)
                    showDateDialog = false
                }) { Text("ОК") }
            },
            dismissButton = { TextButton(onClick = { showDateDialog = false }) { Text("Отмена") } },
            text = { DatePicker(state = datePickerState) },
        )
    }
}

/**
 * Выбор значения из справочника (группы/статусы): выпадающий список без
 * свободного ввода. Пустой выбор ([emptyText]) сбрасывает значение в "".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DictionaryDropdown(
    label: String,
    emptyText: String,
    selectedName: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    hint: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val shownValue = selectedName.ifBlank { emptyText }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = shownValue,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(emptyText) },
                onClick = {
                    onSelect("")
                    expanded = false
                },
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
    hint?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

