package com.openminis.app.ui.settings

import com.openminis.app.ui.components.MinisTopBarIconButton
import com.openminis.app.ui.components.MinisTopBar
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.R
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.DialogTextField

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.openminis.app.ui.components.safeLaunchPicker
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.data.repository.SkillRepository
import com.openminis.app.ui.markdown.MarkdownText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Inline state for the three update actions on [SkillDetailScreen]
 * (T154). Drives the status row right under the buttons so the user
 * sees a spinner / stringResource(R.string.skill_detail_updated) / failure reason without leaving the
 * detail screen.
 */
private sealed class UpdateStatus {
    data object Idle : UpdateStatus()
    data class InProgress(val label: String) : UpdateStatus()
    data object Done : UpdateStatus()
    data class Failed(val reason: String) : UpdateStatus()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillsManagementScreen(
    skillRepository: SkillRepository,
    providerRepository: ProviderRepository? = null,
    onBack: () -> Unit,
    onSkillClick: (String) -> Unit = {},
    onMinisSkillsClick: () -> Unit = {},
) {
    val skills by skillRepository.skills.collectAsState()
    var showImportSheet by remember { mutableStateOf(false) }
    var showMarketplace by remember { mutableStateOf(false) }
    var deleteSkillId by remember { mutableStateOf<String?>(null) }
    var showAddMenu by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val context = LocalContext.current

    // Sort preference — persisted like the file browser's (SharedPreferences,
    // default name ascending). Mirrors iOS skillsList.sortKey/sortAscending.
    val sortPrefs = remember {
        context.getSharedPreferences("skills_prefs", android.content.Context.MODE_PRIVATE)
    }
    var sortByModified by remember { mutableStateOf(sortPrefs.getBoolean("sort_by_modified", false)) }
    var sortAscending by remember { mutableStateOf(sortPrefs.getBoolean("sort_ascending", true)) }

    val filteredSkills by remember(skills) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            val base = if (q.isEmpty()) skills
            else skills.filter {
                it.name.lowercase().contains(q) || it.description.lowercase().contains(q)
            }
            val sorted = if (sortByModified) base.sortedBy { it.updatedAt }
            else base.sortedBy { it.name.lowercase() }
            if (sortAscending) sorted else sorted.reversed()
        }
    }

    // T-skillscan: rescan on screen entry so a skill that was installed in
    // the active chat (e.g. via shell `git clone` into skillsDir, which
    // bypasses the SKILL.md file_write hook) is picked up the moment the
    // user opens this list, instead of requiring a process restart.
    LaunchedEffect(Unit) {
        skillRepository.reloadFromDisk()
    }

    if (showMarketplace) {
        SkillMarketplaceScreen(
            skillRepository = skillRepository,
            providerRepository = providerRepository,
            onBack = { showMarketplace = false },
        )
        return
    }

    SettingsScaffold(
        title = stringResource(R.string.skill_title),
        onBack = onBack,
        // T75-part1 already moved Add off the FAB onto the top-bar action
        // slot; kept here for visual continuity with the rest of Settings.
        actions = {
            // Sort menu — same structure as the file browser's MoreMenu
            // (sort-key items with check marks, divider, direction toggle).
            Box {
                var sortMenuExpanded by remember { mutableStateOf(false) }
                SettingsTopBarTextAction(
                    text = stringResource(R.string.common_sort),
                    onClick = { sortMenuExpanded = true },
                )
                com.openminis.app.ui.components.MinisMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.filebrowser_sort_name)) },
                        leadingIcon = {
                            if (!sortByModified) Icon(AppIcons.CheckBox, contentDescription = null)
                            else Spacer(modifier = Modifier.size(24.dp))
                        },
                        onClick = {
                            sortByModified = false
                            sortPrefs.edit().putBoolean("sort_by_modified", false).apply()
                            sortMenuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.filebrowser_sort_modified)) },
                        leadingIcon = {
                            if (sortByModified) Icon(AppIcons.CheckBox, contentDescription = null)
                            else Spacer(modifier = Modifier.size(24.dp))
                        },
                        onClick = {
                            sortByModified = true
                            sortPrefs.edit().putBoolean("sort_by_modified", true).apply()
                            sortMenuExpanded = false
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(
                                if (sortAscending) R.string.filebrowser_sort_ascending
                                else R.string.filebrowser_sort_descending
                            ))
                        },
                        leadingIcon = {
                            Icon(
                                if (sortAscending) AppIcons.ArrowUpward else AppIcons.ArrowDownward,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            sortAscending = !sortAscending
                            sortPrefs.edit().putBoolean("sort_ascending", sortAscending).apply()
                            sortMenuExpanded = false
                        },
                    )
                }
            }
            SettingsTopBarTextAction(
                text = stringResource(R.string.skill_marketplace_short),
                onClick = { showMarketplace = true },
            )
            SettingsTopBarTextAction(
                text = stringResource(R.string.common_add),
                onClick = { showAddMenu = true },
            )
        },
    ) {
        // Search bar — filters by skill name + description. Sits above the
        // section so it's discoverable without scrolling on a long list.
        //
        // [T-paper-skills] DialogTextField drew an M3 outlined pill; the paper
        // field is a wash row with the same hairline as the cards below it.
        if (skills.isNotEmpty()) {
            SettingsSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(R.string.skills_search_placeholder),
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        SettingsSection {
            SettingsRow(
                title = "技能广场",
                subtitle = "浏览国内外精选 Agent Skill，一键添加至本地技能",
                icon = AppIcons.Apps,
                showChevron = true,
                showDivider = false,
                onClick = { showMarketplace = true },
            )
        }

        SettingsSection(
            header = stringResource(R.string.skill_section_installed),
            footer = stringResource(R.string.skill_section_footer),
        ) {
            if (skills.isEmpty()) {
                // Centred empty-state inside the section card so the empty
                // state is visually owned by the card.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // [T-paper-skills] Ink at 24%, not `onSurfaceVariant` at 30%:
                    // the empty state is a mark on the paper, and a second grey
                    // token here read as a disabled control.
                    // [T-paper-icons] A puzzle piece, not a page: an empty skill
                    // list is "no capabilities installed yet", and the page glyph
                    // read as "no documents".
                    Icon(
                        AppIcons.Extension,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
                    )
                    Text(
                        stringResource(R.string.skill_empty_title),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        stringResource(R.string.skill_empty_action),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                }
            } else if (filteredSkills.isEmpty()) {
                Text(
                    text = stringResource(R.string.skills_search_no_match, searchQuery),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                )
            } else {
                filteredSkills.forEachIndexed { index, skill ->
                    // [T-paper-skills] The source badge keeps its glyph but loses
                    // its colour: which store a skill came from is answered by
                    // the shape, and a blue/green mark beside every switch made
                    // the list the only place with hue.
                    val (badgeIcon, _) = sourceIconAndColor(skill.importSource)
                    // [T-android-skill-copy-source-url] Long-press offers "Copy
                    // Source URL" for a skill installed from one; the others
                    // keep a plain tappable row.
                    val sourceUrl = SkillSourceUrl.copyable(skill)
                    var menuExpanded by remember(skill.id) { mutableStateOf(false) }
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                    Box {
                    SettingsRow(
                        title = skill.name,
                        subtitle = skill.description.takeIf { it.isNotEmpty() }?.let { stripMarkdown(it) },
                        showChevron = true,
                        showDivider = index < filteredSkills.size - 1,
                        onClick = { onSkillClick(skill.id) },
                        onLongClick = sourceUrl?.let {
                            {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                menuExpanded = true
                            }
                        },
                        trailing = {
                            // Source badge + Switch. Wrapping in a Row keeps
                            // them visually grouped before the row's chevron.
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    badgeIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                    // [T-paper-icons] 16dp: at 14dp the source
                                    // glyph (terminal / link / archive / chat)
                                    // was too small to read at a glance.
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                SettingsSwitch(
                                    checked = skill.isEnabled,
                                    onCheckedChange = { skillRepository.setEnabled(skill.id, it) },
                                )
                            }
                        },
                    )
                    if (sourceUrl != null) {
                        com.openminis.app.ui.components.MinisMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.skill_copy_source_url)) },
                                leadingIcon = { Icon(AppIcons.ContentCopy, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    SkillSourceUrl.copy(context, sourceUrl)
                                },
                            )
                        }
                    }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showAddMenu) {
        // [T-paper-skills] The add menu is the same sheet as every other picker
        // in settings: paper container, drag handle, 52dp rows on the hairline.
        // It used to be an M3 sheet (white, 32dp bottom pad) with 20dp rows and
        // a full-bleed divider.
        ModalBottomSheet(
            onDismissRequest = { showAddMenu = false },
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = null,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 34.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                    )
                }
                Spacer(Modifier.height(8.dp))
                // [T-paper-icons] "Import" takes something from outside, so the
                // glyph shows an arrow coming in rather than another document.
                SheetAction(
                    icon = AppIcons.FileDownload,
                    label = stringResource(R.string.skill_import_modal_title),
                    onClick = {
                        showAddMenu = false
                        showImportSheet = true
                    },
                )
                SettingsHairline(startInset = 16.dp)
                // AppIcons.Language is the translate glyph (a 文/A), which read
                // as "change language" on a row that browses the in-app store.
                SheetAction(
                    icon = AppIcons.Apps,
                    label = stringResource(R.string.skill_minis_skills_modal),
                    onClick = {
                        showAddMenu = false
                        onMinisSkillsClick()
                    },
                )
            }
        }
    }

    if (showImportSheet) {
        SkillImportSheet(
            skillRepository = skillRepository,
            onDismiss = { showImportSheet = false },
        )
    }

    if (deleteSkillId != null) {
        val skill = skills.find { it.id == deleteSkillId }
        // [T-paper-skills] MinisAlertDialog owns the paper dialog: red
        // destructive confirm, 13.5sp explanation, ink title.
        MinisAlertDialog(
            onDismissRequest = { deleteSkillId = null },
            title = stringResource(R.string.skill_delete_confirm_title, skill?.name ?: ""),
            text = stringResource(R.string.skill_delete_confirm_text),
            confirmText = stringResource(R.string.common_delete),
            onConfirm = {
                deleteSkillId?.let { skillRepository.delete(it) }
                deleteSkillId = null
            },
            isDestructive = true,
        )
    }
}

/**
 * [T-paper-skills] One action inside a paper sheet: 52dp tall, 22dp ink glyph,
 * 12dp gap, 14.5sp label — the same row the cards use, so a sheet and a card
 * are recognisably the same page.
 */
@Composable
private fun SheetAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

// ─── Import Sheet (3 modes: URL / Paste / File) ─────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SkillImportSheet(
    skillRepository: SkillRepository,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var urlText by remember { mutableStateOf("") }
    var pasteContent by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // File picker
    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            // [T-android-skill-import-zip] Read raw bytes so we can branch on
            // file magic. The previous code piped the InputStream straight
            // through `bufferedReader().readText()`, which corrupted any
            // .zip / .skill bundle into garbage UTF-8 and surfaced as
            // "Invalid SKILL.md content". Skills shared as bundles
            // (scripts/, references/, assets/) are the common case on iOS;
            // matching here aligns Android with iOS
            // `SkillsManagementView.documentPicker` + `SkillStore.importFromArchive`.
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null) {
                errorText = "Failed to read file"
                return@rememberLauncherForActivityResult
            }
            // PK\x03\x04 = standard ZIP local file header; PK\x05\x06 is the
            // empty-archive EOCD; PK\x07\x08 is a spanned/split archive. Accept
            // all three so split exports from less-common zip tools don't fall
            // into the text path. URI may not preserve the filename extension
            // (some DocumentsProviders / share targets strip it), so magic-byte
            // sniffing is more reliable than `.zip` / `.skill` checks.
            val isZip = bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
                (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())
            if (isZip) {
                val result = skillRepository.importFromArchive(
                    java.io.ByteArrayInputStream(bytes),
                )
                if (result != null) onDismiss()
                else errorText = "Invalid skill archive — no SKILL.md found at the root or one directory deep"
            } else {
                val content = String(bytes, Charsets.UTF_8)
                val result = skillRepository.importFromContent(content, SkillRepository.ImportSource.FILE)
                if (result != null) onDismiss()
                else errorText = "Invalid SKILL.md content"
            }
        } catch (e: Exception) {
            errorText = "Failed to read file: ${e.message}"
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.skill_import_modal_title), style = MaterialTheme.typography.titleMedium)

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0; errorText = null }) {
                    Text(stringResource(R.string.skill_import_tab_url), modifier = Modifier.padding(12.dp))
                }
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1; errorText = null }) {
                    Text(stringResource(R.string.skill_import_tab_paste), modifier = Modifier.padding(12.dp))
                }
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2; errorText = null }) {
                    Text(stringResource(R.string.skill_import_tab_file), modifier = Modifier.padding(12.dp))
                }
            }

            when (selectedTab) {
                0 -> {
                    Text(
                        stringResource(R.string.skill_import_url_instruction),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    DialogTextField(
                        value = urlText,
                        onValueChange = { urlText = it; errorText = null },
                        placeholder = stringResource(R.string.skill_import_url_placeholder),
                        singleLine = true,
                        isError = errorText != null,
                    )
                }
                1 -> {
                    Text(
                        stringResource(R.string.skill_import_paste_instruction),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    DialogTextField(
                        value = pasteContent,
                        onValueChange = { pasteContent = it; errorText = null },
                        modifier = Modifier.height(200.dp),
                        singleLine = false,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        isError = errorText != null,
                    )
                }
                2 -> {
                    Text(
                        stringResource(R.string.skill_import_file_instruction),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MinisTextButton(
                        onClick = { fileLauncher.safeLaunchPicker("*/*", context, "SkillsManagement") },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.skill_import_file_button)) }
                }
            }

            if (errorText != null) {
                Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            if (selectedTab < 2) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    MinisTextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
                    MinisTextButton(
                        onClick = {
                            when (selectedTab) {
                                0 -> {
                                    if (urlText.isBlank()) { errorText = context.getString(R.string.skill_import_error_no_url); return@MinisTextButton }
                                    isLoading = true
                                    scope.launch {
                                        try {
                                            // importFromGitHub fetches SKILL.md AND recurses through
                                            // the GitHub Contents API so bundled scripts/references
                                            // land on disk. The old downloadSkillFromUrl +
                                            // importFromContent path only grabbed SKILL.md, leaving
                                            // skills like douyin-downloader non-runnable because the
                                            // sibling python scripts never made it to local storage.
                                            val result = skillRepository.importFromGitHub(urlText.trim())
                                            if (result != null) onDismiss() else errorText = context.getString(R.string.skill_import_error_invalid)
                                        } catch (e: Exception) { errorText = "Error: ${e.message}" }
                                        finally { isLoading = false }
                                    }
                                }
                                1 -> {
                                    val result = skillRepository.importFromContent(pasteContent)
                                    if (result != null) onDismiss()
                                    else errorText = context.getString(R.string.skill_import_error_format)
                                }
                            }
                        },
                        enabled = when (selectedTab) { 0 -> urlText.isNotBlank() && !isLoading; 1 -> pasteContent.isNotBlank(); else -> false },
                    ) { Text(if (isLoading) stringResource(R.string.skill_import_in_progress) else stringResource(R.string.skill_import_submit)) }
                }
            }
        }
    }
}

private fun downloadSkillFromUrl(url: String): String? {
    val rawUrl = if (url.contains("github.com") && url.contains("/blob/")) {
        url.replace("github.com", "raw.githubusercontent.com").replace("/blob/", "/")
    } else if (url.contains("github.com") && !url.contains("raw.githubusercontent.com")) {
        val withFile = if (!url.endsWith("SKILL.md")) "$url/SKILL.md" else url
        withFile.replace("github.com", "raw.githubusercontent.com").replace("/blob/", "/").replace("/tree/", "/")
    } else url

    // [FEAT-261021-16] Follows the default route in Settings > Network.
    return com.openminis.app.network.NetworkUrlRequest.open(
        com.openminis.app.network.NetworkHttp.DEFAULT_TAG, rawUrl, connectTimeoutMs = 15_000, readTimeoutMs = 15_000,
    ).use { r -> if (r.code == 200) r.text() else null }
}

// ─── Skill Detail Sheet ─────────────────────────────────────────────────────

// ─── Skill Detail Screen (full page, matching iOS) ──────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillDetailScreen(
    skillId: String,
    skillRepository: SkillRepository,
    onBack: () -> Unit,
    onFileClick: (String, String) -> Unit = { _, _ -> },
) {
    val skills by skillRepository.skills.collectAsState()
    val skill = skills.find { it.id == skillId }
    var deleted by remember { mutableStateOf(false) }

    if (skill == null && !deleted) { onBack(); return }
    if (skill == null) return // Already deleted, just stop rendering

    var showDeleteDialog by remember { mutableStateOf(false) }
    // T155: name editing now happens in a modal dialog instead of an inline
    // text field — matches the rest of the app's "edit a single string"
    // affordances and avoids the layout jiggle the inline OutlinedTextField
    // caused on a row that's otherwise quiet.
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(skill.name) }

    // T154: replace stub state. Each update action drives `updateStatus` which
    // surfaces inline feedback ("Updating…" / stringResource(R.string.skill_detail_updated) / "Failed: …") next to
    // the button row, clearing itself ~3 s after a terminal result so a slow
    // user can still read it without leaving a permanent banner.
    var updateStatus by remember { mutableStateOf<UpdateStatus>(UpdateStatus.Idle) }
    // [T-android-skill-export] Guards the share button while the zip is being
    // built off the main thread, so a double-tap can't spawn two exports.
    var isExporting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(updateStatus) {
        if (updateStatus is UpdateStatus.Done || updateStatus is UpdateStatus.Failed) {
            kotlinx.coroutines.delay(3000)
            updateStatus = UpdateStatus.Idle
        }
    }
    val fileUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        updateStatus = UpdateStatus.InProgress(context.getString(R.string.skill_detail_status_reading))
        try {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }
            if (content.isNullOrBlank()) {
                updateStatus = UpdateStatus.Failed(context.getString(R.string.skill_detail_error_empty))
            } else {
                // Re-parse the supplied SKILL.md so we can push name +
                // description + body into the existing skill record without
                // creating a new entry.
                val parsed = skillRepository.parseSkillMdPublic(content)
                if (parsed == null) {
                    updateStatus = UpdateStatus.Failed(context.getString(R.string.skill_detail_error_invalid))
                } else {
                    val ok = skillRepository.update(
                        id = skill.id,
                        name = parsed.name,
                        description = parsed.description,
                        body = parsed.body,
                    )
                    updateStatus = if (ok) UpdateStatus.Done else UpdateStatus.Failed(context.getString(R.string.skill_detail_error_update_failed))
                }
            }
        } catch (e: Exception) {
            updateStatus = UpdateStatus.Failed("Failed to read file: ${e.message ?: "unknown"}")
        }
    }

    val sourceLabel = when (skill.importSource) {
        SkillRepository.ImportSource.URL -> stringResource(R.string.skill_import_tab_url)
        SkillRepository.ImportSource.FILE -> stringResource(R.string.skill_detail_source_file)
        SkillRepository.ImportSource.BUNDLED -> stringResource(R.string.skill_detail_source_bundled)
        SkillRepository.ImportSource.SESSION -> stringResource(R.string.skill_detail_source_session)
    }

    SettingsScaffold(
        title = skill.name,
        onBack = onBack,
        actions = {
            // [T-android-skill-export] Export the skill as a .zip and hand it to
            // the system share sheet — the round-trip partner of the existing
            // zip import, and the Android equivalent of iOS's top-bar share
            // button.
            MinisTextButton(
                onClick = {
                    isExporting = true
                    scope.launch {
                        val zip = withContext(Dispatchers.IO) {
                            skillRepository.exportSkillToZip(skill.id)
                        }
                        isExporting = false
                        if (zip == null) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.skill_export_failed),
                                Toast.LENGTH_SHORT,
                            ).show()
                        } else {
                            shareSkillZip(context, zip)
                        }
                    }
                },
                enabled = !isExporting,
            ) {
                Text(
                    text = stringResource(R.string.common_export),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        },
    ) {
        // ── Identity card ──
        // [skill-detail-paper] Label + value rows, not a two-column table: the
        // old rows pinned the label to a hard 120dp box and then pushed the
        // value to the trailing edge, which left a dead gutter on every line
        // and read nothing like the rest of Settings. `SettingsValueRow` puts
        // the value where every other paper page puts it.
        SettingsSection {
            SettingsRow(
                title = stringResource(R.string.skill_detail_label_name),
                showChevron = false,
                onClick = {
                    editName = skill.name
                    showEditNameDialog = true
                },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = skill.name,
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 168.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        // [skill-detail-paper] The pencil used to be the only
                        // tappable thing on the row (a 14dp glyph with its own
                        // clickable). Quiet ink pencil now, whole row taps.
                        Icon(
                            imageVector = AppIcons.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.40f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                },
            )

            SettingsValueRow(
                title = stringResource(R.string.skill_detail_label_version),
                value = skill.version,
            )
            SettingsValueRow(
                title = stringResource(R.string.skill_detail_label_modified),
                value = relativeTime(skill.updatedAt),
            )

            // [T-android-skill-copy-source-url] Long-press copies the URL the
            // skill was installed from, when it has one. A long-press-only row
            // still has to hand a click handler to combinedClickable, so the tap
            // is a deliberate no-op rather than a navigation affordance.
            val sourceUrl = SkillSourceUrl.copyable(skill)
            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            SettingsRow(
                title = stringResource(R.string.skill_detail_label_source),
                showChevron = false,
                showDivider = false,
                onClick = if (sourceUrl != null) ({}) else null,
                onLongClick = sourceUrl?.let { url ->
                    {
                        haptic.performHapticFeedback(
                            androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress,
                        )
                        SkillSourceUrl.copy(context, url)
                    }
                },
                trailing = {
                    Text(
                        text = sourceLabel,
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                    )
                },
            )
        }

        // ── Update actions ──
        // T154: every row drives `updateStatus`. The repository APIs already
        // exist (updateFromURL / update / rescanFromDisk).
        //
        // [skill-detail-paper] The three rows used to carry 30dp iOS-blue /
        // iOS-green discs with white glyphs and coloured their labels with
        // `colorScheme.primary`. Both are gone: the glyph sits on the paper in
        // ink like every other Settings row, and only the trailing status line
        // speaks in colour (error) when something actually went wrong.
        val isBusy = updateStatus is UpdateStatus.InProgress
        SettingsSection(header = stringResource(R.string.skill_detail_section_update)) {
            if (skill.importSource == SkillRepository.ImportSource.URL) {
                SettingsRow(
                    title = stringResource(R.string.skill_detail_update_url),
                    subtitle = "${stringResource(R.string.skill_detail_label_modified)} · ${relativeTime(skill.updatedAt)}",
                    showChevron = false,
                    onClick = {
                        if (isBusy) return@SettingsRow
                        updateStatus = UpdateStatus.InProgress(context.getString(R.string.skill_detail_status_downloading))
                        scope.launch {
                            updateStatus = when (val r = skillRepository.updateFromURL(skill.id)) {
                                is SkillRepository.UpdateResult.Success -> UpdateStatus.Done
                                // T152: SKILL.md updated but sibling-file recursion
                                // failed (e.g. GitHub API 403 rate limit). Surface
                                // the actual cause so the user knows scripts/ may
                                // be incomplete instead of a silent green check.
                                is SkillRepository.UpdateResult.PartialSuccess -> UpdateStatus.Failed("Updated, but: ${r.reason}")
                                is SkillRepository.UpdateResult.Failure -> UpdateStatus.Failed(r.reason)
                            }
                        }
                    },
                    trailing = {
                        Text(
                            text = stringResource(R.string.skill_detail_action_update),
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isBusy) 0.4f else 1f),
                            fontWeight = FontWeight.Medium,
                        )
                    },
                )
            }

            SettingsRow(
                title = stringResource(R.string.skill_detail_update_file),
                showChevron = false,
                onClick = {
                    if (isBusy) return@SettingsRow
                    fileUpdateLauncher.safeLaunchPicker("*/*", context, "SkillsManagement")
                },
                trailing = {
                    Text(
                        text = stringResource(R.string.skill_detail_action_choose_file),
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isBusy) 0.4f else 1f),
                        fontWeight = FontWeight.Medium,
                    )
                },
            )

            SettingsRow(
                title = stringResource(R.string.skill_detail_rescan),
                showChevron = false,
                showDivider = updateStatus !is UpdateStatus.Idle,
                onClick = {
                    if (isBusy) return@SettingsRow
                    updateStatus = UpdateStatus.InProgress(context.getString(R.string.skill_detail_status_rescanning))
                    val refreshed = skillRepository.rescanFromDisk(skill.id)
                    updateStatus = if (refreshed != null) UpdateStatus.Done
                        else UpdateStatus.Failed(context.getString(R.string.skill_detail_error_missing))
                },
                trailing = {
                    Text(
                        text = stringResource(R.string.skill_detail_action_rescan),
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isBusy) 0.4f else 1f),
                        fontWeight = FontWeight.Medium,
                    )
                },
            )

            // Inline status line — only while there is something to say. Holds
            // ~3 s on Done/Failed before LaunchedEffect clears it back to Idle.
            when (val s = updateStatus) {
                is UpdateStatus.InProgress -> SkillStatusLine(
                    text = s.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    spinner = true,
                )
                is UpdateStatus.Done -> SkillStatusLine(
                    text = stringResource(R.string.skill_detail_updated),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    glyph = AppIcons.CheckBox,
                )
                is UpdateStatus.Failed -> SkillStatusLine(
                    text = s.reason,
                    color = MaterialTheme.colorScheme.error,
                    glyph = AppIcons.Error,
                )
                UpdateStatus.Idle -> Unit
            }
        }

        // ── Description ──
        val previewLines = skill.body.lineSequence().filter { it.isNotBlank() }.take(5).toList()
        val hasMore = skill.body.lines().count { it.isNotBlank() } > 5
        val preview = previewLines.joinToString("\n") + if (hasMore) "\n…" else ""

        if (preview.isNotEmpty()) {
            SettingsSection(header = stringResource(R.string.skill_detail_section_description)) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    MarkdownText(
                        markdown = preview,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // ── Files ──
        // Re-list whenever the skill record changes (rescan/update bumps
        // updatedAt, so newly-extracted scripts appear without leaving the
        // screen).
        val skillFiles = remember(skill.id, skill.updatedAt) {
            skillRepository.listSkillFiles(skill.id)
                .ifEmpty { listOf("SKILL.md") }
        }
        SettingsSection(header = stringResource(R.string.skill_detail_section_files)) {
            skillFiles.forEachIndexed { index, relativePath ->
                SkillFileRow(
                    relativePath = relativePath,
                    onClick = { onFileClick(skill.id, relativePath) },
                    showDivider = index != skillFiles.lastIndex,
                )
            }
        }

        // ── Delete ──
        // [skill-detail-paper] Was a filled red `MinisButton` — the loudest
        // element on the page, and the one thing here you almost never want to
        // tap. Destructive actions in this language live as a quiet red text row
        // at the foot of the last section.
        SettingsSection {
            SettingsDestructiveRow(
                title = stringResource(R.string.skill_detail_delete),
                onClick = { showDeleteDialog = true },
            )
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            // [skill-detail-paper] Same shell as the other paper dialogs: the
            // warm page tone plus an 18dp radius, instead of M3's default
            // container and the leftover hard-coded English title/action.
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text(stringResource(R.string.skill_delete_confirm_title, skill.name)) },
            text = { Text(stringResource(R.string.skill_delete_confirm_text)) },
            confirmButton = {
                MinisTextButton(onClick = {
                    deleted = true
                    skillRepository.delete(skill.id)
                    showDeleteDialog = false
                    onBack()
                }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                MinisTextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // T155: rename-skill dialog. Save is disabled while the user has cleared
    // the name or hasn't actually changed it — both would no-op the
    // repository call, so removing the affordance keeps the UX honest.
    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text(stringResource(R.string.skill_detail_edit_name_title)) },
            text = {
                DialogTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                val trimmed = editName.trim()
                val canSave = trimmed.isNotEmpty() && trimmed != skill.name
                MinisTextButton(
                    onClick = {
                        if (canSave) skillRepository.update(skill.id, name = trimmed)
                        showEditNameDialog = false
                    },
                    enabled = canSave,
                ) { Text(stringResource(R.string.skill_file_save)) }
            },
            dismissButton = {
                MinisTextButton(onClick = { showEditNameDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

/**
 * [skill-detail-paper] The one trailing line an update action talks through.
 * Ink carries success (72% grey = "done, nothing to look at"), the muted
 * secondary grey carries "still working", and only a real failure spends the
 * error colour — the old row painted a green iOS check for Done.
 */
@Composable
private fun SkillStatusLine(
    text: String,
    color: Color,
    glyph: androidx.compose.ui.graphics.vector.ImageVector? = null,
    spinner: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 46.dp, end = 12.dp, top = 2.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (spinner) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 1.5.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.60f),
            )
        } else if (glyph != null) {
            Icon(
                imageVector = glyph,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(15.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(text = text, fontSize = 11.5.sp, lineHeight = 15.sp, color = color)
    }
}

/**
 * [skill-detail-paper] A file row keeps its monospaced path — `scripts/x.py`
 * and `scripts/X.py` must not look alike — but borrows `SettingsRow`'s metrics
 * (52dp, 12dp inset, 0.5dp ink hairline) so it sits in the same card rhythm as
 * every other row on the page.
 */
@Composable
private fun SkillFileRow(
    relativePath: String,
    onClick: () -> Unit,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = AppIcons.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = relativePath,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = AppIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                modifier = Modifier.size(14.dp),
            )
        }
        if (showDivider) SettingsHairline(startInset = 44.dp)
    }
}


/**
 * [T-android-skill-export] Hand an exported skill zip to the system share
 * sheet. The file already lives under `cacheDir/share/` — a root declared in
 * `file_provider_paths.xml`, which FileProvider requires; a file outside a
 * declared root makes getUriForFile throw and the user only sees a failure.
 *
 * The zip is deliberately NOT deleted here. Consumers (Save to Files, Drive, a
 * chat app) read the URI asynchronously after the chooser closes, so deleting
 * on dismissal races them — the same trap iOS documented. SkillRepository
 * sweeps exports older than 24h before each new export instead.
 */
private fun shareSkillZip(context: android.content.Context, zip: java.io.File) {
    val uri = try {
        androidx.core.content.FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", zip,
        )
    } catch (t: Throwable) {
        Toast.makeText(context, context.getString(R.string.skill_export_failed), Toast.LENGTH_SHORT).show()
        return
    }
    val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "application/zip"
        putExtra(android.content.Intent.EXTRA_STREAM, uri)
        putExtra(android.content.Intent.EXTRA_SUBJECT, zip.name)
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = android.content.Intent.createChooser(
        sendIntent,
        context.getString(R.string.skill_export_share),
    ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
    runCatching { context.startActivity(chooser) }.onFailure {
        Toast.makeText(context, context.getString(R.string.skill_export_failed), Toast.LENGTH_SHORT).show()
    }
}


/**
 * Strip Markdown syntax for display in compact UI surfaces (subtitle rows
 * etc.) where a single-line plain-text preview is wanted. Handles fenced
 * code blocks, inline code, links, headings, blockquotes, bold, italic,
 * and collapses any remaining whitespace/newlines into single spaces.
 * Output is trimmed and capped at 120 characters.
 */
private fun stripMarkdown(text: String): String {
    // [T-md-inline-html] <br> → space, whitelisted style tags out (code untouched).
    return com.openminis.app.ui.markdown.InlineHtmlTags.stripForPreview(text)
        .replace(Regex("```[\\s\\S]*?```"), "")           // fenced code blocks
        .replace(Regex("`([^`]+)`"), "$1")                  // inline code
        .replace(Regex("!?\\[([^\\]]+)\\]\\([^)]+\\)"), "$1") // [text](url) → text
        .replace(Regex("^#+ ", RegexOption.MULTILINE), "") // headings
        .replace(Regex("^> ", RegexOption.MULTILINE), "")  // blockquote markers
        .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")       // **bold**
        .replace(Regex("__([^_]+)__"), "$1")                // __bold__
        .replace(Regex("\\*([^*]+)\\*"), "$1")             // *italic*
        .replace(Regex("_([^_]+)_"), "$1")                  // _italic_
        .replace(Regex("\\s+"), " ")                       // collapse whitespace + newlines
        .trim()
        .take(120)
}

/** Format millis as relative time string (matching iOS). */
private fun relativeTime(millis: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - millis
    val minutes = diff / 60_000
    val hours = diff / 3_600_000
    val days = diff / 86_400_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        hours < 24 -> "$hours hr ago"
        days < 30 -> "$days days ago"
        else -> SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis))
    }
}

// ─── Skill File Viewer Screen (full page, matching iOS) ─────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillFileViewerScreen(
    skillId: String,
    relativePath: String = "SKILL.md",
    skillRepository: SkillRepository,
    onBack: () -> Unit,
) {
    val skills by skillRepository.skills.collectAsState()
    val skill = skills.find { it.id == skillId }
    if (skill == null) { onBack(); return }

    val isSkillMd = relativePath.equals("SKILL.md", ignoreCase = true)
    val fileName = relativePath.substringAfterLast('/')

    // For SKILL.md, reconstruct from the in-memory record (so frontmatter
    // edits stay in sync with DB metadata). For sibling files, read straight
    // from disk.
    val initialContent = remember(skillId, relativePath, skill.updatedAt) {
        if (isSkillMd) {
            buildString {
                appendLine("---")
                appendLine("name: ${skill.name}")
                appendLine("version: ${skill.version}")
                if (skill.description.isNotEmpty()) {
                    appendLine("description: ${skill.description}")
                }
                appendLine("---")
                appendLine()
                append(skill.body)
            }
        } else {
            skillRepository.readSkillFile(skillId, relativePath) ?: ""
        }
    }

    var isEditing by remember { mutableStateOf(false) }
    var editContent by remember(skillId, relativePath) { mutableStateOf(initialContent) }

    Scaffold(
        topBar = {
            MinisTopBar(
                title = { Text(fileName) },
                navigationIcon = {
                    MinisTopBarIconButton(
                        onClick = onBack,
                        icon = AppIcons.ArrowLeft,
                        contentDescription = stringResource(R.string.common_back),
                    )
                },
                actions = {
                    if (isEditing) {
                        MinisTextButton(onClick = {
                            if (isSkillMd) {
                                // SKILL.md edits go through importFromContent so
                                // YAML frontmatter changes flow back into DB metadata.
                                skillRepository.importFromContent(editContent, skill.importSource)
                            } else {
                                skillRepository.writeSkillFile(skillId, relativePath, editContent)
                            }
                            isEditing = false
                            onBack()
                        }) { Text(stringResource(R.string.skill_file_save)) }
                    } else {
                        MinisTextButton(onClick = {
                            editContent = initialContent
                            isEditing = true
                        }) { Text(stringResource(R.string.skill_file_edit)) }
                    }
                },
            )
        },
    ) { padding ->
        if (isEditing) {
            // [T-android-editor-keyboard-overlap] The caret stays above the
            // keyboard; see DocumentEditorField.
            com.openminis.app.ui.components.DocumentEditorField(
                value = editContent,
                onValueChange = { editContent = it },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 8.dp),
                outlined = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
            ) {
                item {
                    Text(
                        initialContent,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
