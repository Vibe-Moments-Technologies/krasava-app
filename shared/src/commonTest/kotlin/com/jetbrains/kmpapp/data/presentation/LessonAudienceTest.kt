package com.jetbrains.kmpapp.data.presentation

import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.ScheduleTargetType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonAudienceTest {
    private val group = ScheduleTarget(1, "БИСО-02-23", "БИСО-02-23")
    private val teacher = ScheduleTarget(2, "Иванов И. И.", "Иванов Иван Иванович", ScheduleTargetType.TEACHER.id)
    private val normal = LessonCardSize.NORMAL

    @Test
    fun sameLessonHasDifferentPriorities() {
        val groups = listOf("БИСО-02-23", "БИСО-03-23", "БИСО-01-23", " бисо-02-23 ")
        val student = LessonAudience(groups, group)
        assertEquals("3 группы", student.plan(normal)?.summary)
        assertTrue(student.plan(normal)!!.streams.isEmpty())
        val staff = LessonAudience(groups, teacher).plan(normal)!!
        assertTrue(staff.first)
        assertEquals("БИСО-01/02/03-23", staff.streams.single().label)
        assertEquals(staff.streams, student.plan(LessonCardSize.EXPANDED)?.streams)
        assertNull(student.plan(LessonCardSize.EXPANDED)?.summary)
    }

    @Test
    fun compactStudentKeepsBothLocationsAndTeacherKeepsGroups() {
        val lesson = Lesson(
            id = "lecture", subject = "Математика", lessonType = LessonType.LECTURE,
            teachers = listOf(teacher.fullTitle, "Петров Пётр Иванович"),
            classrooms = listOf("249 (С-20)", "СДО"), bellNumber = 1,
            startTime = "09:00", endTime = "10:30", date = LocalDate(2026, 12, 14),
            groups = listOf(group.targetTitle, "БИСО-01-23")
        )
        val compact = LessonPresenter(group, LessonCardSize.COMPACT)
        val student = compact.present(lesson)
        assertNull(student.teachers)
        assertNull(student.audience)
        assertEquals(listOf("СДО", "249 (С-20)"), student.places.map { it.text })
        assertEquals("ЛК", student.typeLabel)
        val staff = compact.copy(target = teacher).present(lesson)
        assertEquals("БИСО-01/02-23", staff.audience?.streams?.single()?.label)
        assertNull(staff.teachers)
        val room = ScheduleTarget(3, "249 (С-20)", "249 (С-20)", ScheduleTargetType.AUDITORIUM.id)
        val roomCard = compact.copy(target = room).present(lesson)
        assertEquals("Иванов И.И.", roomCard.teachers?.text)
        assertEquals(listOf("СДО"), roomCard.places.map { it.text })
        assertEquals(2, LessonFacts(lesson, group).teachers.size)
    }

    @Test
    fun jointLessonShowsTheOtherGroupsFromEitherSide() {
        val groups = listOf("БИСО-02-23", "БББО-03-23", "БИСО-01-23", "БББО-01-23", "БИСО-03-23")
        val biso = LessonAudience(groups, group)
        assertNull(biso.plan(LessonCardSize.COMPACT))
        assertNull(biso.plan(normal)?.summary)
        assertEquals(listOf("БИСО-01/02/03-23", "БББО-01/03-23"), biso.plan(normal)!!.streams.map { it.label })
        val bbbo = LessonAudience(groups, ScheduleTarget(3, "БББО-01-23", "БББО-01-23"))
        assertEquals(listOf("БББО-01/03-23", "БИСО-01/02/03-23"), bbbo.plan(normal)!!.streams.map { it.label })
        val staff = LessonAudience(groups, teacher).plan(normal)!!
        assertEquals(listOf("БИСО-01/02/03-23", "БББО-01/03-23"), staff.streams.map { it.label })
        assertEquals(0, staff.hiddenGroups)
    }

    @Test
    fun differentIntakesKeepTheYear() {
        val audience = LessonAudience(listOf("БИСО-02-23", "БИСО-01-24"), group)
        assertEquals(listOf("БИСО-02-23", "БИСО-01-24"), audience.plan(normal)!!.streams.map { it.label })
    }

    @Test
    fun compareIntakeAndProgramAndKeepSelectedCohortFirst() {
        val groups = listOf("БИСО-02-24", "БСБО-01-23", "БИСО-02-23", "БИСО-01-23")
        val audience = LessonAudience(groups, group)
        assertEquals("4 группы · 2 из других потоков", audience.plan(normal)?.summary)
        assertNull(audience.plan(LessonCardSize.COMPACT))
        assertEquals("БИСО-01/02-23", audience.streams.first().label)
        assertEquals(3, LessonAudience(groups, teacher).plan(normal)?.previewCount)
    }

    @Test
    fun rangesDoNotFillGaps() {
        val groups = listOf("01", "02", "03", "04", "06", "08").map { "БИСО-$it-23" }
        assertEquals("БИСО-01–04/06/08-23", LessonAudience(groups, teacher).streams.single().label)
    }

    @Test
    fun uncertainMembershipDoesNotImplyAnotherCohort() {
        assertNull(LessonAudience(listOf(group.targetTitle), group).plan(normal))
        val unknown = LessonAudience(listOf(group.targetTitle, "Подгруппа А"), group).plan(normal)!!
        assertNull(unknown.summary)
        assertEquals("Подгруппа А", unknown.streams.last().label)
        val absent = LessonAudience(listOf("БСБО-01-23"), group).plan(normal)!!
        assertNull(absent.summary)
        assertEquals("БСБО-01-23", absent.streams.single().label)
    }

    @Test
    fun disclosureCountsGroupsRatherThanCohorts() {
        val groups = (20..25).map { "БИСО-01-$it" } + "БИСО-02-25"
        val plan = LessonAudience(groups, teacher).plan(normal)!!
        assertEquals(4, plan.previewCount)
        assertEquals(3, plan.hiddenGroups)
        assertNull(plan.summary)
    }
}
