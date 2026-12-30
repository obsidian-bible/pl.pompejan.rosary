package pl.pompejan.rosary.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.min

/** One numbered square on the read-only 54-day calendar. */
@SuppressLint("ViewConstructor")
class CalendarCellView(
    context: Context,
    val day: Int,
    borderDp: Float,
    private val boldNumber: Boolean,
    private val showTodayMarker: Boolean
) : View(context) {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = BLACK
        strokeWidth = context.dp(borderDp).toFloat()
    }
    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = BLACK
        typeface = Typeface.create(
            "sans-serif",
            if (boldNumber) Typeface.BOLD else Typeface.NORMAL
        )
    }
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = BLACK
    }
    private val rect = RectF()
    private val marker = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val inset = strokePaint.strokeWidth / 2f + context.dp(1f)
        rect.set(inset, inset, width - inset, height - inset)
        val radius = context.dp(4f).toFloat()
        canvas.drawRoundRect(rect, radius, radius, strokePaint)

        numberPaint.textSize = min(width * 0.42f, context.spToPx(20f))
        val text = day.toString()
        val x = (width - numberPaint.measureText(text)) / 2f
        val metrics = numberPaint.fontMetrics
        val y = height / 2f - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(text, x, y, numberPaint)

        if (showTodayMarker) {
            marker.reset()
            val size = context.dp(9f).toFloat()
            marker.moveTo(width - inset - size, inset)
            marker.lineTo(width - inset, inset)
            marker.lineTo(width - inset, inset + size)
            marker.close()
            canvas.drawPath(marker, markerPaint)
        }
    }
}
