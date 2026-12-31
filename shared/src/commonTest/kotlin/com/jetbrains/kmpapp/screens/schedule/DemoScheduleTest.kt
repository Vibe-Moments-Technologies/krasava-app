package com.jetbrains.kmpapp.screens.schedule

import com.jetbrains.kmpapp.data.model.DemoSchedule
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import kotlinx.datetime.LocalDate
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
        val preview = assertNotNull(ScheduleDays.Empty.demoIfEmpty(today))
        assertEquals(DemoSchedule.ID, preview.targetId)
        assertEquals(7, preview.summaries.size)
        assertTrue(ScheduleDays.Empty.isEmpty)
        val lesson = DemoSchedule.lessons(today).first { it.date == today }
        val actual = ScheduleDays(1, listOf(lesson), emptySet())
        assertNull(actual.demoIfEmpty(today))
        assertNotNull(actual.demoIfEmpty(LocalDate(2027, 1, 1)))
        assertNotNull(ScheduleDays(1, listOf(lesson), setOf(lesson.id)).demoIfEmpty(today))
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
