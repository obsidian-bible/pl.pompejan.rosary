package pl.pompejan.rosary.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import java.time.LocalDate
import kotlin.math.min

/** One day in the start-date picker. Active dates have an outline; selected has a thick outline. */
@SuppressLint("ViewConstructor")
class DayCellView(
    context: Context,
    private val date: LocalDate,
    private val active: Boolean,
    private val selected: Boolean,
    onClick: ((LocalDate) -> Unit)?
) : View(context) {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = BLACK
        strokeWidth = context.dp(if (selected) 3f else 1f).toFloat()
    }
    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = BLACK
        typeface = Typeface.create(
            "sans-serif",
            if (selected) Typeface.BOLD else Typeface.NORMAL
        )
    }
    private val rect = RectF()

    init {
        contentDescription = pl.pompejan.rosary.core.Dates.format(date) +
            if (!active) " (niedostępny)" else if (selected) " (wybrany)" else ""
        isFocusable = active
        isClickable = active
        defaultFocusHighlightEnabled = false
        stateListAnimator = null
        elevation = 0f
        if (active && onClick != null) {
            setOnClickListener { onClick(date) }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val side = (min(width, height) - context.dp(4f)).toFloat()
        val left = (width - side) / 2f
        val top = (height - side) / 2f
        rect.set(
            left + strokePaint.strokeWidth / 2f,
            top + strokePaint.strokeWidth / 2f,
            left + side - strokePaint.strokeWidth / 2f,
            top + side - strokePaint.strokeWidth / 2f
        )
        if (active) {
            val radius = context.dp(5f).toFloat()
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }

        numberPaint.textSize = min(side * 0.40f, context.spToPx(18f))
        val text = date.dayOfMonth.toString()
        val x = (width - numberPaint.measureText(text)) / 2f
        val metrics = numberPaint.fontMetrics
        val y = height / 2f - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(text, x, y, numberPaint)
    }
}
