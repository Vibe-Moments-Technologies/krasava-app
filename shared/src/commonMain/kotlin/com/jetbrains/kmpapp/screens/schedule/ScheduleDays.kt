package com.jetbrains.kmpapp.screens.schedule

import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleSlot
import com.jetbrains.kmpapp.data.model.defaultBells
import com.jetbrains.kmpapp.data.model.orderedForDisplay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

data class DayLessonSummary(val lessonTypes: List<LessonType> = emptyList()) {
    val hasLessons: Boolean get() = lessonTypes.isNotEmpty()
}

/** Календарь и лента используют один порядок пар. Скрытые можно вернуть из ленты. */
internal class ScheduleDays(
    val targetId: Int?,
    lessons: List<Lesson>,
    val hiddenIds: Set<String>
) {
    private val byDate = lessons.groupBy { it.date }.mapValues { (_, day) ->
        day.orderedForDisplay(hiddenIds).groupBy { it.bellNumber }.mapValues { (number, items) ->
            ScheduleSlot.Active(number, items.first().startTime, items.first().endTime, items)
        }
    }

    val isEmpty: Boolean get() = byDate.isEmpty()

    fun hasImminentLesson(date: LocalDate, minute: Int): Boolean =
        byDate[date]?.values?.any { slot ->
            slot.lessons.any { lesson ->
                val start = com.jetbrains.kmpapp.data.model.DateUtils.parseTimeToMinutes(lesson.startTime)
                val end = com.jetbrains.kmpapp.data.model.DateUtils.parseTimeToMinutes(lesson.endTime)
                lesson.id !in hiddenIds && start != null && end != null && minute in (start - 10) until end
            }
        } == true

    val summaries = byDate.mapValues { (_, slots) ->
        DayLessonSummary(slots.values.mapNotNull { slot ->
            slot.lessons.firstOrNull { it.id !in hiddenIds }?.lessonType
        })
    }.filterValues { it.hasLessons }

    fun slots(date: LocalDate, showEmpty: Boolean): List<ScheduleSlot> {
        val active = byDate[date].orEmpty()
        if (!showEmpty || (active.isEmpty() && date.dayOfWeek == DayOfWeek.SUNDAY)) {
            return active.values.toList()
        }
        // Нестандартные звонки из импорта сохраняем вместе с сеткой вуза.
        val result = defaultBells.map { bell ->
            active[bell.number] ?: ScheduleSlot.Empty(bell.number, bell.startTime, bell.endTime)
        }
        val extra = active.values.filter { slot -> defaultBells.none { it.number == slot.bellNumber } }
        return if (extra.isEmpty()) result else (result + extra).sortedBy { it.bellNumber }
    }

    companion object {
        val Empty = ScheduleDays(null, emptyList(), emptySet())
    }
}
