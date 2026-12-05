package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.config.audit.ConfigAuditActor
import com.openminis.app.config.audit.ConfigAuditEntry
import com.openminis.app.config.audit.ConfigAuditLog
import com.openminis.app.config.audit.ConfigAuditStatus
import com.openminis.app.config.ConfigBridge
import com.openminis.app.ui.components.MinisTextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/**
 * Logs → Config Changes tab. Lists every config write attempt
 * recorded in [ConfigAuditLog]. Tap an applied entry to revert it.
 * Mirrors iOS `ConfigAuditView`.
 *
 * Reverts go through a local [AlertDialog] (not the gate's confirm
 * dialog) — the gate's dialog can't stack over the Logs sheet on
 * iOS, and the Android version follows the same shape so the audit
 * log is internally consistent across platforms.
 */
@Composable
fun ConfigAuditScreen(
    modifier: Modifier = Modifier,
    /** [T-config-readable] Opens a record's detail page. */
    onOpenEntry: (String) -> Unit = {},
) {
    val log = remember { ConfigAuditLog.get() }
    val revision by log.revision.collectAsState()
    var entries by remember { mutableStateOf<List<ConfigAuditEntry>>(emptyList()) }
    var usage by remember { mutableStateOf(ConfigAuditLog.Usage(0, 1000)) }
    var revertCandidate by remember { mutableStateOf<ConfigAuditEntry?>(null) }
    var revertResult by remember { mutableStateOf<RevertMessage?>(null) }

    // Reload on every audit log mutation.
    LaunchedEffect(revision) {
        withContext(Dispatchers.IO) {
            val recent = log.recent(limit = 200)
            val u = log.usage()
            entries = recent
            usage = u
        }
    }

    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    val localize = rememberReadableLocalizer()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // [audit-paper] Same inset and weight as a section header, so the
            // counter reads as the list's caption rather than a stray label.
            Text(
                text = stringResource(R.string.logs_config_used_count, usage.count, usage.capacity),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
            // T292: "Clear All" button removed per product decision — config
            // change history is meant to be a permanent audit trail. The
            // ConfigAuditLog.clearAll() API is intentionally left in place
            // for future use (e.g. an admin-only nuke command); only the UI
            // affordance is gone.
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = AppIcons.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                        modifier = Modifier.size(30.dp).padding(bottom = 0.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.logs_config_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, bottom = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(entries, key = { it.id }) { entry ->
                    AuditRow(
                        entry = entry,
                        localize = localize,
                        onOpen = { onOpenEntry(entry.id) },
                        onRevert = { revertCandidate = entry },
                    )
                }
            }
        }
    }

    // Confirm-revert dialog.
    revertCandidate?.let { entry ->
        AlertDialog(
            onDismissRequest = { revertCandidate = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text(stringResource(R.string.logs_config_revert_dialog_title)) },
            // [T-config-readable] Says what will be undone, in words when the
            // row has them; older rows keep the raw key + new → old.
            text = { Text(text = configRevertMessage(entry, localize)) },
            confirmButton = {
                val successTitle = stringResource(R.string.logs_config_revert_success_title)
                val successBody = stringResource(R.string.logs_config_revert_success_body)
                val failedTitle = stringResource(R.string.logs_config_revert_failed_title)
                val unknownErr = stringResource(R.string.logs_config_revert_unknown_error)
                MinisTextButton(onClick = {
                    val target = entry
                    revertCandidate = null
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            ConfigBridge.auditRevert(
                                id = target.id,
                                actorRaw = "user-revert",
                                sessionId = null,
                                skipConfirmation = true,
                            )
                        }
                        revertResult = if (res.optBoolean("ok", false)) {
                            RevertMessage(successTitle, successBody)
                        } else {
                            RevertMessage(failedTitle, res.optString("reason", unknownErr))
                        }
                    }
                }) {
                    Text(stringResource(R.string.logs_config_revert), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { revertCandidate = null }) {
                    Text(stringResource(R.string.logs_config_dialog_cancel))
                }
            },
        )
    }

    // Result alert.
    revertResult?.let { msg ->
        AlertDialog(
            onDismissRequest = { revertResult = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text(msg.title) },
            text = { Text(msg.body) },
            confirmButton = {
                MinisTextButton(onClick = { revertResult = null }) {
                    Text(stringResource(R.string.logs_config_dialog_ok))
                }
            },
        )
    }
}

private data class RevertMessage(val title: String, val body: String)

@Composable
private fun AuditRow(
    entry: ConfigAuditEntry,
    localize: (String) -> String?,
    onOpen: () -> Unit,
    onRevert: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val shape = RoundedCornerShape(12.dp)
    // [audit-paper] Every entry used to be a filled `surfaceVariant` block: a
    // grey sticker on paper, sixteen of them down the page. On paper the row is
    // delimited by a hairline, the way every settings card is, and a reverted
    // entry fades because it is history rather than a pending decision.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = shape,
            )
            .clickable(onClick = onOpen)
            .alpha(if (entry.status == ConfigAuditStatus.REVERTED) 0.62f else 1f)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ConfigAuditStatusBadge(entry.status)
            Spacer(Modifier.width(7.dp))
            Text(
                text = actorLabel(entry.actor),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = coarseRelativeTime(context, entry.at),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
            )
        }
        Text(
            text = entry.key,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
        )
        // [T-config-readable] The readable description when the row has one;
        // older rows keep the raw one-line diff.
        val readable = entry.readable?.displayText(localize).orEmpty()
        if (readable.isNotEmpty()) {
            ConfigReadableDivider()
            Text(
                text = readable,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                color = if (entry.status == ConfigAuditStatus.APPLIED) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        } else Row(verticalAlignment = Alignment.Top) {
            Text(
                text = displayJSON(entry.oldValueJSON),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = AppIcons.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.padding(top = 2.dp).size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = displayJSON(entry.newValueJSON),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = if (entry.status == ConfigAuditStatus.APPLIED) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        // [audit-paper] The note line used to open with a 📝 emoji — the only
        // emoji anywhere in Settings. It is a quiet footnote in ink now.
        if (!entry.caption.isNullOrEmpty()) {
            Text(
                text = entry.caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
        }
        // Reverted entries carry their state on the badge above, so this row
        // only offers the action that still exists: undoing an applied write.
        if (entry.status == ConfigAuditStatus.APPLIED) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    .clickable(onClick = onRevert)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(R.string.logs_config_revert_chip),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f),
                )
            }
        }
    }
}

/**
 * T288: localized label for [ConfigAuditActor]. The enum's `raw` value is
 * the persisted English token ("agent" / "user-revert"); this composable
 * resolves it to the user's locale at render time without changing the
 * underlying audit-log payload.
 */
@Composable
private fun actorLabel(actor: ConfigAuditActor): String = when (actor) {
    ConfigAuditActor.AGENT -> stringResource(R.string.logs_config_source_agent)
    ConfigAuditActor.USER -> stringResource(R.string.logs_config_source_user)
    ConfigAuditActor.AGENT_REVERT -> stringResource(R.string.logs_config_source_agent_revert)
    ConfigAuditActor.USER_REVERT -> stringResource(R.string.logs_config_source_user_revert)
}

/**
 * Coarse, static relative time. Computed once per reload; no Timer
 * needed since the audit log's [ConfigAuditLog.revision] re-emits on
 * every mutation. Mirrors iOS `coarseRelativeTime`.
 */
private fun coarseRelativeTime(ctx: android.content.Context, epochMs: Long): String {
    val now = System.currentTimeMillis()
    val secs = ((now - epochMs) / 1000L).coerceAtLeast(0)
    return when {
        secs < 60 -> ctx.getString(R.string.logs_config_time_just_now)
        secs < 3600 -> ctx.getString(R.string.logs_config_time_min_ago, (secs / 60).toInt())
        secs < 86_400 -> ctx.getString(R.string.logs_config_time_hr_ago, (secs / 3600).toInt())
        else -> {
            // Yesterday/earlier — render an absolute short date.
            val sameDay = (now - epochMs) < 2 * 86_400_000L
            if (sameDay) ctx.getString(R.string.logs_config_time_yesterday)
            else java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(java.util.Date(epochMs))
        }
    }
}

private fun displayJSON(json: String): String {
    if (json.isEmpty()) return "—"
    if (json.length >= 2 && json.startsWith('"') && json.endsWith('"')) {
        return json.substring(1, json.length - 1)
    }
    return json
}
