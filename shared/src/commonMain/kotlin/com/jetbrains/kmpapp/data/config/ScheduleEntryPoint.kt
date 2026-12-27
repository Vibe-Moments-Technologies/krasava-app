package com.jetbrains.kmpapp.data.config

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Виджет и напоминание открывают расписание ради конкретной пары. */
object ScheduleEntryPoint {
    const val EXTRA_DIRECT = "ru.vibemoments.krasava.direct_schedule"
    private val direct = MutableStateFlow(false)
    internal val suppressPromos = direct.asStateFlow()

    fun fromLesson() { direct.value = true }
    internal fun leaveSchedule() { direct.value = false }
}
