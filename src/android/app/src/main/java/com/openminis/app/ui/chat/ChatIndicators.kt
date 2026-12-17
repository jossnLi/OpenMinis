package com.openminis.app.ui.chat

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.components.decorativePhase
import com.openminis.app.ui.components.decorativePingPong
import com.openminis.app.ui.components.rememberDecorativeTick
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.theme.TypingIndicatorStyle
import com.openminis.app.ui.theme.TypingIndicatorStyleStore
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

// [T-android-split-chat] Self-contained "thinking / streaming" dot indicators
// extracted verbatim from ChatScreen.kt. `internal` so the chat package can
// still reference them. No logic change — code moved as-is.

@Composable
internal fun BouncingDots(color: Color) {
    // [T-android-decorative-anim-perf] Was three infinite transitions read in
    // composition and animated through PADDING — a layout-phase property, so
    // every frame recomposed and re-laid-out the row. Now one shared 30 fps
    // tick, read inside the layer lambda, moving translationY only.
    val tick = rememberDecorativeTick()
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) { i ->
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .graphicsLayer {
                        val p = decorativePingPong(decorativePhase(tick.value, 700, i * 120))
                        translationY = -2.dp.toPx() * p
                    }
                    .background(color, CircleShape),
            )
        }
    }
}

// iOS-style streaming "..." after tool title — 3 dots bouncing inline with text
@Composable
internal fun StreamingDotsText() {
    // [T-android-decorative-anim-perf] `Modifier.offset(y = …)` in its
    // non-lambda form is a layout-phase read; the dots re-laid-out the pill
    // title row every frame. Layer translation instead, from the shared tick.
    val tick = rememberDecorativeTick()
    Row {
        repeat(3) { i ->
            Text(
                text = ".",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.graphicsLayer {
                    val p = decorativePingPong(decorativePhase(tick.value, 700, i * 120))
                    translationY = -3.dp.toPx() * p
                },
            )
        }
    }
}

// ─── Compaction progress ──────────────────────────────────────────────────────

/**
 * [T-android-compact-progress] Live status while a compaction runs, with a
 * Cancel affordance.
 *
 * Compaction used to present as a single unchanging flag for however long it
 * took — which on a slow or rate-limited model could be many minutes, and is
 * indistinguishable from a hang. This ticks once a second so the elapsed count
 * visibly moves, and names the split segment when the run had to fall back to
 * summarising halves, so "still working" is legible rather than inferred.
 *
 * [T-android-compact-progress-divider] Drawn as the same centred divider the
 * finished compaction leaves behind ([FallbackInfoBlock], iOS
 * compactDividerRow / systemDividerRow with `isCompactLoading`): a thin rule
 * on each side, a small spinner, the status and Cancel in the middle. The
 * spinner gives way to the fold icon and the "N messages compacted" divider
 * (whose info icon opens the summary) when the run ends. Cancel stays in the
 * row: unlike iOS, the composer has no Stop button while compacting.
 */
@Composable
internal fun CompactProgressIndicator(
    progress: ChatViewModel.CompactProgress,
    onCancel: () -> Unit,
) {
    // Re-reads the clock every second; the changing value is what makes the
    // row demonstrably alive.
    var elapsedSec by remember(progress.startedAtMs) { mutableStateOf(0) }
    LaunchedEffect(progress.startedAtMs) {
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - progress.startedAtMs) / 1000L).toInt()
            kotlinx.coroutines.delay(1000)
        }
    }
    val fg = ChatColors.secondaryText
    val rule = ChatColors.separator

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f).height(1.dp).background(rule))
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(10.dp),
                color = fg,
                strokeWidth = 1.5.dp,
            )
            Text(
                text = if (progress.depth > 0) {
                    // Only surfaced once a split actually happened — saying
                    // "segment 1" on the common single-call path would imply a
                    // complexity that isn't there.
                    stringResource(
                        R.string.compact_progress_split,
                        elapsedSec,
                        progress.callsIssued,
                        progress.callBudget,
                    )
                } else {
                    stringResource(R.string.compact_progress, elapsedSec)
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = fg,
                maxLines = 1,
                // [T-compact-progress-cancel-fits] Weighted (not filling) so
                // Cancel - the only way to stop a compaction - is measured
                // first and the status ellipsizes into what is left. Unweighted,
                // a long status (German split text, large font) took the whole
                // width and left Cancel at zero.
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = stringResource(R.string.cancel),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                modifier = Modifier
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
        Box(modifier = Modifier.weight(1f).height(1.dp).background(rule))
    }
}

// ─── Typing Indicator (three dots pulsing) ────────────────────────────────────

/**
 * [T-android-retry-badge] With [retryAttempt] > 0 and a click handler, a
 * yellow "↻ n/[retryMax]" badge leads the line while an automatic retry is in
 * progress; it goes when the retried request answers, the ladder ends or the
 * user stops. The read-only sub-agent transcript passes nothing.
 */
@Composable
internal fun TypingIndicator(
    retryAttempt: Int = 0,
    retryMax: Int = 0,
    onRetryBadgeClick: (() -> Unit)? = null,
    modelName: String? = null,
    thinkingPreview: String? = null,
    label: String = "Thinking...",
    minimalMode: Boolean = false,
) {
    ThinkingShimmerCard(
        label = label,
        modelName = modelName,
        thinkingPreview = thinkingPreview,
        retryAttempt = retryAttempt,
        retryMax = retryMax,
        onRetryBadgeClick = onRetryBadgeClick,
        minimalMode = minimalMode,
    )
}

/**
 * 无边框原味待回复动态指示器（支持 ChatGPT 呼吸光球 / Claude 放射星芒 / Gemini 星辉骨架三种外观配置）。
 */
@Composable
internal fun ThinkingShimmerCard(
    label: String = "Thinking...",
    modelName: String? = null,
    thinkingPreview: String? = null,
    retryAttempt: Int = 0,
    retryMax: Int = 0,
    onRetryBadgeClick: (() -> Unit)? = null,
    styleOverride: TypingIndicatorStyle? = null,
    minimalMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { TypingIndicatorStyleStore.ensureLoaded(context) }
    val storedStyle by TypingIndicatorStyleStore.style.collectAsState()
    val activeStyle = styleOverride ?: storedStyle

    val tick = rememberDecorativeTick()
    var expanded by remember(thinkingPreview.isNullOrBlank()) {
        mutableStateOf(!thinkingPreview.isNullOrBlank())
    }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (true) {
            elapsedMs = (System.currentTimeMillis() - start).coerceAtLeast(0L)
            delay(200L)
        }
    }

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    when (activeStyle) {
        TypingIndicatorStyle.CHATGPT -> ChatGptBreathingIndicator(
            label = label.removeSuffix("...").ifBlank { "Thinking" },
            modelName = modelName,
            thinkingPreview = thinkingPreview,
            elapsedMs = elapsedMs,
            expanded = expanded,
            onToggleExpand = { expanded = !expanded },
            tickValue = tick.value,
            isDark = isDark,
            minimalMode = minimalMode,
            retryAttempt = retryAttempt,
            retryMax = retryMax,
            onRetryBadgeClick = onRetryBadgeClick,
            modifier = modifier,
        )

        TypingIndicatorStyle.CLAUDE -> ClaudeSparkleIndicator(
            label = label.ifBlank { "Thinking..." },
            modelName = modelName,
            thinkingPreview = thinkingPreview,
            elapsedMs = elapsedMs,
            expanded = expanded,
            onToggleExpand = { expanded = !expanded },
            tickValue = tick.value,
            isDark = isDark,
            minimalMode = minimalMode,
            retryAttempt = retryAttempt,
            retryMax = retryMax,
            onRetryBadgeClick = onRetryBadgeClick,
            modifier = modifier,
        )

        TypingIndicatorStyle.GEMINI -> GeminiAuroraSkeletonIndicator(
            label = label.removeSuffix("...").ifBlank { "Thinking" },
            modelName = modelName,
            thinkingPreview = thinkingPreview,
            tickValue = tick.value,
            isDark = isDark,
            minimalMode = minimalMode,
            retryAttempt = retryAttempt,
            retryMax = retryMax,
            onRetryBadgeClick = onRetryBadgeClick,
            modifier = modifier,
        )
    }
}

/**
 * 方案 1 · ChatGPT 原生呼吸光球：纯正微光球 + Shimmer 标题 + 轻量折叠思绪摘要。
 */
@Composable
private fun ChatGptBreathingIndicator(
    label: String,
    modelName: String?,
    thinkingPreview: String?,
    elapsedMs: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    tickValue: Long,
    isDark: Boolean,
    minimalMode: Boolean,
    retryAttempt: Int,
    retryMax: Int,
    onRetryBadgeClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val primaryInk = if (isDark) Color(0xFFEBE8E0) else Color(0xFF1C1B18)
    val mutedInk = if (isDark) Color(0xFF8C8880) else Color(0xFF7D786F)
    val orbCoreColor = if (isDark) Color(0xFFFFFFFF) else Color(0xFF1C1B18)
    val interactionSource = remember { MutableInteractionSource() }
    val hasRealThink = !thinkingPreview.isNullOrBlank()
    val canExpand = !minimalMode || hasRealThink

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggleExpand,
            )
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (retryAttempt > 0 && onRetryBadgeClick != null) {
                    RetryBadge(attempt = retryAttempt, maxAttempts = retryMax, onClick = onRetryBadgeClick)
                }

                // 呼吸光球（外层微晕 + 核心实心球）
                val breath = decorativePingPong(decorativePhase(tickValue, 1400, 0))
                Box(
                    modifier = Modifier.size(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                val glowScale = 0.85f + 0.35f * breath
                                scaleX = glowScale
                                scaleY = glowScale
                                alpha = 0.16f + 0.18f * breath
                            }
                            .clip(CircleShape)
                            .background(orbCoreColor),
                    )
                    Box(
                        modifier = Modifier
                            .size(9.5.dp)
                            .graphicsLayer {
                                val coreScale = 0.88f + 0.16f * breath
                                scaleX = coreScale
                                scaleY = coreScale
                            }
                            .clip(CircleShape)
                            .background(orbCoreColor),
                    )
                }

                if (!minimalMode || hasRealThink) {
                    val shimmerPhase = decorativePhase(tickValue, 2100, 0)
                    val shiftX = -70f + shimmerPhase * 280f
                    val shimmerBrush = Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF8A8780),
                                Color(0xFFD0CCC4),
                                Color(0xFFFFFFFF),
                                Color(0xFFD0CCC4),
                                Color(0xFF8A8780),
                            )
                        } else {
                            listOf(
                                Color(0xFF6B675E),
                                Color(0xFF1C1B18),
                                Color(0xFF9C968A),
                                Color(0xFF1C1B18),
                                Color(0xFF6B675E),
                            )
                        },
                        start = Offset(shiftX, 0f),
                        end = Offset(shiftX + 110f, 18f),
                    )
                    Text(
                        text = label,
                        style = TextStyle(
                            brush = shimmerBrush,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    if (canExpand) {
                        Icon(
                            imageVector = if (expanded) AppIcons.KeyboardArrowDown else AppIcons.ChevronRight,
                            contentDescription = if (expanded) "收起思考" else "展开思考",
                            tint = mutedInk.copy(alpha = 0.78f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            if (!minimalMode) {
                val sec = elapsedMs / 1000.0
                val timeText = String.format(java.util.Locale.US, "%.1fs", sec)
                val rightMeta = if (!modelName.isNullOrBlank()) "$modelName · $timeText" else timeText
                Text(
                    text = rightMeta,
                    fontSize = 11.5.sp,
                    color = mutedInk.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        AnimatedVisibility(visible = canExpand && expanded) {
            Text(
                text = thinkingPreview?.takeIf { it.isNotBlank() }
                    ?: "正在深度理解问题并制定回复思路...",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = primaryInk.copy(alpha = 0.56f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 28.dp),
            )
        }
    }
}

/**
 * 方案 2 · Claude 无框编辑流光：陶土橙放射星芒 + 无框左侧细竖线引出思考正文流。
 */
@Composable
private fun ClaudeSparkleIndicator(
    label: String,
    modelName: String?,
    thinkingPreview: String?,
    elapsedMs: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    tickValue: Long,
    isDark: Boolean,
    minimalMode: Boolean,
    retryAttempt: Int,
    retryMax: Int,
    onRetryBadgeClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val claudeOrange = Color(0xFFD97757)
    val baseInk = if (isDark) Color(0xFFDDD8CE) else Color(0xFF2B2925)
    val mutedInk = if (isDark) Color(0xFF938E84) else Color(0xFF7D786E)
    val interactionSource = remember { MutableInteractionSource() }
    val hasRealThink = !thinkingPreview.isNullOrBlank()
    val canExpand = !minimalMode || hasRealThink

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggleExpand,
            )
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                if (retryAttempt > 0 && onRetryBadgeClick != null) {
                    RetryBadge(attempt = retryAttempt, maxAttempts = retryMax, onClick = onRetryBadgeClick)
                }

                // Claude 官方标志性陶土橙 8 射线放射星芒（带柔和暖光晕）
                val spinPhase = decorativePhase(tickValue, 5200, 0)
                val pulse = 0.88f + 0.14f * decorativePingPong(decorativePhase(tickValue, 1600, 0))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    claudeOrange.copy(alpha = if (isDark) 0.22f else 0.14f),
                                    Color.Transparent,
                                ),
                            ),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(17.dp)
                            .graphicsLayer {
                                scaleX = pulse
                                scaleY = pulse
                            },
                    ) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = size.minDimension * 0.46f
                        val innerR = size.minDimension * 0.14f
                        rotate(degrees = spinPhase * 360f, pivot = Offset(cx, cy)) {
                            for (i in 0 until 8) {
                                val angle = (i * 45.0) * PI / 180.0
                                val cosA = cos(angle).toFloat()
                                val sinA = sin(angle).toFloat()
                                val rayOuter = if (i % 2 == 0) outerR else outerR * 0.82f
                                drawLine(
                                    color = claudeOrange,
                                    start = Offset(cx + innerR * cosA, cy + innerR * sinA),
                                    end = Offset(cx + rayOuter * cosA, cy + rayOuter * sinA),
                                    strokeWidth = if (i % 2 == 0) 1.75.dp.toPx() else 1.4.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                }

                val shimmerPhase = decorativePhase(tickValue, 2200, 0)
                val shiftX = -70f + shimmerPhase * 280f
                val textBrush = Brush.linearGradient(
                    colors = listOf(
                        baseInk.copy(alpha = 0.78f),
                        claudeOrange,
                        baseInk,
                        baseInk.copy(alpha = 0.78f),
                    ),
                    start = Offset(shiftX, 0f),
                    end = Offset(shiftX + 115f, 18f),
                )
                Text(
                    text = label,
                    style = TextStyle(
                        brush = textBrush,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )

                if (canExpand) {
                    Icon(
                        imageVector = if (expanded) AppIcons.KeyboardArrowDown else AppIcons.ChevronRight,
                        contentDescription = if (expanded) "收起思考" else "展开思考",
                        tint = mutedInk.copy(alpha = 0.8f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            if (!minimalMode) {
                val sec = elapsedMs / 1000.0
                val timeText = String.format(java.util.Locale.US, "%.1fs", sec)
                val rightMeta = if (!modelName.isNullOrBlank()) "$modelName · $timeText" else timeText
                Text(
                    text = rightMeta,
                    fontSize = 11.5.sp,
                    color = mutedInk.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        AnimatedVisibility(visible = canExpand && expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .height(36.dp)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.16f) else claudeOrange.copy(alpha = 0.35f),
                            RoundedCornerShape(1.dp),
                        ),
                )
                Text(
                    text = thinkingPreview?.takeIf { it.isNotBlank() }
                        ?: "正在梳理核心脉络，拆解并验证关键步骤...",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = if (isDark) Color(0xFF9E998E) else Color(0xFF5F5A51),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * 方案 3 · Gemini 星辉流光骨架：蓝紫极光渐变四角星 + 极光扫光提示 + 三条阶梯流光骨架条。
 */
@Composable
private fun GeminiAuroraSkeletonIndicator(
    label: String,
    modelName: String?,
    thinkingPreview: String?,
    tickValue: Long,
    isDark: Boolean,
    minimalMode: Boolean,
    retryAttempt: Int,
    retryMax: Int,
    onRetryBadgeClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val geminiBlue = Color(0xFF4E82EE)
    val geminiViolet = Color(0xFF8F6CE8)
    val geminiRose = Color(0xFFD266A3)
    val mutedInk = if (isDark) Color(0xFF9C98A6) else Color(0xFF6A6674)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (retryAttempt > 0 && onRetryBadgeClick != null) {
                    RetryBadge(attempt = retryAttempt, maxAttempts = retryMax, onClick = onRetryBadgeClick)
                }

                // Gemini 官方极光渐变四角星（Spark）
                val breath = decorativePingPong(decorativePhase(tickValue, 1500, 0))
                val rot = decorativePhase(tickValue, 7000, 0) * 180f
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    geminiBlue.copy(alpha = if (isDark) 0.24f else 0.14f),
                                    geminiViolet.copy(alpha = if (isDark) 0.08f else 0.04f),
                                    Color.Transparent,
                                ),
                            ),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                val s = 0.9f + 0.16f * breath
                                scaleX = s
                                scaleY = s
                            },
                    ) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = size.minDimension * 0.46f
                        val path = Path().apply {
                            moveTo(cx, cy - r)
                            quadraticTo(cx, cy, cx + r, cy)
                            quadraticTo(cx, cy, cx, cy + r)
                            quadraticTo(cx, cy, cx - r, cy)
                            quadraticTo(cx, cy, cx, cy - r)
                            close()
                        }
                        rotate(degrees = rot, pivot = Offset(cx, cy)) {
                            drawPath(
                                path = path,
                                brush = Brush.linearGradient(
                                    colors = listOf(geminiBlue, geminiViolet, geminiRose),
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width, size.height),
                                ),
                            )
                        }
                    }
                }

                if (minimalMode) {
                    val dotColors = listOf(geminiBlue, geminiViolet, geminiRose)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        dotColors.forEachIndexed { idx, dotColor ->
                            val phase = decorativePingPong(decorativePhase(tickValue, 900, idx * 180))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .graphicsLayer {
                                        translationY = (0.5f - phase) * 5.dp.toPx()
                                        alpha = 0.45f + 0.55f * phase
                                    }
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }
                    }
                } else {
                    val shimmerPhase = decorativePhase(tickValue, 2200, 0)
                    val shiftX = -80f + shimmerPhase * 340f
                    val statusText = thinkingPreview
                        ?.takeIf { it.isNotBlank() }
                        ?.let { "$label · $it" }
                        ?: "$label · 正在规划处理步骤..."
                    val auroraBrush = Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF9AA7D8),
                                Color(0xFFC4B0F9),
                                Color(0xFFFFFFFF),
                                Color(0xFF8EB8FF),
                                Color(0xFF9AA7D8),
                            )
                        } else {
                            listOf(
                                Color(0xFF445588),
                                geminiViolet,
                                geminiBlue,
                                Color(0xFF445588),
                            )
                        },
                        start = Offset(shiftX, 0f),
                        end = Offset(shiftX + 140f, 18f),
                    )
                    Text(
                        text = statusText,
                        style = TextStyle(
                            brush = auroraBrush,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!minimalMode && !modelName.isNullOrBlank()) {
                Text(
                    text = modelName,
                    fontSize = 11.sp,
                    color = mutedInk.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        if (!minimalMode) {
            // 三条阶梯宽度流光骨架条
            val barBase = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF1C1B18).copy(alpha = 0.06f)
            val barHighlight = if (isDark) geminiBlue.copy(alpha = 0.20f) else geminiBlue.copy(alpha = 0.16f)
            val skeletonWidths = listOf(0.92f, 0.76f, 0.54f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 27.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                skeletonWidths.forEachIndexed { idx, fraction ->
                    val phase = decorativePhase(tickValue, 1900, idx * 240)
                    val sx = -120f + phase * 520f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(9.dp)
                            .clip(RoundedCornerShape(4.5.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(barBase, barHighlight, barBase),
                                    start = Offset(sx, 0f),
                                    end = Offset(sx + 160f, 0f),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

