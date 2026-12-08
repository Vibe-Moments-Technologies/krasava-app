package com.jetbrains.kmpapp.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Группа конспектов (например, «Математика»). */
@Serializable
data class NoteGroup(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String = "Предмет",
    @SerialName("color") val color: Long = DEFAULT_NOTE_COLOR
)

@Serializable
data class NoteSection(
    @SerialName("text") val text: String = "",
    // ARGB-значение цвета написания (Long для сериализации)
    @SerialName("color") val color: Long = DEFAULT_NOTE_COLOR
)

@Serializable
data class NotePage(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String = "Заметка",
    @SerialName("sections") val sections: List<NoteSection> = listOf(NoteSection()),
    // null = заметка из старого хранилища — при загрузке переносится в группу по умолчанию.
    @SerialName("groupId") val groupId: String? = null,
    val pinned: Boolean = false,
    val updatedAt: Long = 0
) {
    val isEmpty: Boolean get() = sections.all { it.text.isBlank() }

    val markdown: String get() = sections.joinToString("\n") { it.text }
}

const val DEFAULT_NOTE_COLOR: Long = 0xFF1E5BB0
const val DEFAULT_NOTE_GROUP_ID = "group-default"

fun defaultNotePages(): List<NotePage> = listOf(
    NotePage(id = "page-default", title = "Первая заметка", groupId = DEFAULT_NOTE_GROUP_ID)
)

fun defaultNoteGroups(): List<NoteGroup> = listOf(
    NoteGroup(id = DEFAULT_NOTE_GROUP_ID, title = "Мои заметки")
)
