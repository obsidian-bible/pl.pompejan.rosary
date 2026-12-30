package pl.pompejan.rosary.domain

import pl.pompejan.rosary.content.ClosingPrayer
import pl.pompejan.rosary.content.ContentCatalog
import pl.pompejan.rosary.data.FontMode
import pl.pompejan.rosary.data.NovenaState
import pl.pompejan.rosary.data.NovenaStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.round

enum class FontAction { DECREASE, AUTO, INCREASE }

sealed class ReconcileResult {
    data object Start : ReconcileResult()
    data object Completion : ReconcileResult()
    data class CatchUp(val missedDays: List<Int>) : ReconcileResult()
    data class Main(val currentDay: Int) : ReconcileResult()
    data class DailyComplete(val currentDay: Int) : ReconcileResult()
}

sealed class ToggleEffect {
    data object None : ToggleEffect()
    data object ShowDailyComplete : ToggleEffect()
    data object CompleteNovena : ToggleEffect()
    data class CatchUp(val missedDays: List<Int>) : ToggleEffect()
}

data class ToggleResult(
    val state: NovenaState,
    val effect: ToggleEffect
)

data class SelectAllResult(
    val state: NovenaState,
    val effect: ToggleEffect,
    val navigateToNextPage: Boolean
)

/** Pure domain logic. No Android imports. */
object NovenaEngine {

    const val NOVENA_DAYS = ContentCatalog.NOVENA_DAYS
    const val ITEMS_PER_DAY = ContentCatalog.ITEMS_PER_DAY

    fun rawDayNumber(startDate: LocalDate, today: LocalDate): Int =
        ChronoUnit.DAYS.between(startDate, today).toInt() + 1

    fun currentDay(startDate: LocalDate, today: LocalDate): Int =
        rawDayNumber(startDate, today).coerceIn(1, NOVENA_DAYS)

    fun endDate(startDate: LocalDate): LocalDate =
        startDate.plusDays((NOVENA_DAYS - 1).toLong())

    fun progress(startDate: LocalDate, today: LocalDate): Float =
        currentDay(startDate, today) / NOVENA_DAYS.toFloat()

    fun isDayComplete(state: NovenaState, day: Int): Boolean =
        day in state.forcedCompletedDays ||
            state.checksByDay[day].orEmpty().count { it in 1..ITEMS_PER_DAY } == ITEMS_PER_DAY

    fun allDaysComplete(state: NovenaState): Boolean =
        (1..NOVENA_DAYS).all { isDayComplete(state, it) }

    fun checkedOn(state: NovenaState, day: Int): Set<Int> =
        state.checksByDay[day].orEmpty().filter { it in 1..ITEMS_PER_DAY }.toSet()

    fun missedPastDays(state: NovenaState, today: LocalDate): List<Int> {
        if (state.status != NovenaStatus.ACTIVE) return emptyList()
        val start = state.startDate ?: return emptyList()
        val raw = rawDayNumber(start, today)
        if (raw <= 1) return emptyList()
        val lastPastDay = minOf(raw - 1, NOVENA_DAYS)
        return (1..lastPastDay).filterNot { isDayComplete(state, it) }
    }

    fun reconcile(state: NovenaState, today: LocalDate): ReconcileResult {
        when (state.status) {
            NovenaStatus.NOT_STARTED -> return ReconcileResult.Start
            NovenaStatus.COMPLETED -> return ReconcileResult.Completion
            NovenaStatus.ACTIVE -> Unit
        }
        val start = state.startDate ?: return ReconcileResult.Start
        val raw = rawDayNumber(start, today)
        val day = raw.coerceIn(1, NOVENA_DAYS)

        if (allDaysComplete(state)) return ReconcileResult.Completion

        val missed = missedPastDays(state, today)
        if (missed.isNotEmpty()) return ReconcileResult.CatchUp(missed)

        if (checkedOn(state, day).size == ITEMS_PER_DAY) {
            return if (day == NOVENA_DAYS) {
                ReconcileResult.CatchUp(
                    (1..NOVENA_DAYS).filterNot { isDayComplete(state, it) }
                )
            } else {
                ReconcileResult.DailyComplete(day)
            }
        }

        return ReconcileResult.Main(day)
    }

    fun startToday(state: NovenaState, today: LocalDate): NovenaState =
        state.copy(
            status = NovenaStatus.ACTIVE,
            startDate = today,
            forcedCompletedDays = emptySet(),
            checksByDay = emptyMap(),
            lastOpened = today
        )

    fun startWithDate(state: NovenaState, chosen: LocalDate, today: LocalDate): NovenaState {
        val raw = rawDayNumber(chosen, today)
        require(raw in 1..NOVENA_DAYS) { "Start date must be within today-53..today" }
        val autoCompleted = (1 until raw).toSet()
        return state.copy(
            status = NovenaStatus.ACTIVE,
            startDate = chosen,
            forcedCompletedDays = autoCompleted,
            checksByDay = emptyMap(),
            lastOpened = today
        )
    }

    fun toggleItem(state: NovenaState, itemId: Int, today: LocalDate): ToggleResult {
        require(itemId in 1..ITEMS_PER_DAY) { "Item ID out of range" }
        val start = state.startDate ?: return ToggleResult(state, ToggleEffect.None)
        if (state.status != NovenaStatus.ACTIVE) return ToggleResult(state, ToggleEffect.None)

        val day = currentDay(start, today)
        val current = checkedOn(state, day).toMutableSet()
        if (!current.add(itemId)) current.remove(itemId)

        var next = state.copy(
            checksByDay = state.checksByDay + (day to current),
            lastOpened = today
        )
        next = next.copy(forcedCompletedDays = next.forcedCompletedDays - day)

        val effect = effectFor(next, day)
        return ToggleResult(next, effect)
    }

    fun selectAllOnPage(state: NovenaState, pageId: Int, today: LocalDate): SelectAllResult {
        val pageItems = ContentCatalog.itemIdsForPage(pageId)
        val start = state.startDate ?: return SelectAllResult(state, ToggleEffect.None, false)
        if (state.status != NovenaStatus.ACTIVE) {
            return SelectAllResult(state, ToggleEffect.None, pageId < ContentCatalog.PAGE_COUNT)
        }

        val day = currentDay(start, today)
        val current = checkedOn(state, day) + pageItems
        var next = state.copy(
            checksByDay = state.checksByDay + (day to current),
            lastOpened = today
        )
        next = next.copy(forcedCompletedDays = next.forcedCompletedDays - day)

        return SelectAllResult(
            state = next,
            effect = effectFor(next, day),
            navigateToNextPage = pageId < ContentCatalog.PAGE_COUNT
        )
    }

    private fun effectFor(state: NovenaState, day: Int): ToggleEffect {
        val checked = checkedOn(state, day).size
        return when {
            checked < ITEMS_PER_DAY -> ToggleEffect.None
            day == NOVENA_DAYS && allDaysComplete(state) -> ToggleEffect.CompleteNovena
            day == NOVENA_DAYS -> ToggleEffect.CatchUp(
                (1..NOVENA_DAYS).filterNot { isDayComplete(state, it) }
            )
            else -> ToggleEffect.ShowDailyComplete
        }
    }

    fun resetToday(state: NovenaState, today: LocalDate): NovenaState {
        val start = state.startDate ?: return state
        val day = currentDay(start, today)
        return state.copy(
            checksByDay = state.checksByDay - day,
            forcedCompletedDays = state.forcedCompletedDays - day,
            lastOpened = today
        )
    }

    fun applyCatchUpContinue(
        state: NovenaState,
        missedDays: List<Int>,
        today: LocalDate
    ): NovenaState {
        val start = state.startDate ?: return state
        var next = state.copy(
            forcedCompletedDays = state.forcedCompletedDays + missedDays,
            lastOpened = today
        )

        val raw = rawDayNumber(start, today)
        if (raw in 1..NOVENA_DAYS) {
            val day = raw.coerceIn(1, NOVENA_DAYS)
            val todayChecks = checkedOn(next, day)
            if (todayChecks.size in 1 until ITEMS_PER_DAY) {
                next = next.copy(checksByDay = next.checksByDay - day)
            }
        }

        return if (allDaysComplete(next)) {
            next.copy(status = NovenaStatus.COMPLETED)
        } else {
            next.copy(status = NovenaStatus.ACTIVE)
        }
    }

    fun markCompleted(state: NovenaState): NovenaState =
        state.copy(status = NovenaStatus.COMPLETED)

    fun restartNovena(state: NovenaState): NovenaState =
        NovenaState(
            schema = 1,
            status = NovenaStatus.NOT_STARTED,
            startDate = null,
            forcedCompletedDays = emptySet(),
            checksByDay = emptyMap(),
            fontMode = state.fontMode,
            fontScale = state.fontScale,
            lastOpened = null
        )

    fun closingPrayerFor(day: Int): ClosingPrayer = ContentCatalog.closingPrayerFor(day)

    fun changeFont(state: NovenaState, action: FontAction): NovenaState {
        val currentManual = state.fontScale.coerceIn(0.8f, 1.6f)
        val (mode, scale) = when (action) {
            FontAction.AUTO -> FontMode.AUTO to state.fontScale
            FontAction.DECREASE -> {
                val base = if (state.fontMode == FontMode.AUTO) 1.0f else currentManual
                FontMode.MANUAL to roundToTenth(base - 0.1f)
            }
            FontAction.INCREASE -> {
                val base = if (state.fontMode == FontMode.AUTO) 1.0f else currentManual
                FontMode.MANUAL to roundToTenth(base + 0.1f)
            }
        }
        return state.copy(fontMode = mode, fontScale = scale.coerceIn(0.8f, 1.6f))
    }

    private fun roundToTenth(value: Float): Float = round(value * 10f) / 10f
}
