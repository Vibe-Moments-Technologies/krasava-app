package com.jetbrains.kmpapp.screens.compare

import com.jetbrains.kmpapp.data.model.*
import kotlinx.datetime.LocalDate
import kotlin.test.*

class ComparisonTest {
    private val day = LocalDate(2026, 12, 14)
    private val targets = listOf(ScheduleTarget(1, "БИСО-02-23", ""), ScheduleTarget(2, "БББО-01-23", ""))
    private val lesson = Lesson("a", "Анализ", LessonType.LECTURE, listOf("А", "Б"), listOf("101"),
        1, "09:00", "10:30", day)

    @Test
    fun countsSlotsNotColumns() {
        val extra = lesson.copy(id = "b", subject = "Физика", bellNumber = 2, startTime = "10:40", endTime = "12:10")
        val result = buildComparison(targets, mapOf(1 to listOf(lesson, extra),
            2 to listOf(lesson.copy(teachers = listOf("Б", "А")))), day)
        assertEquals(1, result.matchesCount)
        assertEquals(1, result.differencesCount)
        assertTrue(result.days.first().rows[0].simultaneous)
        assertFalse(result.days.first().rows[1].freeForAll)
        assertTrue(result.days.first().rows[2].freeForAll)
    }

    @Test
    fun missingParticipantNeverGivesFreeWindows() {
        val result = buildComparison(targets, mapOf(1 to listOf(lesson)), day)
        assertTrue(result.missing.isNotEmpty())
        assertTrue(result.days.all { day -> day.rows.none { it.freeForAll } })
    }

    @Test
    fun longLessonBlocksNextSlotAndNonOverlappingTimesAreNotSimultaneous() {
        val result = buildComparison(targets, mapOf(1 to listOf(lesson.copy(endTime = "11:00")),
            2 to listOf(lesson.copy(startTime = "11:00", endTime = "11:20"))), day)
        assertFalse(result.days.first().rows[0].simultaneous)
        assertFalse(result.days.first().rows[1].freeForAll)
    }

    @Test
    fun marksOnlyMatchingColumnsInMixedSet() {
        val schedules = targets + ScheduleTarget(3, "101", "")
        val visible = mapOf(1 to listOf(lesson), 2 to listOf(lesson.copy(subject = "Физика")), 3 to listOf(lesson))
        val result = buildComparison(schedules, visible, day)
        val row = result.days.first().rows.first()
        assertEquals(listOf(1, null, 1), row.cells.map { it.matchGroup })
        assertTrue(row.simultaneous)
        assertEquals(setOf(ComparisonFilter.ALL, ComparisonFilter.PARTIAL, ComparisonFilter.DIFFERENT, ComparisonFilter.BUSY),
            ComparisonFilter.entries.filter { it.includes(row) }.toSet())
        assertTrue(ComparisonFilter.entries.none { it.includes(result.days.first().rows[1]) })
        assertEquals(0, result.matchesCount)
        assertEquals(1, result.differencesCount)
        val incomplete = buildComparison(schedules, visible, day, visible - 3)
        assertEquals(listOf("101"), incomplete.missing)
        assertFalse(incomplete.days.any { d -> d.rows.any { it.freeForAll } })
    }

    @Test
    fun comboChecksRemoteSourcesButAllowsEmptyPersonalSchedule() {
        val combo = ScheduleTarget(4, "Комбо", "", isLocal = true, isCombo = true, comboSourceIds = listOf(1, 2))
        val chosen = listOf(combo, targets.first())
        val cache = mapOf(1 to listOf(lesson), 4 to listOf(lesson))
        assertEquals(listOf("Комбо"), buildComparison(chosen, cache, day).missing)
        val personal = targets.last().copy(isLocal = true)
        assertTrue(buildComparison(chosen, cache, day, cache, chosen + personal).missing.isEmpty())
    }
}
