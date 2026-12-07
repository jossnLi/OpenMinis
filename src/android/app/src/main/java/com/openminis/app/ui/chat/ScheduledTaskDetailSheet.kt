package com.openminis.app.ui.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.openminis.app.ui.components.glass.MinisBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.scheduled.ScheduledTask
import com.openminis.app.scheduled.ScheduledTaskDetailModel
import com.openminis.app.scheduled.ScheduledTaskDetailModel.FireState
import com.openminis.app.scheduled.ScheduledTaskDetailModel.Status
import com.openminis.app.scheduled.ScheduledTaskManager
import com.openminis.app.scheduled.ScheduledTaskMarker
import com.openminis.app.ui.settings.SettingsRow
import com.openminis.app.ui.settings.SettingsSection
import com.openminis.app.ui.settings.SettingsValueRow
import com.openminis.app.ui.theme.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * [T-scheduled-task-detail] The page a scheduled-task card opens: the task's
 * parameters, progress, prompt and every fire it has run.
 *
 * Everything shown is derived by [ScheduledTaskDetailModel]; this file only
 * lays it out. The task is read live from
 * [com.openminis.app.scheduled.ScheduledTaskStore], so a fire completing or a
 * cancel elsewhere updates the page in place.
 *
 * [sched-paper] This was the last page on the app's amber chat palette — its
 * own 14dp "section cards" on a secondary fill, an amber pill per status and
 * iOS green / red result marks. It now uses the same paper cards, hairline
 * rules and ink glyphs as the scheduled-task list it is opened beside, so the
 * two halves of the feature stop looking like different apps. Status is said
 * in words (ink, or the palette's error for a failure) instead of a pill.
 *
 * @param hostSessionId the chat the card was tapped in — decides "this chat"
 *   wording and which history rows link to another chat. Null in read-only
 *   transcripts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduledTaskDetailSheet(
    marker: ScheduledTaskMarker,
    hostSessionId: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val manager = remember { ScheduledTaskManager(context.applicationContext) }
    val tasksFlow = remember { manager.store().observe() }
    val tasks by tasksFlow.collectAsState(initial = remember { manager.store().all() })
    val task = tasks.firstOrNull { it.id == marker.taskId }

    // Whether the chat this card lives in is processing right now: with the
    // fire not yet recorded, that means this fire is still running.
    val hostVm = remember(hostSessionId) { hostSessionId?.let { ChatViewModelStore.existing(it) } }
    val hostStreaming = hostVm?.isStreaming?.collectAsState()?.value == true

    // One-second clock for the countdown; only runs while the page is open.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            now = System.currentTimeMillis()
        }
    }

    val fireRunning = ScheduledTaskDetailModel.isFireRunning(task, marker, hostStreaming)
    val status = ScheduledTaskDetailModel.status(task, fireRunning, now)
    val progress = ScheduledTaskDetailModel.progress(task, marker, fireRunning, now)
    val history = ScheduledTaskDetailModel.history(task, marker, hostSessionId, fireRunning)
    val prompt = ScheduledTaskDetailModel.cleanPrompt(task, marker)
    val name = task?.label?.ifBlank { null } ?: marker.label.ifBlank { null } ?: prompt.take(40)
    val phrases = triggerPhrases()
    val trigger = task?.let {
        ScheduledTaskDetailModel.triggerText(
            it, phrases, ::formatHm,
            formatDate = { ms -> formatDay(context, ms) },
            // [T-android-scheduled-triggers] Name the task an on-completion
            // trigger waits for; an agent job has no row and shows its id.
            upstreamName = { id -> scheduledTaskLabel(context, id) },
        )
    }

    var confirmingCancel by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // A fixed-height sheet with the bar pinned above a scrolling body. Sized to
    // its content, a long page grew to the full window and slid under the
    // status bar.
    MinisBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
            // [UI-1211-paper-chat] Header on the settings grammar: 19sp title on
            // the 20dp text edge, close glyph on the right at 55% ink. The old
            // bar centred a 16sp title with the X on the left — the iOS-modal
            // idiom, not this app's — and it fought the 19sp task name heading
            // directly beneath it.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.scheduled_detail_title),
                    modifier = Modifier.weight(1f),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                    Icon(
                        AppIcons.Close,
                        contentDescription = stringResource(R.string.scheduled_detail_close),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            com.openminis.app.ui.settings.SettingsHairline(startInset = 16.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
            ) {
                HeaderBlock(name = name, trigger = trigger, status = status)

                if (status == Status.DELETED) {
                    Text(
                        stringResource(R.string.scheduled_detail_deleted_note),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }

                if (progress.visible) ProgressSection(progress, now)

                if (task != null) ParametersSection(task, name, trigger, hostSessionId, progress.firesSoFar)

                PromptSection(prompt)

                HistorySection(history)

                SettingsSection {
                    if (task != null && task.enabled) {
                        SettingsRow(
                            title = stringResource(R.string.scheduled_card_cancel),
                            icon = AppIcons.EventBusy,
                            iconColor = MaterialTheme.colorScheme.error,
                            titleColor = MaterialTheme.colorScheme.error,
                            onClick = { confirmingCancel = true },
                            showChevron = false,
                        )
                    }
                    SettingsRow(
                        title = stringResource(R.string.scheduled_detail_copy_prompt),
                        icon = AppIcons.ContentCopy,
                        onClick = { copy(context, prompt) },
                        showChevron = false,
                        showDivider = false,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (confirmingCancel) {
        // [UI-1211-paper-chat] Paper confirm instead of a Material AlertDialog:
        // the same dialog every other destructive action in the app uses.
        com.openminis.app.ui.components.MinisAlertDialog(
            onDismissRequest = { confirmingCancel = false },
            title = stringResource(R.string.scheduled_card_cancel_confirm_title),
            text = stringResource(R.string.scheduled_card_cancel_confirm_body, name),
            confirmText = stringResource(R.string.scheduled_card_cancel_confirm_ok),
            onConfirm = {
                // Disable rather than delete, as the card does: the history
                // stays, and the task can be re-enabled from Settings.
                manager.setEnabled(marker.taskId, false)
                confirmingCancel = false
            },
            dismissText = stringResource(R.string.scheduled_card_cancel_confirm_keep),
            isDestructive = true,
        )
    }
}

// ── sections ─────────────────────────────────────────────────────────────

/** Name, trigger and state, as a page heading rather than a card. */
@Composable
private fun HeaderBlock(name: String, trigger: String?, status: Status) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 6.dp)) {
        Text(
            name,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 24.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (trigger != null) {
            Spacer(Modifier.height(3.dp))
            Text(
                trigger,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            statusLabel(status),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (status == Status.FAILED) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun statusLabel(status: Status): String = stringResource(
    when (status) {
        Status.RUNNING -> R.string.scheduled_status_running
        Status.WAITING -> R.string.scheduled_status_waiting
        Status.COMPLETED -> R.string.scheduled_status_completed
        Status.FAILED -> R.string.scheduled_status_failed
        Status.DISABLED -> R.string.scheduled_status_disabled
        Status.DELETED -> R.string.scheduled_status_deleted
    },
)

@Composable
private fun ProgressSection(p: ScheduledTaskDetailModel.Progress, now: Long) {
    val context = LocalContext.current
    SettingsSection(header = stringResource(R.string.scheduled_detail_progress)) {
        // "Run 3 / 12" as a headline inside the card, then what is left.
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 10.dp, bottom = 4.dp)) {
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    val idx = p.currentIndex
                    if (idx != null) {
                        Text(
                            stringResource(R.string.scheduled_detail_run_n, idx),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val total = p.total
                        if (total != null) {
                            Text(
                                stringResource(R.string.scheduled_detail_of_total, total),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                    }
                }
                val total = p.total
                if (total != null && total > 0) {
                    val done = (p.firesSoFar.coerceAtMost(total)).toFloat() / total
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(done)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)),
                        )
                    }
                }
            }
        }
        val next = p.nextFireAt
        SettingsValueRow(
            title = stringResource(R.string.scheduled_detail_next_run),
            value = if (next == null) "—" else "${formatFireTime(context, next, now)} · ${relative(context, next - now)}",
        )
        SettingsValueRow(
            title = stringResource(R.string.scheduled_detail_remaining),
            value = when (val r = p.remaining) {
                null -> stringResource(R.string.scheduled_detail_unlimited)
                else -> stringResource(R.string.scheduled_detail_remaining_n, r)
            },
            showDivider = false,
        )
    }
}

@Composable
private fun ParametersSection(
    task: ScheduledTask,
    name: String,
    trigger: String?,
    hostSessionId: String?,
    firesSoFar: Int,
) {
    val context = LocalContext.current
    SettingsSection(header = stringResource(R.string.scheduled_detail_params)) {
        SettingsValueRow(stringResource(R.string.scheduled_detail_name), name)
        if (trigger != null) SettingsValueRow(stringResource(R.string.scheduled_detail_trigger), trigger)
        SettingsValueRow(stringResource(R.string.scheduled_detail_delivery), deliveryText(task, hostSessionId))
        task.prefillToolCall?.shellCommand?.let { cmd ->
            SettingsValueRow(stringResource(R.string.scheduled_detail_preset), cmd)
        }
        SettingsValueRow(stringResource(R.string.scheduled_detail_fired_count), firesSoFar.toString())
        SettingsValueRow(
            stringResource(R.string.scheduled_detail_created),
            formatFireTime(context, task.createdAt, System.currentTimeMillis()),
        )
        // Tapping the id copies it: the one row here whose value is a token
        // someone would want on the clipboard.
        SettingsValueRow(
            title = stringResource(R.string.scheduled_detail_task_id),
            value = task.id.take(8),
            onClick = { copy(context, task.id) },
            showDivider = false,
        )
    }
}

@Composable
private fun deliveryText(task: ScheduledTask, hostSessionId: String?): String =
    when (val d = ScheduledTaskDetailModel.delivery(task.targetMode, hostSessionId)) {
        ScheduledTaskDetailModel.Delivery.NewSession -> stringResource(R.string.scheduled_delivery_new)
        ScheduledTaskDetailModel.Delivery.ThisChat -> stringResource(R.string.scheduled_delivery_this_chat)
        is ScheduledTaskDetailModel.Delivery.OtherChat ->
            stringResource(R.string.scheduled_delivery_other_chat, sessionTitle(d.sessionId))
        is ScheduledTaskDetailModel.Delivery.Rerun ->
            if (d.inThisChat) stringResource(R.string.scheduled_delivery_rerun_this)
            else stringResource(R.string.scheduled_delivery_rerun_other, sessionTitle(d.sessionId))
        ScheduledTaskDetailModel.Delivery.ChildOfThisChat -> stringResource(R.string.scheduled_delivery_child_this)
        is ScheduledTaskDetailModel.Delivery.ChildOfOtherChat ->
            stringResource(R.string.scheduled_delivery_child_other, sessionTitle(d.sessionId))
    }

/** A chat's title, loaded off the main thread; its short id until then. */
@Composable
private fun sessionTitle(sessionId: String): String {
    val context = LocalContext.current
    val title by produceState(initialValue = sessionId.take(8), sessionId) {
        val app = context.applicationContext as? com.openminis.app.MinisApp ?: return@produceState
        val loaded = withContext(Dispatchers.IO) {
            runCatching { app.chatRepository.getSession(sessionId)?.title }.getOrNull()
        }
        if (!loaded.isNullOrBlank()) value = loaded
    }
    return title
}

@Composable
private fun PromptSection(prompt: String) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    SettingsSection(header = stringResource(R.string.scheduled_detail_prompt)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                prompt,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
            )
            if (overflows || expanded) {
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(if (expanded) R.string.scheduled_detail_collapse else R.string.scheduled_detail_expand),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { expanded = !expanded },
                )
            }
        }
    }
}

@Composable
private fun HistorySection(rows: List<ScheduledTaskDetailModel.FireRow>) {
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    SettingsSection(
        header = stringResource(R.string.scheduled_detail_history),
        footer = if (rows.isEmpty()) stringResource(R.string.scheduled_detail_history_empty) else null,
    ) {
        rows.forEachIndexed { i, row ->
            val sid = row.sessionId
            val opens = row.inOtherSession && sid != null
            SettingsRow(
                title = stringResource(R.string.scheduled_detail_run_n, row.index),
                subtitle = buildString {
                    append(formatFireTime(context, row.firedAt, now))
                    row.preview?.takeIf { it.isNotBlank() }?.let { append("\n").append(it) }
                },
                icon = when (row.state) {
                    FireState.OK -> AppIcons.CheckBox
                    FireState.FAILED -> AppIcons.Error
                    FireState.RUNNING -> AppIcons.Timer
                },
                iconColor = when (row.state) {
                    FireState.FAILED -> MaterialTheme.colorScheme.error
                    FireState.RUNNING -> MaterialTheme.colorScheme.onSurfaceVariant
                    FireState.OK -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                },
                onClick = if (opens) ({ openSession(context, sid!!) }) else null,
                showDivider = i < rows.lastIndex,
            )
        }
    }
}

// ── formatting ───────────────────────────────────────────────────────────

/** [T-android-scheduled-triggers] A scheduled task's label, or null. */
internal fun scheduledTaskLabel(context: Context, id: String): String? =
    runCatching { com.openminis.app.scheduled.ScheduledTaskManager(context).get(id)?.label?.ifBlank { null } }
        .getOrNull()

// internal: the task editor shows the same trigger line for tasks it cannot edit.
@Composable
internal fun triggerPhrases(): ScheduledTaskDetailModel.TriggerPhrases {
    val locale = Locale.getDefault()
    val shortDays = remember(locale) { DateFormatSymbols(locale).shortWeekdays }
    return ScheduledTaskDetailModel.TriggerPhrases(
        once = stringResource(R.string.scheduled_trigger_once),
        daily = stringResource(R.string.scheduled_trigger_daily),
        weekdays = stringResource(R.string.scheduled_trigger_weekdays),
        weekly = stringResource(R.string.scheduled_trigger_weekly),
        daySeparator = stringResource(R.string.scheduled_trigger_day_separator),
        // DateFormatSymbols is 1-based (index 0 is empty); the model wants 0-based.
        dayNames = (Calendar.SUNDAY..Calendar.SATURDAY).map { shortDays[it] },
        from = stringResource(R.string.scheduled_trigger_from),
        until = stringResource(R.string.scheduled_trigger_until),
        window = stringResource(R.string.scheduled_trigger_window),
        interval = stringResource(R.string.scheduled_trigger_interval),
        intervalCount = stringResource(R.string.scheduled_trigger_interval_count),
        onCompletion = stringResource(R.string.scheduled_trigger_on_completion),
    )
}

/** [T-android-scheduled-triggers] HH:mm, shared with the task editor. */
internal fun formatTriggerTime(hour: Int, minute: Int): String = formatHm(hour, minute)

/** [T-android-scheduled-triggers] A day, shared with the task editor. */
internal fun formatTriggerDay(context: Context, ms: Long): String = formatDay(context, ms)

private fun formatHm(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

private fun formatDay(context: Context, ms: Long): String {
    val locale = context.resources.configuration.locales[0]
    val sameYear = Calendar.getInstance().get(Calendar.YEAR) ==
        Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.YEAR)
    val skeleton = if (sameYear) "MMMd" else "yMMMd"
    return SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(Date(ms))
}

/** `HH:mm:ss` today, otherwise the day plus `HH:mm`. */
private fun formatFireTime(context: Context, ms: Long, now: Long): String {
    val locale = context.resources.configuration.locales[0]
    val a = Calendar.getInstance().apply { timeInMillis = ms }
    val b = Calendar.getInstance().apply { timeInMillis = now }
    val today = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    return if (today) {
        SimpleDateFormat("HH:mm:ss", locale).format(Date(ms))
    } else {
        "${formatDay(context, ms)} ${SimpleDateFormat("HH:mm", locale).format(Date(ms))}"
    }
}

/** "in 1 h 5 min" — the two largest units, refreshed by the caller's clock. */
private fun relative(context: Context, deltaMs: Long): String {
    if (deltaMs <= 0) return context.getString(R.string.scheduled_detail_now)
    val parts = ScheduledTaskDetailModel.durationParts(deltaMs / 1000).map { (unit, n) ->
        when (unit) {
            ScheduledTaskDetailModel.DurationUnit.DAY -> context.getString(R.string.scheduled_unit_day, n)
            ScheduledTaskDetailModel.DurationUnit.HOUR -> context.getString(R.string.scheduled_unit_hour, n)
            ScheduledTaskDetailModel.DurationUnit.MINUTE -> context.getString(R.string.scheduled_unit_min, n)
            ScheduledTaskDetailModel.DurationUnit.SECOND -> context.getString(R.string.scheduled_unit_sec, n)
        }
    }
    return context.getString(R.string.scheduled_detail_in, parts.joinToString(" "))
}

private fun copy(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("scheduled task", text))
    Toast.makeText(context, R.string.scheduled_detail_copied, Toast.LENGTH_SHORT).show()
}

/** Same deep link the completion notification uses. */
private fun openSession(context: Context, sessionId: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("minis://session/$sessionId")).apply {
        setPackage(context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
