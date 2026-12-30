package pl.pompejan.rosary.core

import java.time.LocalDate
import java.time.format.DateTimeFormatter

object Dates {

    private val displayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    private val polishMonths = arrayOf(
        "stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca",
        "lipca", "sierpnia", "września", "października", "listopada", "grudnia"
    )

    val shortWeekdays = arrayOf("Pon", "Wt", "Śr", "Czw", "Pt", "Sob", "Ndz")

    fun format(date: LocalDate): String = date.format(displayFormatter)

    fun monthYear(date: LocalDate): String =
        "${polishMonths[date.monthValue - 1]} ${date.year}"
}
