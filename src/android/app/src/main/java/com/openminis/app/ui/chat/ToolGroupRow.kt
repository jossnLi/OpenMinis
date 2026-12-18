package com.openminis.app.ui.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.util.expandToggleClickable

/**
 * [T-port-fold-tools] The "› Ran N tools · 38s · 1 failed · 2 cancelled" row
 * a folded run of tool calls shows as (iOS ToolGroupRowView): 13 sp secondary
 * text, a 28 dp row, the chevron turned down while open, "failed" in red.
 * Tapping toggles the run open or closed in place.
 */
@Composable
internal fun ToolGroupRow(item: FlatChatItem.AssistantToolGroup, onToggle: () -> Unit) {
    val title = stringResource(R.string.tool_fold_ran_n_tools, item.toolCount)
    val failed = stringResource(R.string.tool_fold_n_failed, item.failedCount)
    val cancelled = stringResource(R.string.tool_fold_n_cancelled, item.cancelledCount)
    val duration = item.durationMs?.let(::formatToolDuration)
    val hint = stringResource(if (item.expanded) R.string.tool_fold_collapse_hint else R.string.tool_fold_expand_hint)
    val spoken = buildList {
        add(title)
        duration?.let(::add)
        if (item.failedCount > 0) add(failed)
        if (item.cancelledCount > 0) add(cancelled)
    }.joinToString(", ")
    val chevronAngle = animateFloatAsState(if (item.expanded) 90f else 0f, label = "toolGroupChevron")
    val text = buildAnnotatedString {
        append(title)
        if (duration != null) {
            append(" · ")
            withStyle(SpanStyle(fontFeatureSettings = "tnum")) { append(duration) }
        }
        if (item.failedCount > 0) {
            append(" · ")
            withStyle(SpanStyle(color = ToolErrorColor)) { append(failed) }
        }
        if (item.cancelledCount > 0) {
            append(" · ")
            append(cancelled)
        }
    }
    val pillShape = CircleShape
    val statusColor = when {
        item.failedCount > 0 -> ToolErrorColor
        item.cancelledCount > 0 -> ToolCancelColor
        else -> ToolCheckColor
    }
    val statusIcon = when {
        item.failedCount > 0 -> AppIcons.ErrorOutline
        item.cancelledCount > 0 -> AppIcons.Cancel
        else -> AppIcons.LayersStack
    }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 32.dp)
                .clip(pillShape)
                .background(
                    if (com.openminis.app.ui.theme.rememberGlobalWallpaperActive()) {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f)
                    },
                )
                .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f), pillShape)
                .expandToggleClickable(onClick = onToggle)
                .padding(horizontal = 11.dp)
                .clearAndSetSemantics {
                    contentDescription = spoken
                    stateDescription = hint
                    role = Role.Button
                    onClick(label = hint) { onToggle(); true }
                },
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(7.dp))
            FoldChevron(
                angle = chevronAngle.value,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}

/**
 * [T-fold-row-chevron-align] The "›" drawn edge to edge in its own box, so its
 * visible left edge is the box's left edge. Material's KeyboardArrowRight
 * carries ~3-4 dp of empty space at 14 dp, which pushed the glyph right of the
 * text column. Rotated in graphicsLayer around the box centre, which is the
 * chevron's own centre, so it turns in place when the run opens (iOS
 * chevron.right, rotationEffect 90°).
 */
@Composable
private fun FoldChevron(angle: Float, color: androidx.compose.ui.graphics.Color) {
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .size(width = FoldChevronWidth, height = FoldChevronHeight)
            .graphicsLayer { rotationZ = angle },
    ) {
        val stroke = FoldChevronStroke.toPx()
        // Inset by half the stroke, so the round caps end exactly on the box
        // edges: the leftmost painted pixel is x = 0.
        val inset = stroke / 2f
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(inset, inset)
            lineTo(size.width - inset, size.height / 2f)
            lineTo(inset, size.height - inset)
        }
        drawPath(
            path = path,
            color = color,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
}

/** Visible size of the chevron (iOS chevron.right at 10 pt semibold). */
internal val FoldChevronWidth = 5.5.dp
internal val FoldChevronHeight = 10.dp
private val FoldChevronStroke = 1.6.dp
