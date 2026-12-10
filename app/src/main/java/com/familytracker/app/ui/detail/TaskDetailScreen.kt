package com.familytracker.app.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familytracker.app.data.model.Status
import com.familytracker.app.data.model.Task
import com.familytracker.app.data.model.TaskStatus
import com.familytracker.app.ui.common.FirestoreErrorBanner
import com.familytracker.app.ui.feed.parseStatusColor
import com.familytracker.app.ui.feed.recurrenceLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale("ru"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailScreen(
    taskId: String,
    onBack: () -> Unit,
    onEditTask: (String) -> Unit,
    viewModel: TaskDetailViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(taskId) { viewModel.load(taskId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Дело") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            when {
                state.error != null -> FirestoreErrorBanner(message = state.error!!)
                state.isLoading -> Text("Загрузка…", style = MaterialTheme.typography.bodyMedium)
                else -> state.chain.forEachIndexed { index, task ->
                    TaskDetailCard(
                        task = task,
                        availableStatuses = state.availableStatuses,
                        highlighted = task.id == state.mainTaskId,
                        onStatusChange = { status -> viewModel.setStatus(task, status) },
                        onLongClick = { onEditTask(task.id) },
                    )
                    if (index != state.chain.lastIndex) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "связано с делом ниже",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskDetailCard(
    task: Task,
    availableStatuses: List<Status>,
    highlighted: Boolean,
    onStatusChange: (Status) -> Unit,
    onLongClick: () -> Unit,
) {
    val liveStatus = availableStatuses.firstOrNull { it.id == task.statusId }
    val displayName = liveStatus?.name ?: task.statusName
    val displayColorHex = liveStatus?.colorHex ?: task.statusColor
    val statusColor = if (displayName.isNotBlank()) parseStatusColor(displayColorHex) else null
    val border = when {
        statusColor != null -> BorderStroke(2.dp, statusColor)
        highlighted -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        else -> null
    }
    var statusMenuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = onLongClick),
        border = border,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = task.title, style = MaterialTheme.typography.titleMedium)
            if (task.group.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = task.group,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (displayName.isNotBlank() || availableStatuses.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .then(
                                if (availableStatuses.isNotEmpty()) {
                                    Modifier.clickable { statusMenuExpanded = true }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(vertical = 4.dp),
                    ) {
                        if (displayName.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(parseStatusColor(displayColorHex)),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = displayName, style = MaterialTheme.typography.labelMedium)
                        } else {
                            Text(
                                text = "Без статуса",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (availableStatuses.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Сменить статус",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = statusMenuExpanded,
                        onDismissRequest = { statusMenuExpanded = false },
                    ) {
                        availableStatuses.forEach { status ->
                            DropdownMenuItem(
                                text = { Text(status.name) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(parseStatusColor(status.colorHex)),
                                    )
                                },
                                onClick = {
                                    statusMenuExpanded = false
                                    onStatusChange(status)
                                },
                            )
                        }
                    }
                }
            }

            val infoParts = mutableListOf<String>()
            recurrenceLabel(task)?.let { infoParts.add("повтор $it") }
            task.dueAtMillis?.let { infoParts.add("срок до ${dateFormat.format(Date(it))}") }
            if (infoParts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = infoParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (task.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (task.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = task.notes, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(modifier = Modifier.height(8.dp))
            val footerParts = mutableListOf<String>()
            if (task.createdByName.isNotBlank()) footerParts.add("добавил: ${task.createdByName}")
            if (task.status == TaskStatus.DONE && !task.completedByName.isNullOrBlank()) {
                footerParts.add("выполнил: ${task.completedByName}")
            }
            if (footerParts.isNotEmpty()) {
                Text(
                    text = footerParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
