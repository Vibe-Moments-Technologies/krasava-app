package com.jetbrains.kmpapp.screens.schedule

import com.jetbrains.kmpapp.data.model.DemoSchedule
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.serialization.json.Json
import kotlin.test.*

class DemoScheduleTest {
    private val today = LocalDate(2026, 12, 31)

    @Test
    fun demoIsAnExplicitLocalSearchResult() {
        for (query in listOf("демо", " ДеМо-00-00 ", "demo", "DEMO-00-00")) {
            assertTrue(DemoSchedule.matches(query))
        }
        assertFalse(DemoSchedule.matches("ДЕМО-01-00"))
        assertFalse(DemoSchedule.matches("Демографические исследования"))
        val restored = Json.decodeFromString<ScheduleTarget>(Json.encodeToString(DemoSchedule.target))
        assertTrue(restored.isLocal && restored.isDemo)
        assertFalse(restored.copy(id = -1).isDemo)
    }

    @Test
    fun previewIsSeparateAndOnlyUsedWhenTheSelectedDayHasNoVisibleLessons() {
        val preview = assertNotNull(ScheduleDays.Empty.demoIfEmpty(today, today))
        assertEquals(DemoSchedule.ID, preview.days.targetId)
        assertEquals(today, preview.date)
        assertEquals(6, preview.days.summaries.size)
        assertTrue(ScheduleDays.Empty.isEmpty)
        val lesson = DemoSchedule.lessons(today).first { it.date == today }
        val actual = ScheduleDays(1, listOf(lesson), emptySet())
        assertNull(actual.demoIfEmpty(today, today))
        val friday = LocalDate(2027, 1, 1)
        assertEquals(friday, actual.demoIfEmpty(friday, today)?.date)
        assertNotNull(ScheduleDays(1, listOf(lesson), setOf(lesson.id)).demoIfEmpty(today, today))
    }

    @Test
    fun tourFindsACardOnSundayAndOutsideTheCurrentWeek() {
        val sunday = LocalDate(2027, 1, 3)
        val preview = assertNotNull(ScheduleDays.Empty.demoIfEmpty(sunday, sunday))
        assertEquals(LocalDate(2026, 12, 28), preview.date)
        assertTrue(preview.date in preview.days.summaries)
        assertFalse(sunday in preview.days.summaries)
        val otherWeek = LocalDate(2027, 1, 10)
        assertEquals(today, ScheduleDays.Empty.demoIfEmpty(otherWeek, today)?.date)
    }

    @Test
    fun templateChangesOnlyOnMondayEvenAcrossNewYear() {
        val monday = LocalDate(2026, 12, 28)
        val week = DemoSchedule.lessons(monday)
        assertEquals((0..5).toSet(), week.map { monday.daysUntil(it.date) }.toSet())
        assertEquals(week, DemoSchedule.lessons(today))
        assertEquals(week, DemoSchedule.lessons(LocalDate(2027, 1, 3)))
        val next = DemoSchedule.lessons(LocalDate(2027, 1, 4))
        assertEquals(week.size, next.size)
        week.zip(next).forEach { (before, after) ->
            assertEquals(7, before.date.daysUntil(after.date))
            assertNotEquals(before.id, after.id)
            assertEquals(before.copy(id = after.id, date = after.date), after)
        }
    }

    @Test
    fun weekHasVariedCardsAndStableIdsAcrossMidnight() {
        val lessons = DemoSchedule.lessons(today)
        assertEquals(lessons.size, lessons.map { it.id }.distinct().size)
        assertEquals(LessonType.entries.toSet() - LessonType.USER - LessonType.OTHER, lessons.map { it.lessonType }.toSet())
        assertTrue(lessons.groupBy { it.date to it.bellNumber }.values.any { it.size > 1 })
        assertTrue(lessons.any { it.teachers.size > 1 && it.physicalClassrooms.size > 1 })
        assertTrue(lessons.any { it.isRemote && it.physicalClassrooms.isNotEmpty() })
        assertTrue(lessons.all { DemoSchedule.NAME in it.groups })
        assertEquals(lessons.filter { it.date == today },
            DemoSchedule.lessons(LocalDate(2027, 1, 1)).filter { it.date == today })
    }
}
