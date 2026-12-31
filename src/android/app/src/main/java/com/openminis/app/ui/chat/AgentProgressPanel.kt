package com.openminis.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.agent.jobs.HelperRunner
import com.openminis.app.tools.AgentProgressTools
import com.openminis.app.tools.FileEditTool
import com.openminis.app.tools.FileReadTool
import com.openminis.app.tools.FileWriteTool
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import org.json.JSONObject

/**
 * Antigravity 风格正文双层执行面板（1:1 还原 v2 设计终稿）：
 * 1. 置顶独立微描边 **Plan-First 规划卡片**（4 点旋转 / 细绿圆环勾 / 空心待执行圆圈）
 * 2. 多阶段手风琴自动折叠：已完成的先前阶段自动收起为与规划卡同轴对齐的细圆环勾摘要行，当前阶段展开
 * 3. 无盒语义动作流：现代无衬线字体 + tabular-nums 防抖数字 + Fading Edge 右缘渐隐 + 线性品牌图标
 * 4. 连续并发子代理调用自动聚合为最多 3 列的紧凑微卡片网格
 * 5. 全部完成时保留完成态规划卡，自动将操作明细折叠为可一键展开的一行总览
 */
@Composable
fun AgentProgressPanel(
    progress: AgentProgressTools.TurnProgress,
    onOpenToolDetail: (AssistantBlock) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRunning = progress.isStreaming
    val isError = !isRunning && progress.hasFailure
    var expanded by remember(progress.isStreaming, progress.hasFailure) {
        mutableStateOf(isRunning || isError)
    }
    LaunchedEffect(isRunning, isError) {
        expanded = isRunning || isError
    }

    val isDark = ChatColors.isDark
    val durationText = formatCompactDuration(progress.totalDurationMs)
    val allActions = remember(progress.phases) { progress.phases.flatMap { it.actions } }
    val userAskTitle = stringResource(R.string.user_ask_question_for_you)
    val effectiveSteps = remember(progress.steps, allActions, userAskTitle) {
        if (progress.steps.isNotEmpty()) {
            progress.steps
        } else {
            AgentProgressTools.deriveLiveFallbackSteps(allActions) { b ->
                if (b.toolName == com.openminis.app.agent.userask.UserAskPromptText.TOOL_NAME) {
                    userAskTitle
                } else {
                    b.toolTitle.ifEmpty { b.toolName }
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Layer 1: Plan-First 规划卡片始终作为结构锚点置顶呈现（流式中 & 完成后均清晰展示）
        if (effectiveSteps.isNotEmpty() || isRunning) {
            PlanChecklistCard(
                steps = effectiveSteps,
                isStreaming = isRunning,
                isDark = isDark,
            )
        }

        // Layer 2: 阶段与动作明细区
        if (!isRunning && !isError && !expanded) {
            // 完成态默认折叠动作列表：与 Plan Card 内部圆环同轴对齐的一行完成摘要
            val summaryTitle = buildString {
                if (effectiveSteps.isNotEmpty()) {
                    append("已完成全部 ${effectiveSteps.size} 个步骤（${progress.totalActionCount} 项操作）")
                } else {
                    append("已完成 ${progress.totalActionCount} 项操作")
                }
            }
            PhaseFocusHeaderRow(
                title = summaryTitle,
                durationText = durationText,
                expanded = false,
                completedWithIcon = true,
                hasError = false,
                isDark = isDark,
                onClick = { expanded = true },
            )
        } else {
            if (!isRunning) {
                PhaseFocusHeaderRow(
                    title = if (isError) {
                        "执行中断（${progress.totalActionCount} 项操作）"
                    } else {
                        "收起执行明细（${progress.totalActionCount} 项操作）"
                    },
                    durationText = durationText,
                    expanded = true,
                    completedWithIcon = isError,
                    hasError = isError,
                    isDark = isDark,
                    onClick = { expanded = false },
                )
            }

            // 手风琴多阶段展开记录：仅当前最后活跃阶段默认展开，先前已完成阶段自动折叠
            val userToggledPhases = remember(progress.phases.size) { mutableStateMapOf<Int, Boolean>() }

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                progress.phases.forEachIndexed { idx, phase ->
                    val isLatestPhase = idx == progress.phases.lastIndex
                    val isMultiPhase = progress.phases.size > 1
                    val defaultPhaseExpanded = if (!isRunning) {
                        true
                    } else {
                        isLatestPhase || phase.isRunning
                    }
                    val phaseExpanded = userToggledPhases[idx] ?: defaultPhaseExpanded
                    val phaseHasFailure = phase.actions.any {
                        it.toolStatus == ToolBlockStatus.FAILED || it.toolStatus == ToolBlockStatus.TIMEOUT
                    }
                    val pDur = formatCompactDuration(phase.durationMs)
                    val displayPhaseTitle = phase.title.ifEmpty { "执行任务阶段" }

                    val showDoneSummaryIcon = isMultiPhase && !phase.isRunning && !phaseExpanded
                    PhaseFocusHeaderRow(
                        title = displayPhaseTitle,
                        durationText = pDur,
                        expanded = phaseExpanded,
                        completedWithIcon = showDoneSummaryIcon,
                        hasError = phaseHasFailure,
                        isDark = isDark,
                        onClick = { userToggledPhases[idx] = !phaseExpanded },
                    )

                    AnimatedVisibility(visible = phaseExpanded) {
                        PhaseActionStream(
                            actions = phase.actions,
                            isDark = isDark,
                            onOpenToolDetail = onOpenToolDetail,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanChecklistCard(
    steps: List<AgentProgressTools.StepItem>,
    isStreaming: Boolean,
    isDark: Boolean,
) {
    val cardBg = if (isDark) Color(0xFF181A1E) else Color.White
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFF18181B).copy(alpha = 0.09f)
    val cardShape = RoundedCornerShape(16.dp)

    Column(
        verticalArrangement = Arrangement.spacedBy(9.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, cardShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (steps.isEmpty() && isStreaming) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FourDotMatrixSpinner(sizeDp = 14f)
                Text(
                    text = "正在规划执行步骤…",
                    fontSize = 13.2.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDark) Color(0xFFFAFAFA) else Color(0xFF111827),
                )
            }
        } else {
            steps.forEach { step ->
                StepChecklistRow(step = step)
            }
        }
    }
}

@Composable
private fun PhaseFocusHeaderRow(
    title: String,
    durationText: String,
    expanded: Boolean,
    completedWithIcon: Boolean,
    hasError: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val activeText = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val mutedText = Color(0xFF71717A)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(
                start = if (completedWithIcon) 14.dp else 4.dp,
                end = 4.dp,
                top = 2.dp,
                bottom = 2.dp,
            ),
    ) {
        if (completedWithIcon) {
            StatusBadgeIcon(isError = hasError, sizeDp = 14f)
            Spacer(modifier = Modifier.width(9.dp))
        }
        Text(
            text = title,
            fontSize = 13.3.sp,
            fontWeight = if (completedWithIcon) FontWeight.Normal else FontWeight.Medium,
            color = if (hasError) Color(0xFFDC2626) else if (completedWithIcon) mutedText else activeText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (durationText.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = durationText,
                fontSize = 12.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                color = mutedText,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = if (expanded) AppIcons.ExpandMore else AppIcons.ChevronRight,
            contentDescription = null,
            tint = mutedText,
            modifier = Modifier.size(14.dp),
        )
    }
}

private sealed class ActionStreamSegment {
    data class SingleAction(val block: AssistantBlock) : ActionStreamSegment()
    data class ParallelSubagents(val blocks: List<AssistantBlock>) : ActionStreamSegment()
}

private fun groupPhaseActions(actions: List<AssistantBlock>): List<ActionStreamSegment> {
    val result = mutableListOf<ActionStreamSegment>()
    val pendingSubagents = mutableListOf<AssistantBlock>()

    fun flushSubagents() {
        if (pendingSubagents.isEmpty()) return
        if (pendingSubagents.size >= 2) {
            result.add(ActionStreamSegment.ParallelSubagents(pendingSubagents.toList()))
        } else {
            pendingSubagents.forEach { result.add(ActionStreamSegment.SingleAction(it)) }
        }
        pendingSubagents.clear()
    }

    for (block in actions) {
        val isSubagentRun = HelperRunner.isSubAgentToolName(block.toolName) &&
            !HelperRunner.isControlOnly(block.toolArgs.ifEmpty { null }, block.content.ifEmpty { null })
        if (isSubagentRun) {
            pendingSubagents.add(block)
        } else {
            flushSubagents()
            result.add(ActionStreamSegment.SingleAction(block))
        }
    }
    flushSubagents()
    return result
}

@Composable
private fun PhaseActionStream(
    actions: List<AssistantBlock>,
    isDark: Boolean,
    onOpenToolDetail: (AssistantBlock) -> Unit,
) {
    val segments = remember(actions) { groupPhaseActions(actions) }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 11.dp, top = 2.dp),
    ) {
        segments.forEach { seg ->
            when (seg) {
                is ActionStreamSegment.SingleAction -> {
                    ActionStreamRow(
                        block = seg.block,
                        isDark = isDark,
                        onClick = { onOpenToolDetail(seg.block) },
                    )
                }
                is ActionStreamSegment.ParallelSubagents -> {
                    SubagentMiniGrid(
                        blocks = seg.blocks,
                        isDark = isDark,
                        onOpenToolDetail = onOpenToolDetail,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubagentMiniGrid(
    blocks: List<AssistantBlock>,
    isDark: Boolean,
    onOpenToolDetail: (AssistantBlock) -> Unit,
) {
    val cardBg = if (isDark) Color(0xFF1A1C21) else Color(0xFFF8FAFC)
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFF18181B).copy(alpha = 0.08f)
    val rows = remember(blocks) { blocks.chunked(3) }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        rows.forEach { rowBlocks ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                rowBlocks.forEach { block ->
                    val info = remember(block.id, block.content, block.toolStatus, block.toolTitle) {
                        parseHelperBlock(block)
                    }
                    val isLive = info.isRunning
                    val isFailed = block.toolStatus == ToolBlockStatus.FAILED ||
                        block.toolStatus == ToolBlockStatus.TIMEOUT
                    val dotColor = when {
                        isLive -> Color(0xFF3B82F6)
                        isFailed -> Color(0xFFEF4444)
                        else -> Color(0xFF10B981)
                    }
                    val durLabel = when (val phase = info.phase) {
                        is HelperPhase.Running -> phase.clock.ifEmpty {
                            formatCompactDuration(block.durationMs)
                        }
                        is HelperPhase.Finished -> phase.elapsedSeconds?.let { "${it}s" }
                            ?: formatCompactDuration(block.durationMs)
                        else -> formatCompactDuration(block.durationMs)
                    }
                    val detailLabel = when (val phase = info.phase) {
                        is HelperPhase.Running -> phase.activity.ifBlank {
                            phase.tool?.let(::helperToolLabel) ?: "处理中…"
                        }
                        is HelperPhase.Finished -> when {
                            isFailed -> "执行失败"
                            phase.summary.isNotBlank() -> phase.summary
                            else -> "已完成"
                        }
                        is HelperPhase.Queued -> "排队中…"
                        is HelperPhase.NeverStarted -> "未启动"
                        is HelperPhase.Starting -> "准备中…"
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cardBg)
                            .border(0.75.dp, cardBorder, RoundedCornerShape(10.dp))
                            .clickable { onOpenToolDetail(block) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Text(
                                text = info.agent?.takeIf { it.isNotBlank() } ?: info.title,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (durLabel.isNotEmpty()) {
                                Text(
                                    text = durLabel,
                                    fontSize = 10.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = Color(0xFF71717A),
                                    maxLines = 1,
                                )
                            }
                        }
                        Text(
                            text = detailLabel,
                            fontSize = 10.2.sp,
                            color = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // 最后一行不足 3 列时留白对齐列宽
                repeat(3 - rowBlocks.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun SoftGradientDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.18f to Color.Black.copy(alpha = 0.08f),
                    0.82f to Color.Black.copy(alpha = 0.08f),
                    1f to Color.Transparent,
                ),
            ),
    )
}

private data class FormattedAction(
    val verb: String,
    val target: String,
    val iconKind: FileIconKind?,
    val rangeBadge: String? = null,
    val addCount: Int? = null,
    val delCount: Int? = null,
    val showDetailChevron: Boolean = false,
)

private fun formatActionBlock(
    block: AssistantBlock,
    controlSummary: String? = null,
): FormattedAction {
    val args = runCatching { JSONObject(block.toolArgs) }.getOrNull()
    return when (block.toolName) {
        FileReadTool.NAME -> {
            val path = args?.optString("path", "").orEmpty()
            val name = path.substringAfterLast('/').ifEmpty { path.ifEmpty { "文件" } }
            val start = args?.optInt("start_line", 0) ?: 0
            val end = args?.optInt("end_line", 0) ?: 0
            val range = when {
                start > 0 && end > 0 -> "#L$start-$end"
                start > 0 -> "#L$start"
                else -> null
            }
            FormattedAction(
                verb = "分析",
                target = name,
                iconKind = resolveFileIconKind(name, block.toolName),
                rangeBadge = range,
            )
        }
        FileWriteTool.NAME -> {
            val path = args?.optString("path", "").orEmpty()
            val name = path.substringAfterLast('/').ifEmpty { path.ifEmpty { "文件" } }
            val content = args?.optString("content", "").orEmpty()
            val lines = if (content.isEmpty()) null else content.count { it == '\n' } + 1
            FormattedAction(
                verb = "写入",
                target = name,
                iconKind = resolveFileIconKind(name, block.toolName),
                addCount = lines,
            )
        }
        FileEditTool.NAME -> {
            val path = args?.optString("path", "").orEmpty()
            val name = path.substringAfterLast('/').ifEmpty { path.ifEmpty { "文件" } }
            val oldStr = args?.optString("old_string", "").orEmpty()
            val newStr = args?.optString("new_string", "").orEmpty()
            val delLines = if (oldStr.isEmpty()) null else oldStr.count { it == '\n' } + 1
            val addLines = if (newStr.isEmpty()) null else newStr.count { it == '\n' } + 1
            FormattedAction(
                verb = "编辑",
                target = name,
                iconKind = resolveFileIconKind(name, block.toolName),
                addCount = addLines,
                delCount = delLines,
            )
        }
        "shell_execute" -> {
            val cmd = args?.optString("command", "").orEmpty().trim().lineSequence().firstOrNull().orEmpty()
            val title = block.toolTitle.takeIf { it.isNotBlank() && it != "shell_execute" } ?: cmd.ifEmpty { "终端命令" }
            FormattedAction(
                verb = "执行",
                target = title,
                iconKind = FileIconKind.TERMINAL,
                showDetailChevron = true,
            )
        }
        "browser_use" -> {
            val url = args?.optString("url", "").orEmpty().ifEmpty {
                block.toolTitle.takeIf { it.isNotBlank() && it != "browser_use" }.orEmpty()
            }
            FormattedAction(
                verb = "浏览",
                target = url.ifEmpty { "网页操作" },
                iconKind = FileIconKind.WEB,
                showDetailChevron = true,
            )
        }
        else -> {
            val label = controlSummary
                ?: block.toolTitle.takeIf { it.isNotBlank() }
                ?: block.toolName.takeIf { it.isNotBlank() }
                ?: "工具"
            val verb = when {
                block.toolName == "read_image" -> "读取"
                HelperRunner.isSubAgentToolName(block.toolName) -> "调度"
                else -> "调用"
            }
            FormattedAction(
                verb = verb,
                target = label,
                iconKind = resolveFileIconKind(null, block.toolName),
                showDetailChevron = true,
            )
        }
    }
}

private fun Modifier.fadingRightEdge(enabled: Boolean, fadeWidth: Dp = 18.dp): Modifier {
    if (!enabled) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val fadePx = fadeWidth.toPx().coerceAtMost(size.width * 0.35f)
            if (fadePx > 0f && size.width > fadePx) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Black,
                        ((size.width - fadePx) / size.width) to Color.Black,
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
}

@Composable
private fun ActionStreamRow(
    block: AssistantBlock,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val controlSummary = if (HelperRunner.isSubAgentToolName(block.toolName)) {
        helperControlSummary(block)
    } else {
        null
    }
    val info = remember(block.id, block.toolArgs, block.toolTitle, controlSummary) {
        formatActionBlock(block, controlSummary)
    }
    val verbColor = Color(0xFF71717A)
    val targetColor = if (isDark) Color(0xFFE4E4E7) else Color(0xFF27272A)
    var targetOverflow by remember(block.id, info.target) { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = info.verb,
            fontSize = 12.6.sp,
            color = verbColor,
        )
        if (info.iconKind != null) {
            OfficialFileTypeIcon(kind = info.iconKind, size = 14.dp)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f, fill = false)
                .fadingRightEdge(enabled = targetOverflow),
        ) {
            Text(
                text = info.target,
                fontSize = 12.6.sp,
                fontWeight = FontWeight.Medium,
                color = targetColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                onTextLayout = { result ->
                    if (result.didOverflowWidth != targetOverflow) {
                        targetOverflow = result.didOverflowWidth
                    }
                },
                modifier = Modifier.weight(1f, fill = false),
            )
            if (info.rangeBadge != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = info.rangeBadge,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    color = verbColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (info.addCount != null && info.addCount > 0) {
            Text(
                text = "+${info.addCount}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                color = Color(0xFF16A34A),
            )
        }
        if (info.delCount != null && info.delCount > 0) {
            Text(
                text = "-${info.delCount}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                color = Color(0xFFEF4444),
            )
        }
        if (info.showDetailChevron) {
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                tint = Color(0xFF9CA3AF),
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
internal fun FourDotMatrixSpinner(sizeDp: Float = 14f) {
    val isDark = ChatColors.isDark
    val dotBase = if (isDark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val inf = rememberInfiniteTransition(label = "matrix")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "phase",
    )
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val u = size.width / 16f
        val centers = listOf(
            Offset(5.2f * u, 5.2f * u),
            Offset(10.8f * u, 5.2f * u),
            Offset(10.8f * u, 10.8f * u),
            Offset(5.2f * u, 10.8f * u),
        )
        centers.forEachIndexed { idx, c ->
            val dist = ((idx - phase) % 4f + 4f) % 4f
            val alpha = when {
                dist < 1f -> 0.92f
                dist < 2f -> 0.52f
                dist < 3f -> 0.28f
                else -> 0.72f
            }
            drawCircle(
                color = dotBase.copy(alpha = alpha),
                radius = 1.95f * u,
                center = c,
            )
        }
    }
}

@Composable
internal fun StatusBadgeIcon(isError: Boolean, sizeDp: Float = 14f) {
    val isDark = ChatColors.isDark
    val okColor = if (isDark) Color(0xFF34D399) else Color(0xFF16A34A)
    val strokeColor = if (isError) Color(0xFFDC2626) else okColor
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val u = size.width / 16f
        drawCircle(
            color = strokeColor,
            radius = 5.8f * u,
            style = Stroke(width = 1.3f * u),
        )
        if (isError) {
            drawLine(strokeColor, Offset(5.6f * u, 5.6f * u), Offset(10.4f * u, 10.4f * u), 1.3f * u, StrokeCap.Round)
            drawLine(strokeColor, Offset(10.4f * u, 5.6f * u), Offset(5.6f * u, 10.4f * u), 1.3f * u, StrokeCap.Round)
        } else {
            drawPath(
                Path().apply {
                    moveTo(5.4f * u, 8.1f * u)
                    lineTo(7.25f * u, 9.95f * u)
                    lineTo(10.7f * u, 6.3f * u)
                },
                color = strokeColor,
                style = Stroke(width = 1.3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
internal fun MutedDoneDot(sizeDp: Float = 14f) {
    StatusBadgeIcon(isError = false, sizeDp = sizeDp)
}

@Composable
internal fun PendingCircleDot(sizeDp: Float = 14f) {
    val strokeColor = Color(0xFF71717A)
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val u = size.width / 16f
        drawCircle(
            color = strokeColor,
            radius = 5.8f * u,
            style = Stroke(width = 1.25f * u),
        )
    }
}

@Composable
internal fun StepChecklistRow(step: AgentProgressTools.StepItem) {
    val isDark = ChatColors.isDark
    val runningColor = if (isDark) Color(0xFFFAFAFA) else Color(0xFF111827)
    val pendingColor = if (isDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
    val doneColor = if (isDark) Color(0xFF71717A) else Color(0xFF9CA3AF)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        when (step.status) {
            AgentProgressTools.StepStatus.DONE, AgentProgressTools.StepStatus.SKIPPED -> MutedDoneDot(14f)
            AgentProgressTools.StepStatus.IN_PROGRESS -> FourDotMatrixSpinner(14f)
            AgentProgressTools.StepStatus.FAILED -> StatusBadgeIcon(isError = true, sizeDp = 14f)
            AgentProgressTools.StepStatus.PENDING -> PendingCircleDot(14f)
        }
        Text(
            text = step.title,
            fontSize = 13.2.sp,
            fontWeight = if (step.status == AgentProgressTools.StepStatus.IN_PROGRESS) FontWeight.Medium else FontWeight.Normal,
            color = when (step.status) {
                AgentProgressTools.StepStatus.DONE, AgentProgressTools.StepStatus.SKIPPED -> doneColor
                AgentProgressTools.StepStatus.IN_PROGRESS -> runningColor
                AgentProgressTools.StepStatus.FAILED -> Color(0xFFDC2626)
                AgentProgressTools.StepStatus.PENDING -> pendingColor
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun formatCompactDuration(ms: Long): String {
    if (ms <= 0L) return ""
    val sec = ms / 1000L
    return when {
        sec < 60L -> "${sec}s"
        else -> "${sec / 60L}m ${sec % 60L}s"
    }
}
