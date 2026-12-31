package com.jetbrains.kmpapp.data.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

internal object DemoSchedule {
    // Local IDs are allocated from -1 downwards. Keep the built-in group outside that range.
    const val ID = -2_000_000_000
    const val NAME = "ДЕМО-00-00"
    val target = ScheduleTarget(ID, NAME, "Пример расписания на неделю", isLocal = true)

    fun matches(query: String): Boolean = when (query.trim().uppercase()) {
        "ДЕМО", "DEMO", NAME, "DEMO-00-00" -> true
        else -> false
    }

    // A rolling week with stable dates and IDs for marks, hidden lessons and screenshots.
    fun lessons(today: LocalDate): List<Lesson> = buildList {
        val own = listOf(NAME)
        val stream = own + listOf("ДЕМО-01-00", "ДЕМО-02-00")
        val mixed = stream + listOf("БИСО-01-23", "БББО-02-23")
        val anna = "Ветрова Анна Сергеевна"
        val max = "Орлов Максим Ильич"
        val elena = "Соколова Елена Андреевна"
        for (offset in -2..4) {
            val date = today.plus(DatePeriod(days = offset))
            fun addClass(
                number: Int, subject: String, type: LessonType, teacher: String, room: String,
                groups: List<String> = own, secondTeacher: String? = null, secondRoom: String? = null
            ) {
                val bell = defaultBells.first { it.number == number }
                add(Lesson("demo:$date:$number:${type.name}", subject, type,
                    listOfNotNull(teacher, secondTeacher), listOfNotNull(room, secondRoom),
                    number, bell.startTime, bell.endTime, date, groups))
            }
            when (date.dayOfWeek) {
                DayOfWeek.MONDAY, DayOfWeek.THURSDAY -> {
                    addClass(1, "Компьютерная графика", LessonType.LECTURE, anna, "А-13 (В-78)", mixed)
                    addClass(2, "Проектирование интерфейсов", LessonType.LAB, max, "249 (С-20)", own, elena, "250 (С-20)")
                    addClass(4, "Английский язык", LessonType.PRACTICE, elena, "СДО")
                    addClass(5, "Студенческий хакатон", LessonType.EVENT, max, "Актовый зал", stream)
                }
                DayOfWeek.TUESDAY, DayOfWeek.FRIDAY -> {
                    addClass(1, "Базы данных", LessonType.LECTURE, max, "А-1 (В-78)", stream)
                    addClass(2, "Программирование", LessonType.LAB, anna, "Б-204 (В-78)")
                    addClass(2, "Веб-технологии", LessonType.PRACTICE, elena, "Б-205 (В-78)")
                    addClass(3, "Методы и средства защиты информации в компьютерных сетях", LessonType.LECTURE,
                        max, "А-8 (В-78)", mixed, secondRoom = "СДО")
                    addClass(6, "Дискретная математика", LessonType.CONSULTATION, anna, "СДО")
                }
                DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY -> {
                    addClass(1, "Разработка мобильных приложений", LessonType.PRACTICE, anna, "249 (С-20)")
                    addClass(2, "Теория вероятностей", LessonType.CREDIT, max, "А-3 (В-78)", stream)
                    addClass(3, "Инженерная графика", LessonType.COURSE_WORK, elena, "СДО")
                    addClass(5, "Робототехника", LessonType.ADDITIONAL, anna, "Б-110 (В-78)")
                }
                DayOfWeek.SUNDAY -> {
                    addClass(1, "Алгоритмы и структуры данных", LessonType.EXAM, max, "А-5 (В-78)", stream, anna)
                    addClass(3, "Подготовка проекта", LessonType.INDIVIDUAL_WORK, elena, "СДО")
                }
            }
        }
    }
}
