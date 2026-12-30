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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.openminis.app.ui.components.safeLaunchPicker
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
    var activeTab by remember { mutableIntStateOf(0) }
    var showImportSheet by remember { mutableStateOf(false) }
    var deleteSkillId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var onlyEnabled by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val sortPrefs = remember {
        context.getSharedPreferences("skills_prefs", android.content.Context.MODE_PRIVATE)
    }
    var sortByModified by remember { mutableStateOf(sortPrefs.getBoolean("sort_by_modified", false)) }
    var sortAscending by remember { mutableStateOf(sortPrefs.getBoolean("sort_ascending", true)) }

    val filteredSkills by remember(skills, searchQuery, onlyEnabled, sortByModified, sortAscending) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            val base = skills.filter {
                val matchesQuery = q.isEmpty() ||
                    it.name.lowercase().contains(q) || it.description.lowercase().contains(q)
                val matchesEnabled = !onlyEnabled || it.isEnabled
                matchesQuery && matchesEnabled
            }
            val sorted = if (sortByModified) base.sortedBy { it.updatedAt }
            else base.sortedBy { it.name.lowercase() }
            if (sortAscending) sorted else sorted.reversed()
        }
    }
    val enabledCount = remember(skills) { skills.count { it.isEnabled } }

    LaunchedEffect(Unit) {
        skillRepository.reloadFromDisk()
    }

    SettingsScaffold(
        title = stringResource(R.string.skill_title),
        onBack = onBack,
        actions = {
            if (activeTab == 0) {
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
                                Text(
                                    stringResource(
                                        if (sortAscending) R.string.filebrowser_sort_ascending
                                        else R.string.filebrowser_sort_descending,
                                    ),
                                )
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
            }
            SettingsTopBarTextAction(
                text = stringResource(R.string.common_add),
                onClick = { showImportSheet = true },
            )
        },
    ) {
        SettingsSegmented(
            items = listOf(stringResource(R.string.skill_section_installed), "技能广场"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
        )

        if (activeTab == 1) {
            SkillMarketplaceContent(
                skillRepository = skillRepository,
                providerRepository = providerRepository,
            )
        } else {
            if (skills.isNotEmpty()) {
                SettingsSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = stringResource(R.string.skills_search_placeholder),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 15.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (skills.isEmpty()) {
                        stringResource(R.string.skill_section_installed).uppercase()
                    } else {
                        "${stringResource(R.string.skill_section_installed)} · $enabledCount / ${skills.size} 已启用"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
                    modifier = Modifier.weight(1f),
                )
                if (skills.isNotEmpty()) {
                    Text(
                        text = if (onlyEnabled) "显示全部" else "仅看已启用",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onlyEnabled = !onlyEnabled }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            SettingsSection(
                topGap = 6.dp,
                footer = stringResource(R.string.skill_section_footer),
            ) {
                if (skills.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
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
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "浏览技能广场 →",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { activeTab = 1 }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                } else if (filteredSkills.isEmpty()) {
                    Text(
                        text = if (onlyEnabled && searchQuery.isBlank()) {
                            "当前没有已启用的技能"
                        } else {
                            stringResource(R.string.skills_search_no_match, searchQuery)
                        },
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                    )
                } else {
                    filteredSkills.forEachIndexed { index, skill ->
                        val sourceUrl = SkillSourceUrl.copyable(skill)
                        var menuExpanded by remember(skill.id) { mutableStateOf(false) }
                        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                        Box {
                            SkillRowItem(
                                name = skill.name,
                                description = skill.description.takeIf { it.isNotEmpty() }?.let { stripMarkdown(it) }.orEmpty(),
                                importSource = skill.importSource,
                                isEnabled = skill.isEnabled,
                                onToggle = { skillRepository.setEnabled(skill.id, it) },
                                onClick = { onSkillClick(skill.id) },
                                showDivider = index < filteredSkills.size - 1,
                                sourceUrl = skill.sourceURL,
                                onLongClick = sourceUrl?.let {
                                    {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        menuExpanded = true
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
    }

    if (showImportSheet) {
        SkillImportSheet(
            skillRepository = skillRepository,
            onOpenBrowser = {
                showImportSheet = false
                onMinisSkillsClick()
            },
            onDismiss = { showImportSheet = false },
        )
    }

    if (deleteSkillId != null) {
        val skill = skills.find { it.id == deleteSkillId }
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

// ─── Unified Import Sheet (3 modes: URL / Paste / File + Browser link) ─────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SkillImportSheet(
    skillRepository: SkillRepository,
    onOpenBrowser: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var urlText by remember { mutableStateOf("") }
    var pasteContent by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null) {
                errorText = "Failed to read file"
                return@rememberLauncherForActivityResult
            }
            val isZip = bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
                (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())
            if (isZip) {
                val result = skillRepository.importFromArchive(java.io.ByteArrayInputStream(bytes))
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.skill_import_modal_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                MinisTextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.common_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SettingsSegmented(
                items = listOf(
                    stringResource(R.string.skill_import_tab_url),
                    stringResource(R.string.skill_import_tab_paste),
                    stringResource(R.string.skill_import_tab_file),
                ),
                selectedIndex = selectedTab,
                onSelect = {
                    selectedTab = it
                    errorText = null
                },
            )

            when (selectedTab) {
                0 -> {
                    SettingsSection(
                        topGap = 4.dp,
                        footer = stringResource(R.string.skill_import_url_instruction),
                    ) {
                        SettingsTextArea(
                            label = "GitHub 仓库目录或 SKILL.md 原始链接",
                            value = urlText,
                            onValueChange = { urlText = it; errorText = null },
                            placeholder = stringResource(R.string.skill_import_url_placeholder),
                            singleLine = true,
                            isError = errorText != null,
                        )
                    }
                    if (errorText != null) {
                        Text(
                            text = errorText!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    ExtensionInkButton(
                        text = if (isLoading) stringResource(R.string.skill_import_in_progress) else "解析并导入",
                        enabled = urlText.isNotBlank() && !isLoading,
                        onClick = {
                            if (urlText.isBlank()) {
                                errorText = context.getString(R.string.skill_import_error_no_url)
                                return@ExtensionInkButton
                            }
                            isLoading = true
                            scope.launch {
                                try {
                                    val result = skillRepository.importFromGitHub(urlText.trim())
                                    if (result != null) onDismiss()
                                    else errorText = context.getString(R.string.skill_import_error_invalid)
                                } catch (e: Exception) {
                                    errorText = "Error: ${e.message}"
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                1 -> {
                    SettingsSection(
                        topGap = 4.dp,
                        footer = stringResource(R.string.skill_import_paste_instruction),
                    ) {
                        SettingsTextArea(
                            label = "SKILL.md 内容",
                            value = pasteContent,
                            onValueChange = { pasteContent = it; errorText = null },
                            minLines = 6,
                            isError = errorText != null,
                        )
                    }
                    if (errorText != null) {
                        Text(
                            text = errorText!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    ExtensionInkButton(
                        text = stringResource(R.string.skill_import_submit),
                        enabled = pasteContent.isNotBlank(),
                        onClick = {
                            val result = skillRepository.importFromContent(pasteContent)
                            if (result != null) onDismiss()
                            else errorText = context.getString(R.string.skill_import_error_format)
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                2 -> {
                    SettingsSection(
                        topGap = 4.dp,
                        footer = stringResource(R.string.skill_import_file_instruction),
                    ) {
                        SettingsRow(
                            title = stringResource(R.string.skill_import_file_button),
                            subtitle = "支持 .md / .zip / .skill 文件包",
                            icon = AppIcons.FileDownload,
                            showDivider = false,
                            onClick = { fileLauncher.safeLaunchPicker("*/*", context, "SkillsManagement") },
                        )
                    }
                    if (errorText != null) {
                        Text(
                            text = errorText!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            SettingsSection(header = "或从在线仓库浏览器添加", topGap = 16.dp) {
                SettingsRow(
                    title = stringResource(R.string.skill_minis_skills_modal),
                    subtitle = "在内置网页中浏览仓库并一键抓取目录",
                    icon = AppIcons.Apps,
                    showDivider = false,
                    onClick = onOpenBrowser,
                )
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

    val brand = resolveSkillBrandIcon(skill.name, skill.sourceURL, skill.importSource)

    SettingsScaffold(
        title = "技能详情",
        onBack = onBack,
        actions = {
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
        // ── Identity Hero Card (官方图标 + 改名 + 版本来源 + 总开关 + 简介) ──
        SettingsSection {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExtensionBrandGlyph(
                    icon = brand.icon,
                    isMonochrome = brand.isMonochrome,
                    size = 24.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            editName = skill.name
                            showEditNameDialog = true
                        },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = skill.name,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = AppIcons.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.40f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$sourceLabel · v${skill.version} · ${relativeTime(skill.updatedAt)}",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                SettingsSwitch(
                    checked = skill.isEnabled,
                    onCheckedChange = { skillRepository.setEnabled(skill.id, it) },
                )
            }

            if (skill.description.isNotBlank()) {
                SettingsHairline(startInset = 12.dp)
                Text(
                    text = stripMarkdown(skill.description),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }

        val isBusy = updateStatus is UpdateStatus.InProgress
        val sourceUrl = SkillSourceUrl.copyable(skill)
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        SettingsSection(header = stringResource(R.string.skill_detail_section_update)) {
            if (skill.importSource == SkillRepository.ImportSource.URL) {
                SettingsRow(
                    title = stringResource(R.string.skill_detail_update_url),
                    subtitle = sourceUrl?.removePrefix("https://")?.plus(" · 长按复制")
                        ?: "${stringResource(R.string.skill_detail_label_modified)} · ${relativeTime(skill.updatedAt)}",
                    showChevron = false,
                    onClick = {
                        if (isBusy) return@SettingsRow
                        updateStatus = UpdateStatus.InProgress(context.getString(R.string.skill_detail_status_downloading))
                        scope.launch {
                            updateStatus = when (val r = skillRepository.updateFromURL(skill.id)) {
                                is SkillRepository.UpdateResult.Success -> UpdateStatus.Done
                                is SkillRepository.UpdateResult.PartialSuccess -> UpdateStatus.Failed("Updated, but: ${r.reason}")
                                is SkillRepository.UpdateResult.Failure -> UpdateStatus.Failed(r.reason)
                            }
                        }
                    },
                    onLongClick = sourceUrl?.let { url ->
                        {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            SkillSourceUrl.copy(context, url)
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
            } else {
                SettingsValueRow(
                    title = stringResource(R.string.skill_detail_label_source),
                    value = sourceLabel,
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
