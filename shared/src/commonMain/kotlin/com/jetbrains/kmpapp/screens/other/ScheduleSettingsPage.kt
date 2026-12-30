package com.jetbrains.kmpapp.screens.other
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.jetbrains.kmpapp.screens.tour.tourTarget
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.presentation.LessonCardSize

private const val SCHEDULE_SETTINGS_SCROLL = "schedule_settings"

/**
 * Страница «Настройки расписания».
 *
 * Переработка (решение владельца): раньше здесь были четыре ссылки на
 * подстраницы (Отображение, Прогресс, Календарь, Кнопки шапки) — три уровня
 * вложенности и четыре тапа до любого тумблера. Теперь все настройки лежат
 * на одной странице, сгруппированные заголовками.
 *
 * Подстраницы-исключения: «Цвета занятий» (крупная палитра) и «Кнопки шапки»
 * (согласовано с владельцем отдельным пунктом).
 */
@Composable
fun ScheduleSettingsPage(
    viewModel: OtherViewModel,
    onBack: () -> Unit,
    onOpenLessonColors: () -> Unit,
    onOpenHeaderButtons: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showEmptyLessons by viewModel.showEmptyLessons.collectAsState()
    val hideAdditionalLessons by viewModel.hideAdditionalLessons.collectAsState()
    val showAbbreviatedNames by viewModel.showAbbreviatedNames.collectAsState()
    val cardSize by viewModel.lessonCardSize.collectAsState()
    val autoScrollToCurrentLesson by viewModel.autoScrollToCurrentLesson.collectAsState()
    val showLessonProgress by viewModel.showLessonProgress.collectAsState()
    val showEmptyLessonProgress by viewModel.showEmptyLessonProgress.collectAsState()
    val showBreakProgress by viewModel.showBreakProgress.collectAsState()
    val calendarSwipeCollapse by viewModel.calendarSwipeCollapse.collectAsState()
    val floatingQr by viewModel.qrButtonEnabled.collectAsState()

    SettingsPageScaffold(
        title = "Настройки расписания",
        onBack = onBack,
        modifier = modifier,
        scrollKey = SCHEDULE_SETTINGS_SCROLL
    ) {
        SettingsGroup("Карточки занятий", Modifier.tourTarget("scheduleSettings.cards")) {
            Column(Modifier.selectableGroup()) {
                LessonCardSize.entries.forEach { size ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .selectable(cardSize == size, role = Role.RadioButton) { viewModel.setLessonCardSize(size) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            GlitchText(size.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            GlitchText(
                                when (size) {
                                    LessonCardSize.COMPACT -> "Время, тип, место и предмет. У преподавателя также видны группы"
                                    LessonCardSize.NORMAL -> "Преподаватели, место и состав занятия. Пометки до двух строк"
                                    LessonCardSize.EXPANDED -> "Группы по потокам, полные имена и больше текста"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RadioButton(selected = cardSize == size, onClick = null)
                    }
                }
            }
        }

        SettingsGroup("Отображение", Modifier.tourTarget("scheduleSettings.display")) {
            SettingsSwitchRow(
                title = "Показывать пустые пары",
                subtitle = "Отображать окна между занятиями в списке пар",
                checked = showEmptyLessons,
                onCheckedChange = viewModel::setShowEmptyLessons
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = "Скрывать доп. занятия",
                subtitle = "Не показывать пары типа «ДОП» в расписании, календаре и напоминаниях",
                checked = hideAdditionalLessons,
                onCheckedChange = viewModel::setHideAdditionalLessons
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = "Сокращённые названия",
                subtitle = "Сокращать по первым буквам названия предметов",
                checked = showAbbreviatedNames,
                onCheckedChange = viewModel::setShowAbbreviatedNames
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = "Прокрутка к текущей паре",
                subtitle = "Фокусировать список на текущей паре при открытии",
                checked = autoScrollToCurrentLesson,
                onCheckedChange = viewModel::setAutoScrollToCurrentLesson
            )
        }

        SettingsGroup(title = "Прогресс") {
            SettingsSwitchRow(
                title = "Индикатор прогресса пары",
                subtitle = "Полоска оставшегося времени в карточке идущего занятия",
                checked = showLessonProgress,
                onCheckedChange = viewModel::setShowLessonProgress
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = "Прогресс пустых пар",
                subtitle = "Полоска оставшегося времени в карточке «Нет пары»",
                checked = showEmptyLessonProgress,
                onCheckedChange = viewModel::setShowEmptyLessonProgress
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = "Прогресс перерыва",
                subtitle = "Подсветка надписи показывает, сколько времени уже прошло",
                checked = showBreakProgress,
                onCheckedChange = viewModel::setShowBreakProgress
            )
        }

        SettingsGroup(title = "Календарь") {
            SettingsSwitchRow(
                title = "Сворачивание свайпом",
                subtitle = "Свайп вверх по ленте календаря скрывает её над расписанием",
                checked = calendarSwipeCollapse,
                onCheckedChange = viewModel::setCalendarSwipeCollapse
            )
        }

        // Подстраницы расписания: палитра и кнопки шапки.
        SettingsGroup("Оформление и кнопки", Modifier.tourTarget("scheduleSettings.buttons")) {
            val scroll = viewModel.scrollState(SCHEDULE_SETTINGS_SCROLL)
            SettingsLinkRow(
                title = ScheduleSetting.LESSON_COLORS.title,
                subtitle = "Акценты для лекций, практик, лабораторных",
                icon = Icons.Default.Palette,
                highlightIn = scroll.takeIf { viewModel.settingsFocus == ScheduleSetting.LESSON_COLORS },
                onClick = onOpenLessonColors
            )
            SettingsRowDivider()
            SettingsLinkRow(
                title = ScheduleSetting.HEADER_BUTTONS.title,
                subtitle = "Выбрать до 3 кнопок, включая меню",
                icon = Icons.Default.MoreVert,
                highlightIn = scroll.takeIf { viewModel.settingsFocus == ScheduleSetting.HEADER_BUTTONS },
                onClick = onOpenHeaderButtons
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = ScheduleSetting.FLOATING_QR.title,
                subtitle = if (floatingQr) "Удерживай кнопку на расписании, чтобы переместить её"
                    else "Быстрый доступ к сканеру над нижней панелью",
                checked = floatingQr,
                highlightIn = scroll.takeIf { viewModel.settingsFocus == ScheduleSetting.FLOATING_QR },
                onCheckedChange = viewModel::setQrButtonEnabled
            )
        }
    }
}

@Composable
internal fun ScheduleSettingsShortcut(viewModel: OtherViewModel, target: ScheduleSetting) {
    SettingsLinkRow(
        title = target.title,
        subtitle = "Показать в настройках расписания",
        icon = Icons.Default.Link,
        onClick = { viewModel.navigateToSubScreen(OtherSubScreen.SCHEDULE_SETTINGS, focus = target) }
    )
}
