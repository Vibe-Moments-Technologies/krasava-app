package com.jetbrains.kmpapp.theme

import com.jetbrains.kmpapp.data.model.DateUtils
import kotlinx.datetime.LocalDate

enum class ThemeOverlay {
    NONE,
    SAKURA,
    KAWAII,
    CYBERPUNK,
    MATRIX,
    HALLOWEEN,
    NEW_YEAR,
    COFFEE
}

internal fun ThemeOverlay.isAvailableOn(date: LocalDate): Boolean = when (this) {
    ThemeOverlay.NEW_YEAR -> DateUtils.isNewYearSeason(date)
    ThemeOverlay.HALLOWEEN -> DateUtils.isHalloweenSeason(date)
    else -> true
}

/** Отключение тумблера не должно менять уже выбранную другую тему. */
internal fun ThemeOverlay.afterManualDisable(disabled: ThemeOverlay): ThemeOverlay =
    if (this == disabled) ThemeOverlay.NONE else this

/** Автовозврат только при завершении сезона, с проверкой доступности палитры. */
internal fun themeReturnTarget(
    turningOff: ThemeOverlay,
    lastChosen: ThemeOverlay,
    unlocked: Set<ThemeOverlay>,
    revoked: Set<ThemeOverlay>
): ThemeOverlay {
    val candidate = lastChosen.afterManualDisable(turningOff)
    return if (isThemeAvailable(candidate, unlocked, revoked)) candidate else ThemeOverlay.NONE
}

/** Темы, которые открываются квестом и потому могут быть заблокированы. */
internal val QUEST_THEMES = setOf(
    ThemeOverlay.KAWAII,
    ThemeOverlay.CYBERPUNK,
    ThemeOverlay.MATRIX,
    ThemeOverlay.COFFEE
)

/**
 * Доступна ли тема сейчас: квестовые требуют разблокировки, отозванные
 * недоступны всегда. Сакура и сезонные не блокируются.
 *
 * Используется и при фильтрации сохранённой «предыдущей» темы на старте,
 * и при выборе цели возврата — правило одно на оба случая.
 */
internal fun isThemeAvailable(
    theme: ThemeOverlay,
    unlocked: Set<ThemeOverlay>,
    revoked: Set<ThemeOverlay>
): Boolean {
    if (theme == ThemeOverlay.NONE) return true
    if (theme in revoked) return false
    return theme !in QUEST_THEMES || theme in unlocked
}

/** Offers once at season start, then after 5 and 9 days if the user picks Later. */
internal fun shouldOfferSeasonalTheme(
    inSeason: Boolean,
    dismissedThisSeason: Boolean,
    active: Boolean,
    shownCount: Int,
    lastShownAtMillis: Long?,
    nowMillis: Long
): Boolean {
    if (!inSeason || dismissedThisSeason || active) return false
    val lastShown = lastShownAtMillis ?: return shownCount < 3
    if (nowMillis - lastShown > SEASONAL_PROMPT_RESET_MS) return true
    if (shownCount >= 3) return false
    val daysBeforeReminder = if (shownCount == 1) 5 else 9
    return nowMillis - lastShown >= daysBeforeReminder * 24L * 60 * 60 * 1000
}

internal const val SEASONAL_PROMPT_RESET_MS = 180L * 24 * 60 * 60 * 1000
