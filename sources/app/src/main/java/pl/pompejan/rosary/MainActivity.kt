package pl.pompejan.rosary

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import pl.pompejan.rosary.content.ContentCatalog
import pl.pompejan.rosary.core.Dates
import pl.pompejan.rosary.data.FontMode
import pl.pompejan.rosary.data.NovenaRepository
import pl.pompejan.rosary.data.NovenaState
import pl.pompejan.rosary.data.NovenaStatus
import pl.pompejan.rosary.domain.FontAction
import pl.pompejan.rosary.domain.NovenaEngine
import pl.pompejan.rosary.domain.ReconcileResult
import pl.pompejan.rosary.domain.ToggleEffect
import pl.pompejan.rosary.ui.BwButton
import pl.pompejan.rosary.ui.BwCheckBox
import pl.pompejan.rosary.ui.CalendarCellView
import pl.pompejan.rosary.ui.CalendarGridLayout
import pl.pompejan.rosary.ui.DayCellView
import pl.pompejan.rosary.ui.PaginatedTextView
import pl.pompejan.rosary.ui.ProgressBarView
import pl.pompejan.rosary.ui.WHITE
import pl.pompejan.rosary.ui.applyFontMode
import pl.pompejan.rosary.ui.dp
import pl.pompejan.rosary.ui.divider
import pl.pompejan.rosary.ui.iconButton
import pl.pompejan.rosary.ui.textView
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private enum class Screen { START, MAIN, SETTINGS, CALENDAR, COMPLETION }

    private enum class OverlayKind { NONE, TEXT, DAILY, CATCHUP, DATE_PICKER }

    private lateinit var repository: NovenaRepository
    private lateinit var root: FrameLayout
    private lateinit var appRoot: FrameLayout
    private lateinit var overlayRoot: FrameLayout

    private var state: NovenaState = NovenaState()
    private var screen: Screen = Screen.START
    private var currentPage: Int = 1
    private var overlayKind: OverlayKind = OverlayKind.NONE

    private var currentToday: LocalDate = LocalDate.now()
    private var lastRenderedDate: LocalDate? = null

    private var pickerMonth: YearMonth = YearMonth.now()
    private var pickerSelected: LocalDate? = null
    private var pickerMin: LocalDate = LocalDate.now().minusDays(53)
    private var pickerMax: LocalDate = LocalDate.now()

    private val handler = Handler(Looper.getMainLooper())
    private val midnightTask = object : Runnable {
        override fun run() {
            reconcile(force = true)
            scheduleMidnightCheck()
        }
    }

    private val manualMode: Boolean
        get() = state.fontMode == FontMode.MANUAL

    private fun compact(): Boolean = resources.configuration.screenHeightDp < 600

    private fun topBarHeight(): Int = if (compact()) dp(44) else dp(56)

    private fun pageHeaderHeight(): Int = if (compact()) dp(40) else dp(52)

    private fun touchSize(): Int = if (compact()) dp(40) else dp(48)

    private fun checkboxVisualDp(): Float = if (compact()) 32f else 40f

    private fun selectAllHeight(): Int = if (compact()) dp(40) else dp(56)

    private fun progressHeight(): Int = if (compact()) dp(10) else dp(16)

    private fun horizontalPadding(): Int =
        if (resources.configuration.screenWidthDp >= 600) dp(24) else dp(16)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setBackgroundDrawable(ColorDrawable(WHITE))
        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(true)
        }

        root = FrameLayout(this).apply {
            setBackgroundColor(WHITE)
            fitsSystemWindows = true
        }
        appRoot = FrameLayout(this).apply { setBackgroundColor(WHITE) }
        overlayRoot = FrameLayout(this).apply { setBackgroundColor(Color.TRANSPARENT) }
        root.addView(appRoot, matchParent())
        root.addView(overlayRoot, matchParent())

        repository = NovenaRepository(this)
        state = repository.load()

        setContentView(root)

        currentToday = LocalDate.now()
        reconcile(force = true)
    }

    override fun onResume() {
        super.onResume()
        reconcile(force = false)
        scheduleMidnightCheck()
    }

    override fun onPause() {
        handler.removeCallbacks(midnightTask)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) reconcile(force = false)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (overlayKind == OverlayKind.DATE_PICKER) {
            renderDatePicker()
            return
        }
        overlayKind = OverlayKind.NONE
        overlayRoot.removeAllViews()
        when (screen) {
            Screen.START -> showStart()
            Screen.MAIN -> reconcile(force = true)
            Screen.SETTINGS -> showSettings()
            Screen.CALENDAR -> showCalendar()
            Screen.COMPLETION -> showCompletion()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when (overlayKind) {
            OverlayKind.TEXT -> clearOverlay()
            OverlayKind.DAILY, OverlayKind.CATCHUP -> Unit
            OverlayKind.DATE_PICKER -> clearOverlay()
            OverlayKind.NONE -> when (screen) {
                Screen.SETTINGS, Screen.CALENDAR -> showMain()
                else -> {
                    @Suppress("DEPRECATION")
                    super.onBackPressed()
                }
            }
        }
    }

    private fun scheduleMidnightCheck() {
        handler.removeCallbacks(midnightTask)
        val now = ZonedDateTime.now()
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        val delay = Duration.between(now, nextMidnight).toMillis() + 1_000L
        handler.postDelayed(midnightTask, delay.coerceAtLeast(1_000L))
    }

    private fun persist() {
        repository.save(state)
    }

    private fun ensureToday(): Boolean {
        val now = LocalDate.now()
        if (now == currentToday && now == lastRenderedDate) return true
        reconcile(force = true)
        return false
    }

    private fun reconcile(force: Boolean) {
        val now = LocalDate.now()
        if (!force && now == lastRenderedDate) return
        val dayChanged = lastRenderedDate != null && now != lastRenderedDate
        currentToday = now
        lastRenderedDate = now
        if (dayChanged) currentPage = 1

        when (state.status) {
            NovenaStatus.NOT_STARTED -> {
                showStart()
                return
            }
            NovenaStatus.COMPLETED -> {
                showCompletion()
                return
            }
            NovenaStatus.ACTIVE -> Unit
        }

        when (val result = NovenaEngine.reconcile(state, currentToday)) {
            ReconcileResult.Start -> showStart()
            ReconcileResult.Completion -> {
                state = NovenaEngine.markCompleted(state)
                persist()
                showCompletion()
            }
            is ReconcileResult.CatchUp -> {
                showMain()
                showCatchUp(result.missedDays)
            }
            is ReconcileResult.DailyComplete -> {
                showMain()
                showDailyComplete()
            }
            is ReconcileResult.Main -> showMain()
        }
    }

    private fun clearOverlay() {
        overlayRoot.removeAllViews()
        overlayKind = OverlayKind.NONE
    }

    private fun currentDay(): Int {
        val start = state.startDate ?: return 1
        return NovenaEngine.currentDay(start, currentToday)
    }

    // ---------------------------------------------------------------------
    // Start screen
    // ---------------------------------------------------------------------

    private fun showStart() {
        screen = Screen.START
        clearOverlay()
        appRoot.removeAllViews()
        appRoot.addView(buildStartScreen())
    }

    private fun buildStartScreen(): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(WHITE)
            setPadding(dp(32), dp(24), dp(32), dp(24))
        }

        val width = (resources.displayMetrics.widthPixels - dp(64))
            .coerceAtMost(dp(320))

        val heading = textView("Początek", 28f, bold = true).apply {
            gravity = Gravity.CENTER
        }
        applyFont(heading, 28f, 22, 34, 1)
        container.addView(
            heading,
            LinearLayout.LayoutParams(
                width.coerceAtMost(resources.displayMetrics.widthPixels - dp(32)),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val body = textView(ContentCatalog.START_BODY, 18f).apply {
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.25f)
        }
        applyFont(body, 18f, 14, 22, 4)
        container.addView(
            body,
            LinearLayout.LayoutParams(width, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(24)
            }
        )

        val start = BwButton(this, "Start").apply {
            setOnClickListener {
                currentToday = LocalDate.now()
                state = NovenaEngine.startToday(state, currentToday)
                persist()
                currentPage = 1
                showMain()
            }
        }
        applyFont(start, 18f, 14, 22, 1)
        container.addView(
            start,
            LinearLayout.LayoutParams(width, if (compact()) dp(56) else dp(64)).apply {
                topMargin = dp(32)
            }
        )

        val choose = BwButton(this, "Wybierz dzień").apply {
            setOnClickListener { showDatePicker() }
        }
        applyFont(choose, 18f, 14, 22, 1)
        container.addView(
            choose,
            LinearLayout.LayoutParams(width, if (compact()) dp(56) else dp(64)).apply {
                topMargin = dp(16)
            }
        )

        return container
    }

    // ---------------------------------------------------------------------
    // Main shell
    // ---------------------------------------------------------------------

    private fun showMain() {
        if (state.status == NovenaStatus.NOT_STARTED || state.startDate == null) {
            showStart()
            return
        }
        if (state.status == NovenaStatus.COMPLETED) {
            showCompletion()
            return
        }
        screen = Screen.MAIN
        clearOverlay()
        appRoot.removeAllViews()
        currentPage = currentPage.coerceIn(1, ContentCatalog.PAGE_COUNT)
        appRoot.addView(buildMainScreen(currentDay()))
    }

    private fun buildMainScreen(day: Int): View {
        val startDate = state.startDate ?: LocalDate.now()
        val endDate = NovenaEngine.endDate(startDate)
        val vertical = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(WHITE)
        }

        // Top bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(8), 0)
            setBackgroundColor(WHITE)
        }
        val topTitle = textView("Nowenna pompejańska", 20f, bold = true).apply {
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        applyFont(topTitle, 20f, 14, 24, 1)
        topBar.addView(topTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))

        topBar.addView(
            iconButton(R.drawable.ic_calendar, "Kalendarz") { showCalendar() },
            LinearLayout.LayoutParams(touchSize(), touchSize())
        )
        topBar.addView(
            iconButton(R.drawable.ic_settings, "Ustawienia") { showSettings() },
            LinearLayout.LayoutParams(touchSize(), touchSize())
        )
        vertical.addView(topBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, topBarHeight()))
        vertical.addView(divider(), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))

        // Page header
        val page = ContentCatalog.page(currentPage)
        val header = FrameLayout(this).apply { setBackgroundColor(WHITE) }
        val leftArrow = iconButton(R.drawable.ic_arrow_left, "Poprzednia strona") { navigatePage(-1) }
        header.addView(
            leftArrow,
            FrameLayout.LayoutParams(touchSize(), touchSize(), Gravity.START or Gravity.CENTER_VERTICAL)
        )
        val rightArrow = iconButton(R.drawable.ic_arrow_right, "Następna strona") { navigatePage(1) }
        header.addView(
            rightArrow,
            FrameLayout.LayoutParams(touchSize(), touchSize(), Gravity.END or Gravity.CENTER_VERTICAL)
        )
        val pageTitle = textView(page.title, 22f, bold = true).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        applyFont(pageTitle, 22f, 16, 24, 1)
        header.addView(
            pageTitle,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply {
                leftMargin = touchSize()
                rightMargin = touchSize()
            }
        )
        vertical.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, pageHeaderHeight()))
        vertical.addView(divider(), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))

        // Page content
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(WHITE)
            setPadding(horizontalPadding(), dp(4), horizontalPadding(), dp(2))
        }
        vertical.addView(content, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        for (item in page.items) {
            content.addView(
                buildPrayerRow(item.id, day),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            )
        }

        val selectAll = BwButton(this, "Zaznacz wszystko.").apply {
            setOnClickListener { selectAllOnPage() }
        }
        applyFont(selectAll, 18f, 14, 22, 2)
        content.addView(
            selectAll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                selectAllHeight()
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            }
        )

        // Bottom status and progress
        vertical.addView(
            buildStatusBar(day, startDate, endDate),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        return vertical
    }

    private fun buildPrayerRow(itemId: Int, day: Int): View {
        val label = ContentCatalog.labelForDay(itemId, day)
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(WHITE)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(WHITE)
        }

        val labelView = textView(label, 18f).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            maxLines = 2
            setLineSpacing(0f, 1.15f)
        }
        applyFont(labelView, 18f, 12, 24, 2)
        row.addView(
            labelView,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        )

        row.addView(
            iconButton(R.drawable.ic_book, "Tekst: $label") {
                openTextPopup(ContentCatalog.bookTextForDay(itemId, day))
            },
            LinearLayout.LayoutParams(touchSize(), touchSize())
        )

        if (ContentCatalog.item(itemId).hasHands) {
            row.addView(
                iconButton(R.drawable.ic_hands, "Modlitwa: $label") {
                    openTextPopup(ContentCatalog.sharedHandsText)
                },
                LinearLayout.LayoutParams(touchSize(), touchSize())
            )
        }

        val checked = NovenaEngine.checkedOn(state, day).contains(itemId)
        val checkBox = BwCheckBox(this, checkboxVisualDp()).apply {
            isChecked = checked
            contentDescription = "Zaznacz modlitwę: $label"
            setOnClickListener {
                if (!ensureToday()) return@setOnClickListener
                val result = NovenaEngine.toggleItem(state, itemId, currentToday)
                state = result.state
                persist()
                val nowChecked = NovenaEngine.checkedOn(state, currentDay()).contains(itemId)
                isChecked = nowChecked
                handleEffect(result.effect)
            }
        }
        row.addView(
            checkBox,
            LinearLayout.LayoutParams(touchSize(), touchSize())
        )

        wrapper.addView(
            row,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        wrapper.addView(
            divider(),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        )
        return wrapper
    }

    private fun buildStatusBar(day: Int, startDate: LocalDate, endDate: LocalDate): View {
        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(WHITE)
            setPadding(0, dp(4), 0, 0)
        }
        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(horizontalPadding(), 0, horizontalPadding(), dp(6))
        }

        val startLabel = textView("data rozpoczęcia: ${Dates.format(startDate)}", 11f).apply {
            gravity = Gravity.START
            maxLines = 2
        }
        val dayLabel = textView("dzień: $day", 11f).apply {
            gravity = Gravity.CENTER
            maxLines = 2
        }
        val endLabel = textView("data zakończenia: ${Dates.format(endDate)}", 11f).apply {
            gravity = Gravity.END
            maxLines = 2
        }
        applyFont(startLabel, 11f, 9, 13, 2)
        applyFont(dayLabel, 11f, 9, 13, 2)
        applyFont(endLabel, 11f, 9, 13, 2)
        labels.addView(startLabel, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        labels.addView(dayLabel, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        labels.addView(endLabel, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val progress = ProgressBarView(this).apply {
            this.progress = NovenaEngine.progress(startDate, currentToday)
        }

        strip.addView(labels, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        strip.addView(progress, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, progressHeight()))
        return strip
    }

    private fun navigatePage(delta: Int) {
        if (!ensureToday()) return
        currentPage = ((currentPage - 1 + delta + ContentCatalog.PAGE_COUNT) % ContentCatalog.PAGE_COUNT) + 1
        showMain()
    }

    private fun selectAllOnPage() {
        if (!ensureToday()) return
        val result = NovenaEngine.selectAllOnPage(state, currentPage, currentToday)
        state = result.state
        persist()
        if (result.navigateToNextPage) currentPage += 1
        showMain()
        handleEffect(result.effect)
    }

    private fun handleEffect(effect: ToggleEffect) {
        when (effect) {
            ToggleEffect.None -> Unit
            ToggleEffect.ShowDailyComplete -> showDailyComplete()
            ToggleEffect.CompleteNovena -> {
                state = NovenaEngine.markCompleted(state)
                persist()
                showCompletion()
            }
            is ToggleEffect.CatchUp -> showCatchUp(effect.missedDays)
        }
    }

    // ---------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------

    private fun showSettings() {
        screen = Screen.SETTINGS
        clearOverlay()
        appRoot.removeAllViews()
        appRoot.addView(buildSettingsScreen())
    }

    private fun buildSettingsScreen(): View {
        val vertical = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(WHITE)
        }
        vertical.addView(buildSubHeader("Ustawienia") { showMain() })
        vertical.addView(divider(), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(horizontalPadding(), dp(20), horizontalPadding(), dp(16))
            setBackgroundColor(WHITE)
        }
        vertical.addView(content, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val section = textView("Rozmiar tekstu", 20f, bold = true)
        applyFont(section, 20f, 14, 24, 2)
        content.addView(section, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val buttonHeight = if (compact()) dp(48) else dp(64)

        val decrease = BwButton(this, "A−").apply {
            setOnClickListener { changeFont(FontAction.DECREASE) }
        }
        val auto = BwButton(this, "Auto").apply {
            setOnClickListener { changeFont(FontAction.AUTO) }
        }
        val increase = BwButton(this, "A+").apply {
            setOnClickListener { changeFont(FontAction.INCREASE) }
        }
        listOf(decrease, auto, increase).forEach { applyFont(it, 18f, 14, 22, 1) }

        val activeTypeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        val normalTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        if (manualMode) {
            decrease.typeface = activeTypeface
            increase.typeface = activeTypeface
            auto.typeface = normalTypeface
        } else {
            auto.typeface = activeTypeface
            decrease.typeface = normalTypeface
            increase.typeface = normalTypeface
        }

        controls.addView(
            decrease,
            LinearLayout.LayoutParams(0, buttonHeight, 1f).apply { rightMargin = dp(12) }
        )
        controls.addView(
            auto,
            LinearLayout.LayoutParams(0, buttonHeight, 1f).apply { rightMargin = dp(12) }
        )
        controls.addView(increase, LinearLayout.LayoutParams(0, buttonHeight, 1f))

        content.addView(
            controls,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
            }
        )

        val current = textView(
            if (manualMode) "${(state.fontScale * 100).roundToInt()}%" else "Auto",
            16f
        ).apply { gravity = Gravity.CENTER }
        applyFont(current, 16f, 12, 20, 1)
        content.addView(
            current,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        )

        val previewFrame = FrameLayout(this).apply {
            background = pl.pompejan.rosary.ui.BwBorderDrawable(dp(12).toFloat(), dp(1).toFloat())
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val preview = PaginatedTextView(this)
        preview.setContent(
            ContentCatalog.item(21).bookText,
            manualMode,
            popupTextSizeSp()
        )
        previewFrame.addView(preview, matchParent())
        content.addView(
            previewFrame,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(16)
            }
        )

        val version = textView("wersja 1.0", 11f).apply { gravity = Gravity.CENTER }
        applyFont(version, 11f, 8, 13, 1)
        content.addView(
            version,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        )

        return vertical
    }

    private fun changeFont(action: FontAction) {
        state = NovenaEngine.changeFont(state, action)
        persist()
        showSettings()
    }

    // ---------------------------------------------------------------------
    // Calendar
    // ---------------------------------------------------------------------

    private fun showCalendar() {
        screen = Screen.CALENDAR
        clearOverlay()
        appRoot.removeAllViews()
        appRoot.addView(buildCalendarScreen())
    }

    private fun buildCalendarScreen(): View {
        val vertical = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(WHITE)
        }
        vertical.addView(buildSubHeader("Kalendarz") { showMain() })
        vertical.addView(divider(), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))

        val grid = CalendarGridLayout(this)
        val day = currentDay()
        for (dayNumber in 1..ContentCatalog.NOVENA_DAYS) {
            val complete = NovenaEngine.isDayComplete(state, dayNumber)
            val isToday = dayNumber == day
            val completedPast = complete && (dayNumber < day || (isToday && complete))
            val border = when {
                completedPast -> 3f
                isToday -> 2f
                else -> 1f
            }
            val cell = CalendarCellView(this, dayNumber, border, completedPast, isToday)
            cell.contentDescription = when {
                isToday && complete -> "dzień $dayNumber: dzisiaj, odmówiony"
                isToday -> "dzień $dayNumber: dzisiaj"
                completedPast -> "dzień $dayNumber: odmówiony"
                else -> "dzień $dayNumber"
            }
            grid.addCell(cell)
        }

        val wrapper = FrameLayout(this).apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(WHITE)
        }
        wrapper.addView(grid, matchParent())
        vertical.addView(wrapper, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return vertical
    }

    // ---------------------------------------------------------------------
    // Completion
    // ---------------------------------------------------------------------

    private fun showCompletion() {
        screen = Screen.COMPLETION
        clearOverlay()
        appRoot.removeAllViews()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(WHITE)
            setPadding(dp(32), dp(24), dp(32), dp(24))
        }
        val text = textView("Zakończono odmawianie nowenny pompejańskiej", 26f, bold = true).apply {
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.2f)
        }
        applyFont(text, 26f, 20, 32, 3)
        container.addView(
            text,
            LinearLayout.LayoutParams(
                (resources.displayMetrics.widthPixels - dp(64)).coerceAtMost(dp(420)),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val button = BwButton(this, "zacznij nową nowennę").apply {
            setOnClickListener {
                state = NovenaEngine.restartNovena(state)
                persist()
                currentPage = 1
                showStart()
            }
        }
        applyFont(button, 18f, 14, 22, 2)
        container.addView(
            button,
            LinearLayout.LayoutParams(
                (resources.displayMetrics.widthPixels - dp(64)).coerceAtMost(dp(360)),
                if (compact()) dp(56) else dp(64)
            ).apply { topMargin = dp(32) }
        )

        appRoot.addView(container, matchParent())
    }

    // ---------------------------------------------------------------------
    // Shared sub-header with back arrow
    // ---------------------------------------------------------------------

    private fun buildSubHeader(title: String, onBack: () -> Unit): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(16), 0)
            setBackgroundColor(WHITE)
        }
        bar.addView(
            iconButton(R.drawable.ic_arrow_left, "Wróć") { onBack() },
            LinearLayout.LayoutParams(touchSize(), touchSize())
        )
        val titleView = textView(title, 22f, bold = true).apply {
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
        }
        applyFont(titleView, 22f, 16, 26, 1)
        bar.addView(titleView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        holder.addView(bar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, topBarHeight()))
        return holder
    }

    // ---------------------------------------------------------------------
    // Text popup
    // ---------------------------------------------------------------------

    private fun popupTextSizeSp(): Float = (18f * state.fontScale).coerceIn(14f, 32f)

    private fun openTextPopup(text: String) {
        if (overlayKind == OverlayKind.DAILY ||
            overlayKind == OverlayKind.CATCHUP ||
            overlayKind == OverlayKind.DATE_PICKER
        ) {
            return
        }
        overlayKind = OverlayKind.TEXT
        overlayRoot.removeAllViews()

        val frame = FrameLayout(this).apply { setBackgroundColor(WHITE) }
        val paginated = PaginatedTextView(this).apply {
            setContent(text, manualMode, popupTextSizeSp())
        }

        val horizontal = if (resources.configuration.screenWidthDp >= 600) dp(40) else dp(24)
        frame.addView(
            paginated,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply {
                topMargin = dp(64)
                bottomMargin = dp(40)
                leftMargin = horizontal
                rightMargin = horizontal
            }
        )

        val indicator = textView("1 / 1", 12f).apply {
            gravity = Gravity.CENTER
        }
        applyFont(indicator, 12f, 9, 14, 1)
        frame.addView(
            indicator,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(10) }
        )
        paginated.onPageChanged = { current, total ->
            indicator.text = String.format(Locale.ROOT, "%d / %d", current, total)
        }

        frame.addView(
            iconButton(R.drawable.ic_close, "Zamknij") { clearOverlay() },
            FrameLayout.LayoutParams(
                touchSize(),
                touchSize(),
                Gravity.TOP or Gravity.END
            ).apply {
                topMargin = dp(8)
                rightMargin = dp(8)
            }
        )

        overlayRoot.addView(frame, matchParent())
    }

    // ---------------------------------------------------------------------
    // Daily-completion popup
    // ---------------------------------------------------------------------

    private fun showDailyComplete() {
        if (overlayKind == OverlayKind.DAILY) return
        overlayKind = OverlayKind.DAILY
        overlayRoot.removeAllViews()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(WHITE)
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        val text = textView("Dziś już odmówiono wszystkie modlitwy.", 24f, bold = true).apply {
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.2f)
        }
        applyFont(text, 24f, 18, 30, 3)
        container.addView(
            text,
            LinearLayout.LayoutParams(
                (resources.displayMetrics.widthPixels - dp(64)).coerceAtMost(dp(360)),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val reset = BwButton(this, "RESET DZISIEJSZYCH POSTĘPÓW").apply {
            setOnClickListener {
                if (!ensureToday()) return@setOnClickListener
                state = NovenaEngine.resetToday(state, currentToday)
                persist()
                currentPage = 1
                clearOverlay()
                showMain()
            }
        }
        applyFont(reset, 18f, 13, 22, 2)
        container.addView(
            reset,
            LinearLayout.LayoutParams(
                (resources.displayMetrics.widthPixels - dp(64)).coerceAtMost(dp(360)),
                if (compact()) dp(52) else dp(60)
            ).apply { topMargin = dp(28) }
        )

        overlayRoot.addView(container, matchParent())
    }

    // ---------------------------------------------------------------------
    // Catch-up popup
    // ---------------------------------------------------------------------

    private fun showCatchUp(missedDays: List<Int>) {
        if (overlayKind == OverlayKind.CATCHUP) return
        overlayKind = OverlayKind.CATCHUP
        overlayRoot.removeAllViews()

        val message = if (missedDays.size == 1) {
            "nie zaznaczono wczoraj odmówienia przynajmniej jednej modlitwy"
        } else {
            "nie zaznaczono odmówienia przynajmniej jednej modlitwy od ${missedDays.size} dni"
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(WHITE)
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val text = textView(message, 22f).apply {
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.2f)
        }
        applyFont(text, 22f, 16, 28, 5)
        container.addView(
            text,
            LinearLayout.LayoutParams(
                (resources.displayMetrics.widthPixels - dp(64)).coerceAtMost(dp(380)),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val width = (resources.displayMetrics.widthPixels - dp(64)).coerceAtMost(dp(380))
        val height = if (compact()) dp(48) else dp(58)

        val restart = BwButton(this, "przerwij nowennę i zacznij od nowa").apply {
            setOnClickListener {
                state = NovenaEngine.restartNovena(state)
                persist()
                clearOverlay()
                showStart()
            }
        }
        applyFont(restart, 18f, 13, 22, 2)
        container.addView(
            restart,
            LinearLayout.LayoutParams(width, height).apply { topMargin = dp(28) }
        )

        val continueButton = BwButton(this, "zaznacz wszystkie i kontynuuj").apply {
            setOnClickListener {
                currentToday = LocalDate.now()
                state = NovenaEngine.applyCatchUpContinue(state, missedDays, currentToday)
                persist()
                clearOverlay()
                reconcile(force = true)
            }
        }
        applyFont(continueButton, 18f, 13, 22, 2)
        container.addView(
            continueButton,
            LinearLayout.LayoutParams(width, height).apply { topMargin = dp(12) }
        )

        overlayRoot.addView(container, matchParent())
    }

    // ---------------------------------------------------------------------
    // Start-date picker
    // ---------------------------------------------------------------------

    private fun showDatePicker() {
        pickerMax = LocalDate.now()
        pickerMin = pickerMax.minusDays(53)
        pickerMonth = YearMonth.from(pickerMax)
        pickerSelected = null
        overlayKind = OverlayKind.DATE_PICKER
        renderDatePicker()
    }

    private fun renderDatePicker() {
        overlayRoot.removeAllViews()

        val frame = FrameLayout(this).apply { setBackgroundColor(WHITE) }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(horizontalPadding(), dp(12), horizontalPadding(), dp(12))
            setBackgroundColor(WHITE)
        }

        // Title row
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = textView("Wybierz dzień początkowy", 20f, bold = true).apply {
            maxLines = 2
        }
        applyFont(title, 20f, 14, 24, 2)
        titleRow.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        titleRow.addView(
            iconButton(R.drawable.ic_close, "Zamknij") { clearOverlay() },
            LinearLayout.LayoutParams(touchSize(), touchSize())
        )
        content.addView(titleRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // Month row
        val monthRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val monthLabel = textView(Dates.monthYear(pickerMonth.atDay(1)), 18f, bold = true).apply {
            gravity = Gravity.CENTER
            maxLines = 1
        }
        applyFont(monthLabel, 18f, 13, 22, 1)
        monthRow.addView(
            iconButton(R.drawable.ic_arrow_left, "Poprzedni miesiąc") {
                if (pickerMonth > YearMonth.from(pickerMin)) {
                    pickerMonth = pickerMonth.minusMonths(1)
                    renderDatePicker()
                }
            },
            LinearLayout.LayoutParams(touchSize(), touchSize())
        )
        monthRow.addView(monthLabel, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        monthRow.addView(
            iconButton(R.drawable.ic_arrow_right, "Następny miesiąc") {
                if (pickerMonth < YearMonth.from(pickerMax)) {
                    pickerMonth = pickerMonth.plusMonths(1)
                    renderDatePicker()
                }
            },
            LinearLayout.LayoutParams(touchSize(), touchSize())
        )
        content.addView(monthRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // Weekday header
        val weekdayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        for (name in Dates.shortWeekdays) {
            val cell = textView(name, 12f, bold = true).apply {
                gravity = Gravity.CENTER
            }
            weekdayRow.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        content.addView(weekdayRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // Month grid
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val firstOfMonth = pickerMonth.atDay(1)
        val firstOffset = firstOfMonth.dayOfWeek.value - 1
        val rowsNeeded = ceil((firstOffset + pickerMonth.lengthOfMonth()) / 7.0).toInt()
        for (week in 0 until rowsNeeded) {
            val weekRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for (column in 0..6) {
                val dayNumber = week * 7 + column - firstOffset + 1
                if (dayNumber in 1..pickerMonth.lengthOfMonth()) {
                    val date = pickerMonth.atDay(dayNumber)
                    val active = !date.isBefore(pickerMin) && !date.isAfter(pickerMax)
                    val cell = DayCellView(
                        this,
                        date,
                        active,
                        pickerSelected == date
                    ) { selected ->
                        pickerSelected = selected
                        renderDatePicker()
                    }
                    weekRow.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
                } else {
                    weekRow.addView(View(this), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
                }
            }
            grid.addView(weekRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        content.addView(
            grid,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(4)
            }
        )

        // Notes
        val rangeNote = textView(
            "Możesz wybrać datę od ${Dates.format(pickerMin)} do ${Dates.format(pickerMax)}.",
            12f
        )
        applyFont(rangeNote, 12f, 9, 13, 3)
        content.addView(
            rangeNote,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        )
        val pastNote = textView(
            "Dni przed dzisiaj zostaną oznaczone jako odmówione.",
            12f
        )
        applyFont(pastNote, 12f, 9, 13, 3)
        content.addView(
            pastNote,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(2)
            }
        )

        // Buttons
        val buttonHeight = if (compact()) dp(48) else dp(56)
        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val cancel = BwButton(this, "Anuluj").apply {
            setOnClickListener { clearOverlay() }
        }
        val confirm = BwButton(this, "Zatwierdź").apply {
            setOnClickListener {
                val selected = pickerSelected ?: return@setOnClickListener
                currentToday = LocalDate.now()
                state = NovenaEngine.startWithDate(state, selected, currentToday)
                persist()
                currentPage = 1
                clearOverlay()
                showMain()
            }
        }
        applyFont(cancel, 18f, 14, 22, 1)
        applyFont(confirm, 18f, 14, 22, 1)
        if (resources.configuration.screenWidthDp < 360) {
            buttonRow.orientation = LinearLayout.VERTICAL
            buttonRow.addView(cancel, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, buttonHeight))
            buttonRow.addView(
                confirm,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, buttonHeight).apply {
                    topMargin = dp(8)
                }
            )
        } else {
            buttonRow.addView(cancel, LinearLayout.LayoutParams(0, buttonHeight, 1f).apply { rightMargin = dp(12) })
            buttonRow.addView(confirm, LinearLayout.LayoutParams(0, buttonHeight, 1f))
        }
        content.addView(
            buttonRow,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        )

        frame.addView(content, matchParent())
        overlayRoot.addView(frame, matchParent())
    }

    // ---------------------------------------------------------------------
    // Font helpers and layout params
    // ---------------------------------------------------------------------

    private fun applyFont(
        view: TextView,
        baseSp: Float,
        minSp: Int,
        maxSp: Int,
        maxLines: Int
    ) {
        view.maxLines = maxLines
        view.applyFontMode(manualMode, state.fontScale, baseSp, minSp, maxSp)
    }

    private fun matchParent(): FrameLayout.LayoutParams =
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
}
