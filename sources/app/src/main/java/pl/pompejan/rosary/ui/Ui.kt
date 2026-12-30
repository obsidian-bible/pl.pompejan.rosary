package pl.pompejan.rosary.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView

val BLACK: Int = Color.BLACK
val WHITE: Int = Color.WHITE

fun Context.dp(value: Float): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()

fun Context.dp(value: Int): Int = dp(value.toFloat())

fun Context.spToPx(value: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

/** Draws a white fill with a black rounded-rectangle border. Pressed state doubles the border. */
class BwBorderDrawable(
    private val cornerRadiusPx: Float,
    private val normalStrokePx: Float
) : Drawable() {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = WHITE
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = BLACK
        strokeWidth = normalStrokePx
    }
    private val rect = RectF()

    override fun draw(canvas: Canvas) {
        val inset = strokePaint.strokeWidth / 2f
        rect.set(
            bounds.left + inset,
            bounds.top + inset,
            bounds.right - inset,
            bounds.bottom - inset
        )
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, strokePaint)
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE

    override fun isStateful(): Boolean = true

    override fun onStateChange(state: IntArray): Boolean {
        val pressed = state.contains(android.R.attr.state_pressed)
        strokePaint.strokeWidth = if (pressed) normalStrokePx * 2f else normalStrokePx
        invalidateSelf()
        return true
    }
}

/**
 * White button with a black rounded border. The pressed state only thickens the border.
 * No ripple, no elevation, no animation.
 */
@SuppressLint("ViewConstructor")
class BwButton(
    context: Context,
    text: String,
    cornerRadiusDp: Float = 12f,
    strokeDp: Float = 2f
) : TextView(context) {

    init {
        this.text = text
        gravity = Gravity.CENTER
        setTextColor(BLACK)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setPadding(context.dp(16f), context.dp(8f), context.dp(16f), context.dp(8f))
        background = BwBorderDrawable(context.dp(cornerRadiusDp).toFloat(), context.dp(strokeDp).toFloat())
        isClickable = true
        isFocusable = true
        isAllCaps = false
        includeFontPadding = false
        stateListAnimator = null
        elevation = 0f
        setLineSpacing(0f, 1.05f)
        setAutoSizeTextTypeUniformWithConfiguration(
            14, 22, 1, TypedValue.COMPLEX_UNIT_SP
        )
    }
}

fun Context.textView(
    text: String = "",
    sizeSp: Float = 18f,
    bold: Boolean = false
): TextView = TextView(this).apply {
    this.text = text
    setTextColor(BLACK)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    typeface = Typeface.create(
        if (bold) "sans-serif" else "sans-serif",
        if (bold) Typeface.BOLD else Typeface.NORMAL
    )
    includeFontPadding = false
    background = null
}

fun Context.iconButton(
    drawableRes: Int,
    description: String,
    onClick: () -> Unit
): ImageButton = ImageButton(this).apply {
    setImageResource(drawableRes)
    scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
    background = null
    contentDescription = description
    isClickable = true
    isFocusable = true
    setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
    stateListAnimator = null
    elevation = 0f
    setOnClickListener { onClick() }
}

fun Context.divider(): View = View(this).apply {
    setBackgroundColor(BLACK)
}

fun TextView.applyFontMode(manual: Boolean, scale: Float, baseSp: Float, minSp: Int, maxSp: Int) {
    if (manual) {
        setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE)
        setTextSize(
            TypedValue.COMPLEX_UNIT_SP,
            (baseSp * scale).coerceIn(minSp.toFloat(), maxSp.toFloat())
        )
    } else {
        setAutoSizeTextTypeUniformWithConfiguration(
            minSp, maxSp, 1, TypedValue.COMPLEX_UNIT_SP
        )
    }
}

fun LinearLayout.rowParams(heightPx: Int = 0, weight: Float = 0f): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        if (weight > 0f) 0 else heightPx,
        weight
    )

fun matchWrap(): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

fun wrapWrap(): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )
