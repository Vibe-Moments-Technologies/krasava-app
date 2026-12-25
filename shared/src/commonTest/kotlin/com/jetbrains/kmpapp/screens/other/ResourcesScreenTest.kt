package com.jetbrains.kmpapp.screens.other

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResourcesScreenTest {
    @Test
    fun onlyStudentOrganizationsAreHidden() {
        val limited = otherResourcesRoot(false)
        val full = otherResourcesRoot(true)
        val folder = full.children.filterIsInstance<ResourceFolder>()
            .single { it.title == "Студенческие организации" }
        assertTrue(folder.children.isNotEmpty())
        assertEquals(full.children.map {
            if (it == folder) folder.copy(children = emptyList()) else it
        }, limited.children)
    }
}
