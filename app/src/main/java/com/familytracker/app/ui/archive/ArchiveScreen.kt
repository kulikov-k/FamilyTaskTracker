package com.familytracker.app.ui.archive

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familytracker.app.ui.common.FirestoreErrorBanner
import com.familytracker.app.ui.feed.ArchivedTaskCard

@Composable
fun ArchiveScreen(modifier: Modifier = Modifier, viewModel: ArchiveViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()

    if (state.errorMessage != null) {
        FirestoreErrorBanner(message = state.errorMessage!!, modifier = modifier)
        return
    }

    if (state.groupedTasks.isEmpty()) {
        Text(
            text = "Архив пуст — здесь появятся выполненные дела",
            modifier = modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    ) {
        state.groupedTasks.forEach { (group, tasks) ->
            item {
                Text(
                    text = group,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                )
            }
            items(tasks, key = { it.id }) { task ->
                val count = task.recurringChainId?.let { state.chainCompletionCounts[it] }
                ArchivedTaskCard(task = task, completionCount = count, onRestore = { viewModel.restore(task) })
            }
        }
    }
}
