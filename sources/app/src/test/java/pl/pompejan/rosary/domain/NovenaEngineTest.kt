package pl.pompejan.rosary.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.pompejan.rosary.content.ClosingPrayer
import pl.pompejan.rosary.data.FontMode
import pl.pompejan.rosary.data.NovenaState
import pl.pompejan.rosary.data.NovenaStatus
import java.time.LocalDate

class NovenaEngineTest {

    private val today: LocalDate = LocalDate.of(2026, 11, 14)
    private val allIds: Set<Int> = (1..23).toSet()

    private fun activeState(
        start: LocalDate,
        checks: Map<Int, Set<Int>> = emptyMap(),
        forced: Set<Int> = emptySet()
    ): NovenaState = NovenaState(
        status = NovenaStatus.ACTIVE,
        startDate = start,
        checksByDay = checks,
        forcedCompletedDays = forced
    )

    // Dates and progress -----------------------------------------------------

    @Test
    fun `raw day number is one on start date`() {
        assertEquals(1, NovenaEngine.rawDayNumber(today, today))
    }

    @Test
    fun `raw day number counts calendar days`() {
        assertEquals(2, NovenaEngine.rawDayNumber(today, today.plusDays(1)))
        assertEquals(54, NovenaEngine.rawDayNumber(today, today.plusDays(53)))
        assertEquals(55, NovenaEngine.rawDayNumber(today, today.plusDays(54)))
        assertEquals(0, NovenaEngine.rawDayNumber(today, today.minusDays(1)))
    }

    @Test
    fun `current day is clamped to one and fifty four`() {
        assertEquals(1, NovenaEngine.currentDay(today, today.minusDays(3)))
        assertEquals(1, NovenaEngine.currentDay(today, today))
        assertEquals(54, NovenaEngine.currentDay(today, today.plusDays(53)))
        assertEquals(54, NovenaEngine.currentDay(today, today.plusDays(80)))
    }

    @Test
    fun `end date is start plus fifty three days`() {
        assertEquals(today.plusDays(53), NovenaEngine.endDate(today))
    }

    @Test
    fun `progress is current day over fifty four`() {
        assertEquals(1f / 54f, NovenaEngine.progress(today, today), 0.00001f)
        assertEquals(27f / 54f, NovenaEngine.progress(today, today.plusDays(26)), 0.00001f)
        assertEquals(1f, NovenaEngine.progress(today, today.plusDays(53)), 0.00001f)
        assertEquals(1f, NovenaEngine.progress(today, today.plusDays(54)), 0.00001f)
    }

    @Test
    fun `end date crosses year and month boundary`() {
        val start = LocalDate.of(2026, 12, 20)
        assertEquals(LocalDate.of(2027, 2, 11), NovenaEngine.endDate(start))
    }

    @Test
    fun `day count is unaffected by daylight saving transitions`() {
        val start = LocalDate.of(2026, 3, 20)
        assertEquals(54, NovenaEngine.rawDayNumber(start, start.plusDays(53)))
        assertEquals(32, NovenaEngine.rawDayNumber(start, LocalDate.of(2026, 4, 20)))
    }

    // Completion and missed days --------------------------------------------

    @Test
    fun `no incomplete past days on the first day`() {
        assertTrue(NovenaEngine.missedPastDays(activeState(today), today).isEmpty())
    }

    @Test
    fun `fully checked yesterday is not missed`() {
        val state = activeState(today.minusDays(1), mapOf(1 to allIds))
        assertTrue(NovenaEngine.missedPastDays(state, today).isEmpty())
    }

    @Test
    fun `partially checked yesterday is missed`() {
        val state = activeState(today.minusDays(1), mapOf(1 to setOf(1, 2, 3)))
        assertEquals(listOf(1), NovenaEngine.missedPastDays(state, today))
    }

    @Test
    fun `empty checks count as missed days`() {
        val state = activeState(today.minusDays(3), mapOf(1 to allIds))
        assertEquals(listOf(2, 3), NovenaEngine.missedPastDays(state, today))
    }

    @Test
    fun `incomplete last day is missed after the novena window`() {
        val state = activeState(today.minusDays(54), forced = (1..53).toSet())
        assertEquals(listOf(54), NovenaEngine.missedPastDays(state, today))
    }

    @Test
    fun `all complete days have no missed days`() {
        val state = activeState(today.minusDays(54), forced = (1..54).toSet())
        assertTrue(NovenaEngine.missedPastDays(state, today).isEmpty())
        assertTrue(NovenaEngine.allDaysComplete(state))
    }

    @Test
    fun `forced day counts as complete`() {
        val state = activeState(today, forced = setOf(1))
        assertTrue(NovenaEngine.isDayComplete(state, 1))
        assertFalse(NovenaEngine.isDayComplete(state, 2))
    }

    @Test
    fun `all days complete is false when one day is missing`() {
        val state = activeState(today, forced = (1..53).toSet())
        assertFalse(NovenaEngine.allDaysComplete(state))
    }

    // Reconcile --------------------------------------------------------------

    @Test
    fun `reconcile not started shows start`() {
        assertEquals(ReconcileResult.Start, NovenaEngine.reconcile(NovenaState(), today))
    }

    @Test
    fun `reconcile completed shows completion`() {
        val state = NovenaState(
            status = NovenaStatus.COMPLETED,
            startDate = today.minusDays(53)
        )
        assertEquals(ReconcileResult.Completion, NovenaEngine.reconcile(state, today))
    }

    @Test
    fun `reconcile clean day shows main`() {
        val state = activeState(today)
        assertEquals(ReconcileResult.Main(1), NovenaEngine.reconcile(state, today))
    }

    @Test
    fun `reconcile missed past day shows catch up`() {
        val state = activeState(today.minusDays(2), mapOf(1 to allIds))
        assertEquals(ReconcileResult.CatchUp(listOf(2)), NovenaEngine.reconcile(state, today))
    }

    @Test
    fun `reconcile checked day before the last shows daily complete`() {
        val state = activeState(today, mapOf(1 to allIds))
        assertEquals(ReconcileResult.DailyComplete(1), NovenaEngine.reconcile(state, today))
    }

    @Test
    fun `reconcile checked day fifty four completes the novena`() {
        val state = activeState(
            today.minusDays(53),
            checks = mapOf(54 to allIds),
            forced = (1..53).toSet()
        )
        assertEquals(ReconcileResult.Completion, NovenaEngine.reconcile(state, today))
    }

    @Test
    fun `reconcile after the window with all days complete shows completion`() {
        val state = activeState(today.minusDays(54), forced = (1..54).toSet())
        assertEquals(ReconcileResult.Completion, NovenaEngine.reconcile(state, today))
    }

    @Test
    fun `reconcile after the window with last day missed shows catch up`() {
        val state = activeState(today.minusDays(54), forced = (1..53).toSet())
        assertEquals(ReconcileResult.CatchUp(listOf(54)), NovenaEngine.reconcile(state, today))
    }

    @Test
    fun `reconcile before start shows first day without missed days`() {
        val state = activeState(today.plusDays(2))
        assertEquals(ReconcileResult.Main(1), NovenaEngine.reconcile(state, today))
    }

    // Actions ----------------------------------------------------------------

    @Test
    fun `start today activates day one`() {
        val state = NovenaEngine.startToday(NovenaState(), today)
        assertEquals(NovenaStatus.ACTIVE, state.status)
        assertEquals(today, state.startDate)
        assertEquals(1, NovenaEngine.currentDay(state.startDate!!, today))
        assertTrue(state.checksByDay.isEmpty())
    }

    @Test
    fun `start with past date auto completes earlier days`() {
        val state = NovenaEngine.startWithDate(NovenaState(), today.minusDays(10), today)
        assertEquals((1..10).toSet(), state.forcedCompletedDays)
        assertEquals(11, NovenaEngine.currentDay(state.startDate!!, today))
        assertTrue(state.checksByDay.isEmpty())
    }

    @Test
    fun `start with the oldest allowed date makes today day fifty four`() {
        val state = NovenaEngine.startWithDate(NovenaState(), today.minusDays(53), today)
        assertEquals((1..53).toSet(), state.forcedCompletedDays)
        assertEquals(54, NovenaEngine.currentDay(state.startDate!!, today))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `start date older than fifty three days is rejected`() {
        NovenaEngine.startWithDate(NovenaState(), today.minusDays(54), today)
    }

    @Test
    fun `toggle adds and removes an item`() {
        val base = NovenaEngine.startToday(NovenaState(), today)
        val on = NovenaEngine.toggleItem(base, 5, today)
        assertEquals(setOf(5), on.state.checksByDay[1])
        val off = NovenaEngine.toggleItem(on.state, 5, today)
        assertEquals(emptySet<Int>(), off.state.checksByDay[1])
    }

    @Test
    fun `toggle of the last item on a normal day shows daily complete`() {
        val state = activeState(today, mapOf(1 to (1..22).toSet()))
        val result = NovenaEngine.toggleItem(state, 23, today)
        assertEquals(ToggleEffect.ShowDailyComplete, result.effect)
    }

    @Test
    fun `toggle of the last item on day fifty four completes the novena`() {
        val state = activeState(
            today.minusDays(53),
            checks = mapOf(54 to (1..22).toSet()),
            forced = (1..53).toSet()
        )
        val result = NovenaEngine.toggleItem(state, 23, today)
        assertEquals(ToggleEffect.CompleteNovena, result.effect)
    }

    @Test
    fun `toggle on a forced current day replaces forced with checks`() {
        val state = activeState(today, forced = setOf(1))
        val result = NovenaEngine.toggleItem(state, 7, today)
        assertFalse(1 in result.state.forcedCompletedDays)
        assertEquals(setOf(7), result.state.checksByDay[1])
    }

    @Test
    fun `select all on page one adds ids one to four and navigates`() {
        val state = activeState(today)
        val result = NovenaEngine.selectAllOnPage(state, 1, today)
        assertEquals(setOf(1, 2, 3, 4), result.state.checksByDay[1])
        assertTrue(result.navigateToNextPage)
        assertEquals(ToggleEffect.None, result.effect)
    }

    @Test
    fun `select all on page five adds ids twenty to twenty three and does not navigate`() {
        val state = activeState(today)
        val result = NovenaEngine.selectAllOnPage(state, 5, today)
        assertEquals(setOf(20, 21, 22, 23), result.state.checksByDay[1])
        assertFalse(result.navigateToNextPage)
    }

    @Test
    fun `select all that completes the day still navigates on pages one to four`() {
        val state = activeState(today, mapOf(1 to (1..19).toSet()))
        val result = NovenaEngine.selectAllOnPage(state, 5, today)
        assertEquals(ToggleEffect.ShowDailyComplete, result.effect)
        assertFalse(result.navigateToNextPage)
    }

    @Test
    fun `reset today clears only the current day`() {
        val start = today.minusDays(2)
        val state = activeState(
            start,
            checks = mapOf(1 to allIds, 2 to setOf(1), 3 to setOf(2)),
            forced = setOf(1)
        )
        val result = NovenaEngine.resetToday(state, today)
        assertEquals(allIds, result.checksByDay[1])
        assertEquals(setOf(1), result.checksByDay[2])
        assertFalse(3 in result.checksByDay)
        assertEquals(setOf(1), result.forcedCompletedDays)
    }

    @Test
    fun `reset today removes completion of a full current day`() {
        val state = activeState(today, mapOf(1 to allIds))
        assertTrue(NovenaEngine.isDayComplete(state, 1))
        val result = NovenaEngine.resetToday(state, today)
        assertFalse(NovenaEngine.isDayComplete(result, 1))
    }

    @Test
    fun `catch up continue marks missed days and clears partial today`() {
        val start = today.minusDays(2)
        val state = activeState(
            start,
            checks = mapOf(1 to allIds, 3 to setOf(4, 5))
        )
        val result = NovenaEngine.applyCatchUpContinue(state, listOf(2), today)
        assertTrue(2 in result.forcedCompletedDays)
        assertFalse(3 in result.checksByDay)
        assertEquals(NovenaStatus.ACTIVE, result.status)
    }

    @Test
    fun `catch up continue keeps a full current day`() {
        val start = today.minusDays(2)
        val state = activeState(
            start,
            checks = mapOf(1 to allIds, 3 to allIds)
        )
        val result = NovenaEngine.applyCatchUpContinue(state, listOf(2), today)
        assertEquals(allIds, result.checksByDay[3])
        assertEquals(NovenaStatus.ACTIVE, result.status)
    }

    @Test
    fun `catch up continue on the last day completes the novena`() {
        val state = activeState(today.minusDays(54), forced = (1..53).toSet())
        val result = NovenaEngine.applyCatchUpContinue(state, listOf(54), today)
        assertEquals(NovenaStatus.COMPLETED, result.status)
    }

    @Test
    fun `restart clears novena data but keeps font settings`() {
        val state = NovenaState(
            status = NovenaStatus.ACTIVE,
            startDate = today.minusDays(5),
            forcedCompletedDays = setOf(1, 2),
            checksByDay = mapOf(6 to setOf(1, 2, 3)),
            fontMode = FontMode.MANUAL,
            fontScale = 1.4f
        )
        val result = NovenaEngine.restartNovena(state)
        assertEquals(NovenaStatus.NOT_STARTED, result.status)
        assertEquals(null, result.startDate)
        assertTrue(result.forcedCompletedDays.isEmpty())
        assertTrue(result.checksByDay.isEmpty())
        assertEquals(FontMode.MANUAL, result.fontMode)
        assertEquals(1.4f, result.fontScale)
    }

    @Test
    fun `closing prayer alternates at day twenty eight`() {
        assertEquals(ClosingPrayer.BLAGALNA, NovenaEngine.closingPrayerFor(1))
        assertEquals(ClosingPrayer.BLAGALNA, NovenaEngine.closingPrayerFor(27))
        assertEquals(ClosingPrayer.DZIEKCZYNNA, NovenaEngine.closingPrayerFor(28))
        assertEquals(ClosingPrayer.DZIEKCZYNNA, NovenaEngine.closingPrayerFor(54))
    }

    @Test
    fun `font changes clamp to the allowed range and round to tenths`() {
        var state = NovenaState()
        state = NovenaEngine.changeFont(state, FontAction.INCREASE)
        assertEquals(FontMode.MANUAL, state.fontMode)
        assertEquals(1.1f, state.fontScale)

        state = NovenaEngine.changeFont(state, FontAction.DECREASE)
        assertEquals(1.0f, state.fontScale)

        repeat(10) { state = NovenaEngine.changeFont(state, FontAction.DECREASE) }
        assertEquals(0.8f, state.fontScale)

        repeat(20) { state = NovenaEngine.changeFont(state, FontAction.INCREASE) }
        assertEquals(1.6f, state.fontScale)

        state = NovenaEngine.changeFont(state, FontAction.AUTO)
        assertEquals(FontMode.AUTO, state.fontMode)
        assertEquals(1.6f, state.fontScale)
    }
}
