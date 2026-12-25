package com.jetbrains.kmpapp.data.storage

import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonNote
import com.jetbrains.kmpapp.data.model.NoteScope
import com.jetbrains.kmpapp.data.model.LessonNoteIndex
import com.jetbrains.kmpapp.data.model.occurrenceKey
import com.jetbrains.kmpapp.data.model.slotKey
import com.jetbrains.kmpapp.data.model.subjectKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/**
 * Хранилище заметок, привязанных к расписанию (R2).
 *
 * Ключи:
 *  - LESSON: "{targetId}@{lesson.id}", старые ключи даты и звонка читаются до правки
 *  - SUBJECT: "{targetId}_{subject.lowercase()}" — заметка к предмету
 *
 * Персистентность: файл lesson_notes.json в documents/files-папке
 * ([NotesFileStorage]) — заметки это пользовательский контент, не кеш:
 * они переживают «очистить кеш», «сбросить данные» и пересоздание
 * расписания. Раньше жили в PlatformStorage и терялись при clearAll().
 *
 * Миграция: при первом чтении заметки из старого ключа prefs
 * (krasava_lesson_notes) переезжают в файл, ключ снимается.
 */
class LessonNotesStorage(
    private val legacyStore: KeyValueStore,
    private val fileStorage: NotesFileStorage
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val _notes = MutableStateFlow<List<LessonNote>>(emptyList())
    val notes: StateFlow<List<LessonNote>> = _notes.asStateFlow()

    init {
        load()
    }

    private var unreadableFile: String? = null

    private fun load() {
        try {
            val fromFile = fileStorage.read()
            if (!fromFile.isNullOrBlank()) {
                try {
                    _notes.value = json.decodeFromString(fromFile)
                    return
                } catch (_: IllegalArgumentException) {
                    unreadableFile = fromFile
                    com.jetbrains.kmpapp.data.settings.SettingsRecoveryCenter.report(
                        com.jetbrains.kmpapp.data.settings.RecoveryIssue(
                            "lesson-read", "Файл пометок повреждён",
                            "Не сбрасывайте данные. Проверьте пометки и сохраните доступные записи."
                        )
                    )
                }
            }
            // Миграция со старого ключа prefs: заметки, записанные до
            // перевода на файл, не должны потеряться.
            val legacy = legacyStore.getString(KEY_LEGACY)
            if (!legacy.isNullOrBlank()) {
                val parsed = json.decodeFromString<List<LessonNote>>(legacy)
                _notes.value = parsed
                persist()
            }
        } catch (t: Throwable) {
            println("LessonNotesStorage: failed to load: ${t.message}")
        }
    }

    /**
     * Запись файла — синхронная. Асинхронной она была зря: JSON заметок —
     * килобайты, запись мгновенная, а «смахнутое сразу после шита»
     * приложение убивало корутину до записи — заметки терялись при
     * перезапуске (репорт владельца: «в приложении есть, после
     * перезапуска — нет»). Гарантия «закрыл шит = записано» важнее
     * экономии миллисекунды.
     */
    private fun persist() {
        try {
            unreadableFile?.let { raw ->
                val key = "${KEY_LEGACY}_recovery"
                legacyStore.saveString(key, raw)
                check(legacyStore.getString(key) == raw)
                unreadableFile = null
            }
            check(fileStorage.write(json.encodeToString(_notes.value))) { "Не удалось записать пометки" }
            legacyStore.remove(KEY_LEGACY)
        } catch (e: Exception) {
            com.jetbrains.kmpapp.data.settings.SettingsRecoveryCenter.report(
                com.jetbrains.kmpapp.data.settings.RecoveryIssue(
                    "lesson-write", "Пометки не записаны", "Скопируйте изменения перед выходом из приложения."
                )
            )
        }
    }

    /** Синхронная запись — см. persist(): он теперь тоже синхронный. */
    internal fun persistNow() {
        persist()
    }

    // Старые файлы хранят пометку на весь слот. После первой правки она
    // относится только к выбранному занятию, даже если на звонке несколько пар.
    internal fun saveAnnotations(targetId: Int, lesson: Lesson, occurrence: String?, subject: String?) {
        if (occurrence == null && subject == null) return
        val before = _notes.value
        _notes.update { list ->
            val previous = LessonNoteIndex(list).forLesson(targetId, lesson)
            list.withNote(targetId, NoteScope.LESSON, occurrenceKey(targetId, lesson), occurrence, previous.occurrence)
                .withNote(targetId, NoteScope.SUBJECT, subjectKey(targetId, lesson.subject), subject, previous.subject)
        }
        if (_notes.value !== before) persist()
    }

    private fun List<LessonNote>.withNote(
        targetId: Int, scope: NoteScope, key: String, text: String?,
        existing: LessonNote? = firstOrNull { it.scope == scope && it.noteKey == key }
    ): List<LessonNote> {
        if (text == null || existing?.text.orEmpty() == text || (existing == null && text.isBlank())) return this
        val rest = if (existing == null) this else this - existing
        if (text.isBlank()) return rest
        val now = Clock.System.now().toEpochMilliseconds()
        return rest + LessonNote(
            id = existing?.id ?: "$now:${scope.name}:$key",
            targetId = targetId, scope = scope, noteKey = key, text = text,
            createdAt = existing?.createdAt ?: now, updatedAt = now
        )
    }

    fun getLessonNote(targetId: Int, date: String, bellNumber: Int): LessonNote? =
        _notes.value.firstOrNull { it.scope == NoteScope.LESSON && it.noteKey == slotKey(targetId, date, bellNumber) }

    fun getSubjectNote(targetId: Int, subject: String): LessonNote? =
        _notes.value.firstOrNull { it.scope == NoteScope.SUBJECT && it.noteKey == subjectKey(targetId, subject) }

    fun saveLessonNote(targetId: Int, date: String, bellNumber: Int, text: String) {
        _notes.update { it.withNote(targetId, NoteScope.LESSON, slotKey(targetId, date, bellNumber), text) }
        persist()
    }

    fun saveSubjectNote(targetId: Int, subject: String, text: String) {
        _notes.update { it.withNote(targetId, NoteScope.SUBJECT, subjectKey(targetId, subject), text) }
        persist()
    }

    // ── Каскадное удаление ────────────────────────────────────

    /**
     * Удаляет все заметки расписания — только явное удаление расписания
     * пользователем (removeTarget): заметки переживают обновления,
     * сброс данных и очистку кеша.
     */
    fun removeNotesForTarget(targetId: Int) {
        _notes.update { list -> list.filter { it.targetId != targetId } }
        persist()
    }

    /** При смене UID сначала ищем ту же пару в слоте, затем единственный перенос.
     * Не объединяем две пометки и не угадываем между одноимёнными занятиями. */
    fun remapLessonNotes(
        targetId: Int,
        oldLessons: List<Lesson>,
        newLessons: List<Lesson>,
        sourceOnly: Boolean = false
    ) {
        if (oldLessons.isEmpty() || newLessons.isEmpty() ||
            _notes.value.none { it.targetId == targetId && it.scope == NoteScope.LESSON }) return

        fun Lesson.slot() = slotKey(targetId, date.toString(), bellNumber)
        fun Lesson.signature() = subject.trim().lowercase() to lessonType
        val oldById = oldLessons.associateBy { occurrenceKey(targetId, it) }
        val newIds = newLessons.mapTo(mutableSetOf()) { occurrenceKey(targetId, it) }
        val oldSlots = oldLessons.groupBy { it.slot() }
        val newSlots = newLessons.groupBy { it.slot() }
        val before = _notes.value
        _notes.update { list ->
            val occupied = list.filter { it.scope == NoteScope.LESSON }.mapTo(mutableSetOf()) { it.noteKey }
            list.map { note ->
                if (note.targetId != targetId || note.scope != NoteScope.LESSON ||
                    note.noteKey in newIds || note.noteKey in newSlots) return@map note
                val exact = oldById[note.noteKey]
                // У старой пометки к слоту комбо источник неизвестен.
                if (sourceOnly && exact == null) return@map note
                val old = exact ?: oldSlots[note.noteKey]?.singleOrNull() ?: return@map note
                val signature = old.signature()
                val sameSlot = newSlots[old.slot()].orEmpty().filter { it.signature() == signature }
                val next = when {
                    sameSlot.size == 1 && oldSlots[old.slot()].orEmpty().count { it.signature() == signature } == 1 ->
                        sameSlot.first()
                    sameSlot.isEmpty() && oldLessons.count { it.signature() == signature } == 1 ->
                        newLessons.singleOrNull { it.signature() == signature }
                    else -> null
                } ?: return@map note
                val key = if (exact == null) next.slot() else occurrenceKey(targetId, next)
                if (next.slot() in occupied || occurrenceKey(targetId, next) in occupied) return@map note
                occupied.add(key)
                note.copy(noteKey = key)
            }
        }
        if (_notes.value !== before) persist()
    }

    /** Удаляет заметки к прошедшим парам (старше 90 дней). */
    fun cleanOldLessonNotes(beforeEpochMs: Long): Int {
        val old = _notes.value.filter {
            it.scope == NoteScope.LESSON && it.updatedAt < beforeEpochMs
        }
        if (old.isNotEmpty()) {
            _notes.update { list -> list.filter { it !in old } }
            persist()
        }
        return old.size
    }

    /** Размер данных в байтах (для DataAndCacheScreen). */
    fun getStorageSizeBytes(): Long =
        fileStorage.read()?.encodeToByteArray()?.size?.toLong() ?: 0L

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes Б"
        bytes < 1024 * 1024 -> "${bytes / 1024} КБ"
        else -> "${(bytes * 10 / (1024 * 1024)) / 10.0} МБ"
    }

    companion object {
        /** Старый ключ PlatformStorage — для одноразовой миграции в файл. */
        internal const val KEY_LEGACY = "krasava_lesson_notes"
    }
}
