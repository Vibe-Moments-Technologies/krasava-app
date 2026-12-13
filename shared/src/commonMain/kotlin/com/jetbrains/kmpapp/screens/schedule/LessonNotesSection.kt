package com.jetbrains.kmpapp.screens.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.TextFieldValue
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

private class NoteDraft(val initialScope: NoteScope, val original: LessonAnnotations) {
    var occurrence by mutableStateOf(TextFieldValue(original.occurrence?.text.orEmpty()))
    var subject by mutableStateOf(TextFieldValue(original.subject?.text.orEmpty()))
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
            occurrence = edit.occurrence.text.takeIf { it != edit.original.occurrence?.text.orEmpty() },
            subject = edit.subject.text.takeIf { it != edit.original.subject?.text.orEmpty() }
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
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
            initialScope = edit.initialScope,
            lessonNoteValue = edit.occurrence,
            subjectNoteValue = edit.subject,
            onLessonNoteChange = { edit.occurrence = it },
            onSubjectNoteChange = { edit.subject = it },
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
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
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
    initialScope: NoteScope,
    lessonNoteValue: TextFieldValue,
    subjectNoteValue: TextFieldValue,
    onLessonNoteChange: (TextFieldValue) -> Unit,
    onSubjectNoteChange: (TextFieldValue) -> Unit,
    onDismiss: () -> Unit,
    // Прямое скрытие системной клавиатуры: clearFocus один не сворачивает
    // клаву на всех платформах (репорт владельца: «галочка и жест не
    // сворачивают»); hide() гасит её принудительно.
    onKeyboardHide: () -> Unit
) {
    var format by remember { mutableStateOf(initialScope) }
    var cleared by remember(format) { mutableStateOf<TextFieldValue?>(null) }
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val scope = rememberCoroutineScope()
    // Диагноз по репорту («клавиатура уходит ТОЛЬКО при выходе из шита»):
    // на iOS CMP программные clearFocus/hide()/resignFirstResponder в
    // модальном шите не срабатывают — клавиатура гарантированно закрывается
    // только когда поле ПОКИДАЕТ композицию (выход из шита удаляет поле).
    // «Готово» воспроизводит ровно этот механизм: поле временно убирается
    // из дерева (клавиатура сворачивается), затем возвращается.
    var fieldVisible by remember { mutableStateOf(true) }
    fun hideKeyboard() {
        if (!fieldVisible) return
        fieldVisible = false
        focusManager.clearFocus()
        onKeyboardHide()
        com.jetbrains.kmpapp.screens.components.forceHideKeyboard()
    }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = {
            hideKeyboard()
            onDismiss()
        },
        sheetState = sheetState,
        dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Весь контент шита — зона закрытия жестом (iOS-паттерн):
                // быстрый свайп вниз в ЛЮБОМ месте шторки (не только за
                // шапку-«ручку») закрывает её. Встроенный порог закрытия
                // ModalBottomSheet почти у низа экрана — привычный
                // «маленький» свайп пружинил обратно (репорт владельца).
                // Жест сработает раньше встроенного drag-детектора: наш
                // pointerInput стоит на Column, детектор шита — выше.
                .sheetDragDismiss(
                    onDismiss = {
                        hideKeyboard()
                        scope.launch { sheetState.hide() }.invokeOnCompletion {
                            onDismiss()
                        }
                    }
                )
                .padding(horizontal = 20.dp)
                .imePadding()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlitchText(
                    text = "Пометки",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { hideKeyboard(); onDismiss() }) {
                    GlitchText("Готово", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            // Формат: к паре или к предмету
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.FilterChip(
                    selected = format == NoteScope.LESSON,
                    onClick = { format = NoteScope.LESSON; fieldVisible = true },
                    label = { GlitchText("К этой паре", fontSize = 13.sp) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.FilterChip(
                    selected = format == NoteScope.SUBJECT,
                    onClick = { format = NoteScope.SUBJECT; fieldVisible = true },
                    label = { GlitchText("К предмету", fontSize = 13.sp) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (fieldVisible) {
                OutlinedTextField(
                    value = if (format == NoteScope.LESSON) lessonNoteValue else subjectNoteValue,
                    onValueChange = { newText ->
                        // iOS-ловушка многострочных полей: кнопка Done НЕ зовёт
                        // KeyboardActions, а вставляет «\n». Ловим перенос —
                        // это и есть нажатие Done: срезаем его и прячем клаву.
                        val pressedDone = newText.text.endsWith("\n")
                        if (pressedDone) {
                            val trimmed = newText.text.removeSuffix("\n")
                            val cleaned = TextFieldValue(
                                text = trimmed,
                                selection = newText.selection
                            )
                            if (format == NoteScope.LESSON) onLessonNoteChange(cleaned) else onSubjectNoteChange(cleaned)
                            hideKeyboard()
                        } else {
                            if (format == NoteScope.LESSON) onLessonNoteChange(newText) else onSubjectNoteChange(newText)
                        }
                    },
                    placeholder = {
                        GlitchText(
                            if (format == NoteScope.LESSON) "Например: принести отчёт…"
                            else "Например: всегда брать тетрадь…"
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2,
                    maxLines = 5,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onAny = { hideKeyboard() }
                    )
                )
            } else {
                // Поле вне композиции → клавиатура закрыта. Карточка —
                // точная копия вида OutlinedTextField (рамка 1dp, та же
                // форма/высота), иначе после Done текст «терял оконтовку и
                // висел в пустоте», а высота прыгала (репорт владельца).
                // Тап возвращает поле редактирования.
                val text = if (format == NoteScope.LESSON) lessonNoteValue.text else subjectNoteValue.text
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { fieldVisible = true }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    GlitchText(
                        text = if (text.isBlank()) "Нажмите, чтобы редактировать…" else text,
                        fontSize = 16.sp,
                        color = if (text.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            val active = if (format == NoteScope.LESSON) lessonNoteValue else subjectNoteValue
            val restore = active.text.isEmpty() && cleared != null
            if (active.text.isNotEmpty() || restore) {
                TextButton(onClick = {
                    val next = if (restore) cleared ?: TextFieldValue() else TextFieldValue()
                    cleared = if (restore) null else active
                    if (format == NoteScope.LESSON) onLessonNoteChange(next) else onSubjectNoteChange(next)
                }) {
                    GlitchText(
                        if (restore) "Вернуть текст" else "Очистить пометку",
                        color = if (restore) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            GlitchText(
                text = if (format == NoteScope.LESSON) "Только для этой пары. Сохранится при закрытии."
                else "Для всех занятий по предмету в этом расписании. Сохранится при закрытии.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
