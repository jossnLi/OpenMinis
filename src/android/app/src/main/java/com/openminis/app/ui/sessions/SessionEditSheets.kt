package com.openminis.app.ui.sessions

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.db.ChatSessionEntity
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors

/**
 * Solid Warm Paper (#F7F5F0) / Warm Charcoal (#161512) bottom sheet shell shared by
 * [SessionEditSheet] and [GroupPickerSheet].
 *
 * Deliberately opaque with a soft dark scrim so underlying chat transcripts never bleed through
 * behind icons or labels.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SessionSolidModalSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = ChatColors.isDark
    val container = if (isDark) Color(0xFF161512) else Color(0xFFF7F5F0)
    val scrim = if (isDark) Color.Black.copy(alpha = 0.60f) else Color(0xFF15140F).copy(alpha = 0.42f)
    val topEdge = if (isDark) Color(0xFFF5F1E7).copy(alpha = 0.11f) else Color.White.copy(alpha = 0.85f)
    val handleColor = if (isDark) Color(0xFFF5F1E7).copy(alpha = 0.22f) else Color(0xFF15140F).copy(alpha = 0.18f)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = scrim,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 0.5.dp,
                    color = topEdge,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                )
                .navigationBarsPadding()
                .imePadding(),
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
                        .background(handleColor),
                )
            }
            content()
        }
    }
}

/** Localized label for a session category key; falls back to the raw value. */
@Composable
internal fun sessionCategoryLabel(category: String): String {
    val res = when (category.lowercase()) {
        "code" -> R.string.sessionlist_cat_code
        "writing" -> R.string.sessionlist_cat_writing
        "creative" -> R.string.sessionlist_cat_creative
        "design" -> R.string.sessionlist_cat_design
        "image" -> R.string.sessionlist_cat_image
        "video" -> R.string.sessionlist_cat_video
        "audio" -> R.string.sessionlist_cat_audio
        "research" -> R.string.sessionlist_cat_research
        "analysis" -> R.string.sessionlist_cat_analysis
        "data" -> R.string.sessionlist_cat_data
        "chat" -> R.string.sessionlist_cat_chat
        "math" -> R.string.sessionlist_cat_math
        "translation" -> R.string.sessionlist_cat_translation
        "automation" -> R.string.sessionlist_cat_automation
        "education" -> R.string.sessionlist_cat_education
        "finance" -> R.string.sessionlist_cat_finance
        "legal" -> R.string.sessionlist_cat_legal
        "medical" -> R.string.sessionlist_cat_medical
        "health" -> R.string.sessionlist_cat_health
        "travel" -> R.string.sessionlist_cat_travel
        "food" -> R.string.sessionlist_cat_food
        "fitness" -> R.string.sessionlist_cat_fitness
        "shopping" -> R.string.sessionlist_cat_shopping
        "home" -> R.string.sessionlist_cat_home
        "pet" -> R.string.sessionlist_cat_pet
        "work" -> R.string.sessionlist_cat_work
        "mail" -> R.string.sessionlist_cat_mail
        "social" -> R.string.sessionlist_cat_social
        "productivity" -> R.string.sessionlist_cat_productivity
        "support" -> R.string.sessionlist_cat_support
        "checklist" -> R.string.sessionlist_cat_checklist
        "other" -> R.string.sessionlist_cat_other
        else -> null
    }
    return res?.let { stringResource(it) } ?: category
}

private val QuickFallbackCategories = listOf("chat", "code", "writing", "analysis", "research", "education")

/**
 * Redesigned unified Session Edit + Icon Picker bottom sheet.
 * Matches `previews_session_icons/01_session_edit_and_quick_icons.png`,
 * `02_icon_picker_redesigned_light.png`, and `03_icon_picker_search_and_dark.png` 1:1.
 *
 * Single ModalBottomSheet with animated in-sheet transition (zero dismiss/reopen flicker).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SessionEditSheet(
    session: ChatSessionEntity,
    onDismiss: () -> Unit,
    onSave: (title: String, category: String?) -> Unit,
    liveSession: ChatSessionEntity = session,
    isRegenerating: Boolean = false,
    onScheduleRequest: () -> Unit = {},
    onRegenerate: () -> Unit = {},
) {
    val initialTitle = remember(session.id) { session.title ?: "" }
    val initialCategory = remember(session.id) { session.category }

    var title by remember(session.id) { mutableStateOf(initialTitle) }
    var selectedCategory by remember(session.id) { mutableStateOf(initialCategory) }
    var showingPicker by remember { mutableStateOf(false) }

    // Track AI regeneration snapshot for one-tap Undo inside the identity card footer
    var preRegenSnapshot by remember(session.id) { mutableStateOf<Pair<String, String?>?>(null) }
    var aiUpdated by remember(session.id) { mutableStateOf(false) }

    LaunchedEffect(liveSession.title, liveSession.category) {
        val nextTitle = liveSession.title ?: ""
        val nextCat = liveSession.category
        if (nextTitle != title || nextCat != selectedCategory) {
            if (preRegenSnapshot == null && (nextTitle != initialTitle || nextCat != initialCategory)) {
                preRegenSnapshot = title to selectedCategory
            }
            if (nextTitle.isNotEmpty()) title = nextTitle
            selectedCategory = nextCat
            if (nextTitle != initialTitle || nextCat != initialCategory) {
                aiUpdated = true
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    SessionSolidModalSheet(
        onDismissRequest = {
            if (showingPicker) showingPicker = false else onDismiss()
        },
        sheetState = sheetState,
    ) {
        AnimatedContent(
            targetState = showingPicker,
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 5 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 5 } + fadeOut())
                }
            },
            label = "session_edit_sheet_mode",
        ) { inPicker ->
            if (!inPicker) {
                SessionEditMainContent(
                    title = title,
                    onTitleChange = {
                        title = it
                        aiUpdated = false
                    },
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    isRegenerating = isRegenerating,
                    aiUpdated = aiUpdated,
                    undoTitle = preRegenSnapshot?.first,
                    hasChanges = title != initialTitle || selectedCategory != initialCategory,
                    onRegenerate = {
                        if (preRegenSnapshot == null) {
                            preRegenSnapshot = title to selectedCategory
                        }
                        onRegenerate()
                    },
                    onUndoRegen = {
                        preRegenSnapshot?.let { (prevTitle, prevCat) ->
                            title = prevTitle
                            selectedCategory = prevCat
                        }
                        preRegenSnapshot = null
                        aiUpdated = false
                    },
                    onOpenPicker = { showingPicker = true },
                    onDismiss = onDismiss,
                    onSave = { onSave(title.trim().ifBlank { "New Chat" }, selectedCategory) },
                )
            } else {
                SessionIconPickerContent(
                    sessionTitle = title.ifBlank { "New Chat" },
                    selected = selectedCategory,
                    onPick = { picked ->
                        selectedCategory = picked
                        showingPicker = false
                    },
                    onResetAuto = {
                        selectedCategory = null
                        showingPicker = false
                    },
                    onBack = { showingPicker = false },
                )
            }
        }
    }
}

@Composable
private fun SessionEditMainContent(
    title: String,
    onTitleChange: (String) -> Unit,
    selectedCategory: String?,
    onSelectCategory: (String) -> Unit,
    isRegenerating: Boolean,
    aiUpdated: Boolean,
    undoTitle: String?,
    hasChanges: Boolean,
    onRegenerate: () -> Unit,
    onUndoRegen: () -> Unit,
    onOpenPicker: () -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val isDark = ChatColors.isDark
    val cardBg = if (isDark) Color(0xFF201E19) else Color(0xFFFBFAF5)
    val wash4 = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.045f else 0.04f)
    val wash55 = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.08f else 0.055f)
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.10f else 0.085f)
    val pal = sessionCategoryPalette(selectedCategory, isDark)
    val activeKey = selectedCategory?.lowercase().orEmpty().ifEmpty { "chat" }

    val quickRowKeys = remember(activeKey) {
        buildList {
            add(activeKey)
            for (fallback in QuickFallbackCategories) {
                if (fallback != activeKey && size < 5) add(fallback)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp),
    ) {
        // Sheet header (left title + subtle 30dp circular close)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 2.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.sessionlist_edit_sheet_title),
                fontSize = 17.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(wash4)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = stringResource(R.string.sessionlist_edit_cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Unified Session Identity Card (lit 50dp icon + inline editable title + AI footer)
            val cardShape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(cardBg)
                    .border(
                        width = 0.75.dp,
                        color = if (aiUpdated) pal.fg.copy(alpha = 0.30f) else hairline,
                        shape = cardShape,
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(13.dp),
                ) {
                    SessionCategoryBadge(
                        category = selectedCategory,
                        boxSize = 50.dp,
                        iconSize = 25.dp,
                        lit = true,
                        modifier = Modifier.clickable(onClick = onOpenPicker),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        BasicTextField(
                            value = title,
                            onValueChange = onTitleChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (title.isEmpty()) {
                                        Text(
                                            text = "输入对话标题",
                                            fontSize = 16.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(pal.soft)
                                    .clickable(onClick = onOpenPicker)
                                    .padding(horizontal = 7.dp, vertical = 1.5.dp),
                            ) {
                                Text(
                                    text = selectedCategory?.let { sessionCategoryLabel(it) } ?: "自动归类",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pal.fg,
                                )
                            }
                            Text(
                                text = if (aiUpdated) "已按对话主题更新" else "轻点图标可展开全部",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (title.isNotEmpty() && !aiUpdated) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(wash55)
                                .clickable { onTitleChange("") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = AppIcons.Close,
                                contentDescription = "清空标题",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.75.dp)
                        .background(hairline),
                )

                // Footer: Smart rename or undo strip
                if (aiUpdated && undoTitle != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pal.fg.copy(alpha = 0.06f))
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "原标题：${undoTitle.ifBlank { "未命名" }}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "重生成",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = !isRegenerating, onClick = onRegenerate)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "撤销",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onUndoRegen)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(wash4)
                            .clickable(enabled = !isRegenerating, onClick = onRegenerate)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isRegenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 1.8.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = stringResource(R.string.sessionlist_regenerating_title),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(
                                imageVector = AppIcons.RotateCcw,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "智能生成标题与图标",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "基于当前对话",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f),
                        )
                    }
                }
            }

            // 2. Single-layer Quick Icon Strip (selected item lit solid, zero double-box)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "常用图标",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenPicker)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "全部 32 枚",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    quickRowKeys.forEach { catKey ->
                        val isPicked = selectedCategory?.equals(catKey, ignoreCase = true) == true ||
                            (selectedCategory == null && catKey == "chat")
                        SessionCategoryBadge(
                            category = catKey,
                            boxSize = 44.dp,
                            iconSize = 22.dp,
                            lit = isPicked,
                            modifier = Modifier.clickable { onSelectCategory(catKey) },
                        )
                    }
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(wash55)
                            .clickable(onClick = onOpenPicker)
                            .padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "全部",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        )
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            // 3. Primary Ink Slab Save CTA
            val ctaBg = if (isDark) Color(0xFFF5F1E7) else Color(0xFF15140F)
            val ctaFg = if (isDark) Color(0xFF15140F) else Color(0xFFF7F5F0)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(ctaBg)
                    .clickable(onClick = onSave),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (hasChanges) "保存修改" else stringResource(R.string.sessionlist_edit_save),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ctaFg,
                )
            }
        }
    }
}

@Composable
private fun SessionIconPickerContent(
    sessionTitle: String,
    selected: String?,
    onPick: (String) -> Unit,
    onResetAuto: () -> Unit,
    onBack: () -> Unit,
) {
    val isDark = ChatColors.isDark
    val cardBg = if (isDark) Color(0xFF201E19) else Color(0xFFFBFAF5)
    val segActiveBg = if (isDark) Color(0xFF27241E) else Color(0xFFFBFAF5)
    val wash4 = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.045f else 0.04f)
    val wash55 = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.08f else 0.055f)
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.10f else 0.085f)

    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<SessionCategoryGroup?>(null) } // null = 全部

    val maxListHeight = (LocalConfiguration.current.screenHeightDp * 0.62f).dp.coerceIn(320.dp, 560.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
    ) {
        // Header: ← 选择图标 + 自动归类 pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 16.dp, top = 2.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.ArrowLeft,
                    contentDescription = "返回编辑",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = stringResource(R.string.sessionlist_icon_picker_title),
                fontSize = 17.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 2.dp),
            )
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(wash55)
                    .clickable(onClick = onResetAuto)
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "自动归类",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                )
            }
        }

        // Compact live preview strip (mirrors Scene 02 Right)
        val previewPal = sessionCategoryPalette(selected, isDark)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(cardBg)
                .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SessionCategoryBadge(
                category = selected,
                boxSize = 34.dp,
                iconSize = 19.dp,
                lit = true,
            )
            Text(
                text = sessionTitle,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(previewPal.soft)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = selected?.let { sessionCategoryLabel(it) } ?: "自动",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = previewPal.fg,
                )
            }
        }

        // Instant Search Bar (CN/EN/Synonyms)
        val searchFocused = searchQuery.isNotEmpty()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (searchFocused) cardBg else wash4)
                .border(
                    width = 0.75.dp,
                    color = if (searchFocused) MaterialTheme.colorScheme.primary else hairline,
                    shape = RoundedCornerShape(12.dp),
                )
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = AppIcons.Search,
                contentDescription = null,
                tint = if (searchFocused) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(16.dp),
            )
            BasicTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "搜索场景，如 代码、旅行、财务…",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f),
                            )
                        }
                        inner()
                    }
                },
                modifier = Modifier.weight(1f),
            )
            if (searchQuery.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                        .clickable { searchQuery = "" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "清除搜索",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }

        // Category Segmented Track (hidden while actively searching)
        if (searchQuery.isBlank()) {
            val segments: List<Pair<String, SessionCategoryGroup?>> = listOf(
                "全部" to null,
                SessionCategoryGroup.CREATE.shortZh to SessionCategoryGroup.CREATE,
                SessionCategoryGroup.DAILY.shortZh to SessionCategoryGroup.DAILY,
                SessionCategoryGroup.LIFE.shortZh to SessionCategoryGroup.LIFE,
                SessionCategoryGroup.WORK.shortZh to SessionCategoryGroup.WORK,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(wash55)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                segments.forEach { (label, group) ->
                    val active = selectedGroup == group
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (active) Modifier
                                    .background(segActiveBg)
                                    .border(0.5.dp, hairline, RoundedCornerShape(8.dp))
                                else Modifier,
                            )
                            .clickable { selectedGroup = group },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                    }
                }
            }
        }

        // Scrollable Body: either Search Hits Card or 4-Column Eta Flat Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxListHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val trimmedQ = searchQuery.trim()
            if (trimmedQ.isNotEmpty()) {
                val hits = remember(trimmedQ) {
                    val q = trimmedQ.lowercase()
                    allSessionCategoryMetas.filter { meta ->
                        meta.key.contains(q, ignoreCase = true) ||
                            meta.hintZh.contains(q, ignoreCase = true) ||
                            meta.keywords.contains(q, ignoreCase = true) ||
                            meta.group.titleZh.contains(q, ignoreCase = true)
                    }
                }
                Text(
                    text = if (hits.isEmpty()) "未找到与「$trimmedQ」相关的场景" else "匹配 ${hits.size} 个场景",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.padding(horizontal = 3.dp),
                )
                if (hits.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(0.75.dp, hairline, RoundedCornerShape(16.dp)),
                    ) {
                        hits.forEachIndexed { idx, meta ->
                            if (idx > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.75.dp)
                                        .background(hairline),
                                )
                            }
                            val isPicked = selected?.equals(meta.key, ignoreCase = true) == true
                            val pal = sessionCategoryGroupPalette(meta.group, isDark)
                            val labelText = sessionCategoryLabel(meta.key)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isPicked) pal.halo else Color.Transparent)
                                    .clickable { onPick(meta.key) }
                                    .padding(horizontal = 13.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SessionCategoryBadge(
                                    category = meta.key,
                                    boxSize = 40.dp,
                                    iconSize = 21.dp,
                                    lit = isPicked,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = highlightSearchMatch(labelText, trimmedQ, MaterialTheme.colorScheme.primary),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = highlightSearchMatch(meta.hintZh, trimmedQ, MaterialTheme.colorScheme.primary),
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isPicked) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(pal.soft)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "当前",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = pal.fg,
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(wash4)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = meta.group.shortZh,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val visibleGroups = if (selectedGroup != null) {
                    listOf(selectedGroup!!)
                } else {
                    SessionCategoryGroup.entries
                }
                visibleGroups.forEach { group ->
                    val items = allSessionCategoryMetas.filter { it.group == group }
                    val groupPal = sessionCategoryGroupPalette(group, isDark)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(groupPal.fg),
                                )
                                Text(
                                    text = group.titleZh,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                )
                            }
                            Text(
                                text = "${items.size}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items.chunked(4).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    rowItems.forEach { meta ->
                                        val isPicked = selected?.equals(meta.key, ignoreCase = true) == true
                                        EtaFlatCategoryTile(
                                            categoryKey = meta.key,
                                            selected = isPicked,
                                            onClick = { onPick(meta.key) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

                // Bottom "Auto classify" helper card (mirrors Scene 02 Right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(wash4)
                        .clickable(onClick = onResetAuto)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "交给系统自动归类",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "不锁定图标，随对话内容智能匹配",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    }
                    Text(
                        text = if (selected == null) "当前已启用" else "设为自动",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected == null) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/**
 * Single Eta Flat grid tile:
 * - Unselected: soft Morandi wash tile + crisp duotone icon
 * - Selected: lit solid Morandi tile + inverted duotone icon + gentle outer halo (zero hard border / zero corner checkmark)
 */
@Composable
private fun EtaFlatCategoryTile(
    categoryKey: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = ChatColors.isDark
    val pal = sessionCategoryPalette(categoryKey, isDark)
    val tileShape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .height(72.dp)
            .clip(tileShape)
            .background(if (selected) pal.halo else Color.Transparent)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SessionCategoryBadge(
            category = categoryKey,
            boxSize = 42.dp,
            iconSize = 22.dp,
            lit = selected,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = sessionCategoryLabel(categoryKey),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) pal.fg else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun highlightSearchMatch(
    text: String,
    query: String,
    highlightColor: Color,
) = buildAnnotatedString {
    if (query.isBlank()) {
        append(text)
        return@buildAnnotatedString
    }
    val lowerText = text.lowercase()
    val lowerQuery = query.lowercase()
    var cursor = 0
    while (cursor < text.length) {
        val hit = lowerText.indexOf(lowerQuery, cursor)
        if (hit < 0) {
            append(text.substring(cursor))
            break
        }
        if (hit > cursor) append(text.substring(cursor, hit))
        withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold)) {
            append(text.substring(hit, hit + query.length))
        }
        cursor = hit + query.length
    }
}
