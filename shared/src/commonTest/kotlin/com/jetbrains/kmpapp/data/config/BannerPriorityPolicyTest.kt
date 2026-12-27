package com.jetbrains.kmpapp.data.config

import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.screens.schedule.ScheduleDays
import kotlinx.datetime.LocalDate
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.Test
import kotlin.test.assertEquals

class BannerPriorityPolicyTest {
    private val now = 100L * BannerStackCooldownMs
    private val cards = (1..3).map { Banner("$it", "<b>$it</b>", "https://example.com/$it", id = "id$it",
        priority = true, compact = BannerCompact("$it")) }

    private fun choose(history: BannerPriorityHistory = BannerPriorityHistory(), vpn: Boolean = false,
        launchCount: Int = 2, fresh: Boolean = true, interacted: Boolean = false) =
        choosePriorityBanners(cards, history, now, vpn, true, launchCount, true, false, fresh, interacted)

    @Test
    fun limitsStackAndAppliesVisitAndFeedGates() {
        assertEquals(1, choose().size)
        assertEquals(2, choose(vpn = true).size)
        assertEquals(0, choose(launchCount = 1).size)
        assertEquals(0, choose(fresh = false).size)
        assertEquals(0, choose(interacted = true).size)
    }

    @Test
    fun appliesSevenDayIdPauseAndTwentyFourHourStackPause() {
        assertEquals(0, choose(BannerPriorityHistory(lastStackAt = now - BannerStackCooldownMs + 1)).size)
        assertEquals(listOf("id2"), choose(BannerPriorityHistory(shownAt = mapOf("id1" to now - BannerIdCooldownMs + 1)))
            .map { it.id })
        assertEquals(listOf("id2"), choose(BannerPriorityHistory(shownAt = mapOf("id1" to now + 1))).map { it.id })
    }

    @Test
    fun cooldownExpiresButOpenedCardStaysOut() {
        val history = recordBannerSeen(BannerPriorityHistory(), "id1", now - BannerIdCooldownMs)
        assertEquals(cards.first(), choose(history).single())
        assertEquals(cards[1], choose(recordBannerOpened(history, "id1")).single())
        val many = (1..80).fold(history) { h, i -> recordBannerSeen(h, "id$i", now + i) }
        assertEquals(64, many.shownAt.size)
        assertTrue("id80" in many.shownAt)
    }

    @Test
    fun onlyVisibleLessonsBlockFromTenMinutesBeforeUntilEnd() {
        val date = LocalDate(2026, 12, 21)
        val lesson = Lesson("a", "Test", LessonType.LECTURE, emptyList(), emptyList(), 1, "09:00", "10:30", date)
        val days = ScheduleDays(1, listOf(lesson), emptySet())
        assertFalse(days.hasImminentLesson(date, 529))
        assertTrue(days.hasImminentLesson(date, 530))
        assertTrue(days.hasImminentLesson(date, 629))
        assertFalse(days.hasImminentLesson(date, 630))
        assertFalse(ScheduleDays(1, listOf(lesson), setOf("a")).hasImminentLesson(date, 540))
    }
}
