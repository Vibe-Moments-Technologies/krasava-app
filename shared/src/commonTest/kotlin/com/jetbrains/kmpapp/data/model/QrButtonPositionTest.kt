package com.jetbrains.kmpapp.data.model

import kotlin.test.Test
import kotlin.test.assertEquals

class QrButtonPositionTest {
    @Test
    fun positionIsRelativeToAvailableSpaceAndClamped() {
        val moved = QrButtonPosition().move(-150f, -150f, 200, 600)
        assertEquals(QrButtonPosition(0.25f, 0.75f), moved)
        assertEquals(moved, QrButtonPosition.restore(moved.encode()))
        assertEquals(moved, moved.move(100f, 100f, 0, 0))
        assertEquals(QrButtonPosition(1f, 0f), moved.move(500f, -900f, 600, 200))
    }

    @Test
    fun invalidPositionReturnsToBottomRight() {
        for (raw in listOf(null, "", "0", "0,1,1", "NaN,0", "1,Infinity", "0,-1", "2,1")) {
            assertEquals(QrButtonPosition(1f, 1f), QrButtonPosition.restore(raw), raw)
        }
    }
}
