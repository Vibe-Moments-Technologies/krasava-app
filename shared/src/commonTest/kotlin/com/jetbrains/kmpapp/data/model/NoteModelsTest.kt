package com.jetbrains.kmpapp.data.model

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NoteModelsTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun legacyNoteWithoutGroupDeserializes() {
        val legacy = """{"id":"page-old","title":"Старый конспект","sections":[{"text":"**текст**","color":123}]}"""
        val note = json.decodeFromString<NotePage>(legacy)
        assertEquals(null, note.groupId)
        assertEquals(false, note.pinned)
        assertEquals(0L, note.updatedAt)
        assertEquals(123L, note.sections.single().color)
        assertEquals("**текст**", note.markdown)
    }

    @Test
    fun defaultGroupExists() {
        assertTrue(defaultNoteGroups().any { it.id == DEFAULT_NOTE_GROUP_ID })
        assertTrue(defaultNotePages().all { it.groupId == DEFAULT_NOTE_GROUP_ID })
    }
}
