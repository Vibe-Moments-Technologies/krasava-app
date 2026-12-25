package com.jetbrains.kmpapp.screens.tasks

import com.jetbrains.kmpapp.data.TaskBackup
import com.jetbrains.kmpapp.data.model.*
import kotlinx.datetime.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.*

class TaskPlannerTest {
    private val today = LocalDate(2026, 12, 18)
    private val task = StudyTask("1", title = "Лаба", dueDateIso = today.toString())

    @Test
    fun automaticSubjectDefaults() {
        assertEquals("МА", subjectCode("  Математический   анализ  "))
        assertEquals("ФИЗ", subjectCode("Физика"))
        assertEquals("АБВГ", subjectCode("А Б В Г Д"))
        assertEquals(4, SubjectImportance.entries.map { it.accentHex }.distinct().size)
        val old = Json.decodeFromString<Subject>("""{"id":"s","name":"Анализ","shortCode":"А","colorHex":"#123456"}""")
        assertEquals("#123456", old.colorHex)
        assertEquals(SubjectImportance.MEDIUM.accentHex, old.importance.accentHex)
    }

    @Test
    fun deadlinesAndPriorities() {
        val tasks = listOf(task, task.copy(id = "2", dueDateIso = null),
            task.copy(id = "3", dueDateIso = "2026-12-17"),
            task.copy(id = "4", priority = TaskPriority.HIGH),
            task.copy(id = "5", dueDateIso = "2026-12-19"),
            task.copy(id = "6", status = TaskStatus.COMPLETED))
        fun ids(mode: TaskView) = planTasks(tasks, mode, today).map { it.id }
        assertEquals(tasks.toSet(), planTasks(tasks, TaskView.ALL, today).toSet())
        assertEquals(listOf("3", "4", "1", "5", "2"), ids(TaskView.ACTIVE))
        assertEquals(listOf("4", "1"), ids(TaskView.TODAY))
        assertEquals(listOf("5"), ids(TaskView.FUTURE))
        assertEquals(listOf("3"), ids(TaskView.LATE))
        assertEquals(listOf("6"), ids(TaskView.DONE))
    }

    @Test
    fun legacyAndLinkedTasks() {
        val old = Json.decodeFromString<StudyTask>("""{"id":"old","title":"Зачёт"}""")
        assertNull(old.lesson)
        assertNull(old.noteId)
        val linked = task.copy(lesson = TaskLessonRef(7, "id", today.toString(), 2), noteId = "note",
            subtasks = listOf(Subtask("step", "Отчёт", true)))
        assertEquals(linked, Json.decodeFromString<StudyTask>(Json.encodeToString(linked)))
    }

    @Test
    fun backupPreservesLocalEditsAndRejectsBrokenReferences() {
        val subject = Subject("s", "Физика", "Ф")
        val backup = TaskBackup(listOf(subject), listOf(task.copy(subjectId = "s")))
        val copy = Json.decodeFromString<TaskBackup>(Json.encodeToString(backup)).checked()
        val local = backup.copy(tasks = listOf(task.copy(subjectId = "s", title = "Изменено")))
        assertEquals(local, local.merge(copy).merge(copy))
        assertEquals(backup, TaskBackup(emptyList(), emptyList()).merge(copy))
        val invalidDate = task.copy(subjectId = "s", lesson = TaskLessonRef(1, "lesson", "bad", 1))
        assertFails { copy.copy(tasks = listOf(invalidDate)).checked() }
        val invalidStep = task.copy(subjectId = "s", subtasks = listOf(Subtask("", "Шаг")))
        assertFails { copy.copy(tasks = listOf(invalidStep)).checked() }
        assertFails { copy.copy(version = 2).checked() }
        assertFails { copy.copy(subjects = emptyList()).checked() }
        assertFails { copy.copy(tasks = copy.tasks + copy.tasks).checked() }
    }
}
