package com.jetbrains.kmpapp.theme

/** Сколько переключений между одной темой и Новым годом нужно для разблокировки. */
internal const val NEW_YEAR_COMBO_REQUIRED_STEPS = 8

/** Сообщение, которое появляется в момент разблокировки совмещения тем. */
internal const val NEW_YEAR_COMBO_MESSAGE = "Настойчивым сопутствует удача"

/**
 * Прогресс секретной последовательности: одна и та же базовая тема ↔ Новый год.
 *
 * Шаг 1 — выбрана базовая тема, шаг 2 — Новый год, шаг 3 — снова базовая,
 * и так до [NEW_YEAR_COMBO_REQUIRED_STEPS] (8-й шаг — Новый год).
 */
internal data class NewYearComboProgress(
    val baseTheme: ThemeOverlay? = null,
    val steps: Int = 0
)

/**
 * Регистрирует выбор темы и возвращает новый прогресс вместе с флагом
 * «разблокировка только что случилась».
 *
 * Любое отклонение от чередования (в том числе выбор другой темы вместо
 * базовой) обнуляет цикл; следующая выбранная обычная тема начинает новый цикл.
 */
internal fun recordNewYearComboStep(
    progress: NewYearComboProgress,
    selected: ThemeOverlay
): Pair<NewYearComboProgress, Boolean> {
    if (selected == ThemeOverlay.NONE) return NewYearComboProgress() to false

    if (selected == ThemeOverlay.NEW_YEAR) {
        // Новый год засчитывается только после базовой темы (нечётный шаг).
        if (progress.baseTheme == null || progress.steps % 2 != 1) {
            return NewYearComboProgress() to false
        }
        val next = progress.steps + 1
        return if (next >= NEW_YEAR_COMBO_REQUIRED_STEPS) {
            NewYearComboProgress() to true
        } else {
            NewYearComboProgress(progress.baseTheme, next) to false
        }
    }

    // Ожидали возврат к той же базовой теме после Нового года (чётный шаг).
    if (selected == progress.baseTheme && progress.steps > 0 && progress.steps % 2 == 0) {
        return NewYearComboProgress(selected, progress.steps + 1) to false
    }
    // Другая тема обнулила цикл и стала новой базовой.
    return NewYearComboProgress(selected, 1) to false
}
