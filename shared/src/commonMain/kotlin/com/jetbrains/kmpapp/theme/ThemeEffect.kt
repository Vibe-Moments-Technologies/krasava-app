package com.jetbrains.kmpapp.theme

import com.jetbrains.kmpapp.data.model.DateUtils
import kotlinx.datetime.LocalDate

/** Visual effects are composed over a palette and can be enabled independently. */
enum class ThemeEffect(
    val defaultThemes: Set<ThemeOverlay>,
    val isInSeason: (LocalDate) -> Boolean,
    val seasonYear: (LocalDate) -> Int,
    val seasonal: Boolean
) {
    NEW_YEAR_SNOWFALL(
        setOf(ThemeOverlay.NEW_YEAR),
        DateUtils::isNewYearSeason,
        DateUtils::newYearSeasonYear,
        seasonal = true
    ),
    HALLOWEEN_GLITCH(setOf(ThemeOverlay.HALLOWEEN), { true }, { it.year }, seasonal = false),
    COFFEE_GLOW(setOf(ThemeOverlay.COFFEE), { true }, { it.year }, seasonal = false)
}

internal fun resolveThemeEffects(
    theme: ThemeOverlay,
    disabled: Set<ThemeEffect>,
    seasonalActivationYears: Map<ThemeEffect, Int>,
    today: LocalDate
): Set<ThemeEffect> {
    return ThemeEffect.entries.filterTo(mutableSetOf()) { effect ->
        effect !in disabled && effect.isInSeason(today) && (
            theme in effect.defaultThemes ||
                (effect.seasonal && seasonalActivationYears[effect] == effect.seasonYear(today))
            )
    }
}
