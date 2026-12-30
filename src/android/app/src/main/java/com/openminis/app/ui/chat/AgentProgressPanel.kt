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

    val durationText = formatCompactDuration(progress.totalDurationMs)
    val isDark = com.openminis.app.ui.theme.ChatColors.isDark

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!isRunning && !isError && !expanded) {
            // 完成态默认折叠为单行轻胶囊，不遮挡正文回复
            val pillBg = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF15140F).copy(alpha = 0.045f)
            val pillText = if (isDark) Color(0xFFF5F1E7) else Color(0xFF4A473E)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillBg)
                    .clickable { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                StatusBadgeIcon(isError = false, sizeDp = 13f)
                val summary = buildString {
                    append("已完成 ${progress.totalActionCount} 项操作")
                    if (durationText.isNotEmpty()) append(" · $durationText")
                }
                Text(
                    text = summary,
                    fontSize = 11.5.sp,
                    color = pillText,
                )
                Icon(
                    imageVector = AppIcons.ExpandMore,
                    contentDescription = null,
                    tint = if (isDark) Color(0xFFDFDBD0) else Color(0xFF8C877D),
                    modifier = Modifier.size(13.dp),
                )
            }
        } else {
            // 运行中、失败或已展开：仅展示微观动作流（步骤计划已移至底部悬浮栏）
            if (!isRunning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expanded = false }
                        .padding(vertical = 2.dp),
                ) {
                    StatusBadgeIcon(isError = isError, sizeDp = 13f)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isError) "执行中断 · ${progress.totalActionCount} 项操作" else "收起动作明细 (${progress.totalActionCount})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isError) Color(0xFFDC2626) else Color(0xFF6B675E),
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = AppIcons.ExpandMore,
                        contentDescription = null,
                        tint = Color(0xFF8A857C),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                progress.phases.forEachIndexed { idx, phase ->
                    if (phase.title.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = phase.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) Color(0xFFF2EFE7) else Color(0xFF2B2923),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            val pDur = formatCompactDuration(phase.durationMs)
                            if (pDur.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = pDur,
                                    fontSize = 11.sp,
                                    color = Color(0xFF8C877D),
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
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF16A34A),
            )
        }
        if (info.delCount != null && info.delCount > 0) {
            Text(
                text = "-${info.delCount}",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFDC2626),
            )
        }
    }
}

@Composable
internal fun FourDotMatrixSpinner(sizeDp: Float = 14f) {
    val inf = rememberInfiniteTransition(label = "matrix")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1200, easing = androidx.compose.animation.core.LinearEasing)),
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
                dist < 2f -> 0.62f
                dist < 3f -> 0.36f
                else -> 0.18f
            }
            drawCircle(
                color = Color(0xFF272520).copy(alpha = alpha),
                radius = 2.1f * u,
                center = c,
            )
        }
    }
}

@Composable
internal fun StatusBadgeIcon(isError: Boolean, sizeDp: Float = 14f) {
    val strokeColor = if (isError) Color(0xFFDC2626) else Color(0xFF22A06B)
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val u = size.width / 16f
        drawCircle(
            color = strokeColor,
            radius = 6.5f * u,
            style = Stroke(width = 1.35f * u),
        )
        if (isError) {
            drawLine(strokeColor, Offset(5.6f * u, 5.6f * u), Offset(10.4f * u, 10.4f * u), 1.35f * u, StrokeCap.Round)
            drawLine(strokeColor, Offset(10.4f * u, 5.6f * u), Offset(5.6f * u, 10.4f * u), 1.35f * u, StrokeCap.Round)
        } else {
            drawPath(
                Path().apply {
                    moveTo(5.0f * u, 8.2f * u)
                    lineTo(7.1f * u, 10.2f * u)
                    lineTo(11.0f * u, 6.0f * u)
                },
                color = strokeColor,
                style = Stroke(width = 1.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
internal fun MutedDoneDot(sizeDp: Float = 13f) {
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val u = size.width / 16f
        val c = Color(0xFF7C786E)
        drawCircle(color = c, radius = 6.4f * u, style = Stroke(width = 1.25f * u))
        drawPath(
            Path().apply {
                moveTo(5.0f * u, 8.2f * u)
                lineTo(7.1f * u, 10.2f * u)
                lineTo(11.0f * u, 6.0f * u)
            },
            color = c,
            style = Stroke(width = 1.3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
internal fun PendingCircleDot(sizeDp: Float = 13f) {
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val u = size.width / 16f
        drawCircle(
            color = Color(0xFFB8B3A8),
            radius = 6.2f * u,
            style = Stroke(width = 1.25f * u),
        )
    }
}

@Composable
internal fun StepChecklistRow(step: AgentProgressTools.StepItem) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        when (step.status) {
            AgentProgressTools.StepStatus.DONE, AgentProgressTools.StepStatus.SKIPPED -> MutedDoneDot()
            AgentProgressTools.StepStatus.IN_PROGRESS -> FourDotMatrixSpinner()
            AgentProgressTools.StepStatus.FAILED -> StatusBadgeIcon(isError = true, sizeDp = 13f)
            AgentProgressTools.StepStatus.PENDING -> PendingCircleDot()
        }
        Text(
            text = step.title,
            fontSize = 11.8.sp,
            fontWeight = if (step.status == AgentProgressTools.StepStatus.IN_PROGRESS) FontWeight.SemiBold else FontWeight.Normal,
            color = when (step.status) {
                AgentProgressTools.StepStatus.DONE, AgentProgressTools.StepStatus.SKIPPED -> Color(0xFF8C877D)
                AgentProgressTools.StepStatus.IN_PROGRESS -> Color(0xFF15140F)
                AgentProgressTools.StepStatus.FAILED -> Color(0xFFDC2626)
                AgentProgressTools.StepStatus.PENDING -> Color(0xFF5C584F)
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
