package com.jetbrains.kmpapp.screens.schedule

import androidx.compose.ui.text.TextRange
import com.jetbrains.kmpapp.data.model.LessonAnnotations
import com.jetbrains.kmpapp.data.model.LessonNote
import com.jetbrains.kmpapp.data.model.NoteScope
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScheduleInputTest {
    @Test
    fun previewPrioritizesLessonAndKeepsSubjectIndicator() {
        val subject = LessonNote("id", 1, NoteScope.SUBJECT, "subject", "Тетрадь", 1, 1)
        val lesson = subject.copy(scope = NoteScope.LESSON, text = "Сдать\r\nотчёт")
        assertEquals(NotePreview("Сдать отчёт", true, true), LessonAnnotations(lesson, subject).preview())
        assertEquals(NotePreview("Сдать отчёт", true, false), LessonAnnotations(lesson, null).preview())
        assertEquals(NotePreview("Тетрадь", false, false), LessonAnnotations(lesson.copy(text = " "), subject).preview())
        assertEquals(null, LessonAnnotations(null, null).preview())
    }

    @Test
    fun changingDateAndBellPreservesCursorAndDraft() {
        val form = UserLessonForm(LocalDate(2026, 12, 16))
        form.subject.edit { append("М") }
        val changed = form.copy(date = LocalDate(2026, 12, 17), bellNumber = 2)
        assertEquals(TextRange(1), changed.subject.selection)
        changed.subject.edit { replace(selection.start, selection.end, "атанализ") }
        assertEquals("Матанализ", changed.subject.text.toString())
        changed.subject.edit { selection = TextRange(3, 5) }
        assertEquals(TextRange(3, 5), changed.copy(details = true).subject.selection)
        assertTrue(changed.isValid)
    }

    @Test
    fun noteScopesKeepIndependentSelections() {
        val note = LessonNote("id", 1, NoteScope.SUBJECT, "subject", "Тетрадь", 1, 1)
        val draft = NoteDraft(NoteScope.SUBJECT, LessonAnnotations(null, note))
        assertEquals(TextRange(7), draft.field(NoteScope.SUBJECT).selection)
        draft.field(NoteScope.SUBJECT).edit { selection = TextRange(2) }
        draft.field(NoteScope.LESSON).edit { append("Отчёт") }
        assertEquals(TextRange(2), draft.field(NoteScope.SUBJECT).selection)
        assertEquals("Тетрадь", draft.field(NoteScope.SUBJECT).text.toString())
        assertEquals("Отчёт", draft.field(NoteScope.LESSON).text.toString())
    }
}
