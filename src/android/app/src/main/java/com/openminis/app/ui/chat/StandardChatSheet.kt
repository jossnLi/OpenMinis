package com.openminis.app.ui.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.openminis.app.ui.components.glass.MinisBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.settings.SettingsHairline
import com.openminis.app.ui.theme.AppIcons
import kotlinx.coroutines.launch

/**
 * Standardized half-screen modal sheet used by every popup launched from the
 * chat input "⋯" menu.
 *
 * [T-chat-paper-sheet] Rebuilt on the settings "paper" sheet so a popup opened
 * from a conversation and a popup opened from Settings read as the same
 * surface: paper container (not a white M3 sheet), the 34×4 drag handle, a
 * 19sp/SemiBold title on the sheet's 20dp text edge, and one 7.5% ink hairline
 * under the header instead of a full-bleed `outlineVariant` rule — which drew
 * the darkest line on screen between two lightest surfaces. The Material
 * default handle also reserved ~22dp above and below the pill, pushing the
 * title away from the grip.
 *
 * The title is left-aligned (settings grammar) and the header actions moved to
 * the right edge beside the close glyph, so [leadingAction] keeps working for
 * the sheets that pass a copy/back affordance without reserving a 48dp blank
 * on the text edge.
 *
 * [heightFraction] lets a caller request a smaller detent — for example
 * [TokenUsageSheet] passes 0.5f to match iOS's `.medium` detent
 * (AIChatView.swift:508). The fraction is clamped to (0, 1] so callers can't
 * accidentally collapse the sheet to nothing.
 *
 * [onBack] lets a sheet with inner pages take system back first: return true
 * when it handled the press (e.g. popped a page), false to close the sheet as
 * usual. Needed because the sheet's own back-dismiss is registered on the
 * window at overlay priority (Android 13+), ahead of any BackHandler in
 * [content], so with it on, a BackHandler inside the sheet never runs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StandardChatSheet(
    title: String,
    onDismiss: () -> Unit,
    leadingAction: (@Composable () -> Unit)? = null,
    // [T-chat-paper-sheet] Trailing actions (a detail page's Edit / Save /
    // Revoke) belong in the header, not in a second toolbar row above the
    // body: one top bar, one text edge, one place to look.
    actions: (@Composable () -> Unit)? = null,
    heightFraction: Float = 0.9f,
    onBack: (() -> Boolean)? = null,
    content: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val sheetHeight = (configuration.screenHeightDp * heightFraction.coerceIn(0.1f, 1f)).dp

    MinisBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = onBack == null),
    ) {
        if (onBack != null) {
            BackHandler {
                if (!onBack()) {
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight),
        ) {
            PaperDragHandle()
            StandardChatSheetHeader(
                title = title,
                onDismiss = onDismiss,
                leadingAction = leadingAction,
                actions = actions,
            )
            SettingsHairline(startInset = 16.dp)
            Box(modifier = Modifier.fillMaxSize()) {
                content()
            }
        }
    }
}

/**
 * 34×4 ink grip at 18% — the same handle every settings sheet uses, drawn
 * inside the sheet because the Material default spends 22dp of padding above
 * and below the pill.
 */
@Composable
private fun PaperDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 34.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
        )
    }
}

/**
 * Shared header row used by all chat sheets: 19sp title on the text edge, then
 * the optional [leadingAction] and the close glyph at the right. The close mark
 * is 20dp at 55% ink — an affordance, not a second title.
 */
@Composable
fun StandardChatSheetHeader(
    title: String,
    onDismiss: () -> Unit,
    leadingAction: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (leadingAction == null) 20.dp else 2.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A detail page puts its back arrow on the leading edge, the same place
        // Settings detail pages put theirs; the title then starts after it
        // instead of on the sheet's 20dp text edge.
        if (leadingAction != null) {
            leadingAction()
        }
        Text(
            text = title,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (leadingAction == null) 0.dp else 8.dp),
        )
        if (actions != null) {
            actions()
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = AppIcons.Close,
                contentDescription = stringResource(R.string.standard_sheet_close),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
