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

    /** Кружок с числом дня: применим, когда лента календаря свёрнута. */
    DAY_BADGE("day_badge"),

    /** Кнопка меню: раскрывает пузырёк с невыбранными кнопками. */
    MENU("menu");

    companion object {
        val DEFAULT_SELECTION: List<HeaderButton> = listOf(USER_LESSON, ADD)

        /** Максимум кнопок в шапке (решение владельца). */
        const val MAX_VISIBLE = 3

        private const val EMPTY_ID = "none"
        private const val LEGACY_QR_ID = "qr"
        private val byId = entries.associateBy { it.id }

        /** Пустой выбор отличается от первого запуска, в том числе после переноса QR. */
        fun encodeSelection(buttons: List<HeaderButton>): String =
            buttons.distinct().take(MAX_VISIBLE).joinToString(",") { it.id }.ifEmpty { EMPTY_ID }

        internal fun decodeSelection(raw: String?, legacySlot: String? = null): RestoredHeaderButtons {
            val ids = when {
                // До появления «none» пустой список записывался пустой строкой.
                raw != null -> raw.split(',').map { it.trim() }
                !legacySlot.isNullOrBlank() -> listOf(legacySlot)
                else -> return RestoredHeaderButtons(DEFAULT_SELECTION, false)
            }
            val pinned = ids.filter { it in byId || it == LEGACY_QR_ID }.distinct().take(MAX_VISIBLE)
            return RestoredHeaderButtons(pinned.mapNotNull(byId::get), LEGACY_QR_ID in pinned)
        }
    }
}

internal data class RestoredHeaderButtons(val buttons: List<HeaderButton>, val qrWasPinned: Boolean)

/**
 * Все кнопки, применимые сейчас.
 *
 * USER_LESSON доступна всегда (репорт владельца: «Свою пару» нельзя было
 * добавить ни в шапку, ни в меню). Если расписание ещё не выбрано, нажатие
 * открывает выбор расписания. Кружок дня виден при свёрнутой ленте календаря.
 */
internal fun availableHeaderButtons(
    hasTarget: Boolean,
    calendarCollapsed: Boolean
): List<HeaderButton> = buildList {
    add(HeaderButton.ADD)
    add(HeaderButton.USER_LESSON)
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
    val visible = selected.distinct().filter { it in available }.take(HeaderButton.MAX_VISIBLE)
    // У свёрнутого календаря должен остаться способ раскрытия даже без меню.
    if (HeaderButton.DAY_BADGE in available && HeaderButton.DAY_BADGE !in visible && HeaderButton.MENU !in visible) {
        return listOf(HeaderButton.DAY_BADGE) + visible
    }
    // Убираем пустое меню, пока кружок дня недоступен.
    return if (HeaderButton.MENU in visible && available.all { it in visible }) visible - HeaderButton.MENU else visible
}

/** Кнопки для пузырька: ВСЕ доступные, кроме выбранных. МЕНЮ внутри не показываем. */
internal fun bubbleHeaderButtons(
    selected: List<HeaderButton>,
    available: List<HeaderButton>
): List<HeaderButton> = available.filterNot { it in selected || it == HeaderButton.MENU }
