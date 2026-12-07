package com.openminis.app.ui.components.glass

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * [T-glass-everywhere] The app's one bottom sheet.
 *
 * A drop-in stand-in for [ModalBottomSheet] that differs in exactly two ways:
 *
 * 1. **The window behind it is blurred.** A Material sheet is a `Dialog`, so
 *    its content lives in a Window of its own and a Compose backdrop cannot
 *    see the activity's pixels from there. [GlassWindowEffect] asks the
 *    platform to blur behind that window instead (API 31+).
 * 2. **The container turns translucent and the scrim lightens**, so the blur
 *    is what carries the separation. Without the platform blur (API < 31) the
 *    caller's own colour is used untouched: a translucent sheet over nothing
 *    blurred reads as a washed-out grey card, which is worse than the paper
 *    surface it replaced.
 *
 * Everything else — state, shape, insets, drag handle, dismiss behaviour — is
 * forwarded as-is, so call sites only change the name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MinisBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = GlassTokens.windowBlurSupported
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        shape = shape,
        containerColor = if (glass) {
            containerColor.copy(alpha = GlassTokens.SheetAlpha)
        } else {
            containerColor
        },
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        scrimColor = if (glass) {
            // The blur already separates; the old 32% scrim on top of it made
            // the page read as "dimmed" rather than "behind glass".
            scrimColor.copy(alpha = minOf(scrimColor.alpha, 0.16f))
        } else {
            scrimColor
        },
        dragHandle = dragHandle,
        contentWindowInsets = contentWindowInsets,
        properties = properties,
    ) {
        GlassWindowEffect(enabled = glass)
        content()
    }
}
