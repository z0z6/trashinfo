package com.segrego.odpady.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ReminderPlannerTest {

    private val rule = ReminderRule(2, LocalTime.of(19, 0), true, LocalTime.of(6, 15))
    private val dates = listOf(LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 18))

    @Test
    fun nextIsTwoDaysBeforeAtSeven() {
        val next = ReminderPlanner.next(dates, rule, LocalDateTime.of(2026, 12, 1, 21, 0))
        assertEquals(LocalDateTime.of(2026, 12, 7, 19, 0), next)
    }

    @Test
    fun morningOfComesAfterAdvanceReminder() {
        val next = ReminderPlanner.next(dates, rule, LocalDateTime.of(2026, 12, 7, 19, 0))
        assertEquals(LocalDateTime.of(2026, 12, 9, 6, 15), next)
    }

    @Test
    fun dueWindow() {
        val due = ReminderPlanner.due(
            dates, rule,
            LocalDateTime.of(2026, 12, 7, 18, 0), LocalDateTime.of(2026, 12, 7, 19, 1)
        )
        assertEquals(1, due.size)
        assertEquals(LocalDate.of(2026, 12, 9), due[0].pickupDate)
    }

    @Test
    fun sameDayRuleHasNoDuplicateMorning() {
        val r = ReminderRule(0, LocalTime.of(6, 0), true, LocalTime.of(6, 15))
        val plan = ReminderPlanner.plan(dates, r)
        assertEquals(2, plan.size)
        assertTrue(plan.all { it.sameDay })
    }

    @Test
    fun labels() {
        val today = LocalDate.of(2026, 12, 1)
        assertEquals("Jutro", ReminderPlanner.relativeLabel(LocalDate.of(2026, 12, 2), today))
        assertEquals("Za 8 dni", ReminderPlanner.relativeLabel(LocalDate.of(2026, 12, 9), today))
    }
}
