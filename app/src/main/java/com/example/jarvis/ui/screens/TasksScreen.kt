package com.example.jarvis.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jarvis.data.AssistantTask
import com.example.jarvis.data.TaskCategory
import com.example.jarvis.data.TaskPriority
import com.example.jarvis.data.UiState
import com.example.jarvis.viewmodel.JarvisViewModel
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepBlueContainer
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.HudOutline
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.SlateCyan
import com.example.ui.theme.StarkAmber
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.VoidBlack

private enum class TaskFilter(val label: String) {
    ALL("All"),
    TASKS("Tasks"),
    REMINDERS("Reminders"),
    DONE("Done")
}

@Composable
fun TasksScreen(viewModel: JarvisViewModel) {
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(TaskFilter.ALL) }
    var showAddDialog by remember { mutableStateOf(false) }

    val allTasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val activeCount = allTasks.count { !it.completed }
    val reminderCount = allTasks.count { !it.completed && it.category == TaskCategory.REMINDER.name }
    val doneCount = allTasks.count { it.completed }

    val filtered = remember(allTasks, filter) {
        when (filter) {
            TaskFilter.ALL -> allTasks
            TaskFilter.TASKS -> allTasks.filter { !it.completed && it.category != TaskCategory.REMINDER.name }
            TaskFilter.REMINDERS -> allTasks.filter { !it.completed && it.category == TaskCategory.REMINDER.name }
            TaskFilter.DONE -> allTasks.filter { it.completed }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VoidBlack, DeepNavy)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "TASKS & REMINDERS",
                style = MaterialTheme.typography.headlineMedium,
                color = IceWhite
            )
            Text(
                text = "Voice-synced daily mission planner",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateCyan
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Metrics Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile("ACTIVE", activeCount.toString(), ArcCyan, Modifier.weight(1f))
                MetricTile("REMINDERS", reminderCount.toString(), StarkAmber, Modifier.weight(1f))
                MetricTile("DONE", doneCount.toString(), SuccessEmerald, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskFilter.entries) { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = { Text(item.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepBlueContainer,
                            selectedLabelColor = ArcCyan,
                            containerColor = PanelNavy,
                            labelColor = SlateCyan
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = filter == item,
                            borderColor = HudOutline,
                            selectedBorderColor = ArcCyan
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (tasksState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ArcCyan)
                    }
                }

                is UiState.Error -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = (tasksState as UiState.Error).message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TaskAlt,
                                contentDescription = null,
                                tint = ArcCyan.copy(alpha = 0.6f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "All clear, sir.",
                                style = MaterialTheme.typography.titleLarge,
                                color = IceWhite
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Say \"Remind me in 30 minutes\" in Core or tap + Add Task.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateCyan
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { task ->
                                TaskCard(
                                    task = task,
                                    onToggle = { viewModel.toggleTask(task) },
                                    onDelete = { viewModel.deleteTask(task.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = ArcCyan,
            contentColor = VoidBlack,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_task_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add task or reminder")
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, notes, category, priority, dueLabel, delayMinutes ->
                viewModel.addManualTask(title, notes, category, priority, dueLabel, delayMinutes)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = PanelNavy,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.border(1.dp, HudOutline, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SlateCyan
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.displayMedium,
                color = accent
            )
        }
    }
}

@Composable
private fun TaskCard(
    task: AssistantTask,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val priorityColor = when (TaskPriority.fromRaw(task.priority)) {
        TaskPriority.HIGH -> StarkAmber
        TaskPriority.MEDIUM -> ArcCyan
        TaskPriority.LOW -> MutedSlate
    }
    val isReminder = task.category == TaskCategory.REMINDER.name

    Surface(
        color = PanelNavy,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (task.completed) HudOutline.copy(alpha = 0.5f) else HudOutline,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onToggle)
            .testTag("task_item_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Vertical priority indicator strip
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .background(
                        color = if (task.completed) SuccessEmerald.copy(alpha = 0.45f) else priorityColor,
                        shape = RoundedCornerShape(99.dp)
                    )
            )

            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (task.completed) "Mark incomplete" else "Mark complete",
                    tint = if (task.completed) SuccessEmerald else priorityColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.completed) MutedSlate else IceWhite,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!task.notes.isNullOrBlank()) {
                    Text(
                        text = task.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateCyan,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isReminder) StarkAmber.copy(alpha = 0.14f) else DeepBlueContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isReminder) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = StarkAmber,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = task.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isReminder) StarkAmber else ArcCyan
                            )
                        }
                    }

                    if (!task.dueTimeText.isNullOrBlank()) {
                        Text(
                            text = task.dueTimeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateCyan
                        )
                    }
                }
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete task",
                    tint = MutedSlate,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, TaskCategory, TaskPriority, String, Int?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TaskCategory.TASK) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var selectedDelay by remember { mutableStateOf<Pair<String, Int>?>(null) }

    val quickTimes = listOf(
        "In 15m" to 15,
        "In 1h" to 60,
        "In 3h" to 180,
        "In 12h" to 720
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelElevated,
        title = {
            Text(
                text = "New Task / Reminder",
                style = MaterialTheme.typography.titleLarge,
                color = IceWhite
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArcCyan,
                        unfocusedBorderColor = HudOutline,
                        focusedTextColor = IceWhite,
                        unfocusedTextColor = IceWhite,
                        focusedLabelColor = ArcCyan,
                        unfocusedLabelColor = SlateCyan
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArcCyan,
                        unfocusedBorderColor = HudOutline,
                        focusedTextColor = IceWhite,
                        unfocusedTextColor = IceWhite,
                        focusedLabelColor = ArcCyan,
                        unfocusedLabelColor = SlateCyan
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelMedium, color = SlateCyan)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TaskCategory.TASK, TaskCategory.REMINDER, TaskCategory.CONTENT).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium, color = SlateCyan)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { prio ->
                        FilterChip(
                            selected = priority == prio,
                            onClick = { priority = prio },
                            label = { Text(prio.label) }
                        )
                    }
                }

                if (category == TaskCategory.REMINDER) {
                    Text("Alert Timer", style = MaterialTheme.typography.labelMedium, color = StarkAmber)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        quickTimes.forEach { pair ->
                            FilterChip(
                                selected = selectedDelay == pair,
                                onClick = { selectedDelay = pair },
                                label = { Text(pair.first) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title.trim(),
                            notes.trim(),
                            category,
                            priority,
                            selectedDelay?.first.orEmpty(),
                            selectedDelay?.second
                        )
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidBlack)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SlateCyan)
            }
        }
    )
}
