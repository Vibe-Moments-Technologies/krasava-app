package com.jetbrains.kmpapp.screens.tour

import androidx.compose.ui.geometry.Rect
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleSlot
import com.jetbrains.kmpapp.screens.other.OtherTours
import com.jetbrains.kmpapp.screens.schedule.firstShownLesson
import com.jetbrains.kmpapp.screens.schedule.lessonTour
import com.jetbrains.kmpapp.screens.schedule.scheduleTour
import com.jetbrains.kmpapp.screens.services.ServiceTours
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MiniTourTest {
    @Test
    fun lessonStepSkipsGapsHiddenLessonsAndCardsOutsideTheViewport() {
        val gap = ScheduleSlot.Empty(1, "09:00", "10:30")
        val lesson = Lesson("a", "Test", LessonType.LECTURE, emptyList(), emptyList(), 2,
            "10:40", "12:10", LocalDate(2026, 12, 21))
        val card = ScheduleSlot.Active(2, lesson.startTime, lesson.endTime, listOf(lesson))
        val parallel = card.copy(lessons = listOf(lesson, lesson.copy(id = "b")))
        val hidden = setOf("a")
        assertNull(listOf(gap).firstShownLesson(emptySet()) { true })
        assertNull(listOf(gap, card).firstShownLesson(hidden) { true })
        assertNull(listOf(card).firstShownLesson(emptySet()) { false })
        assertEquals(card, listOf(gap, card).firstShownLesson(emptySet()) { true })
        assertEquals(parallel, listOf(parallel).firstShownLesson(hidden) { true })
    }

    @Test
    fun disablingKeepsHistoryAndResetPreservesTheSwitch() {
        assertEquals(TourPreferences(), TourPreferences.decode(null))
        val legacy = TourPreferences.decode("schedule,other.settings")
        assertEquals(TourPreferences(true, setOf("schedule", "other.settings")), legacy)
        val off = TourPreferences.decode(legacy.copy(enabled = false).encode())
        assertEquals(legacy, off.copy(enabled = true))
        val reset = TourPreferences.decode(off.copy(seen = emptySet()).encode())
        assertEquals(TourPreferences(enabled = false), reset)
        assertEquals(TourPreferences(), TourPreferences.decode(reset.copy(enabled = true).encode()))
    }

    @Test
    fun tourIdsAreDistinctAndStableAcrossEntryPoints() {
        val tours = listOf(scheduleTour, lessonTour, OtherTours.home, OtherTours.schedules) +
            with(ServiceTours) {
                listOf(services, rooms, map, qr, compare, results, tasks, subject, notes, editor, news, post,
                    games, mines, field, tetris, wheel)
            }
        assertEquals(tours.size, tours.distinctBy { it.id }.size)
        for (tour in tours) {
            assertTrue(tour.id.isNotBlank() && ',' !in tour.id && tour.title.isNotBlank())
            assertTrue(tour.steps.size >= 2, tour.id)
            assertEquals(tour.steps.size, tour.steps.distinctBy { it.target }.size, tour.id)
            assertTrue(tour.steps.all { it.title.isNotBlank() && it.text.isNotBlank() }, tour.id)
        }
    }

    @Test
    fun roomsGuideCoversTheFiltersInOrder() {
        assertEquals(listOf("rooms.date", "rooms.campus", "rooms.bell", "rooms.search"),
            ServiceTours.rooms.steps.map { it.target })
    }

    @Test
    fun onlyMountedButtonsAreShownInGuideOrder() {
        val visible = setOf("schedule.dock", "schedule.selector", "schedule.add")
        assertEquals(listOf("schedule.add", "schedule.selector", "schedule.dock"),
            scheduleTour.available(visible).map { it.target })
        assertTrue(scheduleTour.available(emptySet()).isEmpty())
    }

    @Test
    fun shortWindowOnlyShowsAnArrowWhenTheCardFitsBesideItsTarget() {
        val safe = Rect(0f, 20f, 310f, 300f)
        assertNull(tourFocus(Rect(100f, 140f, 160f, 180f), safe, 4f, minSpace = 162f))
        assertEquals(Rect(96f, 20f, 164f, 64f),
            tourFocus(Rect(100f, 20f, 160f, 60f), safe, 4f, minSpace = 162f))
    }

    @Test
    fun spotlightRespectsInsetsAndLeavesSpaceForTheCard() {
        val safe = Rect(0f, 20f, 360f, 700f)
        assertNull(tourFocus(Rect.Zero, safe, 4f))
        assertNull(tourFocus(Rect(20f, 820f, 30f, 870f), safe, 4f))
        assertEquals(Rect(312f, 20f, 360f, 68f), tourFocus(Rect(316f, 20f, 356f, 64f), safe, 4f))
        val focus = requireNotNull(tourFocus(Rect(0f, 160f, 360f, 740f), safe, 4f))
        assertTrue(focus.height < safe.height / 2)
        assertEquals(safe.bottom, focus.bottom)
    }
}
