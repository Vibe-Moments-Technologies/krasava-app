package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.tour.MiniTour
import com.jetbrains.kmpapp.screens.tour.TourStep

internal object OtherTours {
    val home = MiniTour(
        "other.home", "Другое",
        TourStep("other.resources", "Открой сервисы вуза", "Здесь есть ссылки на личный кабинет, СДО и другие ресурсы МИРЭА."),
        TourStep("other.schedules", "Собери свои расписания", "Добавь группу, преподавателя или аудиторию. Здесь же можно объединить несколько расписаний."),
        TourStep("other.settings", "Настрой приложение", "Выбери тему, измени нижнюю панель или включи напоминания о парах.")
    )
    val schedules = MiniTour(
        "other.schedules", "Мои расписания",
        TourStep("schedules.add", "Добавь расписание", "Через плюс можно найти расписание, создать пустое, соединить несколько или открыть ссылку."),
        TourStep("schedules.sort", "Измени порядок", "Отсортируй список по названию или выбери «Сначала новые», чтобы найти последнее расписание.")
    )
}
