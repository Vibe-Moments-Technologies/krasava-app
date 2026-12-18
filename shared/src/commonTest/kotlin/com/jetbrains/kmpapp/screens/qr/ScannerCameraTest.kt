package com.jetbrains.kmpapp.screens.qr

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScannerCameraTest {
    @Test
    fun cameraWaitsForTapAndCanRetryAfterDenial() {
        val camera = ScannerCamera()
        assertFalse(camera.requested)
        camera.start()
        assertTrue(camera.requested)
        assertFalse(camera.ready)
        camera.unavailable(CAMERA_DENIED)
        assertFalse(camera.requested)
        assertEquals(CAMERA_DENIED, camera.error)
        camera.start()
        assertNull(camera.error)
        camera.connected(4f)
        assertTrue(camera.ready)
    }

    @Test
    fun zoomFollowsPinchAndRespectsCameraLimit() {
        val camera = ScannerCamera()
        camera.start()
        camera.zoomBy(2f)
        assertEquals(1f, camera.zoom)
        camera.connected(3f)
        camera.zoomBy(2f)
        camera.zoomBy(2f)
        assertEquals(3f, camera.zoom)
        camera.zoomBy(0.5f)
        assertEquals(1.5f, camera.zoom)
        camera.zoomBy(0.1f)
        assertEquals(1f, camera.zoom)
    }

    @Test
    fun excessiveAndInvalidScaleCannotBreakZoom() {
        val camera = ScannerCamera()
        camera.start()
        camera.connected(60f)
        camera.zoomBy(10f)
        camera.zoomBy(Float.NaN)
        camera.zoomBy(0f)
        assertEquals(8f, camera.zoom)
        camera.unavailable()
        assertEquals(1f, camera.zoom)
    }
}
