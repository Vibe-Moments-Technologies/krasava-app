package com.jetbrains.kmpapp.screens.schedule
import com.jetbrains.kmpapp.screens.components.PickerOption
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.jetbrains.kmpapp.screens.components.PickerShape
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateFloatAsState
import com.jetbrains.kmpapp.screens.components.LocalAppMotion
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.HeaderButton
import com.jetbrains.kmpapp.screens.tour.tourTarget
import com.jetbrains.kmpapp.data.model.ScheduleDiff
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.badgeLabel

/** Подпись кнопки шапки — общая для слота, меню и настроек. */
internal fun HeaderButton.title(): String = when (this) {
    HeaderButton.ADD -> "Добавить"
    HeaderButton.USER_LESSON -> "Своя пара"
    HeaderButton.DAY_BADGE -> "День"
    HeaderButton.MENU -> "Меню"
}

/**
 * Иконка кнопки для списков настроек. В самой шапке кружок дня рисуется
 * числом (см. [HeaderActionButton]), но в настройках нужна иконка —
 * владелец репортил, что у опции «Кружок дня» её не было.
 */
internal fun HeaderButton.icon(): ImageVector = when (this) {
    HeaderButton.ADD -> Icons.Default.Add
    HeaderButton.USER_LESSON -> Icons.Default.EditCalendar
    HeaderButton.DAY_BADGE -> Icons.Default.CalendarToday
    HeaderButton.MENU -> Icons.Default.MoreVert
}

/**
 * Кнопка шапки: иконка либо (для кружка дня) число в кружке.
 */
@Composable
internal fun HeaderActionButton(
    button: HeaderButton,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dayNumber: Int? = null,
    expanded: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val boxModifier = modifier.size(40.dp)
    if (button == HeaderButton.DAY_BADGE) {
        Box(
            modifier = boxModifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .combinedClickable(
                    onClickLabel = "Раскрыть календарь",
                    onLongClickLabel = "Выбрать дату",
                    onLongClick = onLongClick,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            GlitchText(
                text = dayNumber?.toString() ?: "•",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    } else {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = boxModifier,
            colors = if (button == HeaderButton.ADD || expanded) IconButtonDefaults.filledIconButtonColors()
                else IconButtonDefaults.filledTonalIconButtonColors()
        ) {
            Icon(
                imageVector = button.icon(),
                contentDescription = button.title(),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun ScheduleTopBar(
    selectedTarget: ScheduleTarget?,
    selectorModifier: Modifier,
    activeDiff: ScheduleDiff?,
    onSelectorClick: () -> Unit,
    onDiffClick: () -> Unit,
    visibleButtons: List<HeaderButton>,
    onButtonClick: (HeaderButton) -> Unit,
    modifier: Modifier = Modifier,
    calendarBadgeDay: Int? = null,
    onCalendarBadgeLongClick: () -> Unit = {},
    menuExpanded: Boolean,
    selectorExpanded: Boolean,
    menuModifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Капсула группы — единственное СЖИМАЕМОЕ звено левой половины:
            // при нехватке места название уходит в многоточие, а бейдж
            // изменений сохраняет ширину и не переносится на две строки.
            Box(modifier = Modifier.weight(1f, fill = false)) {
                Row(
                    modifier = selectorModifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onSelectorClick)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlitchText(
                        modifier = Modifier.weight(1f, fill = false),
                        text = selectedTarget?.targetTitle ?: "Выберите расписание",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val rotation by animateFloatAsState(
                        if (selectorExpanded) 180f else 0f, tween(if (LocalAppMotion.current.effectsAllowed) 160 else 0)
                    )
                    Icon(
                        modifier = Modifier.rotate(rotation),
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Выбрать расписание",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (activeDiff != null && activeDiff.items.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                // «±N» вместо «Diff (N)»: короче вдвое, ширина не плавает
                // (число ограничено в badgeLabel), перенос запрещён.
                Box(
                    modifier = Modifier
                        .widthIn(min = 40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable(onClickLabel = "Посмотреть изменения расписания", onClick = onDiffClick)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlitchText(
                        text = activeDiff.badgeLabel(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // ПРАВАЯ группа: до трёх выбранных кнопок.
        //
        // Владелец: «выбор до 3 любых кнопок, включая меню». Меню — обычный
        // вариант: если оно выбрано, тап открывает пузырёк с НЕ выбранными
        // кнопками; если не выбрано — в шапке его нет.
        Row(verticalAlignment = Alignment.CenterVertically) {
            visibleButtons.forEachIndexed { index, button ->
                if (index > 0) Spacer(modifier = Modifier.width(8.dp))
                HeaderActionButton(
                    button = button,
                    modifier = if (button == HeaderButton.MENU) menuModifier else Modifier.tourTarget("schedule.${button.id}"),
                    dayNumber = calendarBadgeDay,
                    expanded = button == HeaderButton.MENU && menuExpanded,
                    onLongClick = if (button == HeaderButton.DAY_BADGE) onCalendarBadgeLongClick else null,
                    onClick = { onButtonClick(button) }
                )
            }
        }
    }
}

@Composable
internal fun HeaderButtonBubble(
    buttons: List<HeaderButton>,
    onButtonClick: (HeaderButton) -> Unit,
    modifier: Modifier,
    visible: Boolean
) {
    AnimatedVisibility(
        visible = visible && buttons.isNotEmpty(),
        enter = headerMenuEnter,
        exit = headerMenuExit,
        modifier = modifier
    ) {
        Surface(
            shape = PickerShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp
        ) {
            Column(Modifier.width(208.dp).verticalScroll(rememberScrollState()).padding(4.dp)) {
                buttons.forEach { button ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .clickable { onButtonClick(button) }
                            .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(button.icon(), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                        GlitchText(
                            when (button) {
                                HeaderButton.DAY_BADGE -> "Календарь"
                                HeaderButton.ADD -> "Добавить расписание"
                                else -> button.title()
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScheduleSelector(
    targets: List<ScheduleTarget>,
    selected: ScheduleTarget?,
    onSelect: (ScheduleTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = PickerShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp
    ) {
        val state = rememberLazyListState(
            initialFirstVisibleItemIndex = (targets.indexOfFirst { it.id == selected?.id } - 1).coerceAtLeast(0)
        )
        LazyColumn(Modifier.heightIn(max = 360.dp).padding(4.dp), state = state) {
            items(targets, key = { it.id }) { target ->
                PickerOption(target.targetTitle, target.id == selected?.id, target.displayTypeName) {
                    onSelect(target)
                }
            }
        }
    }
}

internal val headerMenuEnter = fadeIn(tween(160)) + expandVertically(tween(220), expandFrom = Alignment.Top)
internal val headerMenuExit = fadeOut(tween(120)) + shrinkVertically(tween(160), shrinkTowards = Alignment.Top)
