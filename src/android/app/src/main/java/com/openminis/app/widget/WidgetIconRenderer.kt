package com.openminis.app.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import com.openminis.app.R
import com.openminis.app.data.model.ProviderType
import com.openminis.app.data.provider.ProviderIconStore
import com.openminis.app.ui.sessions.sessionCategoryDuotoneVector
import com.openminis.app.ui.settings.providerBrandMark
import kotlin.math.roundToInt

/**
 * [FEAT-WIDGET-V1-ANDROID] Renders session category badges (matching the app's
 * duotone warm-paper [SessionCategoryBadge]), the Minis app mark, and official
 * provider icons to bitmaps for RemoteViews.
 */
object WidgetIconRenderer {
    private const val BADGE_DP = 34f
    private const val GLYPH_DP = 20f

    private const val LIGHT_BADGE_BG = 0xFFFAF8F4.toInt()
    private const val LIGHT_BADGE_BORDER = 0xFFE5DFD3.toInt()
    private const val DARK_BADGE_BG = 0xFF2A2E38.toInt()
    private const val DARK_BADGE_BORDER = 0x1AFFFFFF
    private const val LIGHT_INK_STROKE = 0xFF1E1C19.toInt()
    private const val DARK_INK_STROKE = 0xFFE6E4DF.toInt()

    private val cache = LruCache<String, Bitmap>(64)

    /**
     * Renders the exact duotone category icon used by [SessionListScreen] and
     * [SessionCategoryIcons] so home-screen widget rows match the in-app list.
     */
    fun sessionIcon(context: Context, category: String?): Bitmap {
        val density = context.resources.displayMetrics.density
        val dark = isDarkTheme(context)
        val catKey = category?.lowercase().orEmpty().ifEmpty { "chat" }
        val key = "sess:$catKey:$dark@$density"
        cache.get(key)?.let { return it }

        val sizePx = (BADGE_DP * density).roundToInt().coerceAtLeast(1)
        val glyphPx = GLYPH_DP * density
        val radius = sizePx * 0.30f
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = if (dark) DARK_BADGE_BG else LIGHT_BADGE_BG
        }
        val rect = RectF(0.5f, 0.5f, sizePx - 0.5f, sizePx - 0.5f)
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (0.75f * density).coerceAtLeast(1f)
            color = if (dark) DARK_BADGE_BORDER else LIGHT_BADGE_BORDER
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        val vector = sessionCategoryDuotoneVector(category)
        val scale = glyphPx / maxOf(vector.viewportWidth, vector.viewportHeight)
        val inset = (sizePx - glyphPx) / 2f
        canvas.save()
        canvas.translate(inset, inset)
        canvas.scale(scale, scale)
        drawDuotoneGroup(
            canvas = canvas,
            group = vector.root,
            inkReplacement = if (dark) DARK_INK_STROKE else null,
        )
        canvas.restore()

        cache.put(key, bitmap)
        return bitmap
    }

    /** Rounded tile of the official Minis launcher icon (`ic_app_launcher`). */
    fun appLogoIcon(context: Context, sizeDp: Float = 24f): Bitmap? {
        val density = context.resources.displayMetrics.density
        val key = "applogo:$sizeDp@$density"
        cache.get(key)?.let { return it }
        val src = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_app_launcher)
        }.getOrNull() ?: return null
        val sizePx = (sizeDp * density).roundToInt().coerceAtLeast(1)
        val out = roundedCropBitmap(src, sizePx, borderArgb = 0x14000000)
        cache.put(key, out)
        return out
    }

    /**
     * Renders the provider's official icon (user custom picture -> built-in
     * official PNG from `magpie_icons` -> official brand vector -> fallback tile).
     */
    fun providerBitmap(
        context: Context,
        provider: WidgetUsageStore.Provider?,
        sizeDp: Float = 20f,
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val token = provider?.customIcon
            ?: WidgetProviderIcons.officialBuiltinToken(provider?.vendor, provider?.providerType)
        val style = provider?.icon ?: WidgetProviderIcons.DEFAULT
        val typeName = provider?.providerType?.name.orEmpty()
        val key = "prov:${token.orEmpty()}:$typeName:${style.icon.name}:${style.color.toArgb()}:$sizeDp@$density"
        cache.get(key)?.let { return it }

        val sizePx = (sizeDp * density).roundToInt().coerceAtLeast(1)
        val assetBmp = token?.let { ProviderIconStore.bitmap(context, it) }
        val bitmap = if (assetBmp != null) {
            roundedCropBitmap(assetBmp, sizePx, borderArgb = 0x14000000)
        } else if (provider?.providerType != null && provider.providerType != ProviderType.unsupported) {
            renderOfficialVectorTile(providerBrandMark(provider.providerType).first, sizePx)
        } else {
            providerIcon(context, style, sizeDp)
        }
        cache.put(key, bitmap)
        return bitmap
    }

    /** Fallback tile for monochrome/system icons. */
    fun providerIcon(context: Context, style: WidgetProviderIcons.Style, sizeDp: Float = 20f): Bitmap {
        val density = context.resources.displayMetrics.density
        val argb = style.color.toArgb()
        val key = "provider:${style.icon.name}:$argb:$sizeDp@$density"
        cache.get(key)?.let { return it }
        val sizePx = (sizeDp * density).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.FILL
            color = argb
        }
        val corner = sizePx * 0.28f
        canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), corner, corner, paint)
        paint.color = android.graphics.Color.WHITE
        val glyphPx = sizePx * 0.60f
        val scale = glyphPx / maxOf(style.icon.viewportWidth, style.icon.viewportHeight)
        val inset = (sizePx - glyphPx) / 2f
        canvas.translate(inset, inset)
        canvas.scale(scale, scale)
        drawGroup(canvas, style.icon.root, paint)
        cache.put(key, bitmap)
        return bitmap
    }

    private fun renderOfficialVectorTile(vector: ImageVector, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val corner = sizePx * 0.28f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.WHITE
        }
        val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        canvas.drawRoundRect(rect, corner, corner, bgPaint)

        val glyphPx = sizePx * 0.76f
        val scale = glyphPx / maxOf(vector.viewportWidth, vector.viewportHeight)
        val inset = (sizePx - glyphPx) / 2f
        canvas.save()
        canvas.translate(inset, inset)
        canvas.scale(scale, scale)
        drawDuotoneGroup(canvas, vector.root, inkReplacement = null)
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = 0x14000000
        }
        canvas.drawRoundRect(RectF(0.5f, 0.5f, sizePx - 0.5f, sizePx - 0.5f), corner, corner, borderPaint)
        return bitmap
    }

    private fun roundedCropBitmap(src: Bitmap, sizePx: Int, borderArgb: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val corner = sizePx * 0.28f
        val clipPath = Path().apply {
            addRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), corner, corner, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.WHITE
        }
        canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), bgPaint)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, Rect(0, 0, src.width, src.height), Rect(0, 0, sizePx, sizePx), paint)
        canvas.restore()
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = borderArgb
        }
        canvas.drawRoundRect(RectF(0.5f, 0.5f, sizePx - 0.5f, sizePx - 0.5f), corner, corner, borderPaint)
        return out
    }

    private fun isDarkTheme(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun drawGroup(canvas: Canvas, group: VectorGroup, paint: Paint) {
        for (node in group) {
            when (node) {
                is VectorGroup -> drawGroup(canvas, node, paint)
                is VectorPath -> {
                    val path = PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
                    path.fillType = if (node.pathFillType == PathFillType.EvenOdd) {
                        Path.FillType.EVEN_ODD
                    } else {
                        Path.FillType.WINDING
                    }
                    canvas.drawPath(path, paint)
                }
            }
        }
    }

    private fun drawDuotoneGroup(canvas: Canvas, group: VectorGroup, inkReplacement: Int?) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        for (node in group) {
            when (node) {
                is VectorGroup -> drawDuotoneGroup(canvas, node, inkReplacement)
                is VectorPath -> {
                    val path = PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
                    path.fillType = if (node.pathFillType == PathFillType.EvenOdd) {
                        Path.FillType.EVEN_ODD
                    } else {
                        Path.FillType.WINDING
                    }
                    val fillBrush = node.fill
                    if (fillBrush is SolidColor && fillBrush.value != Color.Transparent) {
                        var argb = fillBrush.value.toArgb()
                        if (inkReplacement != null && (argb and 0x00FFFFFF) == (LIGHT_INK_STROKE and 0x00FFFFFF)) {
                            argb = (argb and 0xFF000000.toInt()) or (inkReplacement and 0x00FFFFFF)
                        }
                        fillPaint.color = argb
                        if (node.fillAlpha < 1f) {
                            fillPaint.alpha = (android.graphics.Color.alpha(argb) * node.fillAlpha).roundToInt()
                        }
                        canvas.drawPath(path, fillPaint)
                    }
                    val strokeBrush = node.stroke
                    if (strokeBrush is SolidColor && strokeBrush.value != Color.Transparent && node.strokeLineWidth > 0f) {
                        var argb = strokeBrush.value.toArgb()
                        if (inkReplacement != null && argb == LIGHT_INK_STROKE) {
                            argb = inkReplacement
                        }
                        strokePaint.color = argb
                        strokePaint.strokeWidth = node.strokeLineWidth
                        strokePaint.strokeCap = when (node.strokeLineCap) {
                            StrokeCap.Round -> Paint.Cap.ROUND
                            StrokeCap.Square -> Paint.Cap.SQUARE
                            else -> Paint.Cap.BUTT
                        }
                        strokePaint.strokeJoin = when (node.strokeLineJoin) {
                            StrokeJoin.Round -> Paint.Join.ROUND
                            StrokeJoin.Bevel -> Paint.Join.BEVEL
                            else -> Paint.Join.MITER
                        }
                        canvas.drawPath(path, strokePaint)
                    }
                }
            }
        }
    }
}
