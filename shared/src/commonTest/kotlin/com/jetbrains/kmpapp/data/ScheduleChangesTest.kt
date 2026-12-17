package com.jetbrains.kmpapp.data

import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonDiffType
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleChangesTest {
    private val group = ScheduleTarget(1, "БИСО-02-23", "")
    private val lesson = Lesson("a", "Математика", LessonType.LECTURE, listOf("А", "Б"),
        listOf("101"), 1, "09:00", "10:30", LocalDate(2026, 12, 17))
    private val parallel = lesson.copy(id = "b", classrooms = listOf("201"))

    @Test
    fun orderAndFeedIdsDoNotCreateChanges() {
        assertNull(computeDiff(listOf(lesson, parallel),
            listOf(parallel, lesson.copy(id = "c", teachers = listOf("Б", "А"))), group))
    }

    @Test
    fun addedAndRemovedParallelLessonsAreCounted() {
        val both = listOf(lesson, parallel)
        assertEquals(LessonDiffType.ADDED, computeDiff(listOf(lesson), both, group)!!.items.single().type)
        assertEquals(LessonDiffType.CANCELLED, computeDiff(both, listOf(lesson), group)!!.items.single().type)
    }

    @Test
    fun onlyChangedParallelLessonIsReported() {
        val changed = parallel.copy(endTime = "10:40", groups = listOf("БИСО-01-23"), lessonType = LessonType.LAB)
        val item = computeDiff(listOf(lesson, parallel), listOf(changed, lesson), group)!!.items.single()
        assertEquals(LessonDiffType.MODIFIED, item.type)
        assertTrue("10:40" in item.description && "БИСО-01-23" in item.description && "Тип" in item.description)
    }

    @Test
    fun separateTargetsAndComboSources() {
        val diff = computeDiff(listOf(lesson), listOf(parallel), group)!!
        val pending = mapOf(group.id to PendingChanges(listOf(lesson), diff))
        assertNull(pending.forTarget(group.copy(id = 2)))
        assertEquals(diff, pending.forTarget(group))
        val combo = group.copy(id = -1, isCombo = true, comboSourceIds = listOf(1, 2))
        val combined = pending.forTarget(combo)!!
        assertEquals(combo.id, combined.targetId)
        assertTrue(combined.items.single().description.startsWith(group.targetTitle))
    }
}
