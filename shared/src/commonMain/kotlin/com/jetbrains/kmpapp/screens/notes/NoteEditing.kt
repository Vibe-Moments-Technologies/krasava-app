package com.jetbrains.kmpapp.screens.notes

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.jetbrains.kmpapp.data.model.NotePage

internal fun filterNotes(pages: List<NotePage>, groupId: String?, query: String, pinnedOnly: Boolean): List<NotePage> {
    val search = query.trim()
    return pages.filter {
        (groupId == null || it.groupId == groupId) &&
            (!pinnedOnly || it.pinned) &&
            (search.isEmpty() || it.title.contains(search, ignoreCase = true) ||
                it.markdown.contains(search, ignoreCase = true))
    }.sortedWith(compareByDescending<NotePage> { it.pinned }.thenByDescending { it.updatedAt })
}

internal enum class NoteTemplate(val label: String, val title: String, val text: String) {
    EMPTY("Пустая запись", "Новая заметка", ""),
    LECTURE("Конспект лекции", "Лекция", "## Тема\n\n\n## Главное\n\n- \n\n## Примеры\n\n\n## Вопросы преподавателю\n\n- "),
    EXAM("Подготовка к экзамену", "Подготовка к экзамену", "## Что нужно повторить\n\n- \n\n## Определения и формулы\n\n\n## Сложные вопросы\n\n- ")
}

internal enum class NoteFormat(val label: String, val marker: String, val block: Boolean = false) {
    HEADING("Заголовок", "## ", true),
    BOLD("Жирный", "**"),
    ITALIC("Курсив", "*"),
    LIST("Список", "- ", true),
    CODE("Код", "`")
}

internal fun formatNoteSelection(value: TextFieldValue, format: NoteFormat): TextFieldValue {
    val start = value.selection.min
    val end = value.selection.max
    val marker = format.marker
    if (format.block) {
        val lineStart = value.text.lastIndexOf('\n', (start - 1).coerceAtLeast(-1)) + 1
        val text = value.text.substring(0, lineStart) + marker + value.text.substring(lineStart)
        return TextFieldValue(text, TextRange(start + marker.length, end + marker.length))
    }
    val text = value.text.substring(0, start) + marker + value.text.substring(start, end) +
        marker + value.text.substring(end)
    return TextFieldValue(text, TextRange(start + marker.length, end + marker.length))
}
