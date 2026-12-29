package com.openminis.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * [FEAT-WIDGET-V1.5-ANDROID] Draws tracked 7-day bar charts, rounded progress
 * bars, and clean multi-window mini progress rows onto bitmaps for RemoteViews.
 */
object WidgetChartRenderer {

    /** Past days use this fraction of the accent's alpha; today is solid. */
    const val PAST_DAY_ALPHA = 0.40f

    data class PoolRowItem(
        val name: String,
        val figure: String,
        val reset: String?,
        val fraction: Double?,
        val levelColor: Int,
    )

    /**
     * Seven rounded bars with subtle full-height background track slots.
     */
    fun bars(
        values: List<Long>,
        widthPx: Int,
        heightPx: Int,
        accent: Int,
        track: Int = Color.argb(34, Color.red(accent), Color.green(accent), Color.blue(accent)),
    ): Bitmap {
        val w = widthPx.coerceAtLeast(1)
        val h = heightPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        if (values.isEmpty()) return bitmap
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val n = values.size
        val gap = (w * 0.06f).coerceAtLeast(2f)
        val barW = ((w - gap * (n - 1)) / n).coerceAtLeast(2f)
        val radius = barW * 0.28f
        val peak = max(values.max(), 1L).toFloat()
        val stub = max(h * 0.08f, 3f)
        values.forEachIndexed { i, v ->
            val left = i * (barW + gap)
            paint.color = track
            canvas.drawRoundRect(RectF(left, 0f, left + barW, h.toFloat()), radius, radius, paint)

            val barH = max(stub, h * (v.coerceAtLeast(0) / peak))
            paint.color = accent
            if (i != n - 1) paint.alpha = (Color.alpha(accent) * PAST_DAY_ALPHA).roundToInt()
            canvas.drawRoundRect(RectF(left, h - barH, left + barW, h.toFloat()), radius, radius, paint)
        }
        return bitmap
    }

    /** A rounded track with a rounded fill of [fraction] (0..1) of its width. */
    fun progress(fraction: Double, widthPx: Int, heightPx: Int, track: Int, fill: Int): Bitmap {
        val w = widthPx.coerceAtLeast(1)
        val h = heightPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = h / 2f
        paint.color = track
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, paint)
        val filled = (w * fraction.coerceIn(0.0, 1.0)).toFloat()
        if (filled > 0f) {
            paint.color = fill
            canvas.drawRoundRect(RectF(0f, 0f, max(filled, h.toFloat()), h.toFloat()), r, r, paint)
        }
        return bitmap
    }

    /**
     * Renders compact quota pool/window rows (`name` + `figure` + mini progress bar
     * + optional `reset` caption) cleanly inside the nested right/bottom card.
     */
    fun poolRows(
        rows: List<PoolRowItem>,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        primaryText: Int,
        secondaryText: Int,
        tertiaryText: Int,
        trackColor: Int,
    ): Bitmap {
        val w = widthPx.coerceAtLeast(1)
        val h = heightPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        if (rows.isEmpty()) return bitmap
        val canvas = Canvas(bitmap)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f * density
            color = secondaryText
        }
        val figPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val resetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f * density
            color = tertiaryText
        }
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        val labelH = labelPaint.fontMetrics.let { it.descent - it.ascent }
        val resetH = resetPaint.fontMetrics.let { it.descent - it.ascent }
        val barH = 3.5f * density
        val rowGap = 6f * density

        var y = 0f
        for (item in rows) {
            val hasBar = item.fraction != null
            val hasReset = !item.reset.isNullOrBlank()
            val needed = labelH + (if (hasBar) 3f * density + barH else 0f) + (if (hasReset) 2f * density + resetH else 0f)
            if (y > 0f && y + needed > h + 2f * density) break

            figPaint.color = if (item.levelColor != 0) item.levelColor else primaryText
            val figW = figPaint.measureText(item.figure)
            val maxNameW = (w - figW - 6f * density).coerceAtLeast(16f * density)
            val clippedName = ellipsize(item.name, labelPaint, maxNameW)

            val baseline = y - labelPaint.fontMetrics.ascent
            canvas.drawText(clippedName, 0f, baseline, labelPaint)
            canvas.drawText(item.figure, w.toFloat(), baseline, figPaint)
            y += labelH

            if (hasBar) {
                y += 3f * density
                val r = barH / 2f
                barPaint.color = trackColor
                canvas.drawRoundRect(RectF(0f, y, w.toFloat(), y + barH), r, r, barPaint)
                val fillW = (w * (item.fraction ?: 0.0).coerceIn(0.0, 1.0)).toFloat()
                if (fillW > 0f) {
                    barPaint.color = item.levelColor
                    canvas.drawRoundRect(RectF(0f, y, max(fillW, barH), y + barH), r, r, barPaint)
                }
                y += barH
            }
            if (hasReset) {
                y += 2f * density
                val clippedReset = ellipsize(item.reset!!, resetPaint, w.toFloat())
                canvas.drawText(clippedReset, 0f, y - resetPaint.fontMetrics.ascent, resetPaint)
                y += resetH
            }
            y += rowGap
        }
        return bitmap
    }

    private fun ellipsize(text: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(text) <= maxW) return text
        val ell = "…"
        val ellW = paint.measureText(ell)
        var end = text.length
        while (end > 1 && paint.measureText(text, 0, end) + ellW > maxW) {
            end--
        }
        return text.substring(0, end) + ell
    }
}
