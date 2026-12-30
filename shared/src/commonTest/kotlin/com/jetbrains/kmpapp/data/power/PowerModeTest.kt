package com.jetbrains.kmpapp.data.power

import com.jetbrains.kmpapp.screens.components.AppMotion
import com.jetbrains.kmpapp.screens.components.effectFrameDelta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PowerModeTest {
    @Test
    fun backgroundFreezesEffectsWithoutRemovingThem() {
        val paused = AppMotion(foreground = false)
        assertTrue(paused.showEffects)
        assertFalse(paused.effectsAllowed)
        assertFalse(paused.copy(saving = true).showEffects)
        assertFalse(paused.copy(reduceMotion = true).showEffects)
        assertEquals(16_000_000L, effectFrameDelta(10_000_000L, 26_000_000L))
        assertEquals(50_000_000L, effectFrameDelta(10_000_000L, 12_000_000_000L))
    }

    @Test
    fun newInstallAndUnknownValuesFollowTheSystem() {
        assertEquals(PowerMode.SYSTEM, PowerMode.restored(null))
        assertEquals(PowerMode.SYSTEM, PowerMode.restored("unknown"))
        for (mode in PowerMode.entries) assertEquals(mode, PowerMode.restored(mode.name))
    }

    @Test
    fun manualChoiceOverridesOnlyTheBatterySignal() {
        for (system in listOf(false, true)) {
            assertEquals(system, PowerMode.SYSTEM.saving(system))
            assertTrue(PowerMode.ALWAYS.saving(system))
            assertFalse(PowerMode.IGNORE.saving(system))
        }
        for (mode in PowerMode.entries) {
            val motion = AppMotion(saving = mode.saving(systemSaving = true))
            assertEquals(mode == PowerMode.IGNORE, motion.effectsAllowed)
            assertFalse(motion.copy(foreground = false).effectsAllowed)
            assertFalse(motion.copy(reduceMotion = true).effectsAllowed)
        }
    }
}
