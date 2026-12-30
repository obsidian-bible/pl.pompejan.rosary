package pl.pompejan.rosary.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Large custom black-and-white checkbox. The visual box is centred inside the view; the view
 * itself is the touch target. No animation, no ripple.
 */
@SuppressLint("ViewConstructor")
class BwCheckBox(
    context: Context,
    private val boxSizeDp: Float = 40f,
    private val strokeDp: Float = 2f,
    private val cornerDp: Float = 4f
) : View(context) {

    var isChecked: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = BLACK
        strokeWidth = context.dp(strokeDp).toFloat()
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = BLACK
        strokeWidth = context.dp(3f).toFloat()
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val path = Path()

    init {
        isClickable = true
        isFocusable = true
        stateListAnimator = null
        elevation = 0f
        defaultFocusHighlightEnabled = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val box = context.dp(boxSizeDp).toFloat()
        val left = (width - box) / 2f
        val top = (height - box) / 2f
        rect.set(left, top, left + box, top + box)
        canvas.drawRoundRect(rect, context.dp(cornerDp).toFloat(), context.dp(cornerDp).toFloat(), boxPaint)

        if (isChecked) {
            path.reset()
            path.moveTo(left + box * 0.23f, top + box * 0.52f)
            path.lineTo(left + box * 0.43f, top + box * 0.72f)
            path.lineTo(left + box * 0.78f, top + box * 0.29f)
            canvas.drawPath(path, checkPaint)
        }
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.CheckBox"
        info.isCheckable = true
        info.isChecked = isChecked
    }

    override fun getAccessibilityClassName(): CharSequence = "android.widget.CheckBox"
}
