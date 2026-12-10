package com.familytracker.app.ui.feed

import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.familytracker.app.data.model.RecurrenceUnit
import com.familytracker.app.data.model.Status
import com.familytracker.app.data.model.Task
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale("ru"))

fun recurrenceLabel(task: Task): String? {
    val recurrence = task.recurrence ?: return null
    val unitLabel = when (recurrence.unit) {
        RecurrenceUnit.DAY -> if (recurrence.amount == 1) "день" else "дней"
        RecurrenceUnit.WEEK -> if (recurrence.amount == 1) "неделю" else "недель"
        RecurrenceUnit.MONTH -> if (recurrence.amount == 1) "месяц" else "месяцев"
    }
    return if (recurrence.amount == 1) "раз в $unitLabel" else "раз в ${recurrence.amount} $unitLabel"
}

fun parseStatusColor(hex: String): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(Color.Gray)

@Composable
private fun StatusDot(colorHex: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(parseStatusColor(colorHex)),
    )
}

@Composable
private fun StatusBadge(
    displayName: String,
    displayColorHex: String,
    availableStatuses: List<Status>,
    onStatusChange: (Status) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .clickable { expanded = true }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            if (displayName.isNotBlank()) {
                StatusDot(displayColorHex)
                Spacer(modifier = Modifier.size(6.dp))
                Text(text = displayName, style = MaterialTheme.typography.labelMedium)
            } else {
                Text(
                    text = "Статус",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            availableStatuses.sortedBy { it.priority }.forEach { status ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(status.colorHex)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(status.name)
                        }
                    },
                    onClick = {
                        expanded = false
                        onStatusChange(status)
                    },
                )
            }
        }
    }
}

/**
 * Статус в карточке дела всегда показывает актуальное название/цвет из
 * справочника (по statusId), а не "замороженные" на момент установки
 * значения из самого дела — иначе переименование/перекраска статуса не
 * отражались бы на уже проставленных делах.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskCard(
    task: Task,
    availableStatuses: List<Status>,
    onStatusChange: (Status) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    statusChangedByName: String? = null,
) {
    val liveStatus = availableStatuses.firstOrNull { it.id == task.statusId }
    val displayName = liveStatus?.name ?: task.statusName
    val displayColorHex = liveStatus?.colorHex ?: task.statusColor
    val borderColor = if (displayName.isNotBlank()) parseStatusColor(displayColorHex) else null

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        border = borderColor?.let { BorderStroke(2.dp, it) },
        colors = if (statusChangedByName != null) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (task.important) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color.Red),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                    }
                    Text(text = task.title, style = MaterialTheme.typography.titleMedium)
                    if (task.linkedTaskId != null) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = "Связано с другим делом",
                            modifier = Modifier.padding(start = 6.dp).size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (statusChangedByName != null) {
                    Text(
                        text = "Статус изменил(а): $statusChangedByName — нажмите, чтобы принять",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                val subtitleParts = mutableListOf<String>()
                recurrenceLabel(task)?.let { subtitleParts.add(it) }
                task.dueAtMillis?.let { subtitleParts.add("до ${dateFormat.format(Date(it))}") }
                if (task.createdByName.isNotBlank()) subtitleParts.add("добавил: ${task.createdByName}")
                if (subtitleParts.isNotEmpty()) {
                    Text(
                        text = subtitleParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (task.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusBadge(
                displayName = displayName,
                displayColorHex = displayColorHex,
                availableStatuses = availableStatuses,
                onStatusChange = onStatusChange,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArchivedTaskCard(task: Task, completionCount: Int? = null, onRestore: () -> Unit = {}) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box {
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .combinedClickable(onClick = {}, onLongClick = { menuExpanded = true }),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = task.title, style = MaterialTheme.typography.titleMedium)
                    val completedAt = task.completedAtMillis?.let { dateFormat.format(Date(it)) } ?: "-"
                    val suffix = if (completionCount != null && completionCount > 1) " · выполнено $completionCount раз" else ""
                    Text(
                        text = "Выполнил: ${task.completedByName ?: "-"} · $completedAt$suffix",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(
                text = { Text("Вернуть из архива") },
                onClick = {
                    menuExpanded = false
                    onRestore()
                },
            )
        }
    }
}
