package com.jetbrains.kmpapp.screens.schedule

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Проверяем даты в процессе свайпа и после остановки. */
class SettledPageDateTest {

    private val friday = LocalDate(2026, 11, 20) // пятница
    private val basePage = 1000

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
