package com.jetbrains.kmpapp.data.model

/**
 * Единая палитра бейджей типов занятий.
 *
 * Используется и в приложении, и в виджете: пользовательские цвета — отдельный
 * слой поверх этой палитры, а тема интерфейса (включая Киберпанк) на бейджи
 * не влияет. ARGB хранится как Long, чтобы быть доступным из Swift-framework.
 */
data class LessonBadgePair(val background: Long, val foreground: Long)

object LessonBadgeColors {
    private val NEUTRAL_DARK = LessonBadgePair(0xFF334155L, 0xFFCBD5E1L)
    private val NEUTRAL_LIGHT = LessonBadgePair(0xFFCBD5E1L, 0xFF475569L)

    private val COLORS: Map<LessonType, Pair<LessonBadgePair, LessonBadgePair>> = mapOf(
        LessonType.LECTURE to (LessonBadgePair(0xFF0C4A6EL, 0xFFBAE6FDL) to LessonBadgePair(0xFFBAE6FDL, 0xFF0369A1L)),
        LessonType.PRACTICE to (LessonBadgePair(0xFF14532DL, 0xFFBBF7D0L) to LessonBadgePair(0xFFBBF7D0L, 0xFF15803DL)),
        LessonType.LAB to (LessonBadgePair(0xFF7C2D12L, 0xFFFED7AAL) to LessonBadgePair(0xFFFED7AAL, 0xFFC2410CL)),
        LessonType.EXAM to (LessonBadgePair(0xFF7F1D1DL, 0xFFFECACAL) to LessonBadgePair(0xFFFECACAL, 0xFFB91C1CL)),
        LessonType.CREDIT to (LessonBadgePair(0xFF134E4AL, 0xFF99F6E4L) to LessonBadgePair(0xFF99F6E4L, 0xFF0F766EL)),
        LessonType.COURSE_WORK to (LessonBadgePair(0xFF713F12L, 0xFFFDE68AL) to LessonBadgePair(0xFFFDE68AL, 0xFFA16207L)),
        LessonType.CONSULTATION to (LessonBadgePair(0xFF312E81L, 0xFFC7D2FEL) to LessonBadgePair(0xFFC7D2FEL, 0xFF4338CAL)),
        LessonType.INDIVIDUAL_WORK to (LessonBadgePair(0xFF334155L, 0xFFCBD5E1L) to LessonBadgePair(0xFFCBD5E1L, 0xFF475569L)),
        LessonType.OTHER to (LessonBadgePair(0xFF581C87L, 0xFFE9D5FFL) to LessonBadgePair(0xFFE9D5FFL, 0xFF7E22CEL)),
        LessonType.ADDITIONAL to (LessonBadgePair(0xFF831843L, 0xFFFBCFE8L) to LessonBadgePair(0xFFFCE7F3L, 0xFFBE185DL)),
        LessonType.USER to (LessonBadgePair(0xFF4A2F1BL, 0xFFE7C9A9L) to LessonBadgePair(0xFFF5E6D8L, 0xFF7C4A1EL))
    )

    /** Прямой вызов из приложения. */
    fun colors(type: LessonType, dark: Boolean): LessonBadgePair =
        (COLORS[type] ?: (if (dark) NEUTRAL_DARK to NEUTRAL_LIGHT else NEUTRAL_LIGHT to NEUTRAL_DARK))
            .let { pair -> if (dark) pair.first else pair.second }

    /** Вызов из Swift-виджета: там тип приходит короткой строкой (ЛК/ПР/...). */
    fun colorsForShortName(name: String, dark: Boolean): LessonBadgePair {
        val type = LessonType.entries.firstOrNull { it.shortName == name }
        return if (type != null) colors(type, dark) else if (dark) NEUTRAL_DARK else NEUTRAL_LIGHT
    }
}
