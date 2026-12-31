package com.openminis.app.ui.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.agent.SoulBodyLimitCheck
import com.openminis.app.agent.SoulFile
import com.openminis.app.agent.SoulIcon
import com.openminis.app.agent.SoulMDParser
import com.openminis.app.agent.SoulMetadata
import com.openminis.app.agent.SoulPreset
import com.openminis.app.agent.SoulPresetStore
import com.openminis.app.agent.SoulStore
import com.openminis.app.agent.SoulUserProfile
import com.openminis.app.agent.SoulUserProfileStore
import com.openminis.app.ui.components.DialogTextField
import com.openminis.app.ui.components.DocumentEditorField
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.ui.components.MinisMenu
import com.openminis.app.ui.components.MinisMenuDivider
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.SectionTextField
import com.openminis.app.ui.components.appLauncherIconBitmap
import com.openminis.app.ui.components.safeLaunchPicker
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Redesigned Persona & Profile Studio (`人格与档案`).
 *
 * Aligns 1:1 with OpenMinis Paper & Ink design system (`SectionDesign`, `SettingsGlyphs` Duotone,
 * `StandardChatSheet`, `MinisMenu`, `MinisAlertDialog`):
 *   - Top segmented toggle separates 「助手人格」 (SOUL.md) from 「我的档案」 (SoulUserProfileStore).
 *   - Assistant tab: Live preview card with mini conversation simulation, Duotone preset carousel,
 *     compact identity card, personality prompt card with quick trait chips + fullscreen studio sheet.
 *   - Profile tab: Personal card with live address preview, gesture avatar cropper, quick address
 *     chips, optional personal background isolated from persona reset, and live bubble preview.
 *   - Floating unsaved save bar + top-bar overflow menu (`查看 SOUL.md 原文`, `恢复默认人格`).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SoulSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = 助手人格, 1 = 我的档案

    // Assistant persona state (SOUL.md)
    var name by remember { mutableStateOf(SoulMetadata.DEFAULT.name) }
    var style by remember { mutableStateOf(SoulMetadata.DEFAULT.style) }
    var lang by remember { mutableStateOf(SoulMetadata.DEFAULT.lang) }
    var body by remember { mutableStateOf("") }
    var preservedEmoji by remember { mutableStateOf(SoulMetadata.DEFAULT.emoji) }
    var icon by remember { mutableStateOf(SoulMetadata.DEFAULT.icon) }

    // User profile state (SoulUserProfileStore)
    var userDisplayName by remember { mutableStateOf("") }
    var userCallMe by remember { mutableStateOf("") }
    var userAvatarPath by remember { mutableStateOf("") }
    var userAboutMe by remember { mutableStateOf("") }

    // Presets
    var presets by remember { mutableStateOf<List<SoulPreset>>(SoulPresetStore.BUILT_IN) }

    // Baselines & dirty tracking
    var loaded by remember { mutableStateOf(false) }
    var baseline by remember { mutableStateOf<SoulFile?>(null) }
    var baselineUserProfile by remember { mutableStateOf(SoulUserProfile()) }

    // Sheet / Menu / Dialog state
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAvatarSheet by remember { mutableStateOf(false) }
    var showPromptFullscreen by remember { mutableStateOf(false) }
    var showSourceInspector by remember { mutableStateOf(false) }
    var showManagePresets by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetTitleDraft by remember { mutableStateOf("") }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var iconError by remember { mutableStateOf<String?>(null) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val iconUnreadableMsg = stringResource(R.string.soul_icon_error_unreadable)
    val iconTooLargeMsg = stringResource(R.string.soul_icon_error_too_large)

    val userAvatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
            if (bmp != null) {
                pendingCropBitmap = bmp
            } else {
                iconError = iconUnreadableMsg
            }
        }
    }

    val assistantImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
                if (bmp == null) {
                    SoulIcon.EncodeResult.Failure(SoulIcon.Rejection.UNREADABLE)
                } else {
                    SoulIcon.encode(bmp)
                }
            }
            when (result) {
                is SoulIcon.EncodeResult.Success -> {
                    icon = result.dataUri
                    showAvatarSheet = false
                }
                is SoulIcon.EncodeResult.Failure -> iconError = when (result.reason) {
                    SoulIcon.Rejection.TOO_LARGE -> iconTooLargeMsg
                    SoulIcon.Rejection.UNREADABLE -> iconUnreadableMsg
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val parsed = withContext(Dispatchers.IO) {
            SoulStore.ensureExists(context)
            SoulStore.load(context) ?: SoulMDParser.parse(SoulStore.DEFAULT_CONTENT)
        }
        name = parsed.metadata.name
        preservedEmoji = parsed.metadata.emoji
        icon = parsed.metadata.icon
        style = parsed.metadata.style
        lang = parsed.metadata.lang
        body = parsed.body
        baseline = SoulFile(
            metadata = SoulMetadata(
                name = parsed.metadata.name.ifBlank { SoulMetadata.DEFAULT.name },
                emoji = parsed.metadata.emoji.ifBlank { SoulMetadata.DEFAULT.emoji },
                icon = parsed.metadata.icon,
                style = parsed.metadata.style,
                lang = parsed.metadata.lang.ifBlank { SoulMetadata.DEFAULT.lang },
            ),
            body = parsed.body,
        )
        val loadedProfile = withContext(Dispatchers.IO) { SoulUserProfileStore.load(context) }
        userDisplayName = loadedProfile.displayName
        userCallMe = loadedProfile.callMe
        userAvatarPath = loadedProfile.avatarPath
        userAboutMe = loadedProfile.aboutMe
        baselineUserProfile = loadedProfile
        presets = withContext(Dispatchers.IO) { SoulPresetStore.loadAll(context) }
        loaded = true
    }

    val bodyLimitCheck by remember(body) { derivedStateOf { SoulStore.isOverLimit(body) } }

    val currentFile = SoulFile(
        metadata = SoulMetadata(
            name = name.ifBlank { SoulMetadata.DEFAULT.name },
            emoji = preservedEmoji.ifBlank { SoulMetadata.DEFAULT.emoji },
            icon = icon,
            style = style,
            lang = lang.ifBlank { SoulMetadata.DEFAULT.lang },
        ),
        body = body,
    )
    val currentUserProfile = SoulUserProfile(
        displayName = userDisplayName.trim(),
        callMe = userCallMe.trim(),
        avatarPath = userAvatarPath,
        aboutMe = userAboutMe.trim(),
    )

    val changeSummary = remember(loaded, baseline, baselineUserProfile, currentFile, currentUserProfile) {
        if (!loaded || baseline == null) emptyList()
        else buildList {
            val base = baseline!!
            if (currentFile.metadata.name != base.metadata.name) {
                add("助手名称：${base.metadata.name} → ${currentFile.metadata.name}")
            }
            if (currentFile.metadata.icon != base.metadata.icon) {
                add("助手形象：${SoulAvatarCatalog.describeIcon(currentFile.metadata.icon)}")
            }
            if (currentFile.metadata.style != base.metadata.style) {
                add("回复风格：${currentFile.metadata.style.ifBlank { "默认" }}")
            }
            if (currentFile.metadata.lang != base.metadata.lang) {
                add("回复语言：${langDisplayLabel(currentFile.metadata.lang)}")
            }
            if (currentFile.body != base.body) {
                add("性格指令正文已更新")
            }
            if (currentUserProfile != baselineUserProfile) {
                add("个人档案资料已更新")
            }
        }
    }
    val isDirty = changeSummary.isNotEmpty()

    val saveAndStayOrExit: (Boolean) -> Unit = { exitAfter ->
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    SoulStore.save(context, currentFile)
                    SoulUserProfileStore.save(context, currentUserProfile)
                }
                baseline = currentFile
                baselineUserProfile = currentUserProfile
                if (exitAfter) onBack()
            } catch (t: Throwable) {
                saveError = t.message ?: "保存失败"
            }
        }
    }

    val revertUnsaved: () -> Unit = {
        baseline?.let { b ->
            name = b.metadata.name
            preservedEmoji = b.metadata.emoji
            icon = b.metadata.icon
            style = b.metadata.style
            lang = b.metadata.lang
            body = b.body
        }
        userDisplayName = baselineUserProfile.displayName
        userCallMe = baselineUserProfile.callMe
        userAvatarPath = baselineUserProfile.avatarPath
        userAboutMe = baselineUserProfile.aboutMe
    }

    val attemptBack: () -> Unit = {
        if (isDirty) showDiscardDialog = true else onBack()
    }
    BackHandler(enabled = isDirty) { showDiscardDialog = true }

    SettingsScaffold(
        title = "人格与档案",
        onBack = attemptBack,
        scrollable = false,
        actions = {
            SettingsTopBarTextAction(
                text = stringResource(R.string.soul_save),
                onClick = { saveAndStayOrExit(true) },
                enabled = loaded && isDirty && !bodyLimitCheck.isOverLimit,
            )
            Box {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (showOverflowMenu) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                            else Color.Transparent,
                        )
                        .clickable { showOverflowMenu = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.MoreHoriz,
                        contentDescription = "更多选项",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                val menuBg = if (ChatColors.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
                MinisMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false },
                    alignEnd = true,
                ) {
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SettingsGlyphView(
                                    spec = SettingsGlyphs.Doc,
                                    tint = SettingsTints.gray,
                                    size = 19.dp,
                                    knockoutColor = menuBg,
                                )
                                Text("查看 SOUL.md 原文", fontSize = 14.sp)
                            }
                        },
                        onClick = {
                            showOverflowMenu = false
                            showSourceInspector = true
                        },
                    )
                    MinisMenuDivider()
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SettingsGlyphView(
                                    spec = SettingsGlyphs.Restore,
                                    tint = MaterialTheme.colorScheme.error,
                                    size = 19.dp,
                                    knockoutColor = menuBg,
                                )
                                Text(
                                    "恢复默认人格",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                        onClick = {
                            showOverflowMenu = false
                            showRestoreDialog = true
                        },
                    )
                }
            }
        },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = if (isDirty) 96.dp else 28.dp),
            ) {
                // Segmented top switch: 助手人格 | 我的档案
                SettingsSegmented(
                    items = listOf("助手人格", "我的档案"),
                    selectedIndex = activeTab,
                    onSelect = { activeTab = it },
                )

                if (activeTab == 0) {
                    AssistantPersonaTab(
                        name = name,
                        icon = icon,
                        style = style,
                        lang = lang,
                        body = body,
                        isDirty = isDirty,
                        bodyLimitCheck = bodyLimitCheck,
                        presets = presets,
                        onOpenAvatarSheet = { showAvatarSheet = true },
                        onNameChange = { name = it },
                        onStyleChange = { style = it },
                        onLangChange = { nextLang ->
                            lang = nextLang
                            val (adaptedBody, adaptedStyle) = adaptSoulTextForLanguage(
                                body = body,
                                style = style,
                                toEnglish = resolveSoulUseEnglish(nextLang),
                            )
                            body = adaptedBody
                            style = adaptedStyle
                        },
                        onBodyChange = { body = it },
                        onSelectPreset = { preset ->
                            val useEn = resolveSoulUseEnglish(lang)
                            name = preset.name
                            icon = preset.icon
                            style = preset.styleForLanguage(useEn)
                            body = preset.bodyForLanguage(useEn)
                        },
                        onSaveAsPreset = {
                            presetTitleDraft = name.ifBlank { "自定义人格" }
                            showSavePresetDialog = true
                        },
                        onManagePresets = { showManagePresets = true },
                        onOpenFullscreenPrompt = { showPromptFullscreen = true },
                    )
                } else {
                    UserProfileTab(
                        assistantName = name.ifBlank { "Minis" },
                        assistantIcon = icon,
                        displayName = userDisplayName,
                        callMe = userCallMe,
                        avatarPath = userAvatarPath,
                        aboutMe = userAboutMe,
                        onPickAvatar = {
                            userAvatarPicker.safeLaunchPicker(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                context,
                                "SoulUserAvatar",
                            )
                        },
                        onClearAvatar = {
                            SoulUserProfileStore.clearAvatar(context)
                            userAvatarPath = ""
                        },
                        onDisplayNameChange = { userDisplayName = it },
                        onCallMeChange = { userCallMe = it },
                        onAboutMeChange = { userAboutMe = it },
                    )
                }
            }

            // Floating unsaved save dock (Scene 01 Right)
            androidx.compose.animation.AnimatedVisibility(
                visible = isDirty,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (ChatColors.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 0.75.dp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(16.dp),
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "已修改 ${changeSummary.size} 项设定",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (bodyLimitCheck.isOverLimit) "性格指令超出长度上限"
                                else "保存后立即同步至对话头部与上下文",
                                fontSize = 11.sp,
                                color = if (bodyLimitCheck.isOverLimit) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        MinisTextButton(onClick = revertUnsaved) {
                            Text(
                                "还原",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (!bodyLimitCheck.isOverLimit) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                                )
                                .clickable(enabled = !bodyLimitCheck.isOverLimit) { saveAndStayOrExit(false) }
                                .padding(horizontal = 15.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "保存",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }

    // ─── Sheets & Dialogs ─────────────────────────────────────────────────────

    if (showAvatarSheet) {
        SoulAvatarStudioSheet(
            currentIcon = icon,
            displayName = name,
            onDismiss = { showAvatarSheet = false },
            onPickImage = {
                assistantImagePicker.safeLaunchPicker(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    context,
                    "SoulSettings",
                )
            },
            onApply = { chosen ->
                icon = chosen
                showAvatarSheet = false
            },
        )
    }

    pendingCropBitmap?.let { cropSrc ->
        UserAvatarGestureCropSheet(
            bitmap = cropSrc,
            onDismiss = { pendingCropBitmap = null },
            onConfirm = { zoom, offsetXFraction, offsetYFraction ->
                val src = cropSrc
                pendingCropBitmap = null
                scope.launch {
                    val savedPath = withContext(Dispatchers.IO) {
                        SoulUserProfileStore.saveCroppedAvatar(
                            context = context,
                            source = src,
                            zoom = zoom,
                            offsetXFraction = offsetXFraction,
                            offsetYFraction = offsetYFraction,
                        )
                    }
                    userAvatarPath = savedPath
                }
            },
        )
    }

    if (showPromptFullscreen) {
        SoulPromptFullscreenSheet(
            initialBody = body,
            lang = lang,
            onDismiss = { showPromptFullscreen = false },
            onDone = { updated ->
                body = updated
                showPromptFullscreen = false
            },
        )
    }

    if (showSourceInspector) {
        SoulSourceInspectorSheet(
            file = currentFile,
            onDismiss = { showSourceInspector = false },
        )
    }

    if (showSavePresetDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("保存为人格预设", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "保存后可在人格工作室与聊天顶部快速切换。",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DialogTextField(
                        value = presetTitleDraft,
                        onValueChange = { presetTitleDraft = it },
                        placeholder = "例如：产品评审官",
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                MinisTextButton(
                    enabled = presetTitleDraft.isNotBlank(),
                    onClick = {
                        val title = presetTitleDraft.trim()
                        val newPreset = SoulPreset(
                            id = "custom_${UUID.randomUUID()}",
                            title = title,
                            subtitle = style.ifBlank { "自定义人格设定" },
                            name = name.ifBlank { SoulMetadata.DEFAULT.name },
                            icon = icon,
                            style = style,
                            lang = lang,
                            body = body,
                            isBuiltIn = false,
                        )
                        SoulPresetStore.saveCustomPreset(context, newPreset)
                        presets = SoulPresetStore.loadAll(context)
                        showSavePresetDialog = false
                    },
                ) { Text("保存预设") }
            },
            dismissButton = {
                MinisTextButton(onClick = { showSavePresetDialog = false }) { Text("取消") }
            },
        )
    }

    if (showManagePresets) {
        SoulPaperSheet(
            title = "管理人格预设",
            subtitle = "点击一键套用，自定义预设支持移除",
            onDismiss = { showManagePresets = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.085f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                            .clickable {
                                val useEn = resolveSoulUseEnglish(lang)
                                name = preset.name
                                icon = preset.icon
                                style = preset.styleForLanguage(useEn)
                                body = preset.bodyForLanguage(useEn)
                                showManagePresets = false
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SoulIconGlyph(icon = preset.icon, sizeDp = 24.dp, emojiSp = 18.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = preset.subtitle.ifBlank { preset.name },
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!preset.isBuiltIn) {
                            Text(
                                text = "删除",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        SoulPresetStore.deleteCustomPreset(context, preset.id)
                                        presets = SoulPresetStore.loadAll(context)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        } else {
                            Text(
                                text = "内置",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            )
                        }
                    }
                }
            }
        }
    }

    // Scene 07 Right: Unsaved changes dialog with change summary + Save & Exit option
    if (showDiscardDialog) {
        val summaryBody = buildString {
            append("当前有未保存的改动，离开后将丢失：\n\n")
            changeSummary.take(4).forEach { line -> append("· ").append(line).append("\n") }
        }.trimEnd()
        MinisAlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = "保存对人格设定的更改？",
            text = summaryBody,
            dismissText = "放弃更改",
            onDismiss = {
                showDiscardDialog = false
                onBack()
            },
            confirmText = "保存并离开",
            onConfirm = {
                showDiscardDialog = false
                if (!bodyLimitCheck.isOverLimit) {
                    saveAndStayOrExit(true)
                }
            },
        )
    }

    // Scene 07 Right: Restore default persona (explicitly preserves User Profile)
    if (showRestoreDialog) {
        MinisAlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = "恢复默认助手人格？",
            text = "将把名称、图标、风格与性格指令还原为初始 Minis。你的「我的档案」与称呼偏好将被保留。",
            confirmText = "恢复默认",
            onConfirm = {
                val parsed = SoulMDParser.parse(SoulStore.DEFAULT_CONTENT)
                name = parsed.metadata.name
                preservedEmoji = parsed.metadata.emoji
                icon = parsed.metadata.icon
                style = parsed.metadata.style
                lang = parsed.metadata.lang
                body = parsed.body
                showRestoreDialog = false
            },
            dismissText = "取消",
            isDestructive = true,
        )
    }

    saveError?.let { err ->
        MinisAlertDialog(
            onDismissRequest = { saveError = null },
            title = stringResource(R.string.soul_save_error_title),
            text = err,
            confirmText = stringResource(R.string.soul_ok),
            onConfirm = { saveError = null },
            showDismiss = false,
        )
    }

    iconError?.let { err ->
        MinisAlertDialog(
            onDismissRequest = { iconError = null },
            title = stringResource(R.string.soul_icon_error_title),
            text = err,
            confirmText = stringResource(R.string.soul_ok),
            onConfirm = { iconError = null },
            showDismiss = false,
        )
    }
}

// ─── Tab 1: Assistant Persona ─────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantPersonaTab(
    name: String,
    icon: String,
    style: String,
    lang: String,
    body: String,
    isDirty: Boolean,
    bodyLimitCheck: SoulBodyLimitCheck,
    presets: List<SoulPreset>,
    onOpenAvatarSheet: () -> Unit,
    onNameChange: (String) -> Unit,
    onStyleChange: (String) -> Unit,
    onLangChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onSelectPreset: (SoulPreset) -> Unit,
    onSaveAsPreset: () -> Unit,
    onManagePresets: () -> Unit,
    onOpenFullscreenPrompt: () -> Unit,
) {
    val wash4 = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.085f)
    val displayName = name.ifBlank { "Minis" }
    val useEnglish = resolveSoulUseEnglish(lang)

    // 1. Live Preview Card + Mini Conversation Simulation
    SettingsSection(topGap = 4.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(wash4)
                    .clickable(onClick = onOpenAvatarSheet),
                contentAlignment = Alignment.Center,
            ) {
                SoulIconGlyph(
                    icon = icon,
                    sizeDp = 48.dp,
                    emojiSp = 26.sp,
                    knockoutColor = MaterialTheme.colorScheme.surface,
                    circular = true,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(0.75.dp, hairline, CircleShape),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        text = displayName,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isDirty) MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f),
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (isDirty) "未保存" else langDisplayLabel(lang),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isDirty) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        )
                    }
                }
                Text(
                    text = style.ifBlank {
                        if (useEnglish) "Direct, candid, no filler — check first, then conclude"
                        else "直接坦诚、不寒暄、先查证后给结论"
                    },
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Mini live conversation preview strip
        SettingsHairline(startInset = 0.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(wash4)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp, bottomStart = 13.dp, bottomEnd = 4.dp))
                    .background(ChatColors.userBubble)
                    .padding(horizontal = 10.dp, vertical = 5.5.dp),
            ) {
                Text(
                    text = if (useEnglish) "Why did this API request time out?" else "帮我排查下这个接口为什么超时",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.padding(top = 2.dp)) {
                    SoulIconGlyph(
                        icon = icon,
                        sizeDp = 18.dp,
                        emojiSp = 14.sp,
                        knockoutColor = MaterialTheme.colorScheme.surface,
                    )
                }
                val simReply = remember(style, useEnglish) {
                    when {
                        useEnglish && (style.contains("rigorous", true) || style.contains("edge", true) || style.contains("严谨")) ->
                            "Works for read-heavy traffic, but lacks stampede protection—add singleflight and raise timeout to 8s."
                        useEnglish && (style.contains("warm", true) || style.contains("patient", true) || style.contains("温和")) ->
                            "No worries—I checked the logs and spotted pool contention at step 3. Let's try bumping the timeout to 8s first."
                        useEnglish ->
                            "Checked the logs: pool contention happens at step 3. Raise timeout to 8s and reuse the client."
                        style.contains("温和") || style.contains("耐心") ->
                            "别着急，我先帮你看完了日志：连接池在第 3 步出现了等待，我们先把超时调到 8s 试试看。"
                        style.contains("严谨") || style.contains("边界") ->
                            "读多写少场景成立，但缺少并发穿透保护；建议补一层 singleflight 并将超时设为 8s。"
                        else ->
                            "已核对日志：连接池在第 3 步被阻塞，建议将超时阈值调整至 8s 并复用实例。"
                    }
                }
                Text(
                    text = simReply,
                    fontSize = 12.sp,
                    lineHeight = 17.5.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                )
            }
        }
    }

    // 2. Persona Presets Carousel
    Column(modifier = Modifier.padding(top = 14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "人格预设",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
            )
            Text(
                text = "管理",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onManagePresets)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            presets.forEach { preset ->
                val isMatch = preset.name == name.ifBlank { "Minis" } && preset.icon == icon
                val chipBg = if (isMatch) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface
                val chipBorder = if (isMatch) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f) else hairline
                Row(
                    modifier = Modifier
                        .height(35.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(chipBg)
                        .border(0.75.dp, chipBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    SoulIconGlyph(
                        icon = preset.icon,
                        sizeDp = 16.dp,
                        emojiSp = 13.sp,
                        knockoutColor = chipBg,
                    )
                    Text(
                        text = preset.title,
                        fontSize = 12.5.sp,
                        fontWeight = if (isMatch) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isMatch) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f),
                        maxLines = 1,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .height(35.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.75.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onSaveAsPreset)
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "存为预设",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // 3. Identity Card (Name / Style / Lang)
    SettingsSection(header = "基础身份", topGap = 12.dp) {
        SectionTextField(
            rowLabel = stringResource(R.string.soul_field_name),
            value = name,
            onValueChange = onNameChange,
            singleLine = true,
            placeholder = SOUL_NAME_PLACEHOLDER,
        )
        SettingsHairline()
        SectionTextField(
            rowLabel = stringResource(R.string.soul_field_style),
            value = style,
            onValueChange = onStyleChange,
            singleLine = true,
            placeholder = stringResource(R.string.soul_field_style_hint),
        )
        SettingsHairline()
        LangPicker(lang = lang, onLangChange = onLangChange)
    }

    // 4. Unified Frameless Paper Prompt Composer Card (single-row pills + clean paper + subtle footer)
    Column(modifier = Modifier.padding(top = 14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 3.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (useEnglish) "性格指令 · EN" else "性格指令",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
            )
            Text(
                text = "全屏编辑",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenFullscreenPrompt)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        SettingsSection(topGap = 0.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Single-row horizontally scrollable trait pills (zero orphan line wraps)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SOUL_TRAIT_SNIPPETS.take(6).forEach { trait ->
                        val active = trait.isActiveIn(body)
                        SoulInkChip(
                            label = trait.label(useEnglish),
                            active = active,
                            onClick = { onBodyChange(toggleTraitInBody(body, trait, useEnglish)) },
                        )
                    }
                }

                SettingsHairline(startInset = 0.dp)

                // Direct-on-paper frameless writing surface (no nested grey box-in-box)
                DocumentEditorField(
                    value = body,
                    onValueChange = onBodyChange,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 22.sp,
                    ),
                    placeholder = if (useEnglish) {
                        "Describe the assistant's tone, stance, and working habits…"
                    } else {
                        stringResource(R.string.soul_body_placeholder)
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    outlined = false,
                    ownScroll = false,
                    minHeight = 148.dp,
                )

                // Subtle integrated paper status footer
                SettingsHairline(startInset = 0.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (useEnglish) "SOUL.md · Layer 1 prompt" else "SOUL.md · 第 1 层系统提示词",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.60f),
                    )
                    val indicatorText = when (val c = bodyLimitCheck) {
                        is SoulBodyLimitCheck.Ok -> soulBodyCountTextAndroid(body, useEnglish)
                        is SoulBodyLimitCheck.OverLimitChinese -> "超出上限 (${c.chars} / ${c.cap} 字)"
                        is SoulBodyLimitCheck.OverLimitEnglish -> "Over limit (${c.words} / ${c.cap} words)"
                    }
                    Text(
                        text = indicatorText,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = if (bodyLimitCheck.isOverLimit) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.64f),
                    )
                }
            }
        }
    }
}

// ─── Tab 2: User Profile ──────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserProfileTab(
    assistantName: String,
    assistantIcon: String,
    displayName: String,
    callMe: String,
    avatarPath: String,
    aboutMe: String,
    onPickAvatar: () -> Unit,
    onClearAvatar: () -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onCallMeChange: (String) -> Unit,
    onAboutMeChange: (String) -> Unit,
) {
    val wash4 = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.085f)
    val userBmp = remember(avatarPath) {
        if (avatarPath.isNotBlank()) runCatching { BitmapFactory.decodeFile(avatarPath) }.getOrNull() else null
    }
    val effectiveCall = callMe.trim().ifBlank { displayName.trim().ifBlank { "你" } }

    // 1. User Profile Hero Card
    SettingsSection(topGap = 4.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f))
                    .clickable(onClick = onPickAvatar),
                contentAlignment = Alignment.Center,
            ) {
                if (userBmp != null) {
                    Image(
                        bitmap = userBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                    )
                } else {
                    SettingsGlyphView(
                        spec = SettingsGlyphs.UserBadge,
                        tint = SettingsTints.blue,
                        size = 28.dp,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(0.75.dp, hairline, CircleShape),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = displayName.ifBlank { "未设置名称" },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = buildAnnotatedString {
                        append("助手在对话中将称呼你为 ")
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                            append(effectiveCall)
                        }
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                )
            }
        }
        SettingsHairline(startInset = 0.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "更换并裁剪头像",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onPickAvatar),
            )
            if (avatarPath.isNotBlank()) {
                Text(
                    text = "清除头像",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.clickable(onClick = onClearAvatar),
                )
            }
        }
    }

    // 2. Identity & Form of Address
    SettingsSection(header = "身份与称呼", topGap = 14.dp) {
        SectionTextField(
            rowLabel = "显示名称",
            value = displayName,
            onValueChange = onDisplayNameChange,
            singleLine = true,
            placeholder = "例如：阿明",
        )
        SettingsHairline()
        SectionTextField(
            rowLabel = "助手称呼你",
            value = callMe,
            onValueChange = onCallMeChange,
            singleLine = true,
            placeholder = "例如：明哥 / 老板 / 你的名字",
        )
        SettingsHairline()
        val quickCalls = remember(displayName) {
            buildList {
                val n = displayName.trim()
                if (n.isNotEmpty()) add(n)
                add("老板")
                add("主人")
                add("直呼其名")
            }.distinct()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "常用",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickCalls.forEach { preset ->
                    val target = if (preset == "直呼其名") displayName.trim() else preset
                    val selected = callMe.trim() == target && target.isNotEmpty()
                    SoulInkChip(
                        label = preset,
                        active = selected,
                        onClick = { onCallMeChange(if (preset == "直呼其名") displayName.trim() else preset) },
                    )
                }
            }
        }
    }

    // 3. Personal Background (isolated from SOUL.md reset)
    SettingsSection(
        header = "个人背景（可选）",
        footer = "此处资料独立于 SOUL.md 保存，重置助手人格时不会被清除。",
        topGap = 14.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(wash4)
                .border(0.75.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(11.dp)),
        ) {
            DocumentEditorField(
                value = aboutMe,
                onValueChange = onAboutMeChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 20.sp),
                placeholder = "可填写职业、常用技术栈或沟通偏好，仅在本地注入上下文…",
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                outlined = false,
                ownScroll = false,
                minHeight = 88.dp,
            )
        }
    }

    // 4. Live Address Preview
    SettingsSection(header = "对话称呼预览", topGap = 14.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.align(Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp, bottomStart = 13.dp, bottomEnd = 4.dp))
                        .background(ChatColors.userBubble)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "今天先看哪个模块？",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        .border(0.5.dp, hairline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (userBmp != null) {
                        Image(
                            bitmap = userBmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    } else {
                        Text(
                            text = displayName.trim().take(1).ifEmpty { "我" },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(modifier = Modifier.padding(top = 2.dp)) {
                    SoulIconGlyph(icon = assistantIcon, sizeDp = 18.dp, emojiSp = 14.sp)
                }
                Text(
                    text = "${effectiveCall}，我已经按你的偏好整理好今天的优先事项，随时可以开始。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                )
            }
        }
    }
}

// ─── Shared Icon Glyph Renderer (Zero Sparkle) ────────────────────────────────

/**
 * Shared identity icon renderer used across Settings, ChatAssistantMessageUI, ChatExportHeader,
 * and ChatSplitScaffold.
 *
 * Precedence:
 *   1. Built-in Duotone role badge (`role:<id>:<tint>`) or 12-zodiac vector (`zodiac:<id>`)
 *   2. Decoded custom PNG bitmap (`data:image/png;base64,…`) clipped to 22% rounded corners
 *   3. Legacy single-emoji string (kept for backward compatibility with existing SOUL.md files)
 *   4. Default official app launcher icon (`appLauncherIconBitmap`), falling back to Duotone AgentBot
 *      (never renders a sparkle glyph).
 */
@Composable
internal fun SoulIconGlyph(
    icon: String,
    sizeDp: Dp,
    emojiSp: TextUnit,
    @Suppress("UNUSED_PARAMETER") sparkleTint: Brush? = null,
    knockoutColor: Color = MaterialTheme.colorScheme.surface,
    circular: Boolean = false,
) {
    val context = LocalContext.current
    if (SoulIcon.isBuiltinToken(icon)) {
        SoulBuiltinIconView(
            icon = icon,
            sizeDp = sizeDp,
            knockoutColor = knockoutColor,
            circular = circular,
        )
        return
    }
    val bitmap = remember(icon) { SoulIcon.decode(icon) }
    val launcherIcon = remember(context) { appLauncherIconBitmap(context) }
    val clipShape = if (circular) CircleShape else RoundedCornerShape(sizeDp * SoulIcon.CORNER_RADIUS_FRACTION)
    when {
        bitmap != null -> Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp)
                .clip(clipShape),
        )
        icon.isNotEmpty() -> Text(text = icon, fontSize = emojiSp)
        launcherIcon != null -> Image(
            bitmap = launcherIcon,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp)
                .clip(clipShape)
                .then(
                    if (circular) Modifier
                    else Modifier.border(
                        width = 0.5.dp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        shape = clipShape,
                    ),
                ),
        )
        else -> SettingsGlyphView(
            spec = SettingsGlyphs.AgentBot,
            tint = SettingsTints.indigo,
            size = if (circular) sizeDp * 0.58f else sizeDp,
            knockoutColor = knockoutColor,
        )
    }
}

@Composable
internal fun soulBodyCountTextAndroid(body: String, preferEnglish: Boolean = false): String {
    val trimmed = body.trim()
    if (trimmed.isEmpty()) {
        return if (preferEnglish) "0 / ${SoulStore.ENGLISH_WORD_LIMIT} words"
        else stringResource(R.string.soul_count_zero)
    }
    var cjk = 0
    var total = 0
    var i = 0
    while (i < trimmed.length) {
        val cp = trimmed.codePointAt(i)
        total += 1
        val isCJK =
            cp in 0x4E00..0x9FFF ||
                cp in 0x3400..0x4DBF ||
                cp in 0x3040..0x309F ||
                cp in 0x30A0..0x30FF ||
                cp in 0xAC00..0xD7AF
        if (isCJK) cjk += 1
        i += Character.charCount(cp)
    }
    val ratio = if (total > 0) cjk.toDouble() / total else 0.0
    return if (ratio > SoulStore.CJK_RATIO_THRESHOLD) {
        val chars = trimmed.codePointCount(0, trimmed.length)
        stringResource(R.string.soul_count_chars, chars, SoulStore.CHINESE_CHAR_LIMIT)
    } else {
        val words = trimmed.split(Regex("\\s+")).count { it.isNotEmpty() }
        stringResource(R.string.soul_count_words, words, SoulStore.ENGLISH_WORD_LIMIT)
    }
}

private fun langDisplayLabel(lang: String): String = when (lang) {
    "zh" -> "中文"
    "en" -> "English"
    else -> "自动语言"
}

private const val SOUL_NAME_PLACEHOLDER = "Minis"

@Composable
private fun LangPicker(lang: String, onLangChange: (String) -> Unit) {
    val options = listOf(
        "auto" to stringResource(R.string.soul_lang_auto),
        "zh" to stringResource(R.string.soul_lang_zh),
        "en" to stringResource(R.string.soul_lang_en),
    )
    val selectedIndex = options.indexOfFirst { it.first == lang }.coerceAtLeast(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.soul_field_lang),
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            maxLines = 1,
            modifier = Modifier.width(92.dp),
        )
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f))
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEachIndexed { index, (key, label) ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (selected) {
                                Modifier
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(
                                        width = 0.5.dp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(8.dp),
                                    )
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onLangChange(key) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.95f)
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
