package pl.pompejan.rosary.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View

/**
 * Full-screen prayer text with line-based pagination. Tap the left 30% for the previous page,
 * the right 30% for the next page. Redraws are instantaneous.
 */
class PaginatedTextView(context: Context) : View(context) {

    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = BLACK
        typeface = android.graphics.Typeface.SANS_SERIF
    }

    private var fullText: String = ""
    private var manualMode: Boolean = false
    private var manualSizeSp: Float = 18f

    private var layout: StaticLayout? = null
    private val pageStartLines = mutableListOf<Int>()

    private var currentPage = 0
    private var lastWidth = 0
    private var lastHeight = 0
    private var lastText: String = ""
    private var lastManual: Boolean = false
    private var lastManualSize: Float = -1f

    var onPageChanged: ((current: Int, total: Int) -> Unit)? = null

    init {
        isClickable = true
        isFocusable = true
        stateListAnimator = null
        elevation = 0f
        setBackgroundColor(WHITE)
    }

    fun setContent(text: String, manual: Boolean, manualSizeSp: Float) {
        fullText = text
        manualMode = manual
        this.manualSizeSp = manualSizeSp
        currentPage = 0
        recomputeIfNeeded(force = true)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        recomputeIfNeeded(force = true)
    }

    private fun recomputeIfNeeded(force: Boolean) {
        val availableWidth = width - paddingLeft - paddingRight
        val availableHeight = height - paddingTop - paddingBottom
        if (availableWidth <= 0 || availableHeight <= 0) return
        if (!force &&
            width == lastWidth &&
            height == lastHeight &&
            fullText == lastText &&
            manualMode == lastManual &&
            manualSizeSp == lastManualSize
        ) {
            return
        }

        lastWidth = width
        lastHeight = height
        lastText = fullText
        lastManual = manualMode
        lastManualSize = manualSizeSp

        val textSize = if (manualMode) {
            manualSizeSp.coerceIn(14f, 32f)
        } else {
            chooseAutoTextSize(availableWidth, availableHeight)
        }
        paint.textSize = context.spToPx(textSize)

        val newLayout = buildLayout(availableWidth)
        layout = newLayout

        pageStartLines.clear()
        var startLine = 0
        var pageTop = 0
        if (newLayout.lineCount > 0) {
            for (line in 0 until newLayout.lineCount) {
                val bottom = newLayout.getLineBottom(line)
                if (bottom - pageTop > availableHeight && line > startLine) {
                    pageStartLines.add(startLine)
                    startLine = line
                    pageTop = newLayout.getLineTop(line)
                }
            }
        }
        pageStartLines.add(startLine)

        if (currentPage >= pageStartLines.size) currentPage = pageStartLines.size - 1
        if (currentPage < 0) currentPage = 0

        updatePageDescription()
        onPageChanged?.invoke(currentPage + 1, pageStartLines.size)
        invalidate()
    }

    private fun chooseAutoTextSize(availableWidth: Int, availableHeight: Int): Float {
        var best = 14
        for (size in 14..32) {
            paint.textSize = context.spToPx(size.toFloat())
            val height = buildLayout(availableWidth).height
            if (height <= availableHeight) {
                best = size
            } else {
                break
            }
        }
        return best.toFloat()
    }

    private fun buildLayout(availableWidth: Int): StaticLayout {
        val builder = StaticLayout.Builder
            .obtain(fullText, 0, fullText.length, paint, availableWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.25f)
            .setIncludePad(false)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_SIMPLE)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        return builder.build()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val activeLayout = layout ?: return
        val startLine = pageStartLines.getOrNull(currentPage) ?: return
        val lineTop = activeLayout.getLineTop(startLine)

        canvas.save()
        canvas.clipRect(
            paddingLeft,
            paddingTop,
            width - paddingRight,
            height - paddingBottom
        )
        canvas.translate(paddingLeft.toFloat(), (paddingTop - lineTop).toFloat())
        activeLayout.draw(canvas)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> return true
            MotionEvent.ACTION_UP -> {
                val x = event.x
                when {
                    x < width * 0.30f -> previousPage()
                    x > width * 0.70f -> nextPage()
                }
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> return true
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun previousPage() {
        if (currentPage > 0) {
            currentPage -= 1
            updatePageDescription()
            onPageChanged?.invoke(currentPage + 1, pageStartLines.size)
            invalidate()
        }
    }

    fun nextPage() {
        if (currentPage < pageStartLines.size - 1) {
            currentPage += 1
            updatePageDescription()
            onPageChanged?.invoke(currentPage + 1, pageStartLines.size)
            invalidate()
        }
    }

    private fun updatePageDescription() {
        val activeLayout = layout ?: return
        val startLine = pageStartLines.getOrNull(currentPage) ?: return
        val endLine = pageStartLines.getOrNull(currentPage + 1) ?: activeLayout.lineCount
        if (startLine < 0 || endLine <= startLine) {
            contentDescription = fullText
            return
        }
        val startOffset = activeLayout.getLineStart(startLine)
        val endOffset = if (endLine >= activeLayout.lineCount) {
            fullText.length
        } else {
            activeLayout.getLineStart(endLine)
        }
        contentDescription = if (endOffset > startOffset) {
            fullText.substring(startOffset, endOffset).trim()
        } else {
            fullText
        }
    }
}
