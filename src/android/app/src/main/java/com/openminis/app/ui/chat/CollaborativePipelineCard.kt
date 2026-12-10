package com.openminis.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.ui.theme.AppIcons
import kotlinx.coroutines.delay

private val CardSurface = Color(0xFFFFFFFF)
private val CardHeaderSurface = Color(0xFFFAF8F4)
private val CardInk = Color(0xFF1C1B18)
private val CardMuted = Color(0xFF8A8479)
private val CardGreen = Color(0xFF2E6F4E)
private val CardOrange = Color(0xFFC85A32)
private val CardRed = Color(0xFFC63D2F)

/**
 * 方案 C · Cursor / Linear 风格「统一协同任务卡」。
 * 收拢「阶段 01 · 执行计划」与「阶段 02 · 工具轨迹」于同一卡片内，下方衔接正文输出。
 */
@Composable
internal fun CollaborativePipelineCard(
    state: PipelineRunState,
    toolBlocks: List<AssistantBlock>,
    onConfirmExecute: () -> Unit,
    onCancelConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var elapsedMs by remember(state.startedAtMs, state.phase, state.totalDurationMs) {
        mutableLongStateOf(state.totalDurationMs ?: (System.currentTimeMillis() - state.startedAtMs).coerceAtLeast(0L))
    }
    LaunchedEffect(state.phase, state.startedAtMs) {
        while (state.phase == PipelinePhase.PLANNING || state.phase == PipelinePhase.EXECUTING) {
            elapsedMs = (System.currentTimeMillis() - state.startedAtMs).coerceAtLeast(0L)
            delay(200L)
        }
        state.totalDurationMs?.let { elapsedMs = it }
    }

    val toolCalls = remember(toolBlocks) {
        toolBlocks.filter { it.kind == "tool_use" }
    }
    var expandToolsDetail by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardInk.copy(alpha = 0.08f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 顶部链路 Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardHeaderSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    PipelineNodePill(
                        name = state.plannerName,
                        providerType = state.plannerProviderType,
                    )
                    Icon(
                        imageVector = AppIcons.ArrowForward,
                        contentDescription = null,
                        tint = CardMuted,
                        modifier = Modifier.size(13.dp),
                    )
                    PipelineNodePill(
                        name = state.executorName,
                        providerType = state.executorProviderType,
                    )
                }
                Spacer(Modifier.width(8.dp))
                val headerRight = when (state.phase) {
                    PipelinePhase.PLANNING -> "规划中 · ${formatSeconds(elapsedMs)}"
                    PipelinePhase.AWAITING_CONFIRM -> "等待确认"
                    PipelinePhase.EXECUTING -> "执行中 · ${formatSeconds(elapsedMs)}"
                    PipelinePhase.COMPLETED -> "已完成 · ${formatSeconds(elapsedMs)}"
                    PipelinePhase.ERROR -> "异常中断"
                }
                Text(
                    text = headerRight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = when (state.phase) {
                        PipelinePhase.COMPLETED -> CardGreen
                        PipelinePhase.ERROR -> CardRed
                        PipelinePhase.PLANNING, PipelinePhase.EXECUTING -> CardOrange
                        PipelinePhase.AWAITING_CONFIRM -> CardOrange
                    },
                )
            }

            HorizontalDivider(color = CardInk.copy(alpha = 0.06f))

            // 阶段 01 · 执行计划
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "阶段 01 · 执行计划",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CardMuted,
                    )
                    val planStatusText = when {
                        state.planDurationMs != null -> "已完成 ${formatSeconds(state.planDurationMs)}"
                        state.phase == PipelinePhase.PLANNING -> "规划中..."
                        else -> ""
                    }
                    if (planStatusText.isNotEmpty()) {
                        Text(
                            text = planStatusText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (state.planDurationMs != null) CardGreen else CardOrange,
                        )
                    }
                }

                if (state.planSteps.isNotEmpty()) {
                    state.planSteps.forEachIndexed { idx, step ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CardGreen,
                            )
                            Text(
                                text = step,
                                fontSize = 13.sp,
                                lineHeight = 18.5.sp,
                                color = CardInk.copy(alpha = 0.88f),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else if (state.planRawText.isNotBlank()) {
                    Text(
                        text = state.planRawText,
                        fontSize = 13.sp,
                        lineHeight = 18.5.sp,
                        color = CardInk.copy(alpha = 0.85f),
                    )
                } else {
                    Text(
                        text = "正在分析问题并生成执行步骤...",
                        fontSize = 12.5.sp,
                        color = CardMuted,
                    )
                }
            }

            // 若需要用户确认后再执行
            if (state.phase == PipelinePhase.AWAITING_CONFIRM) {
                HorizontalDivider(color = CardInk.copy(alpha = 0.06f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onCancelConfirm) {
                        Text("取消", color = CardMuted, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirmExecute,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CardOrange,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Text(
                            text = "确认并交由 ${state.executorName} 执行",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 阶段 02 · 工具轨迹
            if (state.phase == PipelinePhase.EXECUTING || state.phase == PipelinePhase.COMPLETED || toolCalls.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = CardInk.copy(alpha = 0.06f),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = toolCalls.isNotEmpty()) {
                            expandToolsDetail = !expandToolsDetail
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    val runningCount = toolCalls.count {
                        it.toolStatus == ToolBlockStatus.RUNNING || it.toolStatus == ToolBlockStatus.STREAMING
                    }
                    val doneCount = toolCalls.count { it.toolStatus == ToolBlockStatus.SUCCESS }
                    val traceRightText = when {
                        toolCalls.isEmpty() && state.phase == PipelinePhase.EXECUTING -> "执行中..."
                        toolCalls.isEmpty() -> "直接生成回复"
                        runningCount > 0 -> "$doneCount/${toolCalls.size} 运行中"
                        else -> "已完成 ${toolCalls.size} 项"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "阶段 02 · 工具轨迹",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CardMuted,
                        )
                        Text(
                            text = traceRightText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (runningCount > 0 || (toolCalls.isEmpty() && state.phase == PipelinePhase.EXECUTING)) CardOrange else CardGreen,
                        )
                    }

                    if (toolCalls.isNotEmpty()) {
                        toolCalls.forEach { block ->
                            val dotColor = when (block.toolStatus) {
                                ToolBlockStatus.SUCCESS -> CardGreen
                                ToolBlockStatus.FAILED,
                                ToolBlockStatus.CANCELLED,
                                ToolBlockStatus.TIMEOUT -> CardRed
                                else -> CardOrange
                            }
                            val title = block.toolTitle.ifBlank {
                                block.toolName.ifBlank { "执行工具" }
                            }
                            val durLabel = when {
                                block.toolStatus == ToolBlockStatus.RUNNING || block.toolStatus == ToolBlockStatus.STREAMING -> "进行中"
                                block.durationMs > 0L -> formatSeconds(block.durationMs)
                                else -> "完成"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                    Text(
                                        text = title,
                                        fontSize = 12.5.sp,
                                        color = CardInk.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = durLabel,
                                    fontSize = 11.sp,
                                    color = CardMuted,
                                )
                            }
                        }

                        AnimatedVisibility(visible = expandToolsDetail) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CardHeaderSurface)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                toolCalls.forEach { block ->
                                    Text(
                                        text = formatToolDetailsForClipboard(block),
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = CardMuted,
                                        maxLines = 6,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.phase == PipelinePhase.ERROR && !state.errorMessage.isNullOrBlank()) {
                HorizontalDivider(color = CardRed.copy(alpha = 0.15f))
                Text(
                    text = state.errorMessage,
                    fontSize = 12.sp,
                    color = CardRed,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun PipelineNodePill(
    name: String,
    providerType: com.openminis.app.data.model.ProviderType?,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = CardSurface,
        border = BorderStroke(0.75.dp, CardInk.copy(alpha = 0.08f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ModelFamilyBrandIcon(
                modelNameOrId = name,
                fallbackProviderType = providerType,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = name,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = CardInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatSeconds(ms: Long): String {
    val sec = ms / 1000.0
    return if (sec < 10.0) String.format(java.util.Locale.US, "%.1fs", sec)
    else String.format(java.util.Locale.US, "%.0fs", sec)
}
