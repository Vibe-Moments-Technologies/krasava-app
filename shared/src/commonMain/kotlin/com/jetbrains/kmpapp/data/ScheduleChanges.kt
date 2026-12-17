package com.jetbrains.kmpapp.data

import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonDiffItem
import com.jetbrains.kmpapp.data.model.LessonDiffType
import com.jetbrains.kmpapp.data.model.ScheduleDiff
import com.jetbrains.kmpapp.data.model.ScheduleTarget

internal data class PendingChanges(val baseline: List<Lesson>, val diff: ScheduleDiff)

private val order = compareBy<LessonDiffItem>({ it.date }, { it.bellNumber }, { it.subject })

internal fun Map<Int, PendingChanges>.forTarget(target: ScheduleTarget?): ScheduleDiff? {
    if (target == null) return null
    if (!target.isCombo) return get(target.id)?.diff
    val items = target.comboSourceIds.distinct().mapNotNull { get(it)?.diff }.flatMap { source ->
        source.items.map { it.copy(description = "${source.targetTitle} · ${it.description}") }
    }
    return if (items.isEmpty()) null else ScheduleDiff(target.id, target.targetTitle, items.sortedWith(order))
}

private fun List<String>.labels() = map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().joinToString().ifEmpty { "—" }

private fun changes(old: Lesson, new: Lesson) = buildList {
    fun field(title: String, before: String, after: String) {
        if (before != after) add("$title: $before → $after")
    }
    field("Время", "${old.startTime}–${old.endTime}", "${new.startTime}–${new.endTime}")
    field("Тип", old.lessonType.displayName, new.lessonType.displayName)
    field("Место", old.classrooms.labels(), new.classrooms.labels())
    field("Преподаватели", old.teachers.labels(), new.teachers.labels())
    field("Группы", old.groups.labels(), new.groups.labels())
}

internal fun computeDiff(oldLessons: List<Lesson>, newLessons: List<Lesson>, target: ScheduleTarget): ScheduleDiff? {
    fun key(lesson: Lesson) = Triple(lesson.date, lesson.bellNumber, lesson.subject.trim().lowercase())
    val old = oldLessons.groupBy(::key)
    val new = newLessons.groupBy(::key)
    val items = mutableListOf<LessonDiffItem>()
    fun record(lesson: Lesson, type: LessonDiffType, details: String = "") {
        val text = details.ifEmpty {
            listOf(lesson.lessonType.displayName, "${lesson.startTime}–${lesson.endTime}",
                lesson.classrooms.labels(), lesson.teachers.labels()).filterNot { it == "—" }.joinToString(" · ")
        }
        items += LessonDiffItem(type, lesson.date, lesson.bellNumber, lesson.subject, text)
    }

    for (slot in old.keys + new.keys) {
        val remaining = old[slot].orEmpty().toMutableList()
        // Сначала исключаем неизменные параллельные пары независимо от порядка и id фида.
        val unmatched = new[slot].orEmpty().filter { lesson ->
            val same = remaining.indexOfFirst { changes(it, lesson).isEmpty() }
            if (same >= 0) remaining.removeAt(same)
            same < 0
        }
        for (lesson in unmatched) {
            val match = remaining.firstOrNull { it.id.isNotBlank() && it.id == lesson.id }
                ?: remaining.minByOrNull { changes(it, lesson).size }
            if (match == null) record(lesson, LessonDiffType.ADDED)
            else {
                remaining.remove(match)
                record(lesson, LessonDiffType.MODIFIED, changes(match, lesson).joinToString("\n"))
            }
        }
        remaining.forEach { record(it, LessonDiffType.CANCELLED) }
    }
    return if (items.isEmpty()) null else ScheduleDiff(target.id, target.targetTitle, items.sortedWith(order))
}
