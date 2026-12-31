package com.jetbrains.kmpapp.screens.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.theme.GlitchText
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.defaultBells
import kotlinx.datetime.LocalDate

/** При открытии календаря сохраняем и текст, и выделение каждого поля. */
internal data class UserLessonForm(
    val date: LocalDate,
    val subject: TextFieldState = TextFieldState(),
    val bellNumber: Int? = null,
    val teacher: TextFieldState = TextFieldState(),
    val auditorium: TextFieldState = TextFieldState(),
    val groups: TextFieldState = TextFieldState(),
    val repeatEven: Boolean = false,
    val repeatOdd: Boolean = false,
    val details: Boolean = false
) {
    val isValid: Boolean get() = subject.text.isNotBlank() && bellNumber != null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UserLessonBottomSheet(
    sheetState: SheetState,
    form: UserLessonForm,
    onFormChange: (UserLessonForm) -> Unit,
    onPickDate: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    targetTitle: String,
    modifier: Modifier = Modifier
) {
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val bell = defaultBells.firstOrNull { it.number == form.bellNumber }
    val date = form.date
    fun close() {
        focus.clearFocus()
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = ::close, sheetState = sheetState, modifier = modifier,
        containerColor = colors.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 18.dp)) {
            val typing = compactSheetInput()
            if (!typing) SheetHeading("Своя пара", ::close)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                GlitchText("В расписание · $targetTitle", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                ScheduleField(form.subject, "Например, консультация", Icons.Default.Edit, "Название занятия")
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.surfaceContainerHigh)
                    .clickable { focus.clearFocus(); onPickDate() }.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, null, tint = colors.primary)
                    GlitchText("${DateUtils.formatDayOfWeekShort(date.dayOfWeek)}, ${date.day} ${DateUtils.formatMonthRu(date.month)} ${date.year}",
                        Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Default.Edit, "Изменить дату", Modifier.size(18.dp), tint = colors.primary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlitchText("Номер пары", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    if (bell != null) GlitchText("${bell.startTime}–${bell.endTime}", color = colors.primary,
                        fontWeight = FontWeight.SemiBold)
                }
                ChoiceBar(defaultBells.map { it.number.toString() }, defaultBells.indexOfFirst { it.number == bell?.number }) {
                    focus.clearFocus()
                    onFormChange(form.copy(bellNumber = defaultBells[it].number))
                }
                GlitchText("Повтор по неделям", fontWeight = FontWeight.Bold)
                ChoiceBar(listOf("Нет", "Чётные", "Нечётные", "Все"),
                    (if (form.repeatEven) 1 else 0) + (if (form.repeatOdd) 2 else 0)) {
                    onFormChange(form.copy(repeatEven = it == 1 || it == 3, repeatOdd = it >= 2))
                }
                if (form.repeatEven || form.repeatOdd) {
                    GlitchText("В выбранную дату и в тот же день недели по расписанию повтора",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable {
                    focus.clearFocus()
                    onFormChange(form.copy(details = !form.details))
                }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        GlitchText("Подробности", fontWeight = FontWeight.SemiBold)
                        GlitchText("Аудитория, преподаватель и группы", style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant)
                    }
                    Icon(if (form.details) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        if (form.details) "Свернуть" else "Развернуть", tint = colors.primary)
                }
                if (form.details) {
                    ScheduleField(form.auditorium, "249 (С-20) или СДО", Icons.Default.LocationOn, "Аудитория", ImeAction.Next)
                    ScheduleField(form.teacher, "Фамилия и инициалы", Icons.Default.School, "Преподаватель", ImeAction.Next)
                    ScheduleField(form.groups, "Через запятую", Icons.Default.Groups, "Группы")
                }
            }
            if (!typing) Button(onClick = { focus.clearFocus(); onSubmit() }, enabled = form.isValid,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp)) {
                GlitchText(when {
                    form.subject.text.isBlank() -> "Введите название занятия"
                    bell == null -> "Выберите номер пары"
                    else -> "Добавить пару"
                }, fontWeight = FontWeight.Bold)
            }
        }
    }
}
