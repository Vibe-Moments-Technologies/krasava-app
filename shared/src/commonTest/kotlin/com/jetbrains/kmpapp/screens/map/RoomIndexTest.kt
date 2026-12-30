package com.jetbrains.kmpapp.screens.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoomIndexTest {
    @Test
    fun campusAndFloorComeFromPlanNotFirstDigit() {
        assertEquals(2, RoomIndex.find("249 (C–20)").single().floor)
        assertEquals(1, RoomIndex.find("111/2 (С-20)").single().floor)
        assertEquals(0, RoomIndex.find("Л‑026а (В-86)").single().floor)
        assertEquals(0, RoomIndex.find("Г-103-1 (В-78)").single().floor)
        assertEquals(1, RoomIndex.find("Б-101.1 (МП-1)").single().floor)
    }

    @Test
    fun chooseCampusAndShowEveryLabelOnTheSelectedFloor() {
        assertEquals(setOf("v-78", "mp-1"), RoomIndex.find("А-113").map { it.campus.id }.toSet())
        assertEquals("v-78", RoomIndex.find("a113 (B-78)").single().campus.id)
        assertEquals(2, RoomIndex.find("А-200 (МП-1)").single().labelIndices.distinct().size)
    }

    @Test
    fun noMisleadingFallback() {
        for (room in listOf("", "СДО", "249 (В-78)", "249 (СГ-22)", "КПП1", "А-9999", "2", "249/")) {
            assertTrue(RoomIndex.find(room).isEmpty(), room)
        }
    }

    @Test
    fun plansIncludeBasementAndCoverTheCampusCatalog() {
        val floors = FLOOR_LABELS.lines().map { it.split('|', limit = 3) }
        assertEquals(
            CAMPUSES.flatMap { campus -> campus.floors.map { campus.id to it } }.toSet(),
            floors.map { it[0] to it[1].toInt() }.toSet()
        )
    }
}
