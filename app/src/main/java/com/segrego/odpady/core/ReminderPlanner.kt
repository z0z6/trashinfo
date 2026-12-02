package com.segrego.odpady.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

data class ReminderRule(
    val daysBefore: Int,
    val time: LocalTime,
    val morningOf: Boolean,
    val morningTime: LocalTime
)

data class PlannedReminder(val fireAt: LocalDateTime, val pickupDate: LocalDate, val sameDay: Boolean)

/** Wylicza momenty wysłania przypomnień dla zbioru dat odbioru. */
object ReminderPlanner {

    fun plan(dates: Collection<LocalDate>, rule: ReminderRule): List<PlannedReminder> =
        dates.distinct().flatMap { d ->
            buildList {
                add(PlannedReminder(d.minusDays(rule.daysBefore.toLong()).atTime(rule.time), d, rule.daysBefore == 0))
                if (rule.morningOf && rule.daysBefore > 0) {
                    add(PlannedReminder(d.atTime(rule.morningTime), d, true))
                }
            }
        }.sortedBy { it.fireAt }

    /** Najbliższe przypomnienie ściśle po [after]. */
    fun next(dates: Collection<LocalDate>, rule: ReminderRule, after: LocalDateTime): LocalDateTime? =
        plan(dates.filter { !it.isBefore(after.toLocalDate()) }, rule)
            .firstOrNull { it.fireAt.isAfter(after) }?.fireAt

    /** Przypomnienia przypadające w przedziale (from, to]. */
    fun due(dates: Collection<LocalDate>, rule: ReminderRule, from: LocalDateTime, to: LocalDateTime): List<PlannedReminder> =
        plan(dates, rule).filter { it.fireAt.isAfter(from) && !it.fireAt.isAfter(to) }

    /** „Dziś”, „Jutro”, „Pojutrze”, „Za 5 dni”. */
    fun relativeLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String {
        val days = ChronoUnit.DAYS.between(today, date)
        return when {
            days == 0L -> "Dziś"
            days == 1L -> "Jutro"
            days == 2L -> "Pojutrze"
            days < 0L -> if (days == -1L) "Wczoraj" else "${-days} dni temu"
            else -> "Za $days dni"
        }
    }
}
