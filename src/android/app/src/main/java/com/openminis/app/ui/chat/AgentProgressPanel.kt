package com.openminis.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.tools.AgentProgressTools
import com.openminis.app.tools.FileEditTool
import com.openminis.app.tools.FileReadTool
import com.openminis.app.tools.FileWriteTool
import com.openminis.app.ui.theme.AppIcons
import org.json.JSONObject

/**
 * v5 去盒化空气感双层进度板（1:1 还原预览图）：
 * - 紧凑单行触发头（状态图标 + 标题 + 计数/耗时 + Chevron）
 * - 极细 2dp 状态进度微条（仅运行中或失败态显示）
 * - 左侧 1.5dp 状态引导线串联步骤列表与单行语义动作流
 * - 完成后自动折叠为极简单行内嵌头，点击原地展开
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

    val totalSteps = progress.steps.size
    val doneSteps = progress.completedStepCount
    val durationText = formatCompactDuration(progress.totalDurationMs)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        // 1. 紧凑单行触发头
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 3.dp),
        ) {
            when {
                isRunning -> PulseBlueDot()
                isError -> StatusBadgeIcon(isError = true)
                else -> StatusBadgeIcon(isError = false)
            }
            Spacer(Modifier.width(7.dp))
            val headerTitle = when {
                isRunning -> progress.currentFocus
                    ?: progress.steps.firstOrNull { it.status == AgentProgressTools.StepStatus.IN_PROGRESS }?.title
                    ?: "正在执行任务"
                isError && totalSteps > 0 -> "任务已中断 · 完成 $doneSteps/$totalSteps 步"
                isError -> "任务执行中断"
                totalSteps > 0 && progress.phases.size > 1 -> "已完成 $totalSteps 个步骤 · ${progress.phases.size} 个阶段"
                totalSteps > 0 -> "已完成 $totalSteps 个步骤"
                else -> "已完成 ${progress.totalActionCount} 项操作"
            }
            Text(
                text = headerTitle,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (isError) Color(0xFFB9352A) else Color(0xFF45423C),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            val rightMeta = buildString {
                if (isRunning && totalSteps > 0) append("$doneSteps/$totalSteps · ")
                if (durationText.isNotEmpty()) append(durationText)
            }
            if (rightMeta.isNotEmpty()) {
                Text(
                    text = rightMeta,
                    fontSize = 11.sp,
                    color = Color(0xFF878279),
                )
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                imageVector = if (expanded) AppIcons.ExpandMore else AppIcons.ChevronRight,
                contentDescription = null,
                tint = Color(0xFF8A857C),
                modifier = Modifier.size(14.dp),
            )
        }

        // 2. 极细 2dp 进度微条（仅运行中或中断态）
        if ((isRunning || isError) && totalSteps > 0) {
            val fraction = (doneSteps.toFloat() / totalSteps.coerceAtLeast(1)).let {
                if (isRunning && it < 0.15f) 0.25f else it.coerceIn(0f, 1f)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color.Black.copy(alpha = 0.06f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            if (isError) {
                                Brush.horizontalGradient(listOf(Color(0xFFD94136), Color(0xFFD94136)))
                            } else {
                                Brush.horizontalGradient(listOf(Color(0xFF3A8DF6), Color(0xFF246BFD)))
                            },
                        ),
                )
            }
        }

        // 3. 空气感左侧引导线工作区
        AnimatedVisibility(visible = expanded) {
            val railColor = when {
                isRunning -> Color(0xFF246BFD).copy(alpha = 0.26f)
                isError -> Color(0xFFD94136).copy(alpha = 0.28f)
                else -> Color.Black.copy(alpha = 0.09f)
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp)
                    .drawBehind {
                        drawLine(
                            color = railColor,
                            start = Offset(0f, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                    .padding(start = 11.dp),
            ) {
                if (progress.steps.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        progress.steps.forEach { step ->
                            StepChecklistRow(step)
                        }
                    }
                }

                if (progress.steps.isNotEmpty() && progress.phases.isNotEmpty()) {
                    SoftGradientDivider()
                }

                progress.phases.forEachIndexed { idx, phase ->
                    if (progress.phases.size > 1 || (!isRunning && phase.title.isNotEmpty())) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = phase.title,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF3A3833),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            val pDur = formatCompactDuration(phase.durationMs)
                            if (pDur.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = pDur,
                                    fontSize = 10.8.sp,
                                    color = Color(0xFF8A857C),
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        phase.actions.forEach { block ->
                            ActionStreamRow(
                                block = block,
                                onClick = { onOpenToolDetail(block) },
                            )
                        }
                    }
                    if (idx < progress.phases.lastIndex) {
                        SoftGradientDivider()
                    }
                }

                if (isRunning && !progress.currentFocus.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        PulseBlueDot()
                        Text(
                            text = progress.currentFocus,
                            fontSize = 11.3.sp,
                            color = Color(0xFF6B665D),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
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

@Composable
private fun StepChecklistRow(step: AgentProgressTools.StepItem) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        when (step.status) {
            AgentProgressTools.StepStatus.DONE, AgentProgressTools.StepStatus.SKIPPED -> MutedDoneDot()
            AgentProgressTools.StepStatus.IN_PROGRESS -> PulseBlueDot()
            AgentProgressTools.StepStatus.FAILED -> StatusBadgeIcon(isError = true, sizeDp = 12f)
            AgentProgressTools.StepStatus.PENDING -> PendingCircleDot()
        }
        Text(
            text = step.title,
            fontSize = 11.8.sp,
            fontWeight = if (step.status == AgentProgressTools.StepStatus.IN_PROGRESS) FontWeight.SemiBold else FontWeight.Normal,
            color = when (step.status) {
                AgentProgressTools.StepStatus.DONE, AgentProgressTools.StepStatus.SKIPPED -> Color(0xFF8F8A81)
                AgentProgressTools.StepStatus.IN_PROGRESS -> Color(0xFF191815)
                AgentProgressTools.StepStatus.FAILED -> Color(0xFFC93A2E)
                AgentProgressTools.StepStatus.PENDING -> Color(0xFF817D75)
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class FormattedAction(
    val verb: String,
    val target: String,
    val iconKind: FileIconKind,
    val rangeBadge: String? = null,
    val addCount: Int? = null,
    val delCount: Int? = null,
)

private fun formatActionBlock(block: AssistantBlock): FormattedAction {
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
            FormattedAction("读取", name, resolveFileIconKind(name, block.toolName), rangeBadge = range)
        }
        FileWriteTool.NAME -> {
            val path = args?.optString("path", "").orEmpty()
            val name = path.substringAfterLast('/').ifEmpty { path.ifEmpty { "文件" } }
            val content = args?.optString("content", "").orEmpty()
            val lines = if (content.isEmpty()) null else content.count { it == '\n' } + 1
            FormattedAction("创建", name, resolveFileIconKind(name, block.toolName), addCount = lines)
        }
        FileEditTool.NAME -> {
            val path = args?.optString("path", "").orEmpty()
            val name = path.substringAfterLast('/').ifEmpty { path.ifEmpty { "文件" } }
            val oldStr = args?.optString("old_string", "").orEmpty()
            val newStr = args?.optString("new_string", "").orEmpty()
            val delLines = if (oldStr.isEmpty()) null else oldStr.count { it == '\n' } + 1
            val addLines = if (newStr.isEmpty()) null else newStr.count { it == '\n' } + 1
            FormattedAction("修改", name, resolveFileIconKind(name, block.toolName), addCount = addLines, delCount = delLines)
        }
        "shell_execute" -> {
            val cmd = args?.optString("command", "").orEmpty().trim().lineSequence().firstOrNull().orEmpty()
            val title = block.toolTitle?.takeIf { it.isNotBlank() && it != "shell_execute" } ?: cmd.ifEmpty { "终端命令" }
            FormattedAction("执行", title, FileIconKind.TERMINAL)
        }
        "browser_use" -> {
            val url = args?.optString("url", "").orEmpty().ifEmpty {
                block.toolTitle?.takeIf { it.isNotBlank() && it != "browser_use" }.orEmpty()
            }
            FormattedAction("浏览", url.ifEmpty { "网页操作" }, FileIconKind.WEB)
        }
        else -> {
            val label = block.toolTitle?.takeIf { it.isNotBlank() } ?: block.toolName ?: "工具"
            FormattedAction("调用", label, resolveFileIconKind(null, block.toolName))
        }
    }
}

@Composable
private fun ActionStreamRow(
    block: AssistantBlock,
    onClick: () -> Unit,
) {
    val info = remember(block.id, block.toolArgs, block.toolTitle) { formatActionBlock(block) }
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
            fontSize = 10.5.sp,
            color = Color(0xFF827D74),
            modifier = Modifier.width(26.dp),
        )
        OfficialFileTypeIcon(kind = info.iconKind, size = 13.dp)
        Text(
            text = info.target,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFF242320),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (info.rangeBadge != null) {
            Text(
                text = info.rangeBadge,
                fontSize = 10.5.sp,
                color = Color(0xFF7D786F),
            )
        }
        if (info.addCount != null && info.addCount > 0) {
            Text(
                text = "+${info.addCount}",
                fontSize = 10.2.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF197B42),
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFE4F4EA))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        if (info.delCount != null && info.delCount > 0) {
            Text(
                text = "-${info.delCount}",
                fontSize = 10.2.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFC6372C),
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFFCEAE8))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun PulseBlueDot() {
    val inf = rememberInfiniteTransition(label = "pulse")
    val alpha by inf.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "alpha",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(Color(0xFF246BFD).copy(alpha = alpha * 0.24f)),
    ) {
        Box(
            modifier = Modifier
                .size(5.5.dp)
                .clip(CircleShape)
                .background(Color(0xFF246BFD)),
        )
    }
}

@Composable
private fun StatusBadgeIcon(isError: Boolean, sizeDp: Float = 13f) {
    val strokeColor = if (isError) Color(0xFFD94136) else Color(0xFF34C759)
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val u = size.width / 16f
        drawCircle(
            color = strokeColor,
            radius = 6.5f * u,
            style = Stroke(width = 1.3f * u),
        )
        if (isError) {
            drawLine(strokeColor, Offset(5.8f * u, 5.8f * u), Offset(10.2f * u, 10.2f * u), 1.3f * u, StrokeCap.Round)
            drawLine(strokeColor, Offset(10.2f * u, 5.8f * u), Offset(5.8f * u, 10.2f * u), 1.3f * u, StrokeCap.Round)
        } else {
            drawPath(
                Path().apply {
                    moveTo(5.2f * u, 8.2f * u)
                    lineTo(7.1f * u, 10f * u)
                    lineTo(10.8f * u, 6.2f * u)
                },
                color = strokeColor,
                style = Stroke(width = 1.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
private fun MutedDoneDot() {
    Canvas(modifier = Modifier.size(12.dp)) {
        val u = size.width / 16f
        val c = Color(0xFF9D988F)
        drawCircle(color = c, radius = 6.4f * u, style = Stroke(width = 1.2f * u))
        drawPath(
            Path().apply {
                moveTo(5.2f * u, 8.2f * u)
                lineTo(7.1f * u, 10f * u)
                lineTo(10.8f * u, 6.2f * u)
            },
            color = c,
            style = Stroke(width = 1.3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun PendingCircleDot() {
    Canvas(modifier = Modifier.size(12.dp)) {
        val u = size.width / 16f
        drawCircle(
            color = Color(0xFFABA69D),
            radius = 6.2f * u,
            style = Stroke(width = 1.2f * u),
        )
    }
}

private fun formatCompactDuration(ms: Long): String {
    if (ms <= 0L) return ""
    val sec = ms / 1000L
    return when {
        sec < 60L -> "${sec}s"
        else -> "${sec / 60L}m ${sec % 60L}s"
    }
}
