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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.openminis.app.BuildConfig
import com.openminis.app.R
import com.openminis.app.ui.components.openExternalUrl
import com.openminis.app.i18n.uppercaseForDisplay

/**
 * Settings home — the reference layout for the whole settings surface.
 *
 * Everything below is a 1:1 reconstruction of the approved mock
 * (`settings-full-final-v7.png`), so the numbers here are literal, not derived:
 *
 *   title bar   56dp tall, 24dp back arrow, 21sp/500 title, arrow ink 16dp from
 *               the screen edge, ~12dp from the arrow to the title
 *   search      38dp tall, 11dp radius, 6dp under the title bar, filters rows
 *   section     14dp between groups, header 11.5sp / 0.6sp tracking / 20dp inset
 *   card        16dp margins, 13dp radius, 0.5dp hairline border, surface fill
 *   row         52dp min height, 9dp/12dp padding, 22dp glyph, 12dp gap,
 *               14.5sp title, 11.5sp subtitle, divider inset 46dp
 *
 * The shared [SettingsSection]/[SettingsRow] primitives in SettingsComponents.kt
 * are left untouched on purpose: they back ~30 sub-pages, and changing their
 * defaults would silently restyle all of them. The primitives this screen needs
 * are private to this file.
 */

// ─── Data ─────────────────────────────────────────────────────────────────────

/** One tappable row on the settings home. */
private data class SettingsEntry(
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val subtitle: String?,
    val onClick: () -> Unit,
    /** Shows the red「更新」pill right before the chevron. */
    val showUpdate: Boolean = false,
)

/** A titled card of rows. */
private data class SettingsGroup(
    val header: String,
    val entries: List<SettingsEntry>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onProvidersClick: () -> Unit,
    onModelGroupsClick: () -> Unit,
    onRootfsClick: () -> Unit = {},
    onBackupClick: () -> Unit = {},
    onEnvVarsClick: () -> Unit = {},
    /** [T-net-android-phase2] Settings › Network › Network Routing. */
    onNetworkClick: () -> Unit = {},
    /** [FEAT-261021-04] The other rows of the Network section. */
    onTailscaleClick: () -> Unit = {},
    onProxiesClick: () -> Unit = {},
    onContainerDnsClick: () -> Unit = {},
    onSkillsClick: () -> Unit = {},
    onTerminalClick: () -> Unit = {},
    onMemoryClick: () -> Unit = {},
    /** [T-p2-agent-settings] Settings › Agents (delegation on/off), below Memory. */
    onAgentsClick: () -> Unit = {},
    onAgentToolsClick: () -> Unit = {},
    // [T-mcp-integration-android] MCP Integrations page, listed directly below
    // Memory. Default no-op for callers that haven't wired the route yet.
    onMcpClick: () -> Unit = {},
    // [T-soul-md] Soul settings page lives between Skills and Memory in the
    // Agent Runtime section; default no-op for callers that haven't wired
    // the route yet.
    onSoulClick: () -> Unit = {},
    onPermissionsClick: () -> Unit = {},
    onUsageClick: () -> Unit = {},
    onAppearanceClick: () -> Unit = {},
    onLogsClick: () -> Unit = {},
    // T219-2: Mount External Folders entry. Default no-op for any caller
    // that hasn't wired the route yet.
    onMountedFoldersClick: () -> Unit = {},
    // T235: Shared Folders entry (Shared / Skills / Memory). Default no-op
    // for back-compat with callers wired before T235.
    onSharedFoldersClick: () -> Unit = {},
    // T50: Background & Notifications screen (battery optimisation +
    // OEM autostart guidance). Default no-op so older callers/tests
    // don't need to be retrofitted.
    onBackgroundClick: () -> Unit = {},
    // Hook accepted for forward-compat with AppNavigation's About route. The
    // About row below still has a TODO onClick in HEAD; future settings-bucket
    // work will wire this through.
    onAboutClick: () -> Unit = {},
) {
    val context = LocalContext.current
    var showFeedbackSheet by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val updateBadge by com.openminis.app.data.UpdateStateStore.hasUpdateBadge.collectAsState()

    // The mock's section order. Network keeps its own group (it exists on both
    // platforms and dropping it would remove a whole settings bucket) but is
    // styled exactly like every other group.
    val groups = listOf(
        SettingsGroup(
            header = stringResource(R.string.settings_section_llm_providers),
            entries = listOf(
                SettingsEntry(
                    icon = AppIcons.Cloud,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_manage_providers),
                    subtitle = stringResource(R.string.settings_manage_providers_subtitle),
                    onClick = onProvidersClick,
                ),
                SettingsEntry(
                    icon = AppIcons.Layers,
                    tint = SettingsTints.indigo,
                    title = stringResource(R.string.settings_model_groups),
                    subtitle = stringResource(R.string.settings_model_groups_subtitle),
                    onClick = onModelGroupsClick,
                ),
                SettingsEntry(
                    icon = AppIcons.BarChart,
                    tint = SettingsTints.green,
                    title = stringResource(R.string.settings_token_usage),
                    subtitle = stringResource(R.string.settings_token_usage_subtitle),
                    onClick = onUsageClick,
                ),
            ),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_appearance),
            entries = listOf(
                SettingsEntry(
                    icon = AppIcons.Palette,
                    tint = SettingsTints.orange,
                    title = stringResource(R.string.settings_section_appearance),
                    subtitle = stringResource(R.string.settings_appearance_subtitle),
                    onClick = onAppearanceClick,
                ),
            ),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_agent_runtime),
            entries = listOf(
                SettingsEntry(
                    icon = AppIcons.Tune,
                    tint = SettingsTints.indigo,
                    title = stringResource(R.string.settings_agent_tools),
                    subtitle = stringResource(R.string.settings_agent_tools_subtitle),
                    onClick = onAgentToolsClick,
                ),
                SettingsEntry(
                    icon = AppIcons.AccountTree,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_agents),
                    subtitle = stringResource(R.string.settings_agents_subtitle),
                    onClick = onAgentsClick,
                ),
                SettingsEntry(
                    icon = AppIcons.Extension,
                    tint = SettingsTints.green,
                    title = stringResource(R.string.settings_skills),
                    subtitle = stringResource(R.string.settings_skills_subtitle),
                    onClick = onSkillsClick,
                ),
                SettingsEntry(
                    icon = AppIcons.Psychology,
                    tint = SettingsTints.orange,
                    title = stringResource(R.string.settings_soul),
                    subtitle = stringResource(R.string.settings_soul_subtitle),
                    onClick = onSoulClick,
                ),
                SettingsEntry(
                    icon = AppIcons.Memory,
                    tint = SettingsTints.indigo,
                    title = stringResource(R.string.settings_memory),
                    subtitle = stringResource(R.string.settings_memory_subtitle),
                    onClick = onMemoryClick,
                ),
                SettingsEntry(
                    icon = AppIcons.Hub,
                    tint = SettingsTints.teal,
                    title = stringResource(R.string.settings_mcp),
                    subtitle = stringResource(R.string.settings_mcp_subtitle),
                    onClick = onMcpClick,
                ),
                SettingsEntry(
                    icon = AppIcons.Code,
                    tint = SettingsTints.gray,
                    title = stringResource(R.string.settings_env_vars),
                    subtitle = stringResource(R.string.settings_env_vars_subtitle),
                    onClick = onEnvVarsClick,
                ),
            ),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_storage),
            entries = listOf(
                SettingsEntry(
                    icon = AppIcons.Storage,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_section_storage),
                    subtitle = stringResource(R.string.settings_storage_subtitle),
                    onClick = onRootfsClick,
                ),
                SettingsEntry(
                    icon = AppIcons.FolderShared,
                    tint = SettingsTints.green,
                    title = stringResource(R.string.settings_shared_folders),
                    subtitle = stringResource(R.string.settings_shared_folders_subtitle),
                    onClick = onSharedFoldersClick,
                ),
                SettingsEntry(
                    icon = AppIcons.DriveFileMove,
                    tint = SettingsTints.teal,
                    title = stringResource(R.string.settings_mount_external_folders),
                    subtitle = stringResource(R.string.settings_mount_external_folders_subtitle),
                    onClick = onMountedFoldersClick,
                ),
                SettingsEntry(
                    icon = AppIcons.CloudUpload,
                    tint = SettingsTints.indigo,
                    title = stringResource(R.string.settings_backup_restore),
                    subtitle = stringResource(R.string.settings_backup_restore_subtitle),
                    onClick = onBackupClick,
                ),
            ),
        ),
        SettingsGroup(
            header = stringResource(R.string.network_title),
            entries = listOf(
                SettingsEntry(
                    icon = AppIcons.Lan,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.network_routing_title),
                    subtitle = null,
                    onClick = onNetworkClick,
                ),
                SettingsEntry(
                    icon = AppIcons.Public,
                    tint = SettingsTints.teal,
                    title = stringResource(R.string.network_tailscale),
                    subtitle = null,
                    onClick = onTailscaleClick,
                ),
                SettingsEntry(
                    icon = AppIcons.Router,
                    tint = SettingsTints.orange,
                    title = stringResource(R.string.network_proxies),
                    subtitle = null,
                    onClick = onProxiesClick,
                ),
                SettingsEntry(
                    icon = AppIcons.Dns,
                    tint = SettingsTints.gray,
                    title = stringResource(R.string.network_container_dns),
                    subtitle = null,
                    onClick = onContainerDnsClick,
                ),
            ),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_permissions),
            entries = listOf(
                SettingsEntry(
                    icon = AppIcons.Fingerprint,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_section_permissions),
                    subtitle = stringResource(R.string.settings_permissions_subtitle),
                    onClick = onPermissionsClick,
                ),
            ),
        ),
        SettingsGroup(
            header = stringResource(R.string.bg_section_header),
            entries = listOf(
                SettingsEntry(
                    icon = AppIcons.NotificationsActive,
                    tint = SettingsTints.orange,
                    title = stringResource(R.string.bg_section_header),
                    subtitle = stringResource(R.string.bg_section_subtitle),
                    onClick = onBackgroundClick,
                ),
            ),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_logs),
            entries = listOf(
                SettingsEntry(
                    icon = AppIcons.TextSnippet,
                    tint = SettingsTints.gray,
                    title = stringResource(R.string.settings_section_logs),
                    subtitle = stringResource(R.string.settings_logs_subtitle),
                    onClick = onLogsClick,
                ),
            ),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_about),
            entries = listOf(
                SettingsEntry(
                    icon = AppIcons.Info,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_about_minis),
                    subtitle = stringResource(R.string.settings_about_subtitle),
                    onClick = onAboutClick,
                    showUpdate = updateBadge,
                ),
                SettingsEntry(
                    icon = AppIcons.Article,
                    tint = SettingsTints.green,
                    title = stringResource(R.string.settings_privacy_policy),
                    subtitle = null,
                    // iOS canonical URL — ContentView.swift / AddProviderView.swift
                    onClick = {
                        openExternalUrl(context, "https://openminis.github.io/privacy-policy.html")
                    },
                ),
                SettingsEntry(
                    icon = AppIcons.Feedback,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_feedback),
                    subtitle = null,
                    onClick = { showFeedbackSheet = true },
                ),
            ),
        ),
    )

    // Live search over titles and subtitles. Blank query keeps everything, and a
    // group whose every row is filtered out disappears with its header, so the
    // result list reads as a single short list rather than a run of empty cards.
    val needle = query.trim()
    val visibleGroups = if (needle.isEmpty()) groups else groups.mapNotNull { group ->
        val hits = group.entries.filter { entry ->
            entry.title.contains(needle, ignoreCase = true) ||
                entry.subtitle?.contains(needle, ignoreCase = true) == true
        }
        if (hits.isEmpty()) null else group.copy(entries = hits)
    }

    Scaffold(
        topBar = { SettingsTitleBar(title = stringResource(R.string.settings_title), onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SettingsSearchField(
                query = query,
                onQueryChange = { query = it },
            )

            if (visibleGroups.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_search_empty),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 44.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            } else {
                visibleGroups.forEach { group ->
                    SettingsGroupCard(group = group)
                }
            }

            Spacer(Modifier.height(22.dp))
        }
    }

    if (showFeedbackSheet) {
        ModalBottomSheet(onDismissRequest = { showFeedbackSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                FeedbackSheetItem(
                    icon = AppIcons.BugReport,
                    title = stringResource(R.string.settings_submit_github_issues),
                    onClick = {
                        showFeedbackSheet = false
                        openExternalUrl(context, buildBugReportUrl())
                    },
                )
                FeedbackSheetItem(
                    icon = AppIcons.Send,
                    title = stringResource(R.string.settings_feedback_telegram),
                    onClick = {
                        showFeedbackSheet = false
                        openExternalUrl(context, "https://t.me/+2NzhOJuzRyI1YmM1")
                    },
                )
                FeedbackSheetItem(
                    icon = AppIcons.Email,
                    title = stringResource(R.string.settings_feedback_email),
                    onClick = {
                        showFeedbackSheet = false
                        openExternalUrl(context, buildFeedbackMailto())
                    },
                )
            }
        }
    }
}

// ─── Palette ──────────────────────────────────────────────────────────────────

/** The six semantic tints the mock uses, independent of the MD3 scheme. */
private object SettingsTints {
    val blue = Color(0xFF0A84FF)
    val indigo = Color(0xFF5E5CE6)
    val green = Color(0xFF2FB457)
    val orange = Color(0xFFF08A00)
    val teal = Color(0xFF22A7BE)
    val gray = Color(0xFF8E8E93)
}

// ─── Title bar ────────────────────────────────────────────────────────────────

/**
 * Inline title bar: back arrow and title on ONE row, 56dp tall.
 *
 * Why not TopAppBar: MD3's app bar is 64dp and indents its title slot, which
 * neither matches the mock's 56dp nor its ~12dp arrow→title gap. The back box is
 * 28dp wide (not the usual 40dp) so the 24dp glyph's ink lands 16dp from the
 * edge and the title follows almost immediately; the box is still 40dp tall, so
 * the touch target keeps its vertical reach.
 */
@Composable
private fun SettingsTitleBar(
    title: String,
    onBack: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(start = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.ArrowLeft,
                        contentDescription = stringResource(R.string.settings_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Text(
                    text = title,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.1).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

// ─── Search ───────────────────────────────────────────────────────────────────

@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = Modifier
            .padding(top = 6.dp, start = 16.dp, end = 16.dp)
            .fillMaxWidth()
            .height(38.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = AppIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_search_hint),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ─── Section + rows ───────────────────────────────────────────────────────────

@Composable
private fun SettingsGroupCard(group: SettingsGroup) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
    ) {
        Text(
            text = group.header.uppercaseForDisplay(),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 3.dp, bottom = 6.dp),
        )

        val shape = RoundedCornerShape(13.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    shape = shape,
                ),
        ) {
            group.entries.forEachIndexed { index, entry ->
                SettingsRowItem(
                    entry = entry,
                    showDivider = index < group.entries.lastIndex,
                )
            }
        }
    }
}

@Composable
private fun SettingsRowItem(
    entry: SettingsEntry,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = entry.onClick)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = entry.icon,
                contentDescription = null,
                tint = entry.tint,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = entry.title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.subtitle != null) {
                    Text(
                        text = entry.subtitle,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (entry.showUpdate) {
                UpdatePill()
                Spacer(Modifier.width(2.dp))
            }

            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = AppIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(14.dp),
            )
        }

        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 46.dp)
                    .height(0.5.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            )
        }
    }
}

/** The red「更新」capsule, flush against the chevron. */
@Composable
private fun UpdatePill() {
    Text(
        text = stringResource(R.string.settings_update),
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFFFF453A))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
private fun FeedbackSheetItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Build the GitHub Issues "new bug report" URL with the body pre-filled
 * from the existing bug-report template. Platform / OS version / app
 * version / device model are injected so the report arrives ready to
 * triage instead of asking the user to fill in environment details.
 *
 * URL shape:
 *   https://github.com/OpenMinis/OpenMinis/issues/new
 *     ?template=bug_report.md
 *     &title=[Bug]
 *     &body=<percent-encoded markdown>
 *
 * The body is a Markdown template with sections for Problem Summary,
 * Basic Information (table — auto-filled), Steps to Reproduce, Error
 * Details (fenced code block), Expected Behavior, and Additional
 * Information.
 */
private fun buildBugReportUrl(): String {
    val osVersion = android.os.Build.VERSION.RELEASE
    val sdkInt = android.os.Build.VERSION.SDK_INT
    val versionName = BuildConfig.VERSION_NAME
    val versionCode = BuildConfig.VERSION_CODE
    val manufacturer = android.os.Build.MANUFACTURER
    val model = android.os.Build.MODEL

    // Body matches the spec template. Triple-backtick fences are written
    // as "```" — they survive percent-encoding cleanly. Indentation here
    // is significant: trimIndent() removes the common Kotlin indentation
    // but preserves the Markdown structure as-is.
    val body = """
        ## 📝 Problem Summary

        <!-- Briefly describe the issue you encountered -->


        ## 📱 Basic Information

        | Field | Value |
        |-------|-------|
        | Platform | Android |
        | OS Version | Android $osVersion (API $sdkInt) |
        | Minis Version | $versionName (build $versionCode) |
        | Device Model | $manufacturer $model |

        ## 🔁 Steps to Reproduce

        1.
        2.
        3.

        ## ❌ Error Details

        ```
        paste error here
        ```

        ## ✅ Expected Behavior



        ## 🗂️ Additional Information

    """.trimIndent()

    val encodedBody = java.net.URLEncoder.encode(body, "UTF-8")
    // Title carries a "[Bug] " prefix with a trailing space so the cursor
    // lands after it on GitHub's page; encode the space as %20 explicitly
    // since URLEncoder turns spaces into '+' which GitHub also accepts but
    // the spec calls for the literal "[Bug] " form.
    val title = java.net.URLEncoder.encode("[Bug] ", "UTF-8")
    return "https://github.com/OpenMinis/OpenMinis/issues/new" +
        "?template=bug_report.md" +
        "&title=$title" +
        "&body=$encodedBody"
}

/**
 * Compose a `mailto:` URL with a prefilled subject and body that include
 * app version, Android version, and device model. Mirrors iOS
 * `ContentView.makeFeedbackEmailURL()`.
 */
private fun buildFeedbackMailto(): String {
    val body = """
        Please describe your feedback:


        ---
        App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})
        Android Version: ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})
        Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}

        Screenshot (optional): Please attach a screenshot if relevant.
    """.trimIndent()
    val subject = java.net.URLEncoder.encode("Minis Feedback", "UTF-8")
    val encodedBody = java.net.URLEncoder.encode(body, "UTF-8")
    return "mailto:dev@openminis.app?subject=$subject&body=$encodedBody"
}
