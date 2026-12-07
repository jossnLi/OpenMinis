package com.openminis.app.ui.components.glass

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

/**
 * [T-glass-everywhere] One place that owns the app's "liquid glass" numbers.
 *
 * Two different mechanisms are needed, because Compose surfaces do not all
 * live in the same window:
 *
 * 1. **In-window** surfaces (the chat composer, the selection bar) sit in the
 *    activity window next to the content they float over, so the backdrop
 *    library can sample what is actually behind them and refract it. That is
 *    [rememberGlassBackdrop] + [Modifier.glassPanel].
 *
 * 2. **Separate-window** surfaces (`Dialog`, and Material 3's
 *    `ModalBottomSheet`, which is a `Dialog` under the hood) get their own
 *    Window, and a Compose `Backdrop` cannot read the activity window's
 *    pixels from there. The platform's cross-window blur is the honest
 *    equivalent: `FLAG_BLUR_BEHIND` + `setBackgroundBlurRadius` (API 31+)
 *    blurs the app behind the window, and a translucent card on top gives
 *    the same frosted read without pretending to refract.
 *
 * Below API 31 there is no cross-window blur and no `lens` (RuntimeShader is
 * 33+), so every helper here reports "not glass" and callers keep their
 * opaque paper card. No half-glass state: a translucent card with nothing
 * blurred behind it is exactly the washed-out look this is meant to avoid.
 */
object GlassTokens {
    /** Cross-window blur radius. 40dp reads as frosted, not as fog. */
    val WindowBlur: Dp = 40.dp

    /** Dialogs: the scrim only has to separate, the blur does the rest. */
    const val DialogDim: Float = 0.10f

    /** Sheets: slightly lighter, they cover more of the page. */
    const val SheetDim: Float = 0.06f

    /** Paper-card corner radius the app already uses for dialogs/sheets. */
    val DialogCorner: Dp = 22.dp
    val SheetCorner: Dp = 28.dp
    val ComposerCorner: Dp = 26.dp

    /** How much of the card's own fill survives the glass. */
    const val CardAlpha: Float = 0.78f
    const val SheetAlpha: Float = 0.86f
    const val ComposerAlpha: Float = 0.62f

    /** The lit rim that sells the material's edge. */
    val RimWidth: Dp = 0.75.dp
    const val RimAlpha: Float = 0.55f

    /** True when the platform can blur what is behind a separate window. */
    val windowBlurSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    /** True when a Compose backdrop can actually refract (RuntimeShader). */
    val backdropSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** Card fill for a glass dialog/sheet, given the theme's paper color. */
    @Composable
    fun glassFill(alpha: Float = CardAlpha): Color =
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = alpha)

    /** Hairline rim: bright at the top edge, fading toward the bottom. */
    @Composable
    fun rim(): BorderStroke = BorderStroke(
        RimWidth,
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = RimAlpha),
            0.45f to Color.White.copy(alpha = RimAlpha * 0.35f),
            1f to Color.White.copy(alpha = RimAlpha * 0.12f),
        ),
    )
}

/**
 * Blurs the app behind the window that hosts this composable.
 *
 * Must be called from inside a `Dialog` / `ModalBottomSheet` content: it walks
 * up from the local view to the dialog's `Window`. Restores the original
 * flags/blur/dim on dispose, so a recycled window (dialogs are cached by
 * Compose) does not keep blurring after the sheet closes.
 */
@Composable
fun GlassWindowEffect(
    enabled: Boolean = GlassTokens.windowBlurSupported,
    blurRadius: Dp = GlassTokens.WindowBlur,
    dimAmount: Float? = null,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val radiusPx = with(density) { blurRadius.roundToPx() }
    DisposableEffect(enabled, view, radiusPx, dimAmount) {
        if (!enabled) {
            onDispose { }
        } else {
            val window = (view.parent as? DialogWindowProvider)?.window
            if (window == null) {
                onDispose { }
            } else {
                val params = window.attributes
                val previousFlags = params.flags
                val previousDim = params.dimAmount
                var previousRadius = 0
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    previousRadius = window.attributes.blurBehindRadius
                }
                runCatching {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        window.setBackgroundBlurRadius(radiusPx)
                    }
                    if (dimAmount != null) window.setDimAmount(dimAmount)
                }
                onDispose {
                    runCatching {
                        val restore = window.attributes
                        restore.flags = previousFlags
                        restore.dimAmount = previousDim
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            restore.blurBehindRadius = previousRadius
                        }
                        window.attributes = restore
                        if (previousRadius == 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            window.setBackgroundBlurRadius(0)
                        }
                    }
                }
            }
        }
    }
}

/**
 * A layer backdrop for in-window glass: call [Modifier.glassBackdropSource] on
 * the scrolling content that should be refracted, then paint the floating
 * surface with [Modifier.glassPanel].
 */
@Composable
fun rememberGlassBackdrop(pageColor: Color): LayerBackdrop? {
    if (!GlassTokens.backdropSupported) return null
    return rememberLayerBackdrop {
        drawRect(pageColor)
        drawContent()
    }
}

/**
 * Marks the content a [rememberGlassBackdrop] samples. Compose records this
 * layer whether or not anything currently draws glass over it, so gate it on
 * the surface being visible when the extra layer would be wasted.
 */
fun Modifier.glassBackdropSource(backdrop: LayerBackdrop?): Modifier =
    if (backdrop == null) this else this.layerBackdrop(backdrop)

/**
 * Paints a glass panel over a backdrop: refraction + blur + lit rim + shadow.
 * Falls back to a plain translucent card when no backdrop is available.
 */
fun Modifier.glassPanel(
    backdrop: Backdrop?,
    shape: Shape,
    fill: Color,
    alpha: Float,
    blurRadius: Dp = 8.dp,
    refractionHeight: Dp = 12.dp,
    refractionAmount: Dp = 26.dp,
): Modifier {
    if (backdrop == null) {
        return this
            .then(Modifier.background(fill.copy(alpha = 0.94f), shape))
    }
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadius.toPx())
            lens(refractionHeight.toPx(), refractionAmount.toPx())
        },
        highlight = { Highlight(width = GlassTokens.RimWidth, alpha = 0.7f) },
        shadow = {
            Shadow(
                radius = 10.dp,
                offset = androidx.compose.ui.unit.DpOffset(0.dp, 3.dp),
                color = Color.Black.copy(alpha = 0.10f),
            )
        },
        onDrawSurface = { drawRect(fill.copy(alpha = alpha)) },
    )
}

/** Hairline highlight along the top edge of a dialog/sheet card. */
@Composable
fun GlassRimLine(modifier: Modifier = Modifier, shape: Shape? = null) {
    val brush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = GlassTokens.RimAlpha),
        1f to Color.White.copy(alpha = GlassTokens.RimAlpha * 0.10f),
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(GlassTokens.RimWidth)
            .then(
                if (shape != null) Modifier.background(brush, shape) else Modifier.background(brush),
            ),
    )
}

/** Convenience shape for the two card families. */
fun glassDialogShape(): Shape = RoundedCornerShape(GlassTokens.DialogCorner)
