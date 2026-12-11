package com.openminis.app.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.model.ModelEntry
import com.openminis.app.data.model.ModelGroup
import com.openminis.app.data.model.ProviderConfig
import com.openminis.app.data.model.ProviderType
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.ui.theme.AppIcons

private val SheetPaper = Color(0xFFF6F4EF)
private val SheetSegmentBg = Color(0xFFECE8DF)
private val SheetCardBg = Color(0xFFFFFFFF)
private val SheetInk = Color(0xFF1C1B18)
private val SheetMuted = Color(0xFF7D786E)
private val SheetAccent = Color(0xFFC85A32)
private val SheetGreen = Color(0xFF2E6F4E)

private enum class EditingPipelineRole {
    PLANNER,
    EXECUTOR,
}

private data class RecommendedPipelinePreset(
    val title: String,
    val subtitle: String,
    val plannerEntry: ModelEntry,
    val executorEntry: ModelEntry,
    val plannerType: ProviderType?,
    val executorType: ProviderType?,
)

/**
 * 方案 2 · Claude 极简分组「工作模式」配置抽屉。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MultiModelPipelineSheet(
    initialConfig: MultiModelPipelineConfig,
    activeEntryId: String?,
    providerConfig: ProviderConfig,
    providerRepository: ProviderRepository,
    availableGroups: List<ModelGroup>,
    selectedGroupId: String?,
    recentEntryIds: List<String>,
    onSave: (MultiModelPipelineConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // 筛选出当前已启用、有凭证且未明确不可达的可用模型列表
    val enabledInstanceIds = remember(providerConfig) {
        providerConfig.instances
            .filter { it.isEnabled && providerRepository.hasAnyCredential(it) }
            .map { it.id }
            .toSet()
    }
    val selectableEntries = remember(providerConfig, enabledInstanceIds) {
        providerConfig.modelEntries.filter { entry ->
            entry.providerInstanceId in enabledInstanceIds &&
                !ModelProbeCache.isKnownUnreachable(entry.id)
        }
    }

    fun defaultEntryId(preferSecond: Boolean, excludeId: String? = null): String {
        val pool = selectableEntries.filter { it.id != excludeId }
        if (!preferSecond && activeEntryId != null && selectableEntries.any { it.id == activeEntryId }) {
            return activeEntryId
        }
        return pool.firstOrNull()?.id ?: selectableEntries.firstOrNull()?.id.orEmpty()
    }

    var draftEnabled by remember(initialConfig) { mutableStateOf(initialConfig.enabled) }
    var draftPlannerId by remember(initialConfig, selectableEntries) {
        mutableStateOf(
            initialConfig.plannerEntryId.takeIf { id -> selectableEntries.any { it.id == id } }
                ?: defaultEntryId(preferSecond = false),
        )
    }
    var draftExecutorId by remember(initialConfig, selectableEntries) {
        mutableStateOf(
            initialConfig.executorEntryId.takeIf { id -> selectableEntries.any { it.id == id } }
                ?: defaultEntryId(preferSecond = true, excludeId = draftPlannerId),
        )
    }
    var draftAutoRelay by remember(initialConfig) { mutableStateOf(initialConfig.autoRelay) }
    var draftPlannerThinking by remember(initialConfig) { mutableStateOf(initialConfig.plannerThinkingLevel) }
    var draftExecutorThinking by remember(initialConfig) { mutableStateOf(initialConfig.executorThinkingLevel) }
    var editingRole by remember { mutableStateOf<EditingPipelineRole?>(null) }

    fun entryById(id: String): ModelEntry? = providerConfig.modelEntries.firstOrNull { it.id == id }
    fun providerTypeFor(entry: ModelEntry?): ProviderType? =
        entry?.let { e -> providerConfig.instances.firstOrNull { it.id == e.providerInstanceId }?.providerType }

    val plannerEntry = entryById(draftPlannerId)
    val executorEntry = entryById(draftExecutorId)

    // 智能生成「推荐组合」场景卡片（从当前可用模型中动态匹配）
    val presets = remember(selectableEntries, providerConfig) {
        if (selectableEntries.isEmpty()) return@remember emptyList<RecommendedPipelinePreset>()
        fun findByKeyword(vararg keywords: String, exclude: String? = null): ModelEntry? {
            return selectableEntries.firstOrNull { e ->
                e.id != exclude && keywords.any { kw ->
                    e.model.id.contains(kw, ignoreCase = true) ||
                        e.model.displayName.contains(kw, ignoreCase = true)
                }
            }
        }
        val list = mutableListOf<RecommendedPipelinePreset>()
        val gpt = findByKeyword("gpt", "o1", "o3", "o4", "codex") ?: selectableEntries.first()
        val ds = findByKeyword("deepseek", exclude = gpt.id)
            ?: selectableEntries.firstOrNull { it.id != gpt.id }
            ?: gpt
        list.add(
            RecommendedPipelinePreset(
                title = "工程开发黄金档",
                subtitle = "${shortBrandName(gpt)} 拆解 · ${shortBrandName(ds)} 落地",
                plannerEntry = gpt,
                executorEntry = ds,
                plannerType = providerTypeFor(gpt),
                executorType = providerTypeFor(ds),
            ),
        )
        val claude = findByKeyword("claude", "sonnet", "opus")
            ?: findByKeyword("gemini")
            ?: selectableEntries.lastOrNull()
            ?: gpt
        val qwen = findByKeyword("qwen", "glm", "kimi", exclude = claude.id)
            ?: selectableEntries.firstOrNull { it.id != claude.id }
            ?: claude
        if (claude.id != gpt.id || qwen.id != ds.id) {
            list.add(
                RecommendedPipelinePreset(
                    title = "中文长文精修",
                    subtitle = "${shortBrandName(claude)} 构思 · ${shortBrandName(qwen)} 润色",
                    plannerEntry = claude,
                    executorEntry = qwen,
                    plannerType = providerTypeFor(claude),
                    executorType = providerTypeFor(qwen),
                ),
            )
        }
        list
    }

    com.openminis.app.ui.theme.MinisModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        fallbackContainerColor = SheetPaper,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SheetInk.copy(alpha = 0.18f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 顶部标题 + 交换顺序
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "工作模式",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = SheetInk,
                )
                if (draftEnabled) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                val tmpId = draftPlannerId
                                draftPlannerId = draftExecutorId
                                draftExecutorId = tmpId
                                val tmpThink = draftPlannerThinking
                                draftPlannerThinking = draftExecutorThinking
                                draftExecutorThinking = tmpThink
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "交换顺序",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SheetAccent,
                        )
                        Icon(
                            imageVector = AppIcons.SwapVert,
                            contentDescription = "交换顺序",
                            tint = SheetAccent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // 分段切换条：单模型直答 / 双模型接力协同
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SheetSegmentBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ModeSegmentTab(
                    text = "单模型直答",
                    selected = !draftEnabled,
                    onClick = { draftEnabled = false },
                    modifier = Modifier.weight(1f),
                )
                ModeSegmentTab(
                    text = "双模型接力协同",
                    selected = draftEnabled,
                    onClick = { draftEnabled = true },
                    modifier = Modifier.weight(1f),
                )
            }

            if (draftEnabled) {
                // 双模型角色分组卡片
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SheetCardBg,
                    border = BorderStroke(1.dp, SheetInk.copy(alpha = 0.06f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        PipelineRoleRow(
                            roleLabel = "第 1 步 · 规划与推理",
                            entry = plannerEntry,
                            providerType = providerTypeFor(plannerEntry),
                            thinkingLevel = draftPlannerThinking,
                            onSelectThinking = { draftPlannerThinking = it },
                            onClick = { editingRole = EditingPipelineRole.PLANNER },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = SheetInk.copy(alpha = 0.06f),
                        )
                        PipelineRoleRow(
                            roleLabel = "第 2 步 · 工具执行与回复",
                            entry = executorEntry,
                            providerType = providerTypeFor(executorEntry),
                            thinkingLevel = draftExecutorThinking,
                            onSelectThinking = { draftExecutorThinking = it },
                            onClick = { editingRole = EditingPipelineRole.EXECUTOR },
                        )
                    }
                }

                // 推荐组合
                if (presets.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "推荐组合",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SheetMuted,
                            modifier = Modifier.padding(start = 2.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            presets.take(2).forEach { preset ->
                                val selected = draftPlannerId == preset.plannerEntry.id &&
                                    draftExecutorId == preset.executorEntry.id
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SheetCardBg,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) SheetAccent else SheetInk.copy(alpha = 0.08f),
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            draftPlannerId = preset.plannerEntry.id
                                            draftExecutorId = preset.executorEntry.id
                                        },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            OverlappingBrandIcons(
                                                firstModelId = preset.plannerEntry.model.id,
                                                firstProviderType = preset.plannerType,
                                                secondModelId = preset.executorEntry.model.id,
                                                secondProviderType = preset.executorType,
                                                cutoutColor = SheetCardBg,
                                                circleSize = 24.dp,
                                                iconSize = 13.dp,
                                            )
                                            val badgeText = if (selected) "当前" else if (preset.title.contains("长文")) "写作" else "推荐"
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(
                                                        if (selected) SheetAccent.copy(alpha = 0.12f)
                                                        else Color(0xFFF2EFE8),
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Text(
                                                    text = badgeText,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selected) SheetAccent else SheetMuted,
                                                )
                                            }
                                        }
                                        Text(
                                            text = preset.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SheetInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = preset.subtitle,
                                            fontSize = 11.sp,
                                            color = SheetMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 自动接力开关
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SheetCardBg,
                    border = BorderStroke(1.dp, SheetInk.copy(alpha = 0.06f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { draftAutoRelay = !draftAutoRelay }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "自动接力（无需确认计划）",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SheetInk,
                            )
                            Text(
                                text = "开启后规划完成立即交由执行模型",
                                fontSize = 11.5.sp,
                                color = SheetMuted,
                            )
                        }
                        Switch(
                            checked = draftAutoRelay,
                            onCheckedChange = { draftAutoRelay = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = SheetGreen,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = SheetInk.copy(alpha = 0.2f),
                                uncheckedBorderColor = Color.Transparent,
                            ),
                        )
                    }
                }
            } else {
                val activeSingleEntry = activeEntryId?.let { entryById(it) } ?: selectableEntries.firstOrNull()
                val activeSingleType = providerTypeFor(activeSingleEntry)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SheetCardBg,
                    border = BorderStroke(1.dp, SheetInk.copy(alpha = 0.06f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SheetPaper),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (activeSingleEntry != null) {
                                    ModelFamilyBrandIcon(
                                        modelNameOrId = activeSingleEntry.model.id,
                                        fallbackProviderType = activeSingleType,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = AppIcons.Cloud,
                                        contentDescription = null,
                                        tint = SheetMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "当前主模型",
                                    fontSize = 11.5.sp,
                                    color = SheetMuted,
                                )
                                Text(
                                    text = activeSingleEntry?.model?.displayName?.ifBlank { activeSingleEntry.model.id } ?: "未选择模型",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SheetInk,
                                )
                            }
                        }
                        Text(
                            text = "使用单个主模型直接分析问题、调用工具并流式输出答复，可在底部胶囊左右滑动调节推理等级或上下滑动快切模型。",
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            color = SheetMuted,
                        )
                    }
                }
            }

            // 底部主按钮
            Button(
                onClick = {
                    onSave(
                        MultiModelPipelineConfig(
                            enabled = draftEnabled,
                            plannerEntryId = draftPlannerId,
                            executorEntryId = draftExecutorId,
                            autoRelay = draftAutoRelay,
                            plannerThinkingLevel = draftPlannerThinking,
                            executorThinkingLevel = draftExecutorThinking,
                        ),
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (draftEnabled) SheetAccent else SheetInk,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text(
                    text = if (draftEnabled) "启用协同工作流" else "切换为单模型直答",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    // 选择某一步的模型时，直接复用支持「仅显示可联通模型」的 ModelPickerSheet
    val roleBeingEdited = editingRole
    if (roleBeingEdited != null) {
        val currentTargetId = when (roleBeingEdited) {
            EditingPipelineRole.PLANNER -> draftPlannerId
            EditingPipelineRole.EXECUTOR -> draftExecutorId
        }
        ModelPickerSheet(
            recentEntryIds = recentEntryIds,
            groups = availableGroups,
            selectedGroupId = selectedGroupId,
            activeEntryId = currentTargetId,
            defaultPrimaryGroupId = providerConfig.defaultPrimaryGroupId,
            config = providerConfig,
            providerRepository = providerRepository,
            onSelectGroup = { groupId ->
                val group = availableGroups.firstOrNull { it.id == groupId }
                val firstId = group?.memberEntryIds?.firstOrNull { id -> selectableEntries.any { it.id == id } }
                if (firstId != null) {
                    if (roleBeingEdited == EditingPipelineRole.PLANNER) draftPlannerId = firstId
                    else draftExecutorId = firstId
                }
                editingRole = null
            },
            onSelectGroupEntry = { _, entryId ->
                if (roleBeingEdited == EditingPipelineRole.PLANNER) draftPlannerId = entryId
                else draftExecutorId = entryId
                editingRole = null
            },
            onSelectEntry = { entryId ->
                if (roleBeingEdited == EditingPipelineRole.PLANNER) draftPlannerId = entryId
                else draftExecutorId = entryId
                editingRole = null
            },
            onDismiss = { editingRole = null },
            onEditGroups = { editingRole = null },
            onEditProvider = { editingRole = null },
        )
    }
}

@Composable
private fun ModeSegmentTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .then(
                if (selected) {
                    Modifier
                        .shadow(2.dp, RoundedCornerShape(10.dp), clip = false)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                } else {
                    Modifier.clip(RoundedCornerShape(10.dp))
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) SheetInk else SheetMuted,
        )
    }
}

@Composable
private fun PipelineRoleRow(
    roleLabel: String,
    entry: ModelEntry?,
    providerType: ProviderType?,
    thinkingLevel: ThinkingLevel,
    onSelectThinking: (ThinkingLevel) -> Unit,
    onClick: () -> Unit,
) {
    val supportsThinking = entry?.model?.supportsReasoning == true
    val availableLevels = remember(supportsThinking) {
        if (supportsThinking) {
            listOf(
                ThinkingLevel.OFF,
                ThinkingLevel.LOW,
                ThinkingLevel.MEDIUM,
                ThinkingLevel.HIGH,
                ThinkingLevel.XHIGH,
            )
        } else {
            listOf(ThinkingLevel.OFF)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SheetPaper),
                contentAlignment = Alignment.Center,
            ) {
                if (entry != null) {
                    ModelFamilyBrandIcon(
                        modelNameOrId = entry.model.id,
                        fallbackProviderType = providerType,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.Cloud,
                        contentDescription = null,
                        tint = SheetMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = roleLabel,
                    fontSize = 12.sp,
                    color = SheetMuted,
                )
                Text(
                    text = entry?.model?.displayName?.ifBlank { entry.model.id } ?: "点击选择模型",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SheetInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "切换",
                    fontSize = 13.sp,
                    color = SheetMuted,
                )
                Icon(
                    imageVector = AppIcons.ChevronRight,
                    contentDescription = null,
                    tint = SheetMuted,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        // 独立推理等级配置栏（与上方模型标题左对齐，英文等级名）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 48.dp)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            availableLevels.forEach { level ->
                val isSelected = if (supportsThinking) level == thinkingLevel else level == ThinkingLevel.OFF
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isSelected) SheetAccent.copy(alpha = 0.13f)
                            else SheetPaper,
                        )
                        .border(
                            width = if (isSelected) 1.dp else 0.5.dp,
                            color = if (isSelected) SheetAccent.copy(alpha = 0.5f)
                            else SheetInk.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(999.dp),
                        )
                        .clickable(enabled = supportsThinking) { onSelectThinking(level) }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = level.displayName,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            isSelected -> SheetAccent
                            supportsThinking -> SheetInk.copy(alpha = 0.72f)
                            else -> SheetMuted.copy(alpha = 0.65f)
                        },
                    )
                }
            }
        }
    }
}

private fun shortBrandName(entry: ModelEntry): String {
    val raw = entry.model.displayName.ifBlank { entry.model.id }
    return when {
        raw.contains("gpt", ignoreCase = true) -> "GPT"
        raw.contains("deepseek", ignoreCase = true) -> "DeepSeek"
        raw.contains("claude", ignoreCase = true) -> "Claude"
        raw.contains("qwen", ignoreCase = true) -> "Qwen"
        raw.contains("gemini", ignoreCase = true) -> "Gemini"
        else -> raw.substringBefore(" ").take(10)
    }
}
