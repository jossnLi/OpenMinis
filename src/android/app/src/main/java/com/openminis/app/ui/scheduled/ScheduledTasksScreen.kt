package com.openminis.app.ui.scheduled

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.scheduled.ScheduledRepeatMode
import com.openminis.app.scheduled.ScheduledTask
import com.openminis.app.ui.components.MinisMenu
import com.openminis.app.ui.components.MinisTopBarIconButton
import com.openminis.app.ui.settings.SettingsScaffold
import com.openminis.app.ui.settings.SettingsSection
import com.openminis.app.ui.settings.SettingsSwitch
import com.openminis.app.ui.settings.SettingsSwitchRow
import com.openminis.app.ui.theme.AppIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * [T-android-scheduled-tasks-design / T-android-scheduled-tasks-run-records]
 * List + manage scheduled tasks. Tap a row to edit, FAB to create, the switch
 * enables or disables. Long-press opens Edit / Run records / Delete.
 *
 * [sched-paper] The page drew its own top bar, a bare LazyColumn of rows and a
 * 40dp tinted circle per row (primary at 12% while enabled). It is a settings
 * page like its neighbours now: the shared scaffold, one card of switch rows
 * with hairlines, the schedule as each row's second line, and an ink FAB. The
 * circle duplicated what the switch beside it already said, so it is gone.
 */
@Composable
fun ScheduledTasksScreen(
    onBack: () -> Unit,
    onEditTask: (taskId: String?) -> Unit,
    onViewRuns: (taskId: String) -> Unit,
    onOpenSession: (sessionId: String) -> Unit,
) {
    val context = LocalContext.current
    val vm: ScheduledTasksViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = ScheduledTasksViewModel.factory(context),
    )
    val tasks by vm.tasks.collectAsState()
    var pendingDelete by remember { mutableStateOf<ScheduledTask?>(null) }
    val showHomeBadge by vm.showHomeBadge.collectAsState()
    var showMenu by remember { mutableStateOf(false) }
    // Which row's long-press menu is open, if any.
    var menuTaskId by remember { mutableStateOf<String?>(null) }

    SettingsScaffold(
        title = stringResource(R.string.scheduled_tasks_title),
        onBack = onBack,
        actions = {
            Box {
                // [T-topbar-icon-scale] 顶部栏图标统一 20dp 字形 / 40dp 点击区。
                MinisTopBarIconButton(
                    onClick = { showMenu = true },
                    icon = AppIcons.MoreVert,
                    contentDescription = stringResource(R.string.model_group_detail_more_options),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
                MinisMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.scheduled_tasks_show_home_badge)) },
                        onClick = { vm.setShowHomeBadge(!showHomeBadge) },
                        trailingIcon = {
                            SettingsSwitch(
                                checked = showHomeBadge,
                                onCheckedChange = { vm.setShowHomeBadge(it) },
                            )
                        },
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onEditTask(null) },
                shape = CircleShape,
                // Ink, like every other primary action on paper.
                containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.background,
            ) {
                Icon(AppIcons.Add, contentDescription = stringResource(R.string.scheduled_task_new))
            }
        },
        // The empty state centres itself, so it must not scroll.
        scrollable = tasks.isNotEmpty(),
    ) {
        if (tasks.isEmpty()) {
            EmptyTasks()
            return@SettingsScaffold
        }
        SettingsSection(footer = stringResource(R.string.scheduled_tasks_footer)) {
            tasks.forEachIndexed { i, task ->
                Box {
                    SettingsSwitchRow(
                        title = task.label.ifBlank { task.prompt.take(40) },
                        subtitle = formatScheduleSummary(task),
                        checked = task.enabled,
                        onCheckedChange = { vm.setEnabled(task.id, it) },
                        onClick = { onEditTask(task.id) },
                        onLongClick = { menuTaskId = task.id },
                        showDivider = i < tasks.lastIndex,
                    )
                    TaskMenu(
                        expanded = menuTaskId == task.id,
                        onDismiss = { menuTaskId = null },
                        onEdit = { menuTaskId = null; onEditTask(task.id) },
                        onRuns = { menuTaskId = null; onViewRuns(task.id) },
                        onDelete = { menuTaskId = null; pendingDelete = task },
                    )
                }
            }
        }
        Spacer(Modifier.height(80.dp))
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.scheduled_task_delete_title)) },
            text = { Text(stringResource(R.string.scheduled_task_delete_body, toDelete.label)) },
            confirmButton = {
                TextButton(onClick = { vm.delete(toDelete.id); pendingDelete = null }) {
                    Text(stringResource(R.string.scheduled_task_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/** Long-press menu: Edit / Run records / Delete (delete is confirmed above). */
@Composable
private fun TaskMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onRuns: () -> Unit,
    onDelete: () -> Unit,
) {
    MinisMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.scheduled_task_menu_edit)) },
            leadingIcon = { Icon(AppIcons.Edit, contentDescription = null) },
            onClick = onEdit,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.scheduled_task_menu_runs)) },
            leadingIcon = { Icon(AppIcons.History, contentDescription = null) },
            onClick = onRuns,
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(R.string.scheduled_task_menu_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            },
            leadingIcon = {
                Icon(AppIcons.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            onClick = onDelete,
        )
    }
}

@Composable
private fun EmptyTasks() {
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                AppIcons.Schedule,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.scheduled_tasks_empty),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

internal fun formatScheduleSummary(task: ScheduledTask): String {
    val nextSuffix = task.nextTriggerMs()?.let {
        " · next ${SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date(it))}"
    } ?: ""
    // [T-android-scheduled-triggers] Tasks the assistant created with
    // minis-scheduled's relative triggers, described in the CLI's own terms.
    when (task.triggerKind) {
        com.openminis.app.scheduled.ScheduledTriggerKind.AFTER ->
            return "Once after ${com.openminis.app.scheduled.ScheduledTaskDetailModel.formatDuration(task.delaySec ?: 0L)}$nextSuffix"
        com.openminis.app.scheduled.ScheduledTriggerKind.INTERVAL -> {
            val every = com.openminis.app.scheduled.ScheduledTaskDetailModel.formatDuration(task.intervalSec ?: 0L)
            val count = task.maxFires?.let { " ×$it (${task.remainingFires} left)" } ?: ""
            return "Every $every$count$nextSuffix"
        }
        com.openminis.app.scheduled.ScheduledTriggerKind.ON_COMPLETION ->
            return "After ${task.onCompletionOf.orEmpty().take(8)} finishes"
        com.openminis.app.scheduled.ScheduledTriggerKind.CALENDAR -> Unit
    }
    val time = "%02d:%02d".format(task.timeOfDayHour, task.timeOfDayMinute)
    val repeat = when (task.repeatMode) {
        ScheduledRepeatMode.ONCE -> "Once"
        ScheduledRepeatMode.DAILY -> "Daily"
        ScheduledRepeatMode.WEEKDAYS -> "Weekdays"
        ScheduledRepeatMode.CUSTOM -> {
            val days = task.customDays.sorted().joinToString(",") { dowShort(it) }
            if (days.isBlank()) "Custom" else days
        }
    }
    val next = task.nextTriggerMs()?.let {
        val sdf = SimpleDateFormat("MMM d HH:mm", Locale.getDefault())
        " · next ${sdf.format(Date(it))}"
    } ?: ""
    return "$repeat $time$next"
}

private fun dowShort(dow: Int): String = when (dow) {
    java.util.Calendar.SUNDAY -> "Sun"
    java.util.Calendar.MONDAY -> "Mon"
    java.util.Calendar.TUESDAY -> "Tue"
    java.util.Calendar.WEDNESDAY -> "Wed"
    java.util.Calendar.THURSDAY -> "Thu"
    java.util.Calendar.FRIDAY -> "Fri"
    java.util.Calendar.SATURDAY -> "Sat"
    else -> ""
}
