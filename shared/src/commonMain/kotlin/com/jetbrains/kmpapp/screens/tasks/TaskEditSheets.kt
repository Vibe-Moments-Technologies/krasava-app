package com.jetbrains.kmpapp.screens.tasks
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.jetbrains.kmpapp.data.model.Subtask
import com.jetbrains.kmpapp.data.model.TaskLessonRef
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.TaskStatus
import com.jetbrains.kmpapp.screens.components.MonthPickerOverlay
import kotlinx.datetime.LocalDate
import kotlin.random.Random
import com.jetbrains.kmpapp.screens.components.ChoiceShape
import com.jetbrains.kmpapp.screens.components.PickerShape
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.AssessmentType
import com.jetbrains.kmpapp.data.model.DefaultSubjectColors
import com.jetbrains.kmpapp.data.model.StudyTask
import com.jetbrains.kmpapp.data.model.Subject
import com.jetbrains.kmpapp.data.model.SubjectImportance
import com.jetbrains.kmpapp.data.model.TaskCategory
import com.jetbrains.kmpapp.data.model.TaskPriority
import kotlinx.coroutines.launch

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

    var name by remember {
        val initial = initialSubject?.name ?: ""
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }
    var shortCode by remember {
        val initial = initialSubject?.shortCode ?: ""
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }
    var selectedColor by remember { mutableStateOf(initialSubject?.colorHex ?: DefaultSubjectColors.first()) }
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
                .fillMaxHeight(0.88f)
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

            // Name
            OutlinedTextField(
                value = name,
                onValueChange = {
                    val changed = name.text != it.text
                    name = it
                    if (changed && shortCode.text.length <= 4) {
                        val words = it.text.trim().split(" ").filter { w -> w.isNotBlank() }
                        val code = when {
                            words.size >= 2 -> words.map { w -> w.take(1) }.joinToString("").uppercase()
                            words.isNotEmpty() -> words.first().take(3).uppercase()
                            else -> ""
                        }
                        shortCode = TextFieldValue(code, TextRange(code.length))
                    }
                },
                label = { GlitchText("Название предмета *") },
                placeholder = { GlitchText("Например: Математический анализ") },
                singleLine = true,
                shape = PickerShape,
                modifier = Modifier.fillMaxWidth()
            )

            // Short code
            OutlinedTextField(
                value = shortCode,
                onValueChange = { if (it.text.length <= 5) shortCode = it.copy(text = it.text.uppercase()) },
                label = { GlitchText("Короткий код (2-4 буквы) *") },
                placeholder = { GlitchText("МА") },
                singleLine = true,
                shape = PickerShape,
                modifier = Modifier.fillMaxWidth()
            )

            // Color Palette Selector
            Column {
                GlitchText("Цвет предмета", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DefaultSubjectColors.forEach { hex ->
                        val color = parseHexColor(hex)
                        val isSelected = selectedColor.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { selectedColor = hex }
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Assessment Type
            Column {
                GlitchText("Форма итогового контроля", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssessmentType.entries.forEach { at ->
                        FilterChip(
                            selected = assessmentType == at,
                            onClick = { assessmentType = at },
                            label = { GlitchText(at.displayName, fontSize = 11.5.sp) },
                            shape = ChoiceShape
                        )
                    }
                }
            }

            // Importance
            Column {
                GlitchText("Важность предмета", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubjectImportance.entries.forEach { imp ->
                        FilterChip(
                            selected = importance == imp,
                            onClick = { importance = imp },
                            label = {
                                GlitchText(
                                    text = imp.displayName,
                                    fontSize = 11.sp,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            },
                            shape = ChoiceShape,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Teacher
            OutlinedTextField(
                state = teacher,
                label = { GlitchText("Преподаватель (опционально)") },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = PickerShape,
                modifier = Modifier.fillMaxWidth()
            )

            // Room / link
            OutlinedTextField(
                state = room,
                label = { GlitchText("Аудитория или ссылка на СДО") },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = PickerShape,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    if (name.text.isNotBlank()) {
                        focusManager.clearFocus()
                        onSave(name.text, shortCode.text, selectedColor, importance, assessmentType, teacher.text.toString(), room.text.toString(), "")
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
    var showLinks by remember { mutableStateOf(false) }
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
                .fillMaxHeight(0.88f)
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

            // Subject Selector Chips
            Column {
                GlitchText("Предмет", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subjects.forEach { subj ->
                        val isSelected = subj.id == selectedSubjectId
                        val color = parseHexColor(subj.colorHex)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedSubjectId = subj.id },
                            label = { GlitchText(subj.name, fontSize = 11.5.sp) },
                            shape = ChoiceShape
                        )
                    }
                }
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
            TextButton(onClick = { showLinks = !showLinks }) {
                GlitchText(if (showLinks) "Скрыть срок и конспект" else
                    listOfNotNull(due, if (noteId != null) "Конспект" else null)
                        .joinToString(" · ").ifBlank { "Срок и конспект" } + " ▾")
            }
            if (showLinks) {
                TaskLinks(due, { focusManager.clearFocus(); picking = true }, { due = it },
                    noteId, { noteId = it }, lesson)
            }

            // Category
            Column {
                GlitchText("Категория", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { GlitchText(cat.displayName, fontSize = 11.sp) },
                            shape = ChoiceShape
                        )
                    }
                }
            }

            // Priority
            Column {
                GlitchText("Приоритет", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskPriority.entries.forEach { prio ->
                        FilterChip(selected = priority == prio, onClick = { priority = prio },
                            label = { GlitchText(prio.displayName) }, shape = ChoiceShape)
                    }
                }
            }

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

            Spacer(modifier = Modifier.height(6.dp))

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
