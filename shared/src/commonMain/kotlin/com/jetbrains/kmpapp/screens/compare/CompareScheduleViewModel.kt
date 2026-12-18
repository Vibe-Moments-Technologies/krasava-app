package com.jetbrains.kmpapp.screens.compare

import com.jetbrains.kmpapp.data.storage.PlatformStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetbrains.kmpapp.data.ScheduleRepository
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.defaultBells
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

data class CompareCell(
    val lessons: List<Lesson>,
    val isDifferent: Boolean,
    val matchGroup: Int? = null
) {
    val isEmpty: Boolean get() = lessons.isEmpty()
}

data class CompareRow(
    val bellNumber: Int,
    val startTime: String,
    val endTime: String,
    val cells: List<CompareCell>,
    val freeForAll: Boolean = false,
    val simultaneous: Boolean = false
)

internal enum class ComparisonFilter(val label: String, val description: String? = null) {
    ALL("Все пары"),
    DIFFERENT("Различия", "Занятия различаются или у кого-то нет пары"),
    SAME("Совпадения", "Одинаковые занятия во всех расписаниях"),
    PARTIAL("Частичные", "Одинаковые номера отмечают совпадения в строке"),
    BUSY("Все заняты", "Занятия пересекаются по времени у всех");

    fun includes(row: CompareRow): Boolean = when (this) {
        ALL -> row.cells.any { !it.isEmpty }
        DIFFERENT -> row.cells.any { it.isDifferent }
        SAME -> row.cells.isNotEmpty() && row.cells.all { !it.isEmpty && !it.isDifferent }
        PARTIAL -> row.cells.any { it.matchGroup != null }
        BUSY -> row.simultaneous
    }
}

data class CompareDay(
    val date: LocalDate,
    val rows: List<CompareRow>
)

data class ScheduleComparison(
    val targets: List<ScheduleTarget>,
    val days: List<CompareDay>,
    val differencesCount: Int,
    val matchesCount: Int,
    val missing: List<String> = emptyList()
)

class CompareScheduleViewModel(
    private val repository: ScheduleRepository,
    private val storage: PlatformStorage
) : ViewModel() {

    val savedTargets: StateFlow<List<ScheduleTarget>> = repository.savedTargets
    val cachedLessons: StateFlow<Map<Int, List<Lesson>>> = repository.displayLessonsByTarget

    private val presetKey = "compare_target_sets_v1"
    private val presets = MutableStateFlow(runCatching {
        Json.decodeFromString<List<List<Int>>>(storage.getString(presetKey) ?: "[]")
    }.getOrDefault(emptyList()))
    val savedSets = presets.asStateFlow()

    fun toggleSavedSet() {
        val ids = selectedTargets.value.map { it.id }.sorted()
        if (ids.size < 2) return
        val next = if (ids in presets.value) presets.value.filterNot { it == ids }
            else listOf(ids) + presets.value
        storage.saveString(presetKey, Json.encodeToString(next))
        presets.value = next
    }

    fun useSet(ids: List<Int>) {
        _selectedTargetIds.value = ids.filter { id -> savedTargets.value.any { it.id == id } }
    }

    private val _selectedTargetIds = MutableStateFlow<List<Int>>(emptyList())
    val selectedTargetIds: StateFlow<List<Int>> = _selectedTargetIds.asStateFlow()

    private val _selectedWeekStart = MutableStateFlow(DateUtils.getWeekDates(DateUtils.today()).first())
    val selectedWeekStart: StateFlow<LocalDate> = _selectedWeekStart.asStateFlow()

    val selectedTargets: StateFlow<List<ScheduleTarget>> = combine(
        savedTargets,
        _selectedTargetIds
    ) { targets, ids ->
        targets.filter { it.id in ids }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val comparison: StateFlow<ScheduleComparison> = combine(
        savedTargets,
        cachedLessons,
        repository.cachedLessons,
        _selectedTargetIds,
        _selectedWeekStart
    ) { targets, cache, downloaded, ids, weekStart ->
        val chosen = targets.filter { it.id in ids }
        buildComparison(chosen, cache, weekStart, downloaded, targets)
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ScheduleComparison(emptyList(), emptyList(), 0, 0)
    )

    init {
        val targets = repository.savedTargets.value
        if (targets.isNotEmpty()) {
            val known = targets.map { it.id }
            _selectedTargetIds.value = presets.value.firstOrNull { known.containsAll(it) } ?: known.take(2)
        }
    }

    fun toggleTarget(targetId: Int) {
        _selectedTargetIds.update { ids ->
            if (targetId in ids) ids - targetId else ids + targetId
        }
    }

    fun nextWeek() {
        _selectedWeekStart.value = _selectedWeekStart.value.plus(DatePeriod(days = 7))
    }

    fun previousWeek() {
        _selectedWeekStart.value = _selectedWeekStart.value.minus(DatePeriod(days = 7))
    }

    fun goToCurrentWeek() {
        _selectedWeekStart.value = DateUtils.getWeekDates(DateUtils.today()).first()
    }

    fun refreshAll() {
        for (target in selectedTargets.value) {
            repository.refreshTarget(target)
        }
    }

}

internal fun buildComparison(
    targets: List<ScheduleTarget>,
    cache: Map<Int, List<Lesson>>,
    weekStart: LocalDate,
    downloaded: Map<Int, List<Lesson>> = cache,
    allTargets: List<ScheduleTarget> = targets
): ScheduleComparison {
    if (targets.isEmpty()) return ScheduleComparison(targets, emptyList(), 0, 0)

    val weekDates = DateUtils.getWeekDates(weekStart)
    val groupedByDay = targets.map { target ->
        (cache[target.id] ?: emptyList()).filter { it.date in weekDates }
    }

    // Нет данных за неделю — нельзя делать вывод, что участник свободен.
    val localIds = allTargets.filter { it.isLocal && !it.isCombo }.map { it.id }.toSet()
    val missing = targets.filter { target ->
        val sources = if (target.isCombo) target.comboSourceIds else listOf(target.id)
        sources.any { id -> id !in localIds && downloaded[id].orEmpty().none { it.date in weekDates } }
    }.map { it.targetTitle }
    val days = mutableListOf<CompareDay>()
    var differencesCount = 0
    var matchesCount = 0

    for (date in weekDates) {
        val bellsByTarget = groupedByDay.map { lessonsForTarget ->
            lessonsForTarget.filter { it.date == date }.groupBy { it.bellNumber }
        }

        val slots = defaultBells.map { it.number }
        val rows = (slots + bellsByTarget.flatMap { it.keys }).distinct().sorted().map { bell ->
            val lessons = bellsByTarget.map { it[bell].orEmpty().sortedBy { lesson -> lesson.subject } }
            val signatures = lessons.map(::cellSignature)
            val occupied = signatures.any { it != null }
            val different = occupied && signatures.distinct().size > 1
            if (different) differencesCount++ else if (occupied) matchesCount++
            val shared = if (different) signatures.filterNotNull().groupingBy { it }.eachCount()
                .filterValues { it > 1 }.keys.toList() else emptyList()
            val cells = lessons.mapIndexed { index, group ->
                val number = shared.indexOf(signatures[index])
                CompareCell(group, different, if (number >= 0) number + 1 else null)
            }
            val slot = defaultBells.find { it.number == bell }
            val sample = lessons.firstOrNull { it.isNotEmpty() }?.first()
            val free = !occupied && targets.size >= 2 && missing.isEmpty() && slot != null &&
                bellsByTarget.none { schedule -> schedule.values.any { group ->
                    group.any { overlaps(it, slot.startTime, slot.endTime) }
                } }
            CompareRow(bell, slot?.startTime ?: sample?.startTime.orEmpty(),
                slot?.endTime ?: sample?.endTime.orEmpty(), cells, free,
                simultaneous = simultaneous(lessons))
        }
        days += CompareDay(date, rows)
    }

    return ScheduleComparison(targets, days, differencesCount, matchesCount, missing)
}

private fun cellSignature(lessons: List<Lesson>): String? {
    if (lessons.isEmpty()) return null
    return lessons.map { lesson ->
        val teachers = lesson.teachers.map { it.trim().lowercase() }.sorted()
        val classrooms = lesson.classrooms.map { it.trim().lowercase() }.sorted()
        buildString {
            append(lesson.subject.trim().lowercase())
            append('|')
            append(lesson.lessonType.name)
            append('|')
            append(teachers.joinToString(","))
            append('|')
            append(classrooms.joinToString(","))
            append('|')
            append(lesson.startTime)
            append('-')
            append(lesson.endTime)
        }
    }.sorted().joinToString("||")
}

private fun overlaps(lesson: Lesson, start: String, end: String): Boolean {
    val from = DateUtils.parseTimeToMinutes(lesson.startTime) ?: return false
    val to = DateUtils.parseTimeToMinutes(lesson.endTime) ?: return false
    val slotEnd = DateUtils.parseTimeToMinutes(end) ?: return false
    val slotStart = DateUtils.parseTimeToMinutes(start) ?: return false
    return from < slotEnd && to > slotStart
}

// Общий отрезок начинается на старте хотя бы одного занятия.
private fun simultaneous(lessons: List<List<Lesson>>): Boolean {
    if (lessons.size < 2 || lessons.any { it.isEmpty() }) return false
    val ranges = lessons.map { group ->
        group.mapNotNull { lesson ->
            val start = DateUtils.parseTimeToMinutes(lesson.startTime) ?: return@mapNotNull null
            val end = DateUtils.parseTimeToMinutes(lesson.endTime) ?: return@mapNotNull null
            start until end
        }
    }
    return ranges.flatten().any { slot -> ranges.all { group -> group.any { slot.first in it } } }
}
