package pl.pompejan.rosary.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** Instant black-on-white progress bar; no animation and no rounded ends. */
class ProgressBarView(context: Context) : View(context) {

    var progress: Float = 0f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (field != clamped) {
                field = clamped
                invalidate()
            }
        }

    private val paint = Paint().apply { color = BLACK }

    init {
        setBackgroundColor(WHITE)
        stateListAnimator = null
        elevation = 0f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(WHITE)
        canvas.drawRect(0f, 0f, width * progress, height.toFloat(), paint)
    }
}
