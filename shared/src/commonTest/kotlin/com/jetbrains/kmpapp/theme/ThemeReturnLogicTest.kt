package com.jetbrains.kmpapp.theme

import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeReturnLogicTest {
    @Test
    fun manualDisableAlwaysReturnsToStandardPalette() {
        for (theme in ThemeOverlay.entries) {
            assertEquals(ThemeOverlay.NONE, theme.afterManualDisable(theme))
        }
    }

    @Test
    fun staleSwitchCannotDisableAnotherTheme() {
        assertEquals(ThemeOverlay.COFFEE, ThemeOverlay.COFFEE.afterManualDisable(ThemeOverlay.SAKURA))
    }

    @Test
    fun seasonEndStillRestoresPreviousPalette() {
        assertEquals(ThemeOverlay.SAKURA,
            themeReturnTarget(ThemeOverlay.NEW_YEAR, ThemeOverlay.SAKURA, emptySet(), emptySet()))
    }

    @Test
    fun seasonalOfferStartsImmediatelyAndRemindsAfterFiveDays() {
        val day = 24L * 60 * 60 * 1000
        assertEquals(true, shouldOfferSeasonalTheme(true, false, false, 0, null, 0))
        assertEquals(false, shouldOfferSeasonalTheme(true, false, false, 1, 0, 4 * day))
        assertEquals(true, shouldOfferSeasonalTheme(true, false, false, 1, 0, 5 * day))
    }

    @Test
    fun seasonalOfferStopsAfterExplicitDeclineOrThreeOffers() {
        assertEquals(false, shouldOfferSeasonalTheme(true, false, true, 0, null, 0))
        assertEquals(false, shouldOfferSeasonalTheme(true, true, false, 0, null, 0))
        assertEquals(false, shouldOfferSeasonalTheme(true, false, false, 3, null, 0))
        assertEquals(false, shouldOfferSeasonalTheme(false, false, false, 0, null, 0))
    }

    @Test
    fun previousSeasonPromptLimitDoesNotBlockNextSeason() {
        val previousSeason = 365L * 24 * 60 * 60 * 1000
        assertEquals(true, shouldOfferSeasonalTheme(true, false, false, 3, 0, previousSeason))
    }
}
