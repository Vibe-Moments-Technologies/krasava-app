package com.jetbrains.kmpapp.data

import kotlinx.serialization.Serializable
import com.jetbrains.kmpapp.data.model.StudyTask
import com.jetbrains.kmpapp.data.model.Subject
import com.jetbrains.kmpapp.data.model.Subtask
import com.jetbrains.kmpapp.data.model.TaskCategory
import com.jetbrains.kmpapp.data.model.TaskPriority
import com.jetbrains.kmpapp.data.model.TaskStatus
import com.jetbrains.kmpapp.data.storage.PlatformStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class TaskBackup(val subjects: List<Subject>, val tasks: List<StudyTask>, val version: Int = 1) {
    fun checked(): TaskBackup {
        require(version == 1)
        val ids = subjects.map { it.id }.toSet()
        require(ids.size == subjects.size && subjects.all { it.id.isNotBlank() && it.name.isNotBlank() })
        require(tasks.distinctBy { it.id }.size == tasks.size)
        tasks.forEach { task ->
            require(task.id.isNotBlank() && task.title.isNotBlank() && task.subjectId in ids)
            require(task.subtasks.distinctBy { it.id }.size == task.subtasks.size)
            require(task.subtasks.all { it.id.isNotBlank() && it.title.isNotBlank() })
            task.lesson?.let {
                require(it.lessonId.isNotBlank())
                kotlinx.datetime.LocalDate.parse(it.dateIso)
            }
            task.dueDateIso?.let { kotlinx.datetime.LocalDate.parse(it) }
        }
        return this
    }

    fun merge(other: TaskBackup) = TaskBackup(
        (subjects + other.subjects).distinctBy { it.id },
        (tasks + other.tasks).distinctBy { it.id }
    )
}

class TaskRepository(
    private val storage: PlatformStorage
) {
    private val snapshotKey = "saved_study_snapshot"
    private var damagedSnapshot: String? = null
    private val keySubjects = "saved_study_subjects_list"
    private val keyStudyTasks = "saved_study_tasks_list"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val _subjects = MutableStateFlow<List<Subject>>(emptyList())
    val subjects: StateFlow<List<Subject>> = _subjects.asStateFlow()

    private val _tasks = MutableStateFlow<List<StudyTask>>(emptyList())
    val tasks: StateFlow<List<StudyTask>> = _tasks.asStateFlow()

    init {
        val saved = storage.getString(snapshotKey)
        if (saved == null) {
            loadSubjects()
            loadTasks()
        } else {
            runCatching { json.decodeFromString<TaskBackup>(saved) }
                .onSuccess { _subjects.value = it.subjects; _tasks.value = it.tasks }
                .onFailure {
                    damagedSnapshot = saved
                    reportWriteError()
                }
        }
    }

    private val _plannerEnabled = MutableStateFlow(storage.getString("tasks_planner").toBoolean())
    val plannerEnabled = _plannerEnabled.asStateFlow()

    fun setPlannerEnabled(value: Boolean) {
        storage.saveString("tasks_planner", value.toString())
        _plannerEnabled.value = value
    }

    private val _startToday = MutableStateFlow(storage.getString("tasks_start_today").toBoolean())
    val startToday = _startToday.asStateFlow()
    private val _useLessonDate = MutableStateFlow(storage.getString("tasks_lesson_date") != "false")
    val useLessonDate = _useLessonDate.asStateFlow()

    fun setStartToday(value: Boolean) {
        storage.saveString("tasks_start_today", value.toString())
        _startToday.value = value
    }

    fun setUseLessonDate(value: Boolean) {
        storage.saveString("tasks_lesson_date", value.toString())
        _useLessonDate.value = value
    }

    internal fun snapshot() = TaskBackup(subjects.value, tasks.value)

    internal fun importTasks(backup: TaskBackup): Boolean = persist(snapshot().merge(backup))

    private fun reportWriteError() {
        com.jetbrains.kmpapp.data.settings.SettingsRecoveryCenter.report(
            com.jetbrains.kmpapp.data.settings.RecoveryIssue(
                "tasks-storage", "Ошибка хранилища задач", "Проверьте доступное место и резервную копию задач."
            )
        )
    }

    private fun persist(data: TaskBackup): Boolean = try {
        val encoded = json.encodeToString(data)
        damagedSnapshot?.let { raw ->
            val key = "${snapshotKey}_recovery"
            storage.saveString(key, raw)
            check(storage.getString(key) == raw)
            damagedSnapshot = null
        }
        storage.saveString(snapshotKey, encoded)
        check(storage.getString(snapshotKey) == encoded)
        _subjects.value = data.subjects
        _tasks.value = data.tasks
        true
    } catch (e: Exception) {
        reportWriteError()
        false
    }

    fun clearTasks(completedOnly: Boolean) {
        persistTasks(if (completedOnly) tasks.value.filterNot { it.status.isFinished } else emptyList())
    }

    private fun loadSubjects() {
        val raw = storage.getString(keySubjects)
        if (!raw.isNullOrEmpty()) {
            try {
                _subjects.value = json.decodeFromString<List<Subject>>(raw)
            } catch (e: Exception) {
                println("TaskRepository: failed to decode subjects: ${e.message}")
            }
        }
    }

    private fun persistSubjects(list: List<Subject>) {
        persist(snapshot().copy(subjects = list))
    }

    fun addSubject(subject: Subject) {
        val current = _subjects.value.toMutableList()
        current.add(0, subject)
        persistSubjects(current)
    }

    fun updateSubject(updated: Subject) {
        val current = _subjects.value.map { if (it.id == updated.id) updated else it }
        persist(TaskBackup(current, _tasks.value.map { if (it.subjectId == updated.id) it.copy(subjectTitle = updated.name) else it }))
    }

    fun deleteSubject(subjectId: String) {
        val current = _subjects.value.filterNot { it.id == subjectId }
        // Also remove tasks belonging to this subject
        val updatedTasks = _tasks.value.filterNot { it.subjectId == subjectId }
        persist(TaskBackup(current, updatedTasks))
    }

    private fun loadTasks() {
        val raw = storage.getString(keyStudyTasks)
        if (!raw.isNullOrEmpty()) {
            try {
                _tasks.value = json.decodeFromString<List<StudyTask>>(raw)
            } catch (e: Exception) {
                println("TaskRepository: failed to decode tasks: ${e.message}")
            }
        }
    }

    private fun persistTasks(list: List<StudyTask>) {
        persist(snapshot().copy(tasks = list))
    }

    fun addTask(task: StudyTask) {
        val current = _tasks.value.toMutableList()
        current.add(0, task)
        persistTasks(current)
    }

    fun updateTask(updated: StudyTask) {
        val current = _tasks.value.map { if (it.id == updated.id) updated else it }
        persistTasks(current)
    }

    fun deleteTask(taskId: String) {
        val current = _tasks.value.filterNot { it.id == taskId }
        persistTasks(current)
    }

    fun toggleSubtask(taskId: String, subtaskId: String) {
        val current = _tasks.value.map { task ->
            if (task.id == taskId) {
                val newSubtasks = task.subtasks.map { sub ->
                    if (sub.id == subtaskId) sub.copy(isCompleted = !sub.isCompleted) else sub
                }
                val allDone = newSubtasks.isNotEmpty() && newSubtasks.all { it.isCompleted }
                val newStatus = when {
                    allDone -> TaskStatus.COMPLETED
                    task.status.isFinished || task.status == TaskStatus.PENDING ->
                        if (newSubtasks.any { it.isCompleted }) TaskStatus.IN_PROGRESS else TaskStatus.PENDING
                    else -> task.status
                }
                task.copy(subtasks = newSubtasks, status = newStatus)
            } else {
                task
            }
        }
        persistTasks(current)
    }

    fun setTaskStatus(taskId: String, status: TaskStatus) {
        val current = _tasks.value.map { task ->
            if (task.id == taskId) {
                val updatedSubtasks = if (status == TaskStatus.COMPLETED) {
                    task.subtasks.map { it.copy(isCompleted = true) }
                } else {
                    task.subtasks
                }
                task.copy(status = status, subtasks = updatedSubtasks)
            } else {
                task
            }
        }
        persistTasks(current)
    }

    fun toggleTaskCompletion(taskId: String) {
        val current = _tasks.value.map { task ->
            if (task.id == taskId) {
                val isCompleted = task.status == TaskStatus.COMPLETED
                val nextStatus = if (isCompleted) TaskStatus.PENDING else TaskStatus.COMPLETED
                val updatedSubtasks = if (nextStatus == TaskStatus.COMPLETED) {
                    task.subtasks.map { it.copy(isCompleted = true) }
                } else {
                    task.subtasks.map { it.copy(isCompleted = false) }
                }
                task.copy(status = nextStatus, subtasks = updatedSubtasks)
            } else {
                task
            }
        }
        persistTasks(current)
    }

    fun clearAllData() {
        damagedSnapshot = null
        _subjects.value = emptyList()
        _tasks.value = emptyList()
        storage.remove(snapshotKey)
        storage.remove(keySubjects)
        storage.remove(keyStudyTasks)
        storage.remove("tasks_planner")
        storage.remove("tasks_start_today")
        storage.remove("tasks_lesson_date")
        _plannerEnabled.value = false
        _startToday.value = false
        _useLessonDate.value = true
    }
}
