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

    private val own = streams.firstOrNull { selectedGroup in it.names }
    private val known = streams.filter { it.cohort != null }
    // Выбранный поток уже перемещён в начало списка.
    private val partner = if (own != null && streams.size == 2 && known.size == 2) streams.last() else null
    val mixed = known.size > 1

    private fun summary(compact: Boolean): String {
        val total = groupCountText(count)
        if (known.size != streams.size) return total
        if (!mixed) return if (compact || count == 1) total else "$total · один поток"
        if (compact && partner?.cohort != null && partner.cohort.year == own?.cohort?.year) {
            return "$total · ${partner.names.size} из ${partner.cohort.program}"
        }
        if (own == null || compact) return "$total · ${streamCountText(known.size)}"
        val outside = count - own.names.size
        val where = if (known.size == 2) "из другого потока" else "из других потоков"
        return "$total · $outside $where"
    }

    private fun otherCohorts(): String? {
        val ownKey = own?.cohort ?: return null
        if (!mixed || known.size != streams.size) return null
        if (partner != null) return "Вместе с ${partner.label}"
        val others = known.mapNotNull { it.cohort }.filterNot { it == ownKey }
        if (others.size > 3) return "Всего ${streamCountText(known.size)}"
        val sameYear = others.all { it.year == ownKey.year }
        return "Вместе с " + others.joinToString(", ") {
            if (sameYear) it.program else "${it.program} (набор 20${it.year})"
        }
    }

    fun plan(size: LessonCardSize): AudiencePlan? {
        if (count == 0 || (selectedGroup != null && count == 1)) return null
        val compact = size == LessonCardSize.COMPACT
        val student = selectedGroup != null
        val teacher = role == ScheduleTargetType.TEACHER
        val showCodes = !student || size == LessonCardSize.EXPANDED || known.size != streams.size
        val codes = if (showCodes) streams else emptyList()
        // В расписании преподавателя коды — главный ориентир. Не прячем один последний поток.
        val budget = size.maxStreams + if (teacher) 2 else 0
        val visible = if (codes.size <= budget + 1) codes.size else budget
        return AudiencePlan(
            streams = codes,
            previewCount = visible,
            summary = if (student || visible < codes.size) summary(compact) else null,
            otherCohorts = if (student && !compact && !showCodes) otherCohorts() else null,
            mixed = mixed,
            first = teacher || role == ScheduleTargetType.AUDITORIUM
        )
    }

    fun detailTitle(): String = summary(compact = false)
}
