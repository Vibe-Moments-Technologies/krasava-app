package com.jetbrains.kmpapp.data.widget

import androidx.compose.ui.graphics.toArgb
import com.jetbrains.kmpapp.data.model.LessonColor
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ThemeMode
import com.jetbrains.kmpapp.theme.CoffeeDarkColors
import com.jetbrains.kmpapp.theme.CoffeeLightColors
import com.jetbrains.kmpapp.theme.CyberpunkDarkColors
import com.jetbrains.kmpapp.theme.CyberpunkLightColors
import com.jetbrains.kmpapp.theme.CyberpunkClassicLightColors
import com.jetbrains.kmpapp.theme.CyberpunkVariant
import com.jetbrains.kmpapp.theme.HalloweenDarkColors
import com.jetbrains.kmpapp.theme.NewYearDarkColors
import com.jetbrains.kmpapp.theme.NewYearLightColors
import com.jetbrains.kmpapp.theme.SakuraDarkColors
import com.jetbrains.kmpapp.theme.SakuraLightColors
import com.jetbrains.kmpapp.theme.ThemeOverlay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class WidgetThemeTest {
    @Test
    fun onlyAutomaticModeFollowsWidgetAppearance() {
        assertEquals(false, forcedWidgetDark(ThemeMode.LIGHT))
        assertEquals(true, forcedWidgetDark(ThemeMode.DARK))
        assertNull(forcedWidgetDark(ThemeMode.SYSTEM))
    }

    @Test
    fun iosLessonColorsCoverEveryTypeAndRespectCustomChoices() {
        val colors = widgetLessonColors(mapOf(LessonType.LAB to LessonColor.PINK))
        assertEquals(LessonType.entries.size, colors.size)
        assertEquals(LessonColor.PINK.light.toArgb(), colors.getValue("ЛАБ").light)
        assertEquals(LessonColor.TEAL.dark.toArgb(), colors.getValue("ЗАЧ").dark)
        assertEquals(LessonColor.YELLOW.light.toArgb(), colors.getValue("КР").light)
    }


    @Test
    fun lightAndDarkFollowThemeMode() {
        val light = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.NONE,
            systemDark = true,
            halloweenActive = false
        )
        val dark = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.DARK,
            overlay = ThemeOverlay.NONE,
            systemDark = false,
            halloweenActive = false
        )
        assertNotEquals(light.background, dark.background)
        assertNotEquals(light.primaryText, dark.primaryText)
    }

    @Test
    fun systemModeUsesSystemDarkness() {
        val light = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.SYSTEM,
            overlay = ThemeOverlay.SAKURA,
            systemDark = false,
            halloweenActive = false
        )
        val dark = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.SYSTEM,
            overlay = ThemeOverlay.SAKURA,
            systemDark = true,
            halloweenActive = false
        )
        assertEquals(SakuraLightColors.background.toArgb(), light.background)
        assertEquals(SakuraDarkColors.background.toArgb(), dark.background)
    }

    @Test
    fun overlayIsApplied() {
        val sakura = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.SAKURA,
            systemDark = false,
            halloweenActive = false
        )
        val cyberpunk = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.CYBERPUNK,
            systemDark = false,
            halloweenActive = false
        )
        assertEquals(SakuraLightColors.primary.toArgb(), sakura.accent)
        assertEquals(CyberpunkLightColors.primary.toArgb(), cyberpunk.accent)
        assertNotEquals(sakura.background, cyberpunk.background)
    }

    @Test
    fun coffeeOverlayUsesCoffeePalette() {
        val light = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.COFFEE,
            systemDark = true,
            halloweenActive = false
        )
        val dark = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.DARK,
            overlay = ThemeOverlay.COFFEE,
            systemDark = false,
            halloweenActive = false
        )
        assertEquals(CoffeeLightColors.background.toArgb(), light.background)
        assertEquals(CoffeeLightColors.primary.toArgb(), light.accent)
        assertEquals(CoffeeDarkColors.background.toArgb(), dark.background)
        assertEquals(CoffeeDarkColors.primary.toArgb(), dark.accent)
    }

    @Test
    fun halloweenUsesDarkPaletteWhenActive() {
        val colors = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.NONE,
            systemDark = false,
            halloweenActive = true
        )
        assertEquals(HalloweenDarkColors.background.toArgb(), colors.background)
        assertEquals(HalloweenDarkColors.onSurface.toArgb(), colors.subjectText)
    }

    @Test
    fun newYearUsesLightPaletteWhenActive() {
        val colors = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.NONE,
            systemDark = true,
            halloweenActive = false,
            newYearActive = true
        )
        assertEquals(NewYearLightColors.background.toArgb(), colors.background)
        assertEquals(NewYearLightColors.primary.toArgb(), colors.accent)
    }

    @Test
    fun newYearUsesDarkPaletteInDarkMode() {
        val colors = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.DARK,
            overlay = ThemeOverlay.NONE,
            systemDark = false,
            halloweenActive = false,
            newYearActive = true
        )
        assertEquals(NewYearDarkColors.background.toArgb(), colors.background)
        assertEquals(NewYearDarkColors.onSurface.toArgb(), colors.subjectText)
    }

    @Test
    fun selectedThematicThemeWinsOverInactiveSeason() {
        val sakura = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.SAKURA,
            systemDark = true,
            halloweenActive = false,
            newYearActive = false
        )
        assertEquals(SakuraLightColors.background.toArgb(), sakura.background)
        assertEquals(SakuraLightColors.primary.toArgb(), sakura.accent)
    }

    @Test
    fun darkCyberpunkIsAppliedForDarkMode() {
        val colors = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.DARK,
            overlay = ThemeOverlay.CYBERPUNK,
            systemDark = false,
            halloweenActive = false
        )
        assertEquals(CyberpunkDarkColors.primary.toArgb(), colors.accent)
        assertEquals(CyberpunkDarkColors.secondaryContainer.toArgb(), colors.badgeBackground)
    }

    @Test
    fun cyberpunkVariantChangesWidgetColors() {
        // «Старая» палитра (маджента) должна попадать и в виджет — выбор
        // варианта действует вне приложения, как и смена самой темы.
        val neon = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.CYBERPUNK,
            systemDark = false,
            halloweenActive = false,
            cyberpunkVariant = CyberpunkVariant.NEON
        )
        val classic = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.CYBERPUNK,
            systemDark = false,
            halloweenActive = false,
            cyberpunkVariant = CyberpunkVariant.CLASSIC
        )
        assertEquals(CyberpunkLightColors.primary.toArgb(), neon.accent)
        assertEquals(CyberpunkClassicLightColors.primary.toArgb(), classic.accent)
        assertNotEquals(neon.accent, classic.accent)
    }

    @Test
    fun cyberpunkVariantDefaultsToNeonForOlderCallers() {
        // Вызов без параметра (сторонний код, старый тест) не должен
        // получить случайно «старую» палитру.
        val defaulted = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.CYBERPUNK,
            systemDark = false,
            halloweenActive = false
        )
        val explicit = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.LIGHT,
            overlay = ThemeOverlay.CYBERPUNK,
            systemDark = false,
            halloweenActive = false,
            cyberpunkVariant = CyberpunkVariant.NEON
        )
        assertEquals(explicit.accent, defaulted.accent)
    }

    @Test
    fun codecRoundTripsAndIgnoresBrokenInput() {
        val colors = WidgetThemeResolver.resolve(
            themeMode = ThemeMode.DARK,
            overlay = ThemeOverlay.MATRIX,
            systemDark = false,
            halloweenActive = false
        )
        assertEquals(colors, WidgetThemeCodec.decode(WidgetThemeCodec.encode(colors)))
        assertNull(WidgetThemeCodec.decode(null))
        assertNull(WidgetThemeCodec.decode("not json"))
    }
}
