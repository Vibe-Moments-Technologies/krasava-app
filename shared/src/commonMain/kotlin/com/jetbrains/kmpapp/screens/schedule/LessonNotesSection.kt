package com.jetbrains.kmpapp.screens.schedule

import com.jetbrains.kmpapp.screens.tour.tourTarget

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.jetbrains.kmpapp.data.model.DateUtils
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonAnnotations
import com.jetbrains.kmpapp.data.model.LessonNoteIndex
import com.jetbrains.kmpapp.data.model.NoteScope
import com.jetbrains.kmpapp.data.storage.LessonNotesStorage
import com.jetbrains.kmpapp.theme.GlitchText
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

internal class NoteDraft(val initialScope: NoteScope, val original: LessonAnnotations) {
    val occurrence = TextFieldState(original.occurrence?.text.orEmpty())
    val subject = TextFieldState(original.subject?.text.orEmpty())

    fun field(scope: NoteScope) = if (scope == NoteScope.LESSON) occurrence else subject
}

@Composable
internal fun LessonNotesSection(targetId: Int, lesson: Lesson) {
    val storage: LessonNotesStorage = koinInject()
    val notes by storage.notes.collectAsState()
    val current = remember(targetId, lesson, notes) { LessonNoteIndex(notes).forLesson(targetId, lesson) }
    var draft by remember(targetId, lesson.id) { mutableStateOf<NoteDraft?>(null) }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    fun saveDraft() {
        val edit = draft ?: return
        storage.saveAnnotations(
            targetId, lesson,
            occurrence = edit.occurrence.text.toString().takeIf { it != edit.original.occurrence?.text.orEmpty() },
            subject = edit.subject.text.toString().takeIf { it != edit.original.subject?.text.orEmpty() }
        )
    }

    // Закрытие шторки пишет сразу, уход с экрана страхует ещё открытый редактор.
    DisposableEffect(targetId, lesson.id) {
        onDispose {
            if (draft != null) {
                keyboard?.hide()
                saveDraft()
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().tourTarget("lesson.notes").clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        AnnotationRow("К этой паре", current.occurrence?.text, Icons.Default.EditNote) {
            draft = NoteDraft(NoteScope.LESSON, current)
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        AnnotationRow("К предмету", current.subject?.text, Icons.AutoMirrored.Filled.MenuBook) {
            draft = NoteDraft(NoteScope.SUBJECT, current)
        }
    }

    draft?.let { edit ->
        NoteEditorSheet(
            edit = edit,
            lesson = lesson,
            onDismiss = {
                saveDraft()
                draft = null
            },
            onKeyboardHide = { keyboard?.hide() }
        )
    }
}

@Composable
private fun AnnotationRow(title: String, text: String?, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            GlitchText(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            GlitchText(
                text = text?.takeIf { it.isNotBlank() } ?: "Добавить пометку",
                style = MaterialTheme.typography.bodyMedium,
                color = if (text.isNullOrBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
        }
        Icon(
            if (text.isNullOrBlank()) Icons.Default.Add else Icons.Default.Edit,
            contentDescription = if (text.isNullOrBlank()) "Добавить" else "Изменить",
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorSheet(
    edit: NoteDraft,
    lesson: Lesson,
    onDismiss: () -> Unit,
    onKeyboardHide: () -> Unit
) {
    var format by remember(edit) { mutableStateOf(edit.initialScope) }
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val single = format == NoteScope.LESSON
    val field = edit.field(format)
    val cleared = remember(edit) { androidx.compose.runtime.mutableStateMapOf<NoteScope, String>() }
    fun close() {
        focus.clearFocus()
        onKeyboardHide()
        com.jetbrains.kmpapp.screens.components.forceHideKeyboard()
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = ::close, sheetState = sheetState,
        dragHandle = {
            if (compactSheetInput()) {
                TextButton(onClick = ::close) { GlitchText("Готово") }
            } else androidx.compose.material3.BottomSheetDefaults.DragHandle()
        },
        containerColor = colors.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 18.dp)) {
            if (!compactSheetInput()) Box(Modifier.sheetDragDismiss { scope.launch { sheetState.hide(); close() } }) {
                SheetHeading("Пометка", ::close, done = true)
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlitchText(lesson.subject, style = MaterialTheme.typography.titleMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                ChoiceBar(listOf("К этой паре", "К предмету"), if (single) 0 else 1) {
                    format = if (it == 0) NoteScope.LESSON else NoteScope.SUBJECT
                }
                val date = lesson.date
                GlitchText(
                    if (single) "Только ${date.day} ${DateUtils.formatMonthRu(date.month)} · ${lesson.bellNumber} пара · ${lesson.startTime}–${lesson.endTime}"
                    else "На всех занятиях по этому предмету в текущем расписании",
                    style = MaterialTheme.typography.bodyMedium, color = colors.primary
                )
                ScheduleField(field, if (single) "Например, принести отчёт" else "Например, брать тетрадь на каждую пару",
                    multiline = true, action = ImeAction.Default)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlitchText("Сохраняется при закрытии", Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    if (field.text.isNotEmpty()) {
                        TextButton(onClick = {
                            cleared[format] = field.text.toString()
                            field.clearText()
                        }) { GlitchText("Очистить", color = colors.error) }
                    } else if (format in cleared) {
                        TextButton(onClick = {
                            cleared.remove(format)?.let { field.setTextAndPlaceCursorAtEnd(it) }
                        }) { GlitchText("Вернуть текст") }
                    }
                }
            }
        }
    }
}

/**
 * Жест закрытия шторки по «ручке»-шапке (iOS-паттерн): вертикальная тяга
 * вниз от 90dp ИЛИ быстрый флик вниз закрывают шит. Встроенный порог
 * ModalBottomSheet почти у низа экрана — короткая тяга отскакивала
 * обратно, приходилось «сильно вниз» (репорт владельца). жест читается
 * на Main-пассе ДО собственного drag-детектора шита — конфликтов
 * скролла нет: шапка не скроллится.
 */
private fun Modifier.sheetDragDismiss(
    onDismiss: () -> Unit
): Modifier = pointerInput(Unit) {
    // PointerInputScope — Density: 90dp → px прямо тут.
    val thresholdPx = 90.dp.toPx()
    val velocityThresholdPx = 1600f
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var totalDown = 0f
        var lastY = down.position.y
        var trackedTime = down.uptimeMillis
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.all { !it.pressed }) break
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            val dy = change.position.y - lastY
            val dt = (change.uptimeMillis - trackedTime).coerceAtLeast(1L)
            totalDown += dy.coerceAtLeast(0f)
            val velocityY = dy / dt * 1000f
            lastY = change.position.y
            trackedTime = change.uptimeMillis
            // Тяга вниз за порог ИЛИ флик вниз с любой высоты.
            if (totalDown > thresholdPx || velocityY > velocityThresholdPx) {
                event.changes.forEach { it.consume() }
                onDismiss()
                break
            }
        }
    }
}
