package com.jetbrains.kmpapp.screens.schedule

import com.jetbrains.kmpapp.data.model.DemoSchedule
import com.jetbrains.kmpapp.screens.tour.MiniTour
import com.jetbrains.kmpapp.screens.tour.TourStep
import kotlinx.datetime.LocalDate

internal class SchedulePreview(val days: ScheduleDays, val date: LocalDate)

internal fun ScheduleDays.demoIfEmpty(date: LocalDate, today: LocalDate): SchedulePreview? {
    if (date in summaries) return null
    val demo = ScheduleDays(DemoSchedule.ID, DemoSchedule.lessons(today), emptySet())
    val sample = when {
        date in demo.summaries -> date
        today in demo.summaries -> today
        else -> demo.summaries.keys.min()
    }
    return SchedulePreview(demo, sample)
}

internal val scheduleTour = MiniTour(
    "schedule", "Расписание",
    TourStep("schedule.add", "Добавь расписание", "Нажми плюс и введи группу, фамилию преподавателя или номер аудитории."),
    TourStep("schedule.selector", "Смени расписание", "Нажми на название вверху и выбери другое сохранённое расписание. Если список пуст, откроется поиск."),
    TourStep("schedule.user_lesson", "Запиши свою пару", "Сначала выбери расписание. Затем здесь можно добавить занятие на один день или настроить повторы."),
    TourStep("schedule.calendar", "Выбери день", "Листай расписание вбок или нажми на дату. Цветные точки под числом показывают, какие занятия тебя ждут."),
    TourStep("schedule.day_badge", "Верни календарь", "Листай дни вбок или нажми на число, чтобы открыть календарь. Удерживай число, чтобы выбрать дату в месяце."),
    TourStep("schedule.day", "Загляни в детали", "Нажми на карточку пары, чтобы посмотреть аудиторию, добавить пометку или задачу."),
    TourStep("schedule.qr", "Сканер под рукой", "Нажми, чтобы открыть сканер. Удерживай кнопку и перетащи её туда, где удобнее."),
    TourStep("schedule.dock", "Подстрой под себя", "В «Другом» открой настройки расписания. Там можно поменять кнопки шапки и включить плавающую кнопку QR.")
)

internal val lessonTour = MiniTour(
    "lesson", "Подробности пары",
    TourStep("lesson.title", "Скопируй название", "Нажми на название предмета и выбери копирование в меню."),
    TourStep("lesson.teachers", "Посмотри другие пары", "Нажми на имя преподавателя, чтобы сразу найти его расписание. Так же работают аудитории и другие группы."),
    TourStep("lesson.notes", "Оставь пометку", "Для разового напоминания выбери «К этой паре». Пометку «К предмету» увидишь и на других занятиях."),
    TourStep("lesson.tasks", "Поставь задачу", "Запиши задание к этой паре. Его можно будет отметить выполненным прямо здесь.")
)
