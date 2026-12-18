package com.jetbrains.kmpapp.screens.tasks
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.*
import com.jetbrains.kmpapp.screens.components.PickerOption
import com.jetbrains.kmpapp.screens.components.MonthPickerOverlay
import com.jetbrains.kmpapp.screens.components.PickerShape
import com.jetbrains.kmpapp.theme.GlitchText
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import kotlinx.datetime.LocalDate
import kotlin.random.Random

@Composable
internal fun TaskPickerDialog(
    title: String, onDismiss: () -> Unit, options: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), content = options) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

@Composable
private fun <T> EditChoice(
    label: String, value: T, options: List<T>, title: (T) -> String, select: (T) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Surface(onClick = { focus.clearFocus(); open = true }, shape = PickerShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically) {
                if (value is SubjectImportance) {
                    Box(Modifier.size(10.dp).background(parseHexColor(value.accentHex), CircleShape))
                }
                Text(title(value), Modifier.weight(1f, fill = false), color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
            }
            Icon(Icons.Default.ExpandMore, null)
        }
    }
    if (open) TaskPickerDialog(label, { open = false }) {
        options.forEach { option ->
            PickerOption(title(option), option == value) {
                open = false
                select(option)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubjectEditModalSheet(
    initialSubject: Subject?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        shortCode: String,
        colorHex: String,
        importance: SubjectImportance,
        assessmentType: AssessmentType,
        teacher: String,
        room: String,
        notes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val name = rememberTextFieldState(initialSubject?.name.orEmpty())
    val code = rememberTextFieldState(initialSubject?.shortCode.orEmpty())
    var details by remember { mutableStateOf(false) }
    var importance by remember { mutableStateOf(initialSubject?.importance ?: SubjectImportance.MEDIUM) }
    var assessmentType by remember { mutableStateOf(initialSubject?.assessmentType ?: AssessmentType.EXAM) }
    val teacher = rememberTextFieldState(initialSubject?.teacherName ?: "")
    val room = rememberTextFieldState(initialSubject?.roomOrLink ?: "")

    ModalBottomSheet(
        onDismissRequest = {
            focusManager.clearFocus()
            onDismiss()
        },
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlitchText(
                    text = if (initialSubject == null) "Новый предмет" else "Редактировать предмет",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = {
                    focusManager.clearFocus()
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                }) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть")
                }
            }

            OutlinedTextField(state = name, label = { Text("Название предмета") },
                placeholder = { Text("Математический анализ") }, lineLimits = TextFieldLineLimits.SingleLine,
                shape = PickerShape, modifier = Modifier.fillMaxWidth())
            EditChoice("Важность", importance, SubjectImportance.entries, { it.displayName }) { importance = it }
            TextButton(onClick = { details = !details }) {
                Text(if (details) "Свернуть" else "Дополнительно ▾")
            }
            if (details) {
                OutlinedTextField(state = code, label = { Text("Короткий код") },
                    placeholder = { Text(subjectCode(name.text.toString()).ifBlank { "Автоматически" }) },
                    inputTransformation = InputTransformation.maxLength(5),
                    lineLimits = TextFieldLineLimits.SingleLine, shape = PickerShape, modifier = Modifier.fillMaxWidth())
                EditChoice("Контроль", assessmentType, AssessmentType.entries, { it.displayName }) { assessmentType = it }
                OutlinedTextField(state = teacher, label = { Text("Преподаватель") },
                    lineLimits = TextFieldLineLimits.SingleLine, shape = PickerShape, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(state = room, label = { Text("Аудитория или ссылка") },
                    lineLimits = TextFieldLineLimits.SingleLine, shape = PickerShape, modifier = Modifier.fillMaxWidth())
            }
            Button(
                onClick = {
                    if (name.text.isNotBlank()) {
                        focusManager.clearFocus()
                        val fullName = name.text.toString().trim()
                        val short = code.text.toString().trim().uppercase().ifBlank { subjectCode(fullName) }
                        onSave(fullName, short, importance.accentHex, importance, assessmentType,
                            teacher.text.toString().trim(), room.text.toString().trim(), initialSubject?.notes.orEmpty())
                    }
                },
                enabled = name.text.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                GlitchText("Сохранить", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskEditModalSheet(
    subjects: List<Subject>,
    defaultSubjectId: String,
    taskToEdit: StudyTask?,
    onDismiss: () -> Unit,
    lesson: TaskLessonRef? = taskToEdit?.lesson,
    suggestion: String? = null,
    useLessonDate: Boolean = true,
    onSave: (StudyTask) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var selectedSubjectId by remember {
        mutableStateOf(taskToEdit?.subjectId ?: defaultSubjectId.ifEmpty { subjects.firstOrNull()?.id ?: "" })
    }
    val title = rememberTextFieldState(taskToEdit?.title ?: "")
    val description = rememberTextFieldState(taskToEdit?.taskDescription ?: "")
    var category by remember { mutableStateOf(taskToEdit?.category ?: TaskCategory.LAB) }
    var priority by remember { mutableStateOf(taskToEdit?.priority ?: TaskPriority.MEDIUM) }
    val subtasks = remember { mutableStateListOf<Subtask>().apply { addAll(taskToEdit?.subtasks.orEmpty()) } }
    var due by remember { mutableStateOf(taskToEdit?.dueDateIso ?: if (taskToEdit == null && useLessonDate) lesson?.dateIso else null) }
    var noteId by remember { mutableStateOf(taskToEdit?.noteId) }
    var details by remember { mutableStateOf(false) }
    var dateMenu by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val newSubtaskText = rememberTextFieldState("")

    ModalBottomSheet(
        onDismissRequest = {
            focusManager.clearFocus()
            onDismiss()
        },
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        if (picking) {
            MonthPickerOverlay(
                initialDate = due?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: DateUtils.today(),
                onDatePicked = { due = it.toString(); picking = false },
                onDismiss = { picking = false }
            )
            return@ModalBottomSheet
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlitchText(
                    text = if (taskToEdit == null) "Новое задание" else "Редактировать задание",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = {
                    focusManager.clearFocus()
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                }) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть")
                }
            }

            if (subjects.size > 1) {
                EditChoice("Предмет", selectedSubjectId, subjects.map { it.id },
                    { id -> subjects.firstOrNull { it.id == id }?.name ?: "Выбрать" }) { selectedSubjectId = it }
            }

            // Title
            OutlinedTextField(
                state = title,
                label = { GlitchText("Название задачи *") },
                placeholder = { GlitchText("Например: Лабораторная №2") },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = PickerShape,
                modifier = Modifier.fillMaxWidth()
            )

            EditChoice("Тип", category, TaskCategory.entries, { it.displayName }) { category = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssistChip(onClick = { focusManager.clearFocus(); dateMenu = true },
                    label = { Text(due ?: "Срок") }, shape = PickerShape)
                if (dateMenu) TaskPickerDialog("Срок", { dateMenu = false }) {
                    val today = DateUtils.today()
                    val tomorrow = today + DatePeriod(days = 1)
                    PickerOption("Сегодня", due == today.toString()) { due = today.toString(); dateMenu = false }
                    PickerOption("Завтра", due == tomorrow.toString()) { due = tomorrow.toString(); dateMenu = false }
                    PickerOption("Выбрать дату", due != null && due != today.toString() && due != tomorrow.toString()) {
                        dateMenu = false
                        picking = true
                    }
                    PickerOption("Без срока", due == null) { due = null; dateMenu = false }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { details = !details }) {
                    Text(if (details) "Свернуть" else "Ещё ▾")
                }
            }
            if (details) {
                // Description
                OutlinedTextField(
                    state = description,
                    label = { GlitchText("Описание или требования") },
                    placeholder = { GlitchText("Вариант, файлы, дедлайн...") },
                    lineLimits = TextFieldLineLimits.MultiLine(1, 3),
                    shape = PickerShape,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!suggestion.isNullOrBlank() && description.text.isBlank()) {
                    TextButton(onClick = { description.setTextAndPlaceCursorAtEnd(suggestion) }) {
                        GlitchText("Вставить пометку в описание")
                    }
                }
                EditChoice("Приоритет", priority, TaskPriority.entries, { it.displayName }) { priority = it }
                TaskLinks(noteId, { noteId = it }, lesson)
                // Subtasks checklist builder
                Column {
                    GlitchText("Чеклист шагов сдачи", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))

                    subtasks.forEachIndexed { index, subtaskTitle ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlitchText("${index + 1}.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(8.dp))
                            GlitchText(subtaskTitle.title, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { subtasks.removeAt(index) }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Удалить", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            state = newSubtaskText,
                            placeholder = { GlitchText("Добавить шаг (напр. Написать отчет)", fontSize = 12.sp) },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            shape = PickerShape,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (newSubtaskText.text.isNotBlank()) {
                                    subtasks.add(Subtask("step_${Random.nextLong()}", newSubtaskText.text.toString().trim()))
                                    newSubtaskText.clearText()
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            GlitchText("Добавить", fontSize = 12.sp)
                        }
                    }
                }

            }
            Button(
                onClick = {
                    if (title.text.isNotBlank() && selectedSubjectId.isNotBlank()) {
                        focusManager.clearFocus()
                        val subject = subjects.firstOrNull { it.id == selectedSubjectId } ?: return@Button
                        val steps = subtasks.toMutableList()
                        if (newSubtaskText.text.isNotBlank()) {
                            steps.add(Subtask("step_${Random.nextLong()}", newSubtaskText.text.toString().trim()))
                        }
                        val original = taskToEdit ?: StudyTask(
                            id = "task_${Random.nextLong()}", title = "", createdAtIso = DateUtils.today().toString()
                        )
                        onSave(original.copy(
                            subjectId = subject.id, subjectTitle = subject.name, title = title.text.toString().trim(),
                            taskDescription = description.text.toString().trim(), category = category, priority = priority,
                            subtasks = steps, dueDateIso = due, noteId = noteId,
                            lesson = lesson?.takeIf { selectedSubjectId == (taskToEdit?.subjectId ?: defaultSubjectId) },
                            status = if (original.status.isFinished && steps.any { !it.isCompleted })
                                TaskStatus.IN_PROGRESS else original.status
                        ))
                    }
                },
                enabled = title.text.isNotBlank() && selectedSubjectId.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                GlitchText("Сохранить задачу", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
