package com.jetbrains.kmpapp.screens.schedule

import com.jetbrains.kmpapp.data.model.TaskLessonRef
import com.jetbrains.kmpapp.data.ScheduleRepository
import com.jetbrains.kmpapp.screens.tasks.TaskEditModalSheet
import com.jetbrains.kmpapp.screens.components.AppDropdownMenu
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.TaskRepository
import com.jetbrains.kmpapp.data.model.AssessmentType
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.DefaultSubjectColors
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.ScheduleTargetType
import com.jetbrains.kmpapp.data.model.Subject
import com.jetbrains.kmpapp.data.model.SubjectImportance
import com.jetbrains.kmpapp.data.model.UserLessonDeleteScope
import com.jetbrains.kmpapp.data.model.parseUserLessonRef
import com.jetbrains.kmpapp.data.presentation.LessonFacts
import com.jetbrains.kmpapp.data.presentation.LessonAudience
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler
import com.jetbrains.kmpapp.theme.GlitchText
import kotlin.time.Clock
import org.koin.compose.koinInject

@Composable
fun LessonDetailScreen(
    lesson: Lesson,
    targetId: Int,
    owner: ScheduleTarget?,
    onBack: () -> Unit,
    onSearch: (String, ScheduleTargetType) -> Unit,
    onDeleteUserLesson: (Lesson, UserLessonDeleteScope) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    PlatformBackHandler(onBack = onBack)
    val taskRepository: TaskRepository = koinInject()
    val facts = remember(lesson, owner) { LessonFacts(lesson, owner) }
    val subjects by taskRepository.subjects.collectAsState()
    val existing = subjects.firstOrNull { it.name.trim().equals(lesson.subject.trim(), true) }
    val isAlreadyAdded = existing != null
    val subject = existing ?: remember(lesson) {
        val words = lesson.subject.split(" ", "-", "_").filter { it.isNotBlank() }
        val shortCode = if (words.size > 1) {
            words.mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(4).joinToString("")
        } else {
            lesson.subject.take(3).uppercase()
        }
        val colorIdx = (lesson.subject.hashCode().and(0x7fffffff)) % DefaultSubjectColors.size
        Subject(
            id = Clock.System.now().toEpochMilliseconds().toString(),
            name = lesson.subject.trim(),
            shortCode = shortCode,
            colorHex = DefaultSubjectColors[colorIdx],
            importance = SubjectImportance.MEDIUM,
            assessmentType = when (lesson.lessonType) {
                LessonType.EXAM -> AssessmentType.EXAM
                LessonType.CREDIT -> AssessmentType.TEST
                LessonType.COURSE_WORK -> AssessmentType.COURSE_WORK
                LessonType.LAB -> AssessmentType.CREDIT
                LessonType.PRACTICE -> AssessmentType.TEST
                else -> AssessmentType.EXAM
            },
            teacherName = lesson.teachers.joinToString(", "),
            roomOrLink = lesson.classrooms.joinToString(", "),
            notes = "Добавлено из расписания"
        )
    }
    val ref = TaskLessonRef(targetId, lesson.id, lesson.date.toString(), lesson.bellNumber)
    var addingTask by remember(lesson) { mutableStateOf(false) }
    val tasks by taskRepository.tasks.collectAsState()
    if (addingTask) {
        val notes by koinInject<ScheduleRepository>().lessonNotes.collectAsState()
        val annotations = notes.forLesson(targetId, lesson)
        TaskEditModalSheet(
            subjects = listOf(subject), defaultSubjectId = subject.id, taskToEdit = null,
            lesson = ref, suggestion = annotations.occurrence?.text ?: annotations.subject?.text,
            onDismiss = { addingTask = false },
            onSave = { task ->
                if (!isAlreadyAdded) taskRepository.addSubject(subject)
                taskRepository.addTask(task)
                addingTask = false
            }
        )
    }


    val (typeBg, typeTextColor) = getTypeBadgeColors(lesson.lessonType)

    val weekInfo = DateUtils.getWeekInfo(lesson.date)
    val parityStr = if (weekInfo.isEven) "Чётная неделя" else "Нечётная неделя"

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад"
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                GlitchText(
                    text = "Подробности пары",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlitchText(
                        text = lesson.lessonType.displayName,
                        color = typeTextColor, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .background(typeBg).padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                    GlitchText(
                        text = lesson.subject,
                        modifier = Modifier.fillMaxWidth().subjectCopyMenu(lesson.subject),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DetailLine(Icons.Default.AccessTime, "${lesson.bellNumber} пара · ${lesson.startTime}–${lesson.endTime}")
                    DetailLine(
                        Icons.Default.CalendarToday,
                        "${DateUtils.formatDayOfWeekShort(lesson.date.dayOfWeek)}, ${lesson.date.day} " +
                            "${DateUtils.formatMonthRu(lesson.date.month)} ${lesson.date.year}",
                        "${weekInfo.weekNumber} неделя · $parityStr"
                    )
                    facts.rooms.forEach { room ->
                        DetailLine(Icons.Default.LocationOn, room, modifier = Modifier.clickable(
                            interactionSource = null, indication = null,
                            onClickLabel = "Найти расписание аудитории"
                        ) { onSearch(room, ScheduleTargetType.AUDITORIUM) })
                    }
                    if (facts.online) {
                        val uri = androidx.compose.ui.platform.LocalUriHandler.current
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .clickable { uri.openUri("https://online-edu.mirea.ru/") }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(20.dp))
                            GlitchText("Открыть СДО МИРЭА", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (facts.teachers.isNotEmpty()) {
                DetailSectionCard(
                    title = if (facts.teachers.size == 1) "Преподаватель" else "Преподаватели",
                    icon = Icons.Default.Person
                ) {
                    facts.teachers.forEachIndexed { index, teacher ->
                        if (index > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.outlineVariant)
                        GlitchText(teacher, style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null, onClickLabel = "Найти расписание преподавателя") {
                                onSearch(teacher, ScheduleTargetType.TEACHER)
                            })
                    }
                }
            }
            if (facts.audience.count > 0) LessonGroups(facts.audience) { onSearch(it, ScheduleTargetType.GROUP) }

            LessonNotesSection(targetId, lesson)

            tasks.filter { it.lesson == ref }.forEach { task ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(task.status.isFinished, { taskRepository.toggleTaskCompletion(task.id) })
                    GlitchText(task.title, style = MaterialTheme.typography.bodyMedium)
                }
            }
            androidx.compose.material3.FilledTonalButton(onClick = { addingTask = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null)
                GlitchText("Задача к этой паре")
            }

            // Добавить предмет в задачи — одна строка: плюсик + текст
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isAlreadyAdded) {
                        taskRepository.addSubject(subject)
                    }
                    .background(
                        if (isAlreadyAdded) MaterialTheme.colorScheme.surfaceContainerHigh
                        else MaterialTheme.colorScheme.primaryContainer
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isAlreadyAdded) Icons.Default.Check else Icons.Default.Add,
                    contentDescription = null,
                    tint = if (isAlreadyAdded) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                GlitchText(
                    text = if (isAlreadyAdded) "Предмет уже в задачах" else "Добавить предмет в задачи",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (isAlreadyAdded) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            if (lesson.lessonType == LessonType.USER && parseUserLessonRef(lesson.id) != null) {
                UserLessonDeleteButton(
                    onDelete = { scope -> onDeleteUserLesson(lesson, scope) }
                )
            } else if (lesson.lessonType == LessonType.USER) {
                GlitchText(
                    "Удалить эту пару можно в исходном расписании.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}

@Composable
private fun UserLessonDeleteButton(
    onDelete: (UserLessonDeleteScope) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { expanded = true }
                .background(MaterialTheme.colorScheme.errorContainer)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            GlitchText(
                text = "Безвозвратно удалить",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }

        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DeleteMenuItem("Удалить эту пару") {
                expanded = false
                onDelete(UserLessonDeleteScope.THIS)
            }
            DeleteMenuItem("Удалить все эти пары в нечётные недели") {
                expanded = false
                onDelete(UserLessonDeleteScope.ODD_WEEKS)
            }
            DeleteMenuItem("Удалить все эти пары в чётные недели") {
                expanded = false
                onDelete(UserLessonDeleteScope.EVEN_WEEKS)
            }
            DeleteMenuItem("Удалить все эти пары") {
                expanded = false
                onDelete(UserLessonDeleteScope.ALL)
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { GlitchText("Назад", fontSize = 14.sp) },
                onClick = { expanded = false }
            )
        }
    }
}

@Composable
private fun DeleteMenuItem(
    text: String,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            GlitchText(
                text = text,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.error
            )
        },
        onClick = onClick
    )
}

@Composable
private fun DetailSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                GlitchText(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun DetailLine(icon: ImageVector, value: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
        Column {
            GlitchText(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                GlitchText(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LessonGroups(audience: LessonAudience, onSearch: (String) -> Unit) {
    val longList = audience.count > 8
    var expanded by remember(audience) { mutableStateOf(false) }
    DetailSectionCard(
        title = if (audience.count == 1) "Группа" else "Группы",
        icon = if (audience.mixed) Icons.Default.Groups else Icons.Default.Group
    ) {
        val streams = if (longList && !expanded) audience.streams.take(3) else audience.streams
        streams.forEachIndexed { index, stream ->
            if (index > 0) Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val groups = if (longList && !expanded) {
                    stream.names.sortedBy { it != audience.selectedGroup }.take(2)
                } else stream.names
                groups.forEach { group ->
                    val selected = group == audience.selectedGroup
                    GlitchText(
                        group, style = MaterialTheme.typography.bodyMedium,
                        modifier = if (selected) Modifier.semantics { this.selected = true } else Modifier
                            .clickable(interactionSource = null, indication = null, onClickLabel = "Найти расписание группы") { onSearch(group) },
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        if (longList) {
            TextButton(onClick = { expanded = !expanded }) {
                GlitchText(if (expanded) "Свернуть" else "Показать все группы")
            }
        }
    }
}
