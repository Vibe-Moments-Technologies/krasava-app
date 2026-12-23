package com.jetbrains.kmpapp.theme

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Новая логика тем (решение владельца):
 * Выключение темы возвращает на последнюю выбранную, а не на дефолт.
 */
class ThemeReturnLogicTest {

    // --- themeAfterDisable ---

    @Test
    fun disableReturnsToLastChosenTheme() {
        // Выбрал Кавай поверх Сакуры, выключил Кавай → вернулась Сакура.
        assertEquals(
            ThemeOverlay.SAKURA,
            themeAfterDisable(
                turningOff = ThemeOverlay.KAWAII,
                lastChosen = ThemeOverlay.SAKURA
            )
        )
    }

    @Test
    fun disableLastChosenItselfFallsToNone() {
        // Единственная выбранная тема выключена → дефолт.
        assertEquals(
            ThemeOverlay.NONE,
            themeAfterDisable(
                turningOff = ThemeOverlay.SAKURA,
                lastChosen = ThemeOverlay.SAKURA
            )
        )
    }

    @Test
    fun disableWithoutHistoryFallsToNone() {
        assertEquals(
            ThemeOverlay.NONE,
            themeAfterDisable(
                turningOff = ThemeOverlay.MATRIX,
                lastChosen = ThemeOverlay.NONE
            )
        )
    }

    @Test
    fun disableChainRemembersOnlyLatestChoice() {
        // Сакура → Киберпанк → Матрица: выключение Матрицы возвращает
        // на последнюю ВЫБРАННУЮ до неё, а не на весь стек.
        assertEquals(
            ThemeOverlay.CYBERPUNK,
            themeAfterDisable(
                turningOff = ThemeOverlay.MATRIX,
                lastChosen = ThemeOverlay.CYBERPUNK
            )
        )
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
