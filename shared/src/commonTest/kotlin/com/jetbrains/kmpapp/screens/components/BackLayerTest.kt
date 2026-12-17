package com.jetbrains.kmpapp.screens.components

import kotlin.test.Test
import kotlin.test.assertEquals

class BackLayerTest {
    @Test
    fun dockPopsOnlyTheDeepestVisiblePage() {
        val closed = mutableListOf<String>()
        val tab = BackLayer()
        val service = BackLayer { closed += "service" }
        val folder = BackLayer { closed += "folder" }
        tab.child = service
        service.child = folder
        folder.child = BackLayer { closed += "editor" }
        tab.pop()
        assertEquals(listOf("editor"), closed)
        folder.child = null
        tab.pop()
        service.child = null
        tab.pop()
        tab.child = null
        tab.pop()
        assertEquals(listOf("editor", "folder", "service"), closed)
    }
}
