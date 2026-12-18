package com.jetbrains.kmpapp.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class SubjectImportance(
    val displayName: String,
    val order: Int
) {
    CRITICAL("Критичный", 0),
    HIGH("Высокий", 1),
    MEDIUM("Средний", 2),
    LOW("Обычный", 3);
}

@Serializable
enum class AssessmentType(
    val displayName: String
) {
    EXAM("Экзамен"),
    TEST("Зачет"),
    DIFF_TEST("Диф. зачет"),
    COURSE_WORK("Курсовая"),
    CREDIT("Практика");
}

internal val SubjectImportance.accentHex: String
    get() = when (this) {
        SubjectImportance.CRITICAL -> "#EF4444"
        SubjectImportance.HIGH -> "#F97316"
        SubjectImportance.MEDIUM -> "#EAB308"
        SubjectImportance.LOW -> "#22C55E"
    }

internal fun subjectCode(name: String): String {
    val words = name.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
    return if (words.size > 1) words.take(4).joinToString("") { it.take(1) }.uppercase()
        else name.trim().take(3).uppercase()
}

@Serializable
data class Subject(
    val id: String,
    val name: String,
    val shortCode: String,
    val colorHex: String = SubjectImportance.MEDIUM.accentHex,
    val importance: SubjectImportance = SubjectImportance.MEDIUM,
    val assessmentType: AssessmentType = AssessmentType.EXAM,
    val teacherName: String = "",
    val roomOrLink: String = "",
    val notes: String = ""
)

@Serializable
enum class TaskPriority(
    val displayName: String,
    val order: Int
) {
    CRITICAL("Критичный", 0),
    HIGH("Высокий", 1),
    MEDIUM("Средний", 2),
    LOW("Низкий", 3);
}

@Serializable
enum class TaskCategory(
    val displayName: String
) {
    LAB("Лабораторная"),
    PRACTICE("Практика"),
    HOMEWORK("Домашнее задание"),
    TERM_PROJECT("Курсовая работа"),
    SEMINAR("Семинар / Доклад"),
    TEST_PREP("Подготовка к зачету"),
    CUSTOM("Другое");
}

@Serializable
enum class TaskStatus(
    val displayName: String
) {
    PENDING("Не начато"),
    IN_PROGRESS("В процессе"),
    SUBMITTED("На проверке"),
    COMPLETED("Завершено"),
    NEEDS_FIX("Требует доработки");

    val isFinished: Boolean
        get() = this == COMPLETED
}

@Serializable
data class Subtask(
    val id: String,
    val title: String,
    val isCompleted: Boolean = false
)

@Serializable
data class TaskLessonRef(val targetId: Int, val lessonId: String, val dateIso: String, val bell: Int)

@Serializable
data class StudyTask(
    val id: String,
    val subjectId: String = "",
    val subjectTitle: String = "",
    val title: String,
    val taskDescription: String = "",
    val category: TaskCategory = TaskCategory.LAB,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val status: TaskStatus = TaskStatus.PENDING,
    val subtasks: List<Subtask> = emptyList(),
    val dueDateIso: String? = null,
    val pointsEarned: Double? = null,
    val maxPoints: Double? = null,
    val createdAtIso: String = "",
    val lesson: TaskLessonRef? = null,
    val noteId: String? = null
) {
    val completionRatio: Double
        get() {
            if (status == TaskStatus.COMPLETED) return 1.0
            if (subtasks.isEmpty()) {
                return when (status) {
                    TaskStatus.IN_PROGRESS -> 0.5
                    TaskStatus.SUBMITTED -> 0.8
                    TaskStatus.NEEDS_FIX -> 0.3
                    TaskStatus.PENDING -> 0.0
                    TaskStatus.COMPLETED -> 1.0
                }
            }
            val completed = subtasks.count { it.isCompleted }
            return completed.toDouble() / subtasks.size
        }

    val progressPercentage: Int
        get() = (completionRatio * 100).toInt()
}
