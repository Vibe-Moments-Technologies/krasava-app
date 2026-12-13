package com.jetbrains.kmpapp.data.presentation

import com.jetbrains.kmpapp.data.model.Lesson

/** Уведомления используют полное место проведения, включая смешанные занятия. */
internal fun Lesson.reminderText(): String = buildString {
    append("$subject в $startTime")
    if (isRemote) append(", дистанционно (СДО)")
    val rooms = physicalClassrooms.distinctLabels()
    if (rooms.isNotEmpty()) append(", ауд. ${rooms.joinToString()}")
}

/** Общие подписи для расписания и компактных представлений занятия. */
internal fun subjectAbbreviation(subject: String): String {
    val words = subject.split(' ', '-').filter { it.isNotBlank() }
    if (words.size <= 2) return subject
    return words.joinToString("") { word ->
        if (word.length > 2) word.first().uppercaseChar().toString() else word.first().toString()
    }
}

internal fun groupCountText(count: Int): String = when {
    count % 100 in 11..14 -> "$count групп"
    count % 10 == 1 -> "$count группа"
    count % 10 in 2..4 -> "$count группы"
    else -> "$count групп"
}

internal fun List<String>.distinctLabels(): List<String> =
    map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

private val campusSuffix = Regex(""" \([А-ЯЁA-Z]{1,4}-[0-9]+(?:/[0-9]+)?\)$""")

/** Убираем повтор корпуса только у однозначных «номер (корпус)» одного кампуса. */
internal fun roomSummary(rooms: List<String>): String {
    if (rooms.size <= 1) return rooms.firstOrNull().orEmpty()
    val suffix = campusSuffix.find(rooms.first())?.value
    if (suffix != null && rooms.all { it.endsWith(suffix) }) {
        return rooms.joinToString(", ") { it.removeSuffix(suffix) } + suffix
    }
    return rooms.joinToString(" · ")
}

private val personName = Regex("""[А-ЯЁA-Z][а-яёa-z-]+(?: +[А-ЯЁA-Z][а-яёa-z-]+){1,2}""")

/** Не сокращаем инициалы, должности и свободный текст из «Своей пары». */
internal fun shortTeacher(name: String): String {
    if (!personName.matches(name)) return name
    val words = name.split(' ').filter { it.isNotBlank() }
    return words.first() + " " + words.drop(1).joinToString("") { "${it.first()}." }
}
