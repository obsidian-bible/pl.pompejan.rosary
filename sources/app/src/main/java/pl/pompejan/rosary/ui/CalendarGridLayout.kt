package pl.pompejan.rosary.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import kotlin.math.ceil
import kotlin.math.min

/** Lays out 54 square cells in 6x9 (narrow) or 9x6 (wide) grids, centred. */
class CalendarGridLayout(context: Context) : ViewGroup(context) {

    private val gap = context.dp(5f)
    private var columns = 6
    private var rows = 9
    private var cellSize = 0

    fun addCell(cell: View) {
        addView(cell)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availableWidth = MeasureSpec.getSize(widthMeasureSpec)
        val availableHeight = MeasureSpec.getSize(heightMeasureSpec)
        columns = if (availableWidth >= context.dp(600f)) 9 else 6
        rows = ceil(54.0 / columns).toInt()

        val byWidth = (availableWidth - gap * (columns - 1)) / columns
        val byHeight = (availableHeight - gap * (rows - 1)) / rows
        cellSize = min(byWidth, byHeight).coerceAtLeast(1)

        setMeasuredDimension(availableWidth, availableHeight)
        val exact = MeasureSpec.makeMeasureSpec(cellSize, MeasureSpec.EXACTLY)
        for (index in 0 until childCount) {
            getChildAt(index).measure(exact, exact)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val gridWidth = columns * cellSize + gap * (columns - 1)
        val gridHeight = rows * cellSize + gap * (rows - 1)
        val startX = (width - gridWidth) / 2
        val startY = (height - gridHeight) / 2

        for (index in 0 until childCount) {
            val row = index / columns
            val column = index % columns
            val childLeft = startX + column * (cellSize + gap)
            val childTop = startY + row * (cellSize + gap)
            getChildAt(index).layout(
                childLeft,
                childTop,
                childLeft + cellSize,
                childTop + cellSize
            )
        }
    }
}
