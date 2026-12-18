package com.jetbrains.kmpapp.screens.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.ScheduleRepository
import com.jetbrains.kmpapp.data.model.*
import com.jetbrains.kmpapp.screens.components.*
import com.jetbrains.kmpapp.screens.notes.MarkdownText
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.koin.compose.koinInject

internal enum class TaskView(val label: String) {
    ALL("Все"), ACTIVE("Активные"), TODAY("Сегодня"), FUTURE("Предстоящие"), LATE("Просроченные"),
    SUBJECTS("По предметам"), DONE("Готовые")
}

internal fun StudyTask.due() = dueDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

internal fun planTasks(tasks: List<StudyTask>, view: TaskView, today: LocalDate): List<StudyTask> =
    tasks.filter { task ->
        val due = task.due()
        when (view) {
            TaskView.DONE -> task.status.isFinished
            TaskView.ALL, TaskView.SUBJECTS -> true
            TaskView.ACTIVE -> !task.status.isFinished
            TaskView.TODAY -> !task.status.isFinished && due == today
            TaskView.FUTURE -> !task.status.isFinished && due != null && due > today
            TaskView.LATE -> !task.status.isFinished && due != null && due < today
        }
    }.sortedWith(compareBy({ it.due()?.toEpochDays() ?: Long.MAX_VALUE }, { it.priority.order }, { it.title }))

private fun LocalDate.label(today: LocalDate) = when (this) {
    today -> "Сегодня"
    today + DatePeriod(days = 1) -> "Завтра"
    else -> "$day ${DateUtils.formatMonthRu(month)}" + if (year != today.year) " $year" else ""
}

@Composable
internal fun TaskPlanner(
    subjects: List<Subject>, tasks: List<StudyTask>, viewModel: TasksViewModel,
    mode: TaskView?, onView: (TaskView) -> Unit,
    create: () -> Unit, createSubject: () -> Unit, select: (String) -> Unit,
    edit: (StudyTask) -> Unit, delete: (StudyTask) -> Unit
) {
    val today = DateUtils.today()
    val shown by produceState(emptyList<StudyTask>(), tasks, mode, today) {
        if (mode != null && mode != TaskView.SUBJECTS) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { planTasks(tasks, mode, today) }
        }
    }
    if (mode != null) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TaskView.entries.forEach { option ->
                FilterChip(mode == option, { onView(option) }, { Text(option.label) }, shape = ChoiceShape)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = create, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Add, null)
                Text("Задача")
            }
            TextButton(onClick = createSubject) { Text("+ Предмет") }
        }
    }
    key(mode) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (mode == TaskView.ALL) {
                item {
                    Text("Предметы", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        subjects.forEach { subject ->
                            FilledTonalButton(onClick = { select(subject.id) }, shape = ChoiceShape) {
                                Text(subject.name, Modifier.widthIn(max = 210.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            if (mode == null || mode == TaskView.SUBJECTS) {
                items(subjects, key = { it.id }) { subject ->
                    SubjectCompactCard(subject = subject, tasks = tasks.filter { it.subjectId == subject.id },
                        onClick = { select(subject.id) })
                }
            } else if (shown.isEmpty()) {
                item {
                    Text(when (mode) {
                        TaskView.ALL -> "Выберите предмет или добавьте первую задачу"
                        TaskView.LATE -> "Нет просроченных задач"
                        TaskView.TODAY -> "На сегодня нет дедлайнов"
                        TaskView.DONE -> "Здесь появятся завершённые задачи"
                        TaskView.FUTURE -> "Нет задач с будущим сроком"
                        else -> "Нет активных задач"
                    }, Modifier.padding(vertical = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                shown.groupBy { it.due() }.forEach { (date, group) ->
                    item {
                        Text(date?.label(today) ?: "Без срока", Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                            color = if (date != null && date < today && group.any { !it.status.isFinished })
                                MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    }
                    items(group, key = { it.id }) { task ->
                        TaskRowItem(task, { viewModel.toggleTaskCompletion(task.id) },
                            { viewModel.toggleSubtask(task.id, it) }, { edit(task) }, { delete(task) },
                            subject = subjects.firstOrNull { it.id == task.subjectId }?.name ?: task.subjectTitle,
                            onStatusChange = { viewModel.setTaskStatus(task.id, it) })
                    }
                }
            }
        }
    }
}

@Composable
internal fun TaskSummary(task: StudyTask, subject: String?) {
    val today = DateUtils.today()
    val date = task.due()
    val late = !task.status.isFinished && date != null && date < today
    val details = listOfNotNull(subject, if (subject == null) date?.label(today) else null,
        if (late) "Просрочено" else null, "Приоритет: ${task.priority.displayName.lowercase()}",
        if (task.noteId != null) "Конспект" else null)
    Text(details.joinToString(" · "), maxLines = 2, overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelMedium,
        color = if (late || task.priority == TaskPriority.CRITICAL) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.primary)
    task.lesson?.let { Text("Пара №${it.bell} · ${it.dateIso}", style = MaterialTheme.typography.bodySmall) }
}

@Composable
internal fun TaskLinks(
    due: String?, pick: () -> Unit, setDate: (String?) -> Unit,
    noteId: String?, setNote: (String?) -> Unit, lesson: TaskLessonRef?
) {
    val notes by koinInject<ScheduleRepository>().notePages.collectAsState()
    var open by remember { mutableStateOf(false) }
    val today = DateUtils.today()
    if (lesson != null) Text("Из расписания · ${lesson.dateIso} · ${lesson.bell} пара",
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AssistChip(onClick = pick, label = { Text(due ?: "Указать срок") }, shape = ChoiceShape,
            leadingIcon = { Icon(Icons.Default.Event, null) })
        if (due != null) TextButton(onClick = { setDate(null) }) { Text("Без срока") }
        TextButton(onClick = { setDate(today.toString()) }) { Text("Сегодня") }
        TextButton(onClick = { setDate((today + DatePeriod(days = 1)).toString()) }) { Text("Завтра") }
    }
    if (notes.isNotEmpty() || noteId != null) Box {
        OutlinedButton(onClick = { open = true }, shape = PickerShape) {
            Text(notes.find { it.id == noteId }?.title ?: if (noteId == null) "Прикрепить конспект" else "Конспект удалён",
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AppDropdownMenu(open, { open = false }) {
            if (noteId != null) DropdownMenuItem({ Text("Открепить") }, { setNote(null); open = false })
            notes.forEach { note ->
                DropdownMenuItem({ Text(note.title.ifBlank { "Без названия" }) }, { setNote(note.id); open = false })
            }
        }
    }
}

@Composable
internal fun LinkedNote(id: String) {
    val notes by koinInject<ScheduleRepository>().notePages.collectAsState()
    val note = notes.find { it.id == id }
    var expanded by remember(id) { mutableStateOf(false) }
    if (note == null) Text("Конспект удалён", style = MaterialTheme.typography.bodySmall)
    else {
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Свернуть конспект" else "Конспект · ${note.title}") }
        if (expanded) MarkdownText(note.markdown)
    }
}
