package pl.pompejan.rosary.data

import java.time.LocalDate

enum class NovenaStatus { NOT_STARTED, ACTIVE, COMPLETED }

enum class FontMode { AUTO, MANUAL }

/**
 * The complete persisted application state.
 *
 * [forcedCompletedDays] holds days that are considered recited without individual checkboxes
 * (auto-completed past days when a past start date is chosen, or catch-up days).
 * [checksByDay] holds real checkbox state, keyed by novena day 1..54.
 */
data class NovenaState(
    val schema: Int = 1,
    val status: NovenaStatus = NovenaStatus.NOT_STARTED,
    val startDate: LocalDate? = null,
    val forcedCompletedDays: Set<Int> = emptySet(),
    val checksByDay: Map<Int, Set<Int>> = emptyMap(),
    val fontMode: FontMode = FontMode.AUTO,
    val fontScale: Float = 1.0f,
    val lastOpened: LocalDate? = null
)
