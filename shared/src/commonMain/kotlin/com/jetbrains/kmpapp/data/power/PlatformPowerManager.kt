package com.jetbrains.kmpapp.data.power

import kotlinx.coroutines.flow.StateFlow

expect class PlatformPowerManager() {
    val isLowPowerMode: StateFlow<Boolean>
    val reduceMotion: StateFlow<Boolean>
    val screenReader: StateFlow<Boolean>
    val isAppInForeground: StateFlow<Boolean>
}

internal enum class PowerMode(val title: String) {
    SYSTEM("Как в системе"),
    ALWAYS("Экономить всегда"),
    IGNORE("Не менять поведение");

    fun saving(systemSaving: Boolean) = when (this) {
        SYSTEM -> systemSaving
        ALWAYS -> true
        IGNORE -> false
    }

    companion object {
        fun restored(value: String?) = entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}
