package com.jetbrains.kmpapp.screens.games

import com.jetbrains.kmpapp.theme.ThemeOverlay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.*

class CasinoTest {
    private val winning = object : Random() {
        override fun nextBits(bitCount: Int) = 0
    }

    @Test
    fun wheelIsADirectGameWithGroupAccess() {
        val wheel = GamesViewModel.Game.DAILY_WHEEL
        assertNull(wheel.parent)
        assertFalse(wheel.available(false))
        assertTrue(wheel.available(true))
        assertTrue(GamesViewModel.Game.SAPER_MENU.available(false))
        assertTrue(GamesViewModel.Game.TETRIS.available(false))
    }

    @Test
    fun dailyLimitSurvivesRestoreAndClockRollback() {
        val result = assertNotNull(spin(100L, null, emptySet(), winning))
        val restored = Json.decodeFromString<Spin>(Json.encodeToString(result))
        assertEquals(result, restored)
        assertNull(spin(0L, restored, emptySet()))
        assertNull(spin(86_400_099L, restored, emptySet()))
        assertNotNull(spin(86_400_100L, restored, emptySet()))
    }

    @Test
    fun bonusOnlyPicksFromAvailableThemes() {
        val eligible = setOf(ThemeOverlay.COFFEE)
        assertEquals(ThemeOverlay.COFFEE, spin(0L, null, eligible, winning)?.prize)
        assertNull(spin(0L, null, emptySet(), winning)?.prize)
        assertNull(spin(0L, null, eligible, Random(42))?.prize)
    }
}
