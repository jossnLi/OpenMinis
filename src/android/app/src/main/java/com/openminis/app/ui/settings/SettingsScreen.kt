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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * Settings home — a 1:1 reconstruction of the approved mock
 * (`settings-full-final-v7.png`). Numbers below are measured from that mock,
 * not derived from MD3 defaults:
 *
 *   title bar   56dp row, 24dp arrow, 21sp/500 title, arrow ink 18.8dp from the
 *               screen edge, arrow→title ink gap 11.4dp, title lifted 1.4dp
 *   search      38dp tall, 11dp radius, 6dp under the title bar, filters rows
 *   group       14dp between groups; header 11.5sp, .6sp tracking, 20dp inset
 *   card        16dp margins, 13dp radius, 0.5dp hairline, surface fill
 *   row         52dp min height, 9dp/12dp padding, 22dp duotone glyph,
 *               12dp gap, 14.5sp title, 11.5sp subtitle, divider inset 46dp
 *
 * Glyphs are the mock's own filled, two-tone vectors (body tinted by the row's
 * semantic colour, knockout details painted in the card colour, exactly like
 * the SVG `fill="#fff"` pieces in the design source). The shared mono-line
 * [AppIcons] set is left for the 30-odd sub-pages.
 */

// ─── Data ─────────────────────────────────────────────────────────────────────

/** One tappable row on the settings home. */
private data class SettingsEntry(
    val glyph: SettingsGlyphSpec,
    val tint: Color,
    val title: String,
    val subtitle: String?,
    val onClick: () -> Unit,
    /** Shows the red「更新」pill right before the chevron. */
    val showUpdate: Boolean = false,
)

/** A titled card of rows, plus the one-line footnote under it. */
private data class SettingsGroup(
    val header: String,
    val entries: List<SettingsEntry>,
    val note: String? = null,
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
    onKnowledgeBaseClick: () -> Unit = {},
    /** [T-p2-agent-settings] Settings › Agents (delegation on/off), below Memory. */
    onAgentsClick: () -> Unit = {},
    onAgentToolsClick: () -> Unit = {},
    // [T-mcp-integration-android] MCP Integrations page, listed directly below
    // Memory. Default no-op for callers that haven't wired the route yet.
    onMcpClick: () -> Unit = {},
    onConnectorsClick: () -> Unit = {},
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

    // Section order follows the mock. Network keeps its own group (it exists on
    // both platforms and dropping it would remove a settings bucket) but is
    // styled exactly like every other group.
    val groups = listOf(
        SettingsGroup(
            header = stringResource(R.string.settings_section_llm_providers),
            entries = listOf(
                SettingsEntry(
                    glyph = SettingsGlyphs.CloudKey,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_manage_providers),
                    subtitle = stringResource(R.string.settings_manage_providers_subtitle),
                    onClick = onProvidersClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Layers,
                    tint = SettingsTints.indigo,
                    title = stringResource(R.string.settings_model_groups),
                    subtitle = stringResource(R.string.settings_model_groups_subtitle),
                    onClick = onModelGroupsClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Bars,
                    tint = SettingsTints.green,
                    title = stringResource(R.string.settings_token_usage),
                    subtitle = stringResource(R.string.settings_token_usage_subtitle),
                    onClick = onUsageClick,
                ),
            ),
            note = stringResource(R.string.settings_note_llm),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_appearance),
            entries = listOf(
                SettingsEntry(
                    glyph = SettingsGlyphs.Palette,
                    tint = SettingsTints.orange,
                    title = stringResource(R.string.settings_section_appearance),
                    subtitle = stringResource(R.string.settings_appearance_subtitle),
                    onClick = onAppearanceClick,
                ),
            ),
            note = stringResource(R.string.settings_note_appearance),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_agent_runtime),
            entries = listOf(
                SettingsEntry(
                    glyph = SettingsGlyphs.Sliders,
                    tint = SettingsTints.indigo,
                    title = stringResource(R.string.settings_agent_tools),
                    subtitle = stringResource(R.string.settings_agent_tools_subtitle),
                    onClick = onAgentToolsClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Tree,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_agents),
                    subtitle = stringResource(R.string.settings_agents_subtitle),
                    onClick = onAgentsClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Puzzle,
                    tint = SettingsTints.green,
                    title = stringResource(R.string.settings_skills),
                    subtitle = stringResource(R.string.settings_skills_subtitle),
                    onClick = onSkillsClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Persona,
                    tint = SettingsTints.orange,
                    title = stringResource(R.string.settings_soul),
                    subtitle = stringResource(R.string.settings_soul_subtitle),
                    onClick = onSoulClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Memory,
                    tint = SettingsTints.indigo,
                    title = stringResource(R.string.settings_memory),
                    subtitle = stringResource(R.string.settings_memory_subtitle),
                    onClick = onMemoryClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Memory,
                    tint = SettingsTints.blue,
                    title = "知识库",
                    subtitle = "文档切块索引、挂载目录同步与混合检索 (RAG)",
                    onClick = onKnowledgeBaseClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Grid,
                    tint = SettingsTints.teal,
                    title = "连接器",
                    subtitle = "一键授权 Notion、Figma、GitHub、高德等常用应用",
                    onClick = onConnectorsClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Grid,
                    tint = SettingsTints.teal,
                    title = stringResource(R.string.settings_mcp),
                    subtitle = stringResource(R.string.settings_mcp_subtitle),
                    onClick = onMcpClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Terminal,
                    tint = SettingsTints.gray,
                    title = stringResource(R.string.settings_env_vars),
                    subtitle = stringResource(R.string.settings_env_vars_subtitle),
                    onClick = onEnvVarsClick,
                ),
            ),
            note = stringResource(R.string.settings_note_agent_runtime),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_storage),
            entries = listOf(
                SettingsEntry(
                    glyph = SettingsGlyphs.Drive,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_section_storage),
                    subtitle = stringResource(R.string.settings_storage_subtitle),
                    onClick = onRootfsClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.FolderShare,
                    tint = SettingsTints.green,
                    title = stringResource(R.string.settings_shared_folders),
                    subtitle = stringResource(R.string.settings_shared_folders_subtitle),
                    onClick = onSharedFoldersClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.FolderMount,
                    tint = SettingsTints.teal,
                    title = stringResource(R.string.settings_mount_external_folders),
                    subtitle = stringResource(R.string.settings_mount_external_folders_subtitle),
                    onClick = onMountedFoldersClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.CloudUp,
                    tint = SettingsTints.indigo,
                    title = stringResource(R.string.settings_backup_restore),
                    subtitle = stringResource(R.string.settings_backup_restore_subtitle),
                    onClick = onBackupClick,
                ),
            ),
            note = stringResource(R.string.settings_note_storage),
        ),
        SettingsGroup(
            header = stringResource(R.string.network_title),
            entries = listOf(
                SettingsEntry(
                    glyph = SettingsGlyphs.Route,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.network_routing_title),
                    subtitle = stringResource(R.string.settings_network_routing_subtitle),
                    onClick = onNetworkClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.CloudKey,
                    tint = SettingsTints.teal,
                    title = stringResource(R.string.network_tailscale),
                    subtitle = stringResource(R.string.settings_network_tailscale_subtitle),
                    onClick = onTailscaleClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Sliders,
                    tint = SettingsTints.orange,
                    title = stringResource(R.string.network_proxies),
                    subtitle = stringResource(R.string.settings_network_proxies_subtitle),
                    onClick = onProxiesClick,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Terminal,
                    tint = SettingsTints.gray,
                    title = stringResource(R.string.network_container_dns),
                    subtitle = stringResource(R.string.settings_network_dns_subtitle),
                    onClick = onContainerDnsClick,
                ),
            ),
            note = stringResource(R.string.settings_note_network),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_permissions),
            entries = listOf(
                SettingsEntry(
                    glyph = SettingsGlyphs.KeyCard,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_section_permissions),
                    subtitle = stringResource(R.string.settings_permissions_subtitle),
                    onClick = onPermissionsClick,
                ),
            ),
            note = stringResource(R.string.settings_note_permissions),
        ),
        SettingsGroup(
            header = stringResource(R.string.bg_section_header),
            entries = listOf(
                SettingsEntry(
                    glyph = SettingsGlyphs.Bell,
                    tint = SettingsTints.orange,
                    title = stringResource(R.string.bg_section_header),
                    subtitle = stringResource(R.string.bg_section_subtitle),
                    onClick = onBackgroundClick,
                ),
            ),
            note = stringResource(R.string.settings_note_background),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_logs),
            entries = listOf(
                SettingsEntry(
                    glyph = SettingsGlyphs.LogDoc,
                    tint = SettingsTints.gray,
                    title = stringResource(R.string.settings_section_logs),
                    subtitle = stringResource(R.string.settings_logs_subtitle),
                    onClick = onLogsClick,
                ),
            ),
            note = stringResource(R.string.settings_note_logs),
        ),
        SettingsGroup(
            header = stringResource(R.string.settings_section_about),
            entries = listOf(
                SettingsEntry(
                    glyph = SettingsGlyphs.Info,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_about_minis),
                    subtitle = stringResource(R.string.settings_about_subtitle),
                    onClick = onAboutClick,
                    showUpdate = updateBadge,
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Doc,
                    tint = SettingsTints.green,
                    title = stringResource(R.string.settings_privacy_policy),
                    subtitle = null,
                    // iOS canonical URL — ContentView.swift / AddProviderView.swift
                    onClick = {
                        openExternalUrl(context, "https://openminis.github.io/privacy-policy.html")
                    },
                ),
                SettingsEntry(
                    glyph = SettingsGlyphs.Bubble,
                    tint = SettingsTints.blue,
                    title = stringResource(R.string.settings_feedback),
                    subtitle = null,
                    onClick = { showFeedbackSheet = true },
                ),
            ),
            note = stringResource(R.string.settings_note_about),
        ),
    )

    // Live search over titles and subtitles. A group whose every row is filtered
    // out disappears with its header, so results read as one short list.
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 44.dp),
                    textAlign = TextAlign.Center,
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
internal object SettingsTints {
    val blue = Color(0xFF0A84FF)
    val indigo = Color(0xFF5E5CE6)
    val green = Color(0xFF2FB457)
    val orange = Color(0xFFF08A00)
    val teal = Color(0xFF22A7BE)
    val gray = Color(0xFF8E8E93)
}

// ─── Duotone glyphs (ported from the mock's SVGs) ─────────────────────────────

/**
 * One path of a glyph.
 *
 * [alpha] is the path's own opacity in the design (`.62`, `.35`, …); [strokeWidth]
 * switches the path from fill to stroke; [detail] marks the knockout pieces the
 * design paints with `fill="#fff"` — they are drawn in the CARD colour so the
 * tint underneath shows through as a hole.
 */
internal data class GlyphPath(
    val d: String,
    val alpha: Float = 1f,
    val strokeWidth: Float = 0f,
    val detail: Boolean = false,
)

internal class SettingsGlyphSpec(
    val name: String,
    val paths: List<GlyphPath>,
)

private fun glyph(name: String, vararg paths: GlyphPath) = SettingsGlyphSpec(name, paths.toList())

/** SVG `circle` as path data. */
private fun circ(cx: Float, cy: Float, r: Float): String =
    "M ${cx - r} $cy a $r $r 0 1 0 ${2 * r} 0 a $r $r 0 1 0 ${-2 * r} 0 Z"

/** SVG `rect` with rx as path data (Compose's path parser has no rect node). */
private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float): String {
    val innerW = w - 2 * r
    val innerH = h - 2 * r
    return "M ${x + r} $y h $innerW a $r $r 0 0 1 $r $r v $innerH " +
        "a $r $r 0 0 1 ${-r} $r h ${-innerW} a $r $r 0 0 1 ${-r} ${-r} v ${-innerH} " +
        "a $r $r 0 0 1 $r ${-r} Z"
}

internal object SettingsGlyphs {

    /** Cloud with a keyhole — LLM providers. */
    val CloudKey = glyph(
        "settings_cloud_key",
        GlyphPath(
            "M 7.2 18.6 h 9.7 a 3.75 3.75 0 0 0 .5 -7.46 A 5.6 5.6 0 0 0 6.7 10.4 " +
                "a 4.1 4.1 0 0 0 .5 8.2 Z",
        ),
        GlyphPath(circ(12f, 13.4f, 1.5f), detail = true),
        GlyphPath("M 12 15.1 v 1.6", strokeWidth = 1.5f, detail = true),
    )

    /** Stacked planes — model groups. */
    val Layers = glyph(
        "settings_layers",
        GlyphPath("m 12 3.4 8.4 4.2 -8.4 4.2 L 3.6 7.6 Z"),
        GlyphPath("m 4.8 11.6 7.2 3.6 7.2 -3.6 1.8 .9 -9 4.5 -9 -4.5 Z", alpha = 0.62f),
        GlyphPath("m 4.8 15.6 7.2 3.6 7.2 -3.6 1.8 .9 -9 4.5 -9 -4.5 Z", alpha = 0.35f),
    )

    /** Four rising bars — token usage. */
    val Bars = glyph(
        "settings_bars",
        GlyphPath(rr(3.6f, 12.4f, 3.4f, 7.4f, 1.2f)),
        GlyphPath(rr(9.1f, 9.4f, 3.4f, 10.4f, 1.2f), alpha = 0.72f),
        GlyphPath(rr(14.6f, 6.2f, 3.4f, 13.6f, 1.2f)),
        GlyphPath(rr(20f, 3.6f, 3.4f, 16.2f, 1.2f), alpha = 0.38f),
    )

    /** Painter's palette — appearance. */
    val Palette = glyph(
        "settings_palette",
        GlyphPath(
            "M 12 3.4 c 4.8 0 8.6 3.5 8.6 7.9 0 2.3 -1.7 3.6 -3.6 3.6 h -1.6 " +
                "c -.9 0 -1.5 .6 -1.5 1.4 0 .4 .2 .7 .4 1 .3 .4 .5 .8 .5 1.3 " +
                "0 1 -.8 1.7 -1.9 1.7 -4.9 0 -8.8 -3.8 -8.8 -8.5 S 7.2 3.4 12 3.4 Z",
        ),
        GlyphPath(circ(8.4f, 9f, 1.25f), detail = true),
        GlyphPath(circ(12f, 7.4f, 1.25f), detail = true),
        GlyphPath(circ(15.6f, 9f, 1.25f), detail = true),
        GlyphPath(circ(7.6f, 13f, 1.25f), detail = true),
    )

    /** Two sliders — available tools. */
    val Sliders = glyph(
        "settings_sliders",
        GlyphPath(rr(3.4f, 6.2f, 17.2f, 2.4f, 1.2f)),
        GlyphPath(rr(3.4f, 15.4f, 17.2f, 2.4f, 1.2f), alpha = 0.48f),
        GlyphPath(circ(8.8f, 7.4f, 3.2f), detail = true),
        GlyphPath(circ(8.8f, 7.4f, 2.2f)),
        GlyphPath(circ(15.4f, 16.6f, 3.2f), detail = true),
        GlyphPath(circ(15.4f, 16.6f, 2.2f), alpha = 0.7f),
    )

    /** Named sub-agents hanging off one node. */
    val Tree = glyph(
        "settings_tree",
        GlyphPath(
            "M 8.6 6.4 h 6.8 M 7.6 8.9 l 3.1 6.4 M 16.4 8.9 l -3.1 6.4",
            strokeWidth = 2.1f,
        ),
        GlyphPath(circ(6f, 6.2f, 2.9f)),
        GlyphPath(circ(18f, 6.2f, 2.9f), alpha = 0.55f),
        GlyphPath(circ(12f, 18f, 2.9f), alpha = 0.8f),
    )

    /** Puzzle piece — skills. */
    val Puzzle = glyph(
        "settings_puzzle",
        GlyphPath(
            "M 9.7 4.4 a 2.1 2.1 0 0 1 4.2 0 c 0 .4 -.1 .8 -.3 1.1 h 4.1 " +
                "a 1.5 1.5 0 0 1 1.5 1.5 v 3.3 c .3 -.2 .7 -.3 1.1 -.3 " +
                "a 2.1 2.1 0 0 1 0 4.2 c -.4 0 -.8 -.1 -1.1 -.3 v 3.4 " +
                "a 1.5 1.5 0 0 1 -1.5 1.5 h -3.5 c .2 .3 .3 .7 .3 1.1 " +
                "a 2.1 2.1 0 0 1 -4.2 0 c 0 -.4 .1 -.8 .3 -1.1 H 7.1 " +
                "a 1.5 1.5 0 0 1 -1.5 -1.5 v -3.4 c -.3 .2 -.7 .3 -1.1 .3 " +
                "a 2.1 2.1 0 0 1 0 -4.2 c .4 0 .8 .1 1.1 .3 V 7 " +
                "a 1.5 1.5 0 0 1 1.5 -1.5 h 4.1 c -.2 -.3 -.3 -.7 -.3 -1.1 Z",
        ),
    )

    /** Persona card — SOUL.md. */
    val Persona = glyph(
        "settings_persona",
        GlyphPath(rr(3.4f, 4.6f, 17.2f, 14.8f, 2.8f)),
        GlyphPath(circ(9f, 10.4f, 2.5f), detail = true),
        GlyphPath("M 5.2 17.1 c .7 -2.3 6.9 -2.3 7.6 0 Z", detail = true),
        GlyphPath(rr(14.2f, 9.2f, 4.8f, 1.8f, 0.9f), detail = true),
        GlyphPath(rr(14.2f, 12.8f, 3.4f, 1.8f, 0.9f), alpha = 0.8f, detail = true),
    )

    /** Memory die — persistent knowledge. */
    val Memory = glyph(
        "settings_memory",
        GlyphPath(rr(4.4f, 4.4f, 15.2f, 15.2f, 3.6f)),
        GlyphPath(rr(8.4f, 8.4f, 7.2f, 7.2f, 1.9f), detail = true),
        GlyphPath(rr(10.4f, 10.4f, 3.2f, 3.2f, 1f)),
    )

    /** Bolt with halo — hardware/instruction acceleration. */
    val BoltAccel = glyph(
        "settings_bolt_accel",
        GlyphPath(circ(12f, 12f, 9.5f), alpha = 0.16f),
        GlyphPath("M 13.2 3.6 L 5.8 13 h 5.1 l -1 7.4 L 18.2 11 h -5 Z"),
    )

    /** Shield with keyhole — offline zero-credential privacy. */
    val ShieldLock = glyph(
        "settings_shield_lock",
        GlyphPath("M 12 2.8 L 4.6 5.8 v 5.8 c 0 4.8 3.2 8.9 7.4 10 c 4.2 -1.1 7.4 -5.2 7.4 -10 V 5.8 L 12 2.8 Z"),
        GlyphPath(circ(12f, 11.2f, 1.7f), detail = true),
        GlyphPath("M 12 12.6 v 2.8", strokeWidth = 1.7f, detail = true),
    )

    /** Filled chat bubble with three knockout dots — conversational model. */
    val ChatDots = glyph(
        "settings_chat_dots",
        GlyphPath(
            "M 4.2 5.4 h 15.6 a 2.4 2.4 0 0 1 2.4 2.4 v 8.4 a 2.4 2.4 0 0 1 -2.4 2.4 " +
                "H 9.2 L 5 21.6 V 18.6 H 4.2 a 2.4 2.4 0 0 1 -2.4 -2.4 V 7.8 a 2.4 2.4 0 0 1 2.4 -2.4 Z",
        ),
        GlyphPath(circ(8.6f, 12f, 1.25f), detail = true),
        GlyphPath(circ(12f, 12f, 1.25f), detail = true),
        GlyphPath(circ(15.4f, 12f, 1.25f), detail = true),
    )

    /** Speedometer dial — on-device inference benchmark. */
    val SpeedDial = glyph(
        "settings_speed_dial",
        GlyphPath(
            "M 12 4.5 a 8.5 8.5 0 0 0 -8.5 8.5 c 0 2.3 0.9 4.4 2.4 5.9 l 1.6 -1.6 " +
                "a 6.3 6.3 0 1 1 9 0 l 1.6 1.6 A 8.5 8.5 0 0 0 12 4.5 Z",
            alpha = 0.28f,
        ),
        GlyphPath("M 12 4.5 a 8.5 8.5 0 0 1 7.6 4.7 l -2 1 a 6.3 6.3 0 0 0 -5.6 -3.5 Z"),
        GlyphPath("m 12 13 4.2 -4.2", strokeWidth = 2.2f),
        GlyphPath(circ(12f, 13f, 2f)),
    )

    /** Four tiles — MCP servers. */
    val Grid = glyph(
        "settings_grid",
        GlyphPath(rr(3.6f, 3.6f, 7.6f, 7.6f, 2.1f)),
        GlyphPath(rr(12.8f, 3.6f, 7.6f, 7.6f, 2.1f), alpha = 0.6f),
        GlyphPath(rr(3.6f, 12.8f, 7.6f, 7.6f, 2.1f), alpha = 0.6f),
        GlyphPath(rr(12.8f, 12.8f, 7.6f, 7.6f, 2.1f), alpha = 0.33f),
    )

    /** Terminal window — environment variables. */
    val Terminal = glyph(
        "settings_terminal",
        GlyphPath(rr(3.2f, 5f, 17.6f, 14f, 3.2f)),
        GlyphPath(
            "m 9.8 9.6 -3 2.4 3 2.4 M 14.2 9.6 l 3 2.4 -3 2.4",
            strokeWidth = 1.9f,
            detail = true,
        ),
    )

    /** Drive with a status lamp — storage. */
    val Drive = glyph(
        "settings_drive",
        GlyphPath(rr(3.2f, 5f, 17.6f, 14f, 3f)),
        GlyphPath(rr(6.2f, 8.2f, 8.4f, 1.9f, 0.95f), detail = true),
        GlyphPath(rr(6.2f, 11.8f, 5.6f, 1.9f, 0.95f), alpha = 0.8f, detail = true),
        GlyphPath(circ(17f, 13.2f, 1.3f), detail = true),
    )

    /** Folder with an out-arrow — shared folders. */
    val FolderShare = glyph(
        "settings_folder_share",
        GlyphPath(
            "M 3.4 8.2 a 2.5 2.5 0 0 1 2.5 -2.5 H 9 l 1.9 2 h 6.6 " +
                "a 2.5 2.5 0 0 1 2.5 2.5 v 7 a 2.5 2.5 0 0 1 -2.5 2.5 H 5.9 " +
                "a 2.5 2.5 0 0 1 -2.5 -2.5 Z",
        ),
        GlyphPath(
            "M 12 10.8 v 4.2 m 0 0 1.7 -1.7 M 12 15 l -1.7 -1.7",
            strokeWidth = 1.8f,
            detail = true,
        ),
    )

    /** Two shelves with a down-arrow — mount external folder. */
    val FolderMount = glyph(
        "settings_folder_mount",
        GlyphPath(rr(3.2f, 4.2f, 17.6f, 7.6f, 2.4f)),
        GlyphPath(rr(3.2f, 14f, 17.6f, 5.8f, 2.2f), alpha = 0.5f),
        GlyphPath(
            "M 12 8.4 v 4.6 m 0 0 1.9 -1.9 M 12 13 L 10.1 11.1",
            strokeWidth = 1.9f,
            detail = true,
        ),
    )

    /** Cloud with an up-arrow — backup & restore. */
    val CloudUp = glyph(
        "settings_cloud_up",
        GlyphPath(
            "M 7.4 19 h 9.2 a 3.7 3.7 0 0 0 .5 -7.36 A 5.5 5.5 0 0 0 6.9 10.9 " +
                "A 4 4 0 0 0 7.4 19 Z",
        ),
        GlyphPath(
            "M 12 16.2 v -5.1 m 0 0 2 2 m -2 -2 -2 2",
            strokeWidth = 1.9f,
            detail = true,
        ),
    )

    /** Access card with a check — permissions. */
    val KeyCard = glyph(
        "settings_keycard",
        GlyphPath(rr(3.2f, 5.4f, 17.6f, 13.2f, 2.9f)),
        GlyphPath(rr(6f, 9f, 5f, 2f, 1f), detail = true),
        GlyphPath(
            "m 14.4 12.9 1.9 1.9 3.3 -3.5",
            strokeWidth = 1.9f,
            detail = true,
        ),
    )

    /** A→B route with two endpoints — network routing. */
    val Route = glyph(
        "settings_route",
        GlyphPath(
            "M 4.6 17.2 h 4.6 a 3 3 0 0 0 3 -3 V 9.8 a 3 3 0 0 1 3 -3 h 3.4",
            strokeWidth = 2.1f,
        ),
        GlyphPath(circ(4.4f, 17.2f, 2.6f)),
        GlyphPath(circ(19.6f, 6.8f, 2.6f), alpha = 0.6f),
    )

    /** Bell — background & notifications. */
    val Bell = glyph(
        "settings_bell",
        GlyphPath(
            "M 12 3.2 a 6.1 6.1 0 0 0 -6.1 6.1 v 4.2 L 4 17 h 16 l -1.9 -3.5 " +
                "V 9.3 A 6.1 6.1 0 0 0 12 3.2 Z",
        ),
        GlyphPath(
            "M 9.8 19.2 a 2.4 2.4 0 0 0 4.4 0",
            strokeWidth = 2.1f,
        ),
    )

    /** Folded page with rules — logs. */
    val LogDoc = glyph(
        "settings_log_doc",
        GlyphPath("M 6 3.4 h 7.4 L 19.2 9 v 11.6 H 6 Z"),
        GlyphPath("M 13.4 3.4 V 9 h 5.8", alpha = 0.5f, detail = true),
        GlyphPath("M 9 12.4 h 6 M 9 15.6 h 4", strokeWidth = 1.8f, detail = true),
    )

    /** Info disc — about. */
    val Info = glyph(
        "settings_info",
        GlyphPath(circ(12f, 12f, 8.8f)),
        GlyphPath("M 12 10.8 v 5.4", strokeWidth = 2.1f, detail = true),
        GlyphPath(circ(12f, 7.8f, 1.25f), detail = true),
    )

    /** Folded page with thicker rules — privacy policy. */
    val Doc = glyph(
        "settings_doc",
        GlyphPath("M 5.2 3.4 h 8.2 l 5.4 5.4 v 11.8 H 5.2 Z"),
        GlyphPath("M 13.4 3.4 v 5.4 h 5.4", alpha = 0.55f, detail = true),
        GlyphPath("M 8.6 12.6 h 6.8 M 8.6 15.8 h 4.6", strokeWidth = 1.8f, detail = true),
    )

    /** Speech bubble — feedback. */
    val Bubble = glyph(
        "settings_bubble",
        GlyphPath(
            "M 20.4 11.4 c 0 3.9 -3.8 7 -8.4 7 -1 0 -2 -.15 -2.9 -.44 " +
                "L 4.4 19.6 l 1.4 -3.7 a 6.6 6.6 0 0 1 -1.4 -4.5 " +
                "c 0 -3.9 3.8 -7 8.4 -7 s 7.6 3.1 7.6 7 Z",
        ),
        GlyphPath(circ(9.6f, 11.6f, 1.15f), detail = true),
        GlyphPath(circ(12.6f, 11.6f, 1.15f), detail = true),
        GlyphPath(circ(15.6f, 11.6f, 1.15f), detail = true),
    )

    /** Friendly agent bot — persona role badge. */
    val AgentBot = glyph(
        "settings_agent_bot",
        GlyphPath(rr(10.9f, 2.8f, 2.2f, 3.2f, 1.1f), alpha = 0.55f),
        GlyphPath(rr(2.4f, 10.2f, 2.4f, 5.2f, 1.2f), alpha = 0.48f),
        GlyphPath(rr(19.2f, 10.2f, 2.4f, 5.2f, 1.2f), alpha = 0.48f),
        GlyphPath(rr(4.4f, 5.8f, 15.2f, 13.8f, 4.4f)),
        GlyphPath(circ(9.4f, 11.8f, 1.5f), detail = true),
        GlyphPath(circ(14.6f, 11.8f, 1.5f), detail = true),
        GlyphPath(rr(9.2f, 15.2f, 5.6f, 1.6f, 0.8f), detail = true),
    )

    /** Fountain pen nib — writing & editing persona. */
    val WriterPen = glyph(
        "settings_writer_pen",
        GlyphPath("M 14.8 3.6 l 5.6 5.6 l -2.4 2.4 l -5.6 -5.6 Z", alpha = 0.48f),
        GlyphPath("M 12.2 6.2 l 5.6 5.6 l -3.6 7.4 l -9.2 1.8 l 1.8 -9.2 Z"),
        GlyphPath("M 5.4 18.6 L 10.6 13.4", strokeWidth = 1.7f, detail = true),
        GlyphPath(circ(11.6f, 12.4f, 1.35f), detail = true),
    )

    /** Open book — scholar & tutor persona. */
    val ScholarBook = glyph(
        "settings_scholar_book",
        GlyphPath("M 3.6 5.6 a 2 2 0 0 1 2 -2 h 4.6 a 3 3 0 0 1 1.8 .6 v 15.2 a 3 3 0 0 0 -1.8 -.6 H 5.6 a 2 2 0 0 1 -2 -2 Z"),
        GlyphPath("M 20.4 5.6 a 2 2 0 0 0 -2 -2 h -4.6 a 3 3 0 0 0 -1.8 .6 v 15.2 a 3 3 0 0 1 1.8 -.6 h 4.6 a 2 2 0 0 0 2 -2 Z", alpha = 0.52f),
        GlyphPath("M 6.2 8.2 h 3.2 M 6.2 11.4 h 3.2", strokeWidth = 1.5f, detail = true),
    )

    /** Compass dial — research & exploration persona. */
    val Compass = glyph(
        "settings_compass",
        GlyphPath(circ(12f, 12f, 8.8f)),
        GlyphPath("M 15.8 8.2 L 13.6 13.6 L 8.2 15.8 L 10.4 10.4 Z", detail = true),
        GlyphPath(circ(12f, 12f, 1.25f)),
    )

    /** Calendar card with checkmark — productivity planner persona. */
    val Planner = glyph(
        "settings_planner",
        GlyphPath(rr(3.6f, 5.2f, 16.8f, 15.2f, 3.2f)),
        GlyphPath(rr(7.4f, 2.8f, 2.2f, 3.8f, 1.1f), alpha = 0.55f),
        GlyphPath(rr(14.4f, 2.8f, 2.2f, 3.8f, 1.1f), alpha = 0.55f),
        GlyphPath("M 8.6 13.4 l 2.3 2.3 l 4.6 -4.8", strokeWidth = 2.1f, detail = true),
    )

    /** Photo frame — custom image / sidecar indicator. */
    val Photo = glyph(
        "settings_photo",
        GlyphPath(rr(3.4f, 4.4f, 17.2f, 15.2f, 3.2f)),
        GlyphPath(circ(8.6f, 9.2f, 1.7f), detail = true),
        GlyphPath("M 5.4 17.2 L 10.2 12.2 L 13.4 15.2 L 15.6 13 L 18.8 17.2 Z", detail = true),
    )

    /** Circular undo arrow with soft halo — restore default. */
    val Restore = glyph(
        "settings_restore",
        GlyphPath(circ(12f, 12f, 9.2f), alpha = 0.14f),
        GlyphPath("M 7.8 9.2 H 5.2 V 6.6 M 5.8 9.2 a 6.4 6.4 0 1 1 1.1 7.2", strokeWidth = 2.0f),
    )

    /** User silhouette — personal profile default badge. */
    val UserBadge = glyph(
        "settings_user_badge",
        GlyphPath(circ(12f, 8.2f, 3.8f)),
        GlyphPath("M 4.8 19.4 c 0 -3.6 3.2 -5.6 7.2 -5.6 s 7.2 2 7.2 5.6 a 1.2 1.2 0 0 1 -1.2 1.2 H 6 a 1.2 1.2 0 0 1 -1.2 -1.2 Z", alpha = 0.55f),
    )
}

/** Rasterises a glyph with the row tint and the card colour as its knockout. */
private fun SettingsGlyphSpec.toVector(tint: Color, cardColor: Color): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    paths.forEach { path ->
        val color = (if (path.detail) cardColor else tint).copy(alpha = path.alpha)
        builder.addPath(
            pathData = addPathNodes(path.d),
            fill = if (path.strokeWidth <= 0f) SolidColor(color) else null,
            stroke = if (path.strokeWidth > 0f) SolidColor(color) else null,
            strokeLineWidth = path.strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}

@Composable
internal fun SettingsGlyphView(
    spec: SettingsGlyphSpec,
    tint: Color,
    size: Dp = 22.dp,
    knockoutColor: Color = MaterialTheme.colorScheme.surface,
) {
    val vector = remember(spec, tint, knockoutColor) { spec.toVector(tint, knockoutColor) }
    Icon(
        imageVector = vector,
        contentDescription = null,
        tint = Color.Unspecified,
        modifier = Modifier.size(size),
    )
}

/**
 * The "cloud + keyhole" mark, drawable from screens outside this file.
 *
 * The provider list's empty state sits one tap away from the settings row that
 * opens it, so it shows the same glyph rather than a look-alike: one vector, one
 * tint, and a change here propagates to both.
 *
 * [cardColor] must match the surface behind the glyph — the knockout paths (the
 * keyhole ring and its stem) are painted in that colour, and a mismatch shows up
 * as a pale blot on the card.
 */
@Composable
internal fun SettingsProviderGlyph(
    tint: Color,
    cardColor: Color,
    modifier: Modifier = Modifier,
) {
    val vector = remember(tint, cardColor) { SettingsGlyphs.CloudKey.toVector(tint, cardColor) }
    Icon(
        imageVector = vector,
        contentDescription = null,
        tint = Color.Unspecified,
        modifier = modifier,
    )
}

// ─── Title bar ────────────────────────────────────────────────────────────────

/**
 * Inline title bar: back arrow at the start, title centred on the screen, 56dp
 * tall — the same geometry as [com.openminis.app.ui.components.MinisTopBar].
 *
 * [T-settings-title-centred] It used to be a Row: a 40dp back box then a 21sp
 * left-aligned title. Settings was the last page whose header did not centre its
 * title, so landing here after any sub-page read as a different app — and the
 * title's ink started at 50dp while every other header's title sits on the
 * screen's centreline. Centring it with the standard 76dp gutters (which keep a
 * long name clear of the arrow) and the shared 16sp / SemiBold / -0.22sp spec
 * makes this header identical to the other 27.
 *
 * The old 1.4dp optical lift and 6dp pull were compensation for left-aligned CJK
 * ink in a Row; a centred single line needs neither, so both are gone.
 */
@Composable
private fun SettingsTitleBar(
    title: String,
    onBack: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.statusBarsPadding()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 4.dp)
                        .size(width = 40.dp, height = 40.dp)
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
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 76.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.22).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), shape)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = AppIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_search_hint),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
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
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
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
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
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

        // 分组说明：卡片下方一行，和组头同 20dp 缩进，距卡片 6dp。
        if (group.note != null) {
            Text(
                text = group.note,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                lineHeight = 15.sp,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
            )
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
            SettingsGlyphView(spec = entry.glyph, tint = entry.tint)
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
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
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                modifier = Modifier.size(14.dp),
            )
        }

        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 46.dp)
                    .height(0.5.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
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
