package com.jetbrains.kmpapp.data.model

/**
 * Кнопка, которую можно поставить в шапку расписания.
 *
 * Владелец: можно выбрать до ТРЁХ любых кнопок, включая кнопку меню.
 * В меню (пузырьке) показываются все НЕ выбранные доступные кнопки.
 */
enum class HeaderButton(val id: String) {
    /** «Добавить расписание» — плюс. */
    ADD("add"),

    /** «Своя пара» — календарик с карандашом. */
    USER_LESSON("user_lesson"),

    /** QR остаётся в меню, если плавающая кнопка выключена. Старые закрепления мигрируют. */
    QR("qr"),

    /** Кружок с числом дня: применим, когда лента календаря свёрнута. */
    DAY_BADGE("day_badge"),

    /** Кнопка меню: раскрывает пузырёк с невыбранными кнопками. */
    MENU("menu");

    companion object {
        /** Старый одиночный слот: дефолт «плюс + меню» сохраняем. */
        val LEGACY_DEFAULT: HeaderButton = ADD

        /** Дефолт нового списка: плюс и меню. */
        val DEFAULT_SELECTION: List<HeaderButton> = listOf(ADD, MENU)

        /** Максимум кнопок в шапке (решение владельца). */
        const val MAX_VISIBLE = 3

        const val EMPTY_ID = "none"

        /** Разбор старого одиночного значения (для миграции). */
        fun fromStoredId(id: String?): HeaderButton? = when {
            id.isNullOrBlank() -> LEGACY_DEFAULT
            id == EMPTY_ID -> null
            else -> entries.firstOrNull { it.id == id }
        }

        fun fromId(id: String): HeaderButton? = entries.firstOrNull { it.id == id }

        /** Пустой выбор отличается от первого запуска, в том числе после переноса QR. */
        fun encodeSelection(buttons: List<HeaderButton>): String =
            buttons.distinct().take(MAX_VISIBLE).joinToString(",") { it.id }.ifEmpty { EMPTY_ID }

        fun decodeSelection(raw: String?): List<HeaderButton>? {
            if (raw.isNullOrBlank()) return null
            return raw.split(',')
                .mapNotNull { fromId(it.trim()) }
                .distinct()
                .take(MAX_VISIBLE)
        }
    }
}

/**
 * Все кнопки, применимые сейчас.
 *
 * USER_LESSON доступна всегда (репорт владельца: «Свою пару» нельзя было
 * добавить ни в шапку, ни в меню). Если расписание ещё не выбрано, нажатие
 * открывает выбор расписания. Кружок дня виден при свёрнутой ленте календаря.
 */
internal fun availableHeaderButtons(
    hasTarget: Boolean,
    calendarCollapsed: Boolean,
    floatingQr: Boolean = false
): List<HeaderButton> = buildList {
    add(HeaderButton.ADD)
    add(HeaderButton.USER_LESSON)
    if (!floatingQr) add(HeaderButton.QR)
    if (hasTarget && calendarCollapsed) add(HeaderButton.DAY_BADGE)
    add(HeaderButton.MENU)
}

/**
 * Выбранные кнопки, очищенные от неприменимых и лишних.
 * Порядок сохраняем заданный пользователем, дубли убираем.
 */
internal fun normalizeHeaderSelection(
    selected: List<HeaderButton>,
    available: List<HeaderButton>
): List<HeaderButton> {
    val visible = selected.distinct().filter { it in available && it != HeaderButton.QR }.take(HeaderButton.MAX_VISIBLE)
    // После переноса QR в меню может не остаться действий.
    return if (HeaderButton.MENU in visible && available.all { it in visible }) visible - HeaderButton.MENU else visible
}

/** Кнопки для пузырька: ВСЕ доступные, кроме выбранных. МЕНЮ внутри не показываем. */
internal fun bubbleHeaderButtons(
    selected: List<HeaderButton>,
    available: List<HeaderButton>
): List<HeaderButton> = available.filterNot { it in selected || it == HeaderButton.MENU }
