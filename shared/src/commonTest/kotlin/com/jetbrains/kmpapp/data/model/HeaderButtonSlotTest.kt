package com.jetbrains.kmpapp.data.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Выбор кнопок шапки (решение владельца): до 3 любых, включая меню.
 * В пузырьке — все НЕ выбранные доступные кнопки.
 */
class HeaderButtonSlotTest {

    private val all = listOf(
        HeaderButton.ADD,
        HeaderButton.USER_LESSON,
        HeaderButton.DAY_BADGE,
        HeaderButton.MENU
    )

    @Test
    fun defaultSelectionIsUserLessonThenAddOnlyWithoutSavedPreferences() {
        val default = listOf(HeaderButton.USER_LESSON, HeaderButton.ADD)
        assertEquals(default, HeaderButton.DEFAULT_SELECTION)
        assertEquals(RestoredHeaderButtons(default, false), HeaderButton.decodeSelection(null))
        val saved = listOf(HeaderButton.ADD, HeaderButton.MENU)
        assertEquals(RestoredHeaderButtons(saved, false), HeaderButton.decodeSelection("add,menu", "qr"))
    }

    @Test
    fun selectionRoundTripsThroughStorage() {
        val selected = listOf(HeaderButton.DAY_BADGE, HeaderButton.MENU, HeaderButton.ADD)
        val encoded = HeaderButton.encodeSelection(selected)
        assertEquals(selected, HeaderButton.decodeSelection(encoded).buttons)
    }

    @Test
    fun selectionIsLimitedToThree() {
        val encoded = HeaderButton.encodeSelection(all)
        assertEquals(3, encoded.split(',').size)
        assertEquals(3, HeaderButton.decodeSelection(encoded).buttons.size)
        assertEquals(RestoredHeaderButtons(all.take(3), false), HeaderButton.decodeSelection("$encoded,qr"))
    }

    @Test
    fun legacySingleSlotIsMigrated() {
        assertEquals(listOf(HeaderButton.ADD), HeaderButton.decodeSelection(null, "add").buttons)
        assertEquals(emptyList(), HeaderButton.decodeSelection(null, "none").buttons)
        assertEquals(RestoredHeaderButtons(emptyList(), true), HeaderButton.decodeSelection(null, "qr"))
        assertEquals(emptyList(), HeaderButton.decodeSelection(null, "не-кнопка").buttons)
    }

    @Test
    fun migratesOnlyPinnedQrOnceAndPreservesOrder() {
        val restored = HeaderButton.decodeSelection("menu, qr,menu,add")
        val buttons = listOf(HeaderButton.MENU, HeaderButton.ADD)
        assertEquals(RestoredHeaderButtons(buttons, true), restored)
        val saved = HeaderButton.encodeSelection(restored.buttons)
        assertEquals(RestoredHeaderButtons(buttons, false), HeaderButton.decodeSelection(saved, "qr"))
    }

    @Test
    fun explicitEmptyChoiceOverridesLegacyPinEvenAfterMigratingQrAlone() {
        val migrated = HeaderButton.decodeSelection("qr")
        assertEquals(RestoredHeaderButtons(emptyList(), true), migrated)
        val saved = HeaderButton.encodeSelection(migrated.buttons)
        assertEquals("none", saved)
        for (raw in listOf("", saved)) {
            assertEquals(RestoredHeaderButtons(emptyList(), false), HeaderButton.decodeSelection(raw, "qr"))
        }
    }

    @Test
    fun menuCanBeTheOnlySelectedButton() {
        val selected = normalizeHeaderSelection(listOf(HeaderButton.MENU), all)
        assertEquals(listOf(HeaderButton.MENU), selected)
    }

    @Test
    fun anyThreeButtonsCanBeSelected() {
        val selected = normalizeHeaderSelection(
            listOf(HeaderButton.ADD, HeaderButton.USER_LESSON, HeaderButton.MENU), all
        )
        assertEquals(3, selected.size)
        assertTrue(HeaderButton.MENU in selected)
    }

    @Test
    fun noButtonsCanBeSelected() {
        assertTrue(normalizeHeaderSelection(emptyList(), availableHeaderButtons(true, false)).isEmpty())
    }

    @Test
    fun collapsedCalendarStaysReachableWithoutMenuAndPlusRemainsLast() {
        val pinned = HeaderButton.DEFAULT_SELECTION
        assertEquals(listOf(HeaderButton.DAY_BADGE) + pinned, normalizeHeaderSelection(pinned, all))
        assertEquals(listOf(HeaderButton.DAY_BADGE), normalizeHeaderSelection(emptyList(), all))
        assertEquals(pinned, normalizeHeaderSelection(pinned, availableHeaderButtons(true, false)))
        assertEquals(listOf(HeaderButton.MENU), normalizeHeaderSelection(listOf(HeaderButton.MENU), all))
    }

    @Test
    fun unavailableButtonsAreRemovedButOrderKept() {
        val available = availableHeaderButtons(true, false)
        val selected = normalizeHeaderSelection(
            listOf(HeaderButton.DAY_BADGE, HeaderButton.ADD, HeaderButton.MENU), available
        )
        assertEquals(listOf(HeaderButton.ADD, HeaderButton.MENU), selected)
    }

    @Test
    fun bubbleContainsAllNotSelectedButtons() {
        val selected = listOf(HeaderButton.ADD, HeaderButton.MENU)
        assertEquals(
            listOf(HeaderButton.USER_LESSON, HeaderButton.DAY_BADGE),
            bubbleHeaderButtons(selected, all)
        )
    }

    @Test
    fun menuIsNeverShownInsideBubble() {
        assertTrue(HeaderButton.MENU !in bubbleHeaderButtons(emptyList(), all))
    }

    @Test
    fun qrIsNeverOfferedInHeaderSettingsOrOverflow() {
        assertEquals(all, HeaderButton.entries)
        assertEquals(all, availableHeaderButtons(true, true))
        val available = availableHeaderButtons(false, false)
        assertEquals(listOf(HeaderButton.ADD, HeaderButton.USER_LESSON), bubbleHeaderButtons(emptyList(), available))
    }

    @Test
    fun menuIsHiddenOnlyWhenNoActionsRemain() {
        val selected = listOf(HeaderButton.ADD, HeaderButton.USER_LESSON, HeaderButton.MENU)
        assertEquals(selected.dropLast(1), normalizeHeaderSelection(selected, availableHeaderButtons(true, false)))
        assertEquals(selected, normalizeHeaderSelection(selected, availableHeaderButtons(true, true)))
    }

    @Test
    fun userLessonIsAlwaysAvailable() {
        // Репорт владельца: «Свою пару» нельзя было добавить ни в шапку, ни в меню.
        assertTrue(HeaderButton.USER_LESSON in availableHeaderButtons(false, false))
        assertTrue(HeaderButton.USER_LESSON in availableHeaderButtons(true, false))
    }
}
