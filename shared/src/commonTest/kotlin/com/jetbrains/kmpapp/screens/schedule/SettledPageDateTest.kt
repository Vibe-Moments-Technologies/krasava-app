package com.jetbrains.kmpapp.screens.schedule

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Проверяем даты в процессе свайпа и после остановки. */
class SettledPageDateTest {

    private val friday = LocalDate(2026, 11, 20) // пятница
    private val basePage = 1000

    @Test
    fun daySnapCarriesReleaseVelocityAndSettlesWithoutBounce() {
        fun motion(speed: Float) = TargetBasedAnimation(
            daySnapAnimation, Float.VectorConverter, 0f, 1000f, initialVelocity = speed
        )
        val slow = motion(0f)
        val fast = motion(3000f)
        assertTrue(fast.getValueFromNanos(16_000_000L) > slow.getValueFromNanos(16_000_000L))
        var previous = 0f
        for (time in 0L..fast.durationNanos step 16_000_000L) {
            val position = fast.getValueFromNanos(time)
            assertTrue(position in previous..1000f)
            previous = position
        }
        assertEquals(1000f, fast.getValueFromNanos(fast.durationNanos))
    }

    @Test
    fun eighthSwipeContinuesFromFridayToSaturdayBeforeFridaySettles() {
        val start = LocalDate(2026, 12, 11)
        var target = basePage + 1
        repeat(6) {
            target = requireNotNull(continuedDayTarget(target, 0.32f, 0.07f, 0f, 2001))
        }
        assertEquals(LocalDate(2026, 12, 18), dateForSchedulePage(start, basePage, target))
        target = requireNotNull(continuedDayTarget(target, 0.20f, 0.10f, 1.5f, 2001))
        assertEquals(LocalDate(2026, 12, 19), dateForSchedulePage(start, basePage, target))
    }

    @Test
    fun interruptedSwipeLeavesReversalsAndSmallMovementsToPager() {
        assertEquals(null, continuedDayTarget(1000, 0.32f, 0.30f, 2f, 2001))
        assertEquals(null, continuedDayTarget(1000, 0.32f, 0.07f, -2f, 2001))
        assertEquals(null, continuedDayTarget(1000, -0.32f, -0.07f, -2f, 2001))
        assertEquals(null, continuedDayTarget(1000, 0.32f, -0.2f, 2f, 2001))
        assertEquals(null, continuedDayTarget(2000, 0.32f, 0.07f, 2f, 2001))
    }

    @Test
    fun rapidSundayMondayReversalKeepsTheVisibleDay() {
        val sunday = LocalDate(2026, 12, 20)
        val monday = LocalDate(2026, 12, 21)
        val pages = listOf(1000, 1001, 1002, 1001, 1000, 1001, 1000)
        assertEquals(
            listOf(sunday, monday, LocalDate(2026, 12, 22), monday, sunday, monday, sunday),
            pages.map { dateForSchedulePage(sunday, basePage, it) }
        )
    }

    @Test
    fun currentFridayKeepsItsPage() {
        val date = dateForSchedulePage(friday, basePage, basePage)
        assertEquals(friday, date)
        assertEquals(DayOfWeek.FRIDAY, date.dayOfWeek)
    }

    @Test
    fun nextPageAfterFridayIsFollowingMonday() {
        // Свайп пятница → понедельник: ровно три дня вперёд.
        val date = dateForSchedulePage(friday, basePage, basePage + 3)
        assertEquals(LocalDate(2026, 11, 23), date)
        assertEquals(DayOfWeek.MONDAY, date.dayOfWeek)
    }

    @Test
    fun previousPageAfterMondayIsPreviousFriday() {
        // Обратный свайп понедельник → пятница: никаких -1/-2 вместо даты.
        val monday = LocalDate(2026, 11, 23)
        val date = dateForSchedulePage(monday, basePage + 3, basePage)
        assertEquals(LocalDate(2026, 11, 20), date)
        assertEquals(DayOfWeek.FRIDAY, date.dayOfWeek)
    }

    @Test
    fun backwardMotionGoesToPreviousWeekWithoutWrappingDayIndex() {
        // Страница назад = неделя назад; индекс дня недели не участвует.
        val date = dateForSchedulePage(friday, basePage, basePage - 7)
        assertEquals(LocalDate(2026, 11, 13), date)
        assertEquals(DayOfWeek.FRIDAY, date.dayOfWeek)
    }

    @Test
    fun monthAndYearBoundariesStayCorrect() {
        val newYear = LocalDate(2027, 1, 1)
        assertEquals(
            LocalDate(2026, 12, 31),
            dateForSchedulePage(newYear, basePage, basePage - 1)
        )
        assertEquals(
            LocalDate(2027, 1, 4),
            dateForSchedulePage(newYear, basePage, basePage + 3)
        )
    }
}
