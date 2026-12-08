package com.jetbrains.kmpapp.screens.notes

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.jetbrains.kmpapp.data.model.NotePage
import com.jetbrains.kmpapp.data.model.NoteSection
import kotlin.test.Test
import kotlin.test.assertEquals

class NoteEditingTest {
    @Test
    fun searchFindsBodyWithinSubjectAndKeepsPinnedFirst() {
        val pages = listOf(
            NotePage("a", "Лекция", listOf(NoteSection("Интеграл")), "math", updatedAt = 20),
            NotePage("b", "ИНТЕГРАЛ", groupId = "math", pinned = true, updatedAt = 10),
            NotePage("c", "Интеграл", groupId = "other")
        )
        assertEquals(listOf("b", "a"), filterNotes(pages, "math", " интеграл ", false).map { it.id })
        assertEquals(listOf("b"), filterNotes(pages, null, "", true).map { it.id })
    }

    @Test
    fun boldWrapsSelectionWithoutLosingSurroundingText() {
        val result = formatNoteSelection(TextFieldValue("abc def", TextRange(4, 7)), NoteFormat.BOLD)
        assertEquals("abc **def**", result.text)
        assertEquals(TextRange(6, 9), result.selection)
    }

    @Test
    fun headingInsertsAtCurrentLineAndEmptyCodeKeepsCursorInside() {
        val heading = formatNoteSelection(TextFieldValue("first\nsecond", TextRange(9)), NoteFormat.HEADING)
        assertEquals("first\n## second", heading.text)
        val code = formatNoteSelection(TextFieldValue("", TextRange.Zero), NoteFormat.CODE)
        assertEquals("``", code.text)
        assertEquals(TextRange(1), code.selection)
    }
}
