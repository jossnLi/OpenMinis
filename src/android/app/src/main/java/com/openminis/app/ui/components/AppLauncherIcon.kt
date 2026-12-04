package com.openminis.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.openminis.app.ui.theme.AppIcons

/**
 * [T-default-avatar-launcher] The app's own launcher mark as a square bitmap, or
 * null when it cannot be loaded.
 *
 * `painterResource(R.mipmap.ic_launcher)` is the obvious way to draw it and the one
 * way that crashes. From API 26 the asset that resolves for that name is
 * `mipmap-anydpi-v26/ic_launcher.xml`, an `<adaptive-icon>`; Compose's resource
 * loader accepts only VectorDrawables and rasterized assets and throws at
 * composition time:
 *
 * ```
 * IllegalArgumentException: Only VectorDrawables and rasterized asset types are
 * supported ex. PNG, JPG, WEBP
 * ```
 *
 * So every caller that used the painter threw on any device where the adaptive icon
 * was the one that resolved — which is every phone the app runs on. Resolving the
 * Drawable through the PackageManager and drawing it into a Bitmap skips the loader
 * and works for both the adaptive icon and the plain PNG each pre-26 density ships.
 *
 * An adaptive icon's layers are 108dp with only the middle 72dp guaranteed visible,
 * so they are drawn at 1.5x, centred: the square then shows exactly the visible part,
 * i.e. a full-bleed app icon the way iOS draws its own.
 */
internal fun appLauncherIconBitmap(context: Context, sizePx: Int = 96): ImageBitmap? =
    runCatching {
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (drawable is AdaptiveIconDrawable) {
            val inset = sizePx / 4
            for (layer in listOfNotNull(drawable.background, drawable.foreground)) {
                layer.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
                layer.draw(canvas)
            }
        } else {
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
        }
        bitmap.asImageBitmap()
    }.getOrNull()

/**
 * [T-brand-mark-is-the-launcher-icon] The app's own launcher icon at [size], with
 * [cornerRadius] — for the two places that introduce the app itself (the
 * onboarding welcome and the empty chat).
 *
 * Both used to paint a hand-made tile instead: a blue gradient rounded square with
 * a Material glyph centred in it. That drew a *different* logo from the one on the
 * user's home screen, and a different glyph in each place (a notebook here, a
 * sparkle there), so the app never once showed its actual mark in its own UI.
 * Rendering the launcher drawable keeps every surface — light, dark and the
 * per-variant aliases — in step with whatever icon the build ships.
 *
 * Falls back to the old gradient tile only if the package's icon cannot be read,
 * which should not happen for our own package.
 */
@Composable
internal fun AppLauncherMark(
    size: Dp,
    cornerRadius: Dp = size * 0.3f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // 192px: the largest surface here is 76dp, ~2.5x density of headroom.
    val icon = remember(context) { appLauncherIconBitmap(context, 192) }
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius)),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF0C7BE8), Color(0xFF54A8F5))),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.EditNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.47f),
            )
        }
    }
}
