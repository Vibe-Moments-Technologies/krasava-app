package com.jetbrains.kmpapp.data.presentation

import com.jetbrains.kmpapp.data.model.COMBO_LESSON_PREFIX
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.ScheduleTargetType

enum class LessonCardSize(
    val label: String,
    internal val maxStreams: Int,
    internal val maxTeachers: Int,
    internal val maxRooms: Int
) {
    COMPACT("Компактное", maxStreams = 1, maxTeachers = 1, maxRooms = 1),
    NORMAL("Нормальное", maxStreams = 2, maxTeachers = 2, maxRooms = 2),
    EXPANDED("Расширенное", maxStreams = 4, maxTeachers = 4, maxRooms = 5)
}

/** Полные данные для подробностей. Сокращения никогда не попадают в Lesson или кеш. */
internal class LessonFacts(lesson: Lesson, owner: ScheduleTarget?) {
    val teachers = lesson.teachers.distinctLabels()
    val rooms = lesson.physicalClassrooms.distinctLabels()
    val online = lesson.isRemote
    val audience = LessonAudience(lesson.groups, owner.takeUnless { lesson.lessonType == LessonType.USER })
}

internal enum class LessonField { TEACHERS, PLACE, ONLINE }

internal data class LessonLine(val field: LessonField, val text: String, val remaining: Int = 0)

internal data class LessonPresentation(
    val title: String,
    val typeLabel: String,
    val teachers: LessonLine?,
    val places: List<LessonLine>,
    val source: String?,
    val audience: AudiencePlan?
)

/** Точка выбора контекста и объёма информации, без Compose и хранилища. */
internal data class LessonPresenter(
    val target: ScheduleTarget?,
    val size: LessonCardSize = LessonCardSize.NORMAL,
    val abbreviate: Boolean = false,
    val sources: Map<Int, ScheduleTarget> = emptyMap()
) {
    fun ownerOf(lesson: Lesson): ScheduleTarget? {
        if (target?.isCombo != true || !lesson.id.startsWith(COMBO_LESSON_PREFIX)) return target
        val id = lesson.id.removePrefix(COMBO_LESSON_PREFIX).substringBefore(':').toIntOrNull()
        return id?.let(sources::get)
    }

    fun present(lesson: Lesson): LessonPresentation {
        val owner = ownerOf(lesson)
        val facts = LessonFacts(lesson, owner)
        val role = owner?.takeUnless { it.isLocal || it.isCombo || it.isImported || lesson.lessonType == LessonType.USER }?.type
        val compact = size == LessonCardSize.COMPACT
        val expanded = size == LessonCardSize.EXPANDED
        val teachers = when {
            compact && role != ScheduleTargetType.AUDITORIUM -> emptyList()
            role == ScheduleTargetType.TEACHER -> facts.teachers.withoutOwner(owner)
            else -> facts.teachers
        }
        val teacherLine = if (teachers.isEmpty()) null else {
            val visible = teachers.take(size.maxTeachers)
            val names = if (compact || (!expanded && teachers.size > 1)) visible.map(::shortTeacher) else visible
            LessonLine(LessonField.TEACHERS, names.joinToString(if (expanded) "\n" else ", "), teachers.size - visible.size)
        }
        val places = buildList {
            // В календаре аудитории оставляем другие места проведения и онлайн-часть.
            val rooms = if (role == ScheduleTargetType.AUDITORIUM) {
                facts.rooms.filterNot { it.equals(owner.targetTitle, true) || it.equals(owner.fullTitle, true) }
            } else facts.rooms
            if (facts.online) {
                add(LessonLine(LessonField.ONLINE, if (compact) "СДО" else "Дистанционно · СДО"))
            }
            if (rooms.isNotEmpty()) {
                val visible = rooms.take(this@LessonPresenter.size.maxRooms)
                add(LessonLine(LessonField.PLACE, roomSummary(visible), rooms.size - visible.size))
            }
        }
        return LessonPresentation(
            title = if (abbreviate) subjectAbbreviation(lesson.subject) else lesson.subject,
            typeLabel = if (compact) lesson.lessonType.shortName else lesson.lessonType.displayName,
            teachers = teacherLine,
            places = places,
            source = if (target?.isCombo == true && owner != target) owner?.targetTitle else null,
            audience = facts.audience.plan(size)
        )
    }
}

/** Если совпали инициалы двух однофамильцев, оставляем обоих. */
private fun List<String>.withoutOwner(owner: ScheduleTarget): List<String> {
    val exact = singleOrNull { it.equals(owner.fullTitle.trim(), true) || it.equals(owner.targetTitle.trim(), true) }
    val short = owner.targetTitle.replace(" ", "")
    val match = exact ?: singleOrNull { shortTeacher(it).replace(" ", "").equals(short, true) }
    return if (match == null) this else filterNot { it == match }
}
