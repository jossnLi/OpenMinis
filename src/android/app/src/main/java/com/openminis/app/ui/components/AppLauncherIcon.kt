package com.openminis.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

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
