package com.jetbrains.kmpapp.data.model

import kotlinx.serialization.Serializable

/** Область заметки: к конкретной паре или к предмету в рамках расписания. */
enum class NoteScope {
    LESSON,
    SUBJECT
}

/**
 * Заметка, привязанная к расписанию.
 *
 * Ключ уникальности:
 *  - LESSON:  targetId + lesson.id (до 26.5.1 — дата и номер пары)
 *  - SUBJECT: targetId + subject (нормализованный: trim().lowercase())
 */
@Serializable
data class LessonNote(
    val id: String,
    val targetId: Int,
    val scope: NoteScope,
    val noteKey: String,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long
)

internal fun occurrenceKey(targetId: Int, lesson: Lesson) = "$targetId@${lesson.id}"
internal fun slotKey(targetId: Int, date: String, bellNumber: Int) = "${targetId}_${date}_$bellNumber"
internal fun subjectKey(targetId: Int, subject: String) = "${targetId}_${subject.trim().lowercase()}"

internal data class LessonAnnotations(val occurrence: LessonNote?, val subject: LessonNote?)

/** Один индекс на изменение файла, без поиска по всем пометкам для каждой карточки. */
internal class LessonNoteIndex(notes: List<LessonNote>) {
    private val byKey = notes.associateBy { it.scope to it.noteKey }

    fun forLesson(targetId: Int, lesson: Lesson) = LessonAnnotations(
        occurrence = byKey[NoteScope.LESSON to occurrenceKey(targetId, lesson)]
            ?: byKey[NoteScope.LESSON to slotKey(targetId, lesson.date.toString(), lesson.bellNumber)],
        subject = byKey[NoteScope.SUBJECT to subjectKey(targetId, lesson.subject)]
    )
}
