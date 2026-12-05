package com.openminis.app.ui.scheduled

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.scheduled.ScheduledRun
import com.openminis.app.ui.settings.SettingsRow
import com.openminis.app.ui.settings.SettingsScaffold
import com.openminis.app.ui.settings.SettingsSection
import com.openminis.app.ui.theme.AppIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * [T-android-scheduled-tasks-run-records] Execution log for one scheduled
 * task. Lists each recorded run newest-first; a run that produced a chat
 * (non-null sessionId) is tappable → opens that chat. Backed by the live
 * tasks flow so new runs appear without re-entering the screen.
 *
 * [sched-paper] The task's name was a 12sp second line inside the top bar;
 * it is the section header now, which is where the rest of Settings names the
 * thing a list belongs to. The row's leading glyph is a result mark, so pass
 * is ink and a failure is the palette's error, not blue/green.
 */
@Composable
fun ScheduledTaskRunsScreen(
    taskId: String,
    onBack: () -> Unit,
    onOpenSession: (sessionId: String) -> Unit,
) {
    val context = LocalContext.current
    val vm: ScheduledTasksViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = ScheduledTasksViewModel.factory(context),
    )
    val tasks by vm.tasks.collectAsState()
    val task = tasks.firstOrNull { it.id == taskId }
    val runs = task?.runHistory ?: emptyList()

    SettingsScaffold(
        title = stringResource(R.string.scheduled_task_runs_title),
        onBack = onBack,
        scrollable = runs.isNotEmpty(),
    ) {
        if (runs.isEmpty()) {
            EmptyRuns()
            return@SettingsScaffold
        }
        SettingsSection(header = task?.label?.takeIf { it.isNotBlank() }) {
            runs.forEachIndexed { i, run ->
                val tappable = run.sessionId != null
                SettingsRow(
                    title = formatRunTime(run.firedAt),
                    subtitle = run.preview?.takeIf { it.isNotBlank() },
                    icon = if (run.ok) AppIcons.CheckBox else AppIcons.Error,
                    iconColor = if (run.ok) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    onClick = if (tappable) ({ onOpenSession(run.sessionId!!) }) else null,
                    showDivider = i < runs.lastIndex,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun EmptyRuns() {
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                AppIcons.History,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.scheduled_task_runs_empty),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatRunTime(ms: Long): String =
    SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()).format(Date(ms))
