package com.jetbrains.kmpapp.data.presentation

import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.ScheduleTargetType

private val groupCode = Regex("""([А-ЯЁA-Z]{4})-([0-9]{2})-([0-9]{2})""")

internal data class Cohort(val program: String, val year: String)

private fun cohortOf(name: String): Cohort? {
    val match = groupCode.matchEntire(name.uppercase()) ?: return null
    return Cohort(match.groupValues[1], match.groupValues[3])
}

/** Одно направление и один год. Неизвестный формат остаётся отдельной подписью. */
internal data class GroupStream(val cohort: Cohort?, val names: List<String>) {
    val label: String = if (cohort == null || names.size == 1) names.first() else {
        val numbers = names.map { it.substringAfter('-').substringBefore('-') }
        val parts = mutableListOf<String>()
        var first = 0
        while (first < numbers.size) {
            var last = first
            while (last < numbers.lastIndex && numbers[last + 1].toInt() == numbers[last].toInt() + 1) last++
            // Короткое перечисление проще сверить по номерам, длинную серию — по границам.
            if (last - first >= 3) parts.add("${numbers[first]}–${numbers[last]}")
            else parts.addAll(numbers.subList(first, last + 1))
            first = last + 1
        }
        "${cohort.program}-${parts.joinToString("/")}-${cohort.year}"
    }
}

private fun streamCountText(count: Int): String = when {
    count % 100 in 11..14 -> "$count потоков"
    count % 10 == 1 -> "$count поток"
    count % 10 in 2..4 -> "$count потока"
    else -> "$count потоков"
}

/** Один план подходит ленте и подробностям. Все коды остаются доступны при раскрытии. */
internal data class AudiencePlan(
    val streams: List<GroupStream>,
    val previewCount: Int,
    val summary: String?,
    val otherCohorts: String?,
    val mixed: Boolean,
    val first: Boolean
) {
    val hiddenGroups = streams.drop(previewCount).sumOf { it.names.size }
}

internal class LessonAudience(groups: List<String>, owner: ScheduleTarget?) {
    private val role = owner?.takeUnless { it.isLocal || it.isCombo || it.isImported }?.type
    private val names = groups.distinctLabels()
    val count = names.size
    // Считать долю своего потока можно только при наличии выбранной группы в данных.
    val selectedGroup = if (owner != null && role == ScheduleTargetType.GROUP) names.firstOrNull {
        it.equals(owner.targetTitle.trim(), true) || it.equals(owner.fullTitle.trim(), true)
    } else null
    val streams = names.groupBy { name ->
        val cohort = cohortOf(name)
        cohort to if (cohort == null) name else ""
    }.map { (key, members) ->
        GroupStream(key.first, members.sortedBy { it.uppercase() })
    }.sortedBy { selectedGroup !in it.names }

    private val known = streams.filter { it.cohort != null }
    val mixed = known.size > 1

    private fun otherCohorts(own: GroupStream): String {
        if (streams.size > 4) return "Всего ${streamCountText(streams.size)}"
        val others = streams.drop(1).mapNotNull { it.cohort }
        val sameYear = others.all { it.year == own.cohort?.year }
        return "Вместе с " + others.joinToString(", ") {
            if (sameYear) it.program else "${it.program} (набор 20${it.year})"
        }
    }

    fun plan(size: LessonCardSize): AudiencePlan? {
        if (count == 0 || (selectedGroup != null && count == 1)) return null
        if (size == LessonCardSize.COMPACT && role == ScheduleTargetType.GROUP) return null

        val teacher = role == ScheduleTargetType.TEACHER
        // Для двух потоков показываем сразу оба кода. Сводка нужна только без кодов.
        val summarize = size == LessonCardSize.NORMAL && selectedGroup != null &&
            known.size == streams.size && streams.size != 2
        if (summarize) {
            val own = streams.first()
            val total = groupCountText(count)
            return AudiencePlan(
                streams = emptyList(), previewCount = 0,
                summary = if (mixed) "$total · ${count - own.names.size} из других потоков" else total,
                otherCohorts = if (mixed) otherCohorts(own) else null,
                mixed = mixed, first = false
            )
        }

        // В расписании преподавателя коды — главный ориентир. Не прячем один последний поток.
        val budget = size.maxStreams + if (teacher) 2 else 0
        return AudiencePlan(
            streams = streams,
            previewCount = if (streams.size <= budget + 1) streams.size else budget,
            summary = null, otherCohorts = null,
            mixed = mixed, first = teacher || role == ScheduleTargetType.AUDITORIUM
        )
    }
}
