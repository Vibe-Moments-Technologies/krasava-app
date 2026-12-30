package com.jetbrains.kmpapp.theme

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeEffectTest {
    @Test
    fun newYearPaletteRespectsSnowPreferenceAndSnowAloneKeepsOtherEffects() {
        val winter = LocalDate(2026, 12, 30)
        val snow = ThemeEffect.NEW_YEAR_SNOWFALL
        assertEquals(setOf(snow), resolveThemeEffects(ThemeOverlay.NEW_YEAR, emptySet(), emptyMap(), winter))
        assertEquals(emptySet(), resolveThemeEffects(ThemeOverlay.NEW_YEAR, setOf(snow), emptyMap(), winter))
        assertEquals(
            setOf(ThemeEffect.COFFEE_GLOW, snow),
            resolveThemeEffects(ThemeOverlay.COFFEE, emptySet(), mapOf(snow to 2027), winter)
        )
    }

    @Test
    fun newYearPaletteEnablesItsDefaultEffectOnlyDuringItsSeason() {
        assertEquals(
            setOf(ThemeEffect.NEW_YEAR_SNOWFALL),
            resolveThemeEffects(ThemeOverlay.NEW_YEAR, emptySet(), emptyMap(), LocalDate(2026, 12, 23))
        )
        assertEquals(
            emptySet(),
            resolveThemeEffects(ThemeOverlay.NEW_YEAR, emptySet(), emptyMap(), LocalDate(2027, 1, 12))
        )
    }

    @Test
    fun seasonalEffectCanRunOverAnyPaletteAndEndsWithItsSeason() {
        val activation = mapOf(ThemeEffect.NEW_YEAR_SNOWFALL to 2027)
        assertEquals(
            setOf(ThemeEffect.NEW_YEAR_SNOWFALL),
            resolveThemeEffects(ThemeOverlay.MATRIX, emptySet(), activation, LocalDate(2026, 12, 23))
        )
        assertEquals(
            emptySet(),
            resolveThemeEffects(ThemeOverlay.MATRIX, emptySet(), activation, LocalDate(2027, 1, 12))
        )
        assertEquals(
            emptySet(),
            resolveThemeEffects(ThemeOverlay.MATRIX, emptySet(), activation, LocalDate(2027, 12, 23))
        )
    }

    @Test
    fun disabledEffectOverridesThemeDefaultAndSeasonalActivation() {
        assertEquals(
            emptySet(),
            resolveThemeEffects(
                ThemeOverlay.NEW_YEAR,
                setOf(ThemeEffect.NEW_YEAR_SNOWFALL),
                mapOf(ThemeEffect.NEW_YEAR_SNOWFALL to 2027),
                LocalDate(2026, 12, 23)
            )
        )
    }

    @Test
    fun persistentThemeEffectsFollowTheirPaletteAndCanBeDisabled() {
        val today = LocalDate(2027, 6, 1)
        assertEquals(
            setOf(ThemeEffect.COFFEE_GLOW),
            resolveThemeEffects(ThemeOverlay.COFFEE, emptySet(), emptyMap(), today)
        )
        assertEquals(
            emptySet(),
            resolveThemeEffects(
                ThemeOverlay.COFFEE,
                setOf(ThemeEffect.COFFEE_GLOW),
                emptyMap(),
                today
            )
        )
    }
}
