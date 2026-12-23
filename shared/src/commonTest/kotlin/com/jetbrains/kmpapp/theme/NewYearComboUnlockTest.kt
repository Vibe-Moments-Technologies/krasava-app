package com.jetbrains.kmpapp.theme

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NewYearComboUnlockTest {

    @Test
    fun unlocksOnEighthStepWithSameBaseTheme() {
        var progress = NewYearComboProgress()
        val sequence = listOf(
            ThemeOverlay.SAKURA,
            ThemeOverlay.NEW_YEAR,
            ThemeOverlay.SAKURA,
            ThemeOverlay.NEW_YEAR,
            ThemeOverlay.SAKURA,
            ThemeOverlay.NEW_YEAR,
            ThemeOverlay.SAKURA,
            ThemeOverlay.NEW_YEAR
        )

        val results = sequence.map { selected ->
            val (next, unlocked) = recordNewYearComboStep(progress, selected)
            progress = next
            unlocked
        }

        assertEquals(listOf(false, false, false, false, false, false, false, true), results)
        assertEquals(NewYearComboProgress(), progress)
    }

    @Test
    fun differentThemeResetsCycle() {
        var progress = NewYearComboProgress()
        val sequence = listOf(
            ThemeOverlay.SAKURA,
            ThemeOverlay.NEW_YEAR,
            ThemeOverlay.COFFEE, // сброс
            ThemeOverlay.NEW_YEAR,
            ThemeOverlay.SAKURA,
            ThemeOverlay.NEW_YEAR,
            ThemeOverlay.SAKURA,
            ThemeOverlay.NEW_YEAR
        )

        val unlocked = sequence.any { selected ->
            val (next, hit) = recordNewYearComboStep(progress, selected)
            progress = next
            hit
        }

        assertFalse(unlocked)
        assertEquals(NewYearComboProgress(ThemeOverlay.SAKURA, 4), progress)
    }

    @Test
    fun newYearWithoutBaseThemeDoesNotCount() {
        val (progress, unlocked) = recordNewYearComboStep(NewYearComboProgress(), ThemeOverlay.NEW_YEAR)
        assertFalse(unlocked)
        assertEquals(NewYearComboProgress(), progress)
    }

    @Test
    fun sameThemeTwiceStartsFreshCycle() {
        val (p1, _) = recordNewYearComboStep(NewYearComboProgress(), ThemeOverlay.SAKURA)
        val (p2, unlocked) = recordNewYearComboStep(p1, ThemeOverlay.SAKURA)
        assertFalse(unlocked)
        assertEquals(NewYearComboProgress(ThemeOverlay.SAKURA, 1), p2)
    }

    @Test
    fun canRestartAfterUnlock() {
        var progress = NewYearComboProgress()
        repeat(7) { i ->
            val selected = if (i % 2 == 0) ThemeOverlay.SAKURA else ThemeOverlay.NEW_YEAR
            progress = recordNewYearComboStep(progress, selected).first
        }
        val (afterUnlock, unlocked) = recordNewYearComboStep(progress, ThemeOverlay.NEW_YEAR)
        assertTrue(unlocked)
        assertEquals(NewYearComboProgress(), afterUnlock)
    }
}
