package com.jetbrains.kmpapp.data.storage

import com.jetbrains.kmpapp.data.model.ScheduleTarget
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScheduleRecoveryTest {
    private val key = "krasava_saved_targets"
    private val values = mutableMapOf<String, String>()
    @Test
    fun damagedEntryDoesNotHideValidSchedulesOrLoseTheOriginal() {
        val raw = """[{"id":7,"targetTitle":"A","fullTitle":"A"},{"id":8}]"""
        values[key] = raw
        val restored = readScheduleTargets(Json, values::get, values::set) { assertTrue(it) }
        assertEquals(listOf(7), restored.map { it.id })
        assertEquals(raw, values[key + "_recovery"])
        assertEquals(raw, values[key])
        values[key] = "["
        var blocked = false
        assertTrue(readScheduleTargets(Json, values::get, values::set) { blocked = !it }.isEmpty())
        assertTrue(blocked)
        assertEquals(raw, values[key + "_recovery"])
    }

    @Test
    fun firstLaunchAndEmptyListDoNotTriggerRecovery() {
        for (raw in listOf(null, "[]")) {
            if (raw != null) values[key] = raw
            assertTrue(readScheduleTargets(Json, values::get, values::set) { error("unexpected recovery") }.isEmpty())
            assertFalse(values.containsKey(key + "_recovery"))
        }
    }

    @Test
    fun creationAndImportSkipOrphanedLessonsHiddenIdsAndNotes() {
        assertEquals(-5, availableLocalId(listOf(ScheduleTarget(-4, "A", "A", isLocal = true)),
            listOf(-3), setOf("1:-1"), setOf("1:-2")))
    }
}
