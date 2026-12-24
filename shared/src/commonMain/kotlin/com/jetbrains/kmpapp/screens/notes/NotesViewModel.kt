package com.jetbrains.kmpapp.screens.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetbrains.kmpapp.data.ScheduleRepository
import com.jetbrains.kmpapp.data.model.DEFAULT_NOTE_GROUP_ID
import com.jetbrains.kmpapp.data.model.NoteGroup
import com.jetbrains.kmpapp.data.model.NotePage
import com.jetbrains.kmpapp.data.model.NoteSection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * «Конспекты» 26.4.2: группы по предметам + markdown-заметки.
 * Старые заметки без группы мигрируют в «Мои заметки» на уровне хранилища.
 */
class NotesViewModel(
    private val repository: ScheduleRepository
) : ViewModel() {

    val pages: StateFlow<List<NotePage>> = repository.notePages
    val groups: StateFlow<List<NoteGroup>> = repository.noteGroups
    val askBeforeNoteDelete: StateFlow<Boolean> = repository.askBeforeNoteDelete

    private val _selectedGroupId = MutableStateFlow<String?>(null)
    val selectedGroupId: StateFlow<String?> = _selectedGroupId.asStateFlow()

    private val _selectedNoteId = MutableStateFlow<String?>(null)
    val selectedNoteId: StateFlow<String?> = _selectedNoteId.asStateFlow()

    val currentNote: StateFlow<NotePage?> = combine(pages, _selectedNoteId) { pages, id ->
        pages.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()
    private val _pinnedOnly = MutableStateFlow(false)
    val pinnedOnly = _pinnedOnly.asStateFlow()

    val visibleNotes = combine(pages, _selectedGroupId, _query, _pinnedOnly) { pages, group, query, pinned ->
        filterNotes(pages, group, query, pinned)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun search(query: String) { _query.value = query }
    fun showPinnedOnly(enabled: Boolean) { _pinnedOnly.value = enabled }

    fun selectGroup(id: String?) {
        _selectedGroupId.value = id
        _selectedNoteId.value = null
    }

    fun openNote(id: String) {
        _selectedNoteId.value = id
    }

    fun closeNote() {
        repository.flushNotePages()
        _selectedNoteId.value = null
    }

    fun addGroup(title: String) {
        val trimmed = title.trim().ifEmpty { "Новый предмет" }
        val group = NoteGroup(id = newId("group"), title = trimmed)
        repository.updateNoteGroups(repository.noteGroups.value + group)
        _selectedGroupId.value = group.id
        _selectedNoteId.value = null
    }

    fun renameGroup(id: String, title: String) {
        repository.updateNoteGroups(
            repository.noteGroups.value.map { if (it.id == id) it.copy(title = title) else it }
        )
    }

    fun deleteGroup(id: String) {
        if (id == DEFAULT_NOTE_GROUP_ID) return // базовую группу не удаляем
        repository.updateNoteGroups(repository.noteGroups.value.filterNot { it.id == id })
        // Заметки группы переносим в базовую, чтобы не терять контент.
        repository.updateNotePages(
            repository.notePages.value.map {
                if (it.groupId == id) it.copy(groupId = DEFAULT_NOTE_GROUP_ID) else it
            }
        )
        _selectedGroupId.value = DEFAULT_NOTE_GROUP_ID
        _selectedNoteId.value = null
    }

    fun addNote(title: String = "Новая заметка", text: String = "") {
        val groupId = _selectedGroupId.value ?: repository.noteGroups.value.firstOrNull()?.id
            ?: DEFAULT_NOTE_GROUP_ID
        val note = NotePage(
            id = newId("note"),
            title = title.trim().ifEmpty { "Новая заметка" },
            groupId = groupId,
            sections = listOf(NoteSection(text = text)),
            updatedAt = kotlin.time.Clock.System.now().toEpochMilliseconds()
        )
        repository.updateNotePages(repository.notePages.value + note)
        _selectedNoteId.value = note.id
    }

    fun deleteNote(id: String) {
        repository.updateNotePages(repository.notePages.value.filterNot { it.id == id })
        if (_selectedNoteId.value == id) _selectedNoteId.value = null
    }

    fun saveNote(id: String, title: String, text: String) {
        val existing = pages.value.firstOrNull { it.id == id } ?: return
        if (existing.title == title && existing.markdown == text) return
        updateNote(id) {
            it.copy(
                title = title,
                sections = if (it.markdown == text) it.sections else listOf(NoteSection(text = text)),
                updatedAt = kotlin.time.Clock.System.now().toEpochMilliseconds()
            )
        }
    }

    fun togglePin(id: String) = updateNote(id) { it.copy(pinned = !it.pinned) }

    fun moveNote(id: String, groupId: String) {
        if (groups.value.none { it.id == groupId }) return
        updateNote(id) { it.copy(groupId = groupId) }
    }

    private fun updateNote(id: String, transform: (NotePage) -> NotePage) {
        repository.updateNotePages(
            repository.notePages.value.map { if (it.id == id) transform(it) else it }
        )
    }

    private fun newId(prefix: String): String =
        "$prefix-${kotlin.time.Clock.System.now().toEpochMilliseconds()}-${kotlin.random.Random.nextLong()}"
}
