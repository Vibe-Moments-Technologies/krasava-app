package com.jetbrains.kmpapp.screens.other

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsNavigationTest {

    private val sectionPages = listOf(
        OtherSubScreen.SCHEDULE_SETTINGS,
        OtherSubScreen.NOTIFICATION_SETTINGS,
        OtherSubScreen.APPEARANCE_SETTINGS,
        OtherSubScreen.SERVICES_SETTINGS,
        OtherSubScreen.ADVANCED_SETTINGS,
        OtherSubScreen.DATA_AND_CACHE
    )

    @Test
    fun everySectionPageIsDirectChildOfSettings() {
        assertEquals(sectionPages.toSet(), OtherSubScreen.entries.filter { it.parent() == OtherSubScreen.SETTINGS }.toSet())
    }

    @Test
    fun nestedSettingsSubpagesBelongToScheduleSettings() {
        // Согласованные исключения: палитра типов и кнопки шапки.
        assertEquals(OtherSubScreen.SCHEDULE_SETTINGS, OtherSubScreen.LESSON_COLORS.parent())
        assertEquals(OtherSubScreen.SCHEDULE_SETTINGS, OtherSubScreen.HEADER_BUTTONS.parent())
    }

    @Test
    fun oldThreeLevelPagesAreGone() {
        // Раньше: Настройки → Расписание → Отображение (4 тапа до тумблера).
        val names = OtherSubScreen.entries.map { it.name }
        listOf(
            "SCHEDULE_DISPLAY", "SCHEDULE_PROGRESS", "SCHEDULE_CALENDAR",
            "SERVICE_NOTES_SETTINGS", "DOCK_SETTINGS"
        ).forEach { obsolete ->
            assertTrue(obsolete !in names, "$obsolete должна быть удалена")
        }
    }

    @Test
    fun experimentsBelongToAdvancedAndDebugStaysSeparate() {
        assertEquals(OtherSubScreen.ADVANCED_SETTINGS, OtherSubScreen.EXPERIMENTAL_SETTINGS.parent())
        assertEquals(OtherSubScreen.ABOUT, OtherSubScreen.DEBUG_SETTINGS.parent())
        assertEquals(OtherSubScreen.DEBUG_SETTINGS, OtherSubScreen.DEBUG_MODES.parent())
        assertEquals(OtherSubScreen.DEBUG_SETTINGS, OtherSubScreen.DEBUG_INFO.parent())
        assertEquals(OtherSubScreen.DEBUG_SETTINGS, OtherSubScreen.DEBUG_TESTS.parent())
        assertEquals(OtherSubScreen.DEBUG_SETTINGS, OtherSubScreen.DEBUG_STORAGE.parent())
    }

    @Test
    fun taskSettingsOpenFromServices() {
        assertEquals(OtherSubScreen.SERVICES_SETTINGS, OtherSubScreen.TASK_SETTINGS.parent())
    }

    @Test
    fun appearanceIncludesThemesIconDockAndPower() {
        val appearance = OtherSubScreen.APPEARANCE_SETTINGS
        assertEquals(appearance, OtherSubScreen.THEMED_THEMES.parent())
        assertEquals(appearance, OtherSubScreen.ICON_PICKER.parent())
        assertEquals(appearance, OtherSubScreen.INTERFACE_SETTINGS.parent())
        assertEquals(appearance, OtherSubScreen.POWER_SETTINGS.parent())
        assertEquals(OtherSubScreen.THEMED_THEMES, OtherSubScreen.THEME_EFFECTS.parent())
    }

    @Test
    fun everyNonRootScreenHasParentAndChainEndsAtRoot() {
        // Битая карта родителей = экран без «назад» или пустая подложка.
        OtherSubScreen.entries.filter { it != OtherSubScreen.ROOT }.forEach { screen ->
            assertEquals(screen.parent()!!.depth + 1, screen.depth, screen.name)
            var current: OtherSubScreen? = screen
            val seen = mutableSetOf<OtherSubScreen>()
            while (current != null && current != OtherSubScreen.ROOT) {
                assertTrue(seen.add(current), "цикл в родителях у $screen")
                current = current.parent()
            }
            assertEquals(OtherSubScreen.ROOT, current, "цепочка $screen не доходит до корня")
        }
    }

    @Test
    fun rootHasNoParent() {
        assertNull(OtherSubScreen.ROOT.parent())
    }

    @Test
    fun notificationPageIncludesWidgetsOnlyOnAndroid() {
        // Владелец: Android — «Уведомления и виджеты», iOS — «Уведомления».
        assertEquals("Уведомления и виджеты", notificationSettingsTitle(widgetsSupported = true))
        assertEquals("Уведомления", notificationSettingsTitle(widgetsSupported = false))
    }
}
