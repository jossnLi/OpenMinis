package com.openminis.app.ui.chat

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.components.rememberDecorativeTick
import com.openminis.app.ui.components.decorativePhase
import com.openminis.app.ui.components.decorativePingPong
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
) {
    ThinkingShimmerCard(
        label = label,
        modelName = modelName,
        thinkingPreview = thinkingPreview,
        retryAttempt = retryAttempt,
        retryMax = retryMax,
        onRetryBadgeClick = onRetryBadgeClick,
    )
}

/**
 * 带浮光掠过（Shimmer）与折叠交互的待回复动态指示卡。
 */
@Composable
internal fun ThinkingShimmerCard(
    label: String = "Thinking...",
    modelName: String? = null,
    thinkingPreview: String? = null,
    retryAttempt: Int = 0,
    retryMax: Int = 0,
    onRetryBadgeClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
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

    val accentOrange = Color(0xFFC85A32)
    val inkColor = Color(0xFF1C1B18)
    val mutedColor = Color(0xFF8A8479)

    Surface(
        shape = RoundedCornerShape(15.dp),
        color = Color.White.copy(alpha = 0.90f),
        border = BorderStroke(0.75.dp, inkColor.copy(alpha = 0.07f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(15.dp))
            .clickable { expanded = !expanded },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val p = decorativePhase(tick.value, 2200, 0)
                    val bandWidth = size.width * 0.48f
                    val startX = (size.width + bandWidth * 2f) * p - bandWidth
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentOrange.copy(alpha = 0.08f),
                                Color.Transparent,
                            ),
                            start = Offset(startX, 0f),
                            end = Offset(startX + bandWidth, size.height),
                        ),
                    )
                }
                .padding(horizontal = 13.dp, vertical = 10.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (retryAttempt > 0 && onRetryBadgeClick != null) {
                            RetryBadge(attempt = retryAttempt, maxAttempts = retryMax, onClick = onRetryBadgeClick)
                        }
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(accentOrange.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .graphicsLayer {
                                        val pulse = 0.82f + 0.28f * decorativePingPong(
                                            decorativePhase(tick.value, 1100, 0),
                                        )
                                        scaleX = pulse
                                        scaleY = pulse
                                    }
                                    .clip(CircleShape)
                                    .background(accentOrange),
                            )
                        }
                        val shimmerPhase = decorativePhase(tick.value, 2000, 0)
                        val shiftX = -80f + shimmerPhase * 320f
                        val textBrush = Brush.linearGradient(
                            colors = listOf(
                                inkColor,
                                Color(0xFF5C574E),
                                Color(0xFFE8825B),
                                accentOrange,
                                inkColor,
                            ),
                            start = Offset(shiftX, 0f),
                            end = Offset(shiftX + 120f, 20f),
                        )
                        Text(
                            text = label,
                            style = TextStyle(
                                brush = textBrush,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val sec = elapsedMs / 1000.0
                        val timeText = String.format(java.util.Locale.US, "%.1fs", sec)
                        val rightMeta = if (!modelName.isNullOrBlank()) "$modelName · $timeText" else timeText
                        Text(
                            text = rightMeta,
                            fontSize = 11.5.sp,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = if (expanded) AppIcons.KeyboardArrowUp else AppIcons.KeyboardArrowDown,
                            contentDescription = if (expanded) "收起思考" else "展开思考",
                            tint = mutedColor,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = expanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(32.dp)
                                .background(accentOrange.copy(alpha = 0.28f), RoundedCornerShape(1.dp)),
                        )
                        Text(
                            text = thinkingPreview?.takeIf { it.isNotBlank() }
                                ?: "正在深度理解问题并组织回复...",
                            fontSize = 12.sp,
                            lineHeight = 17.5.sp,
                            color = Color(0xFF6B665D),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
