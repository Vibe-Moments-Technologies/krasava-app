package com.jetbrains.kmpapp.screens.schedule
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import com.jetbrains.kmpapp.screens.components.calendarExpandGesture
import com.jetbrains.kmpapp.screens.components.LocalAppMotion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.CalendarExpandState
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.screens.components.getLessonDotColor
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape

private const val BASE_PAGE = 1000

@Composable
fun WeekCalendarStrip(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    lessonSummaries: Map<LocalDate, DayLessonSummary> = emptyMap(),
    onTitleClick: () -> Unit = {},
    onCollapse: () -> Unit = {},
    swipeCollapseEnabled: Boolean = false,
    expandState: CalendarExpandState = CalendarExpandState.WEEK,
    onExpandStateChange: (CalendarExpandState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val today = DateUtils.today()
    val baseMonday = DateUtils.getWeekDates(today).first()

    val selectedMonday = DateUtils.getWeekDates(selectedDate).first()
    val weeksOffset = (baseMonday.daysUntil(selectedMonday) / 7)
    val targetPage = BASE_PAGE + weeksOffset

    val pagerState = rememberPagerState(
        initialPage = targetPage,
        pageCount = { 2000 }
    )
    val scope = rememberCoroutineScope()

    // Автопрокрутка ленты — ТОЛЬКО когда выбранная неделя не видна.
    //
    // Баг с устройства владельца: в режиме «две недели» тап по дню во второй
    // строке (это следующая неделя) перелистывал ленту так, что эта неделя
    // становилась первой, — хотя она и так была на экране. Причина в прежней
    // проверке «понедельник текущей страницы != понедельник выбранного дня»:
    // в двухнедельном режиме выбранная неделя легально может быть второй
    // строкой. Отсюда и несогласованность: после ручного возврата лента уже
    // стояла на нужной странице, и повторный тап по той же строке ничего не
    // перелистывал (ключ эффекта не менялся).
    //
    // Теперь окно видимости совпадает с фактической вёрсткой: 1 неделя в WEEK
    // и 2 в TWO_WEEKS. Прокрутка нужна, только когда выбранная неделя выпала
    // из окна: дальний переход из пикера месяца, свайп списка пар через две
    // недели, схлопывание TWO_WEEKS → WEEK, когда выбор был во второй строке.
    LaunchedEffect(selectedMonday, expandState) {
        val currentMonday = baseMonday.plus(DatePeriod(days = (pagerState.currentPage - BASE_PAGE) * 7))
        val weeksAhead = currentMonday.daysUntil(selectedMonday) / 7
        val needsScroll = calendarStripNeedsScroll(
            weeksAhead = weeksAhead,
            twoWeeksMode = expandState == CalendarExpandState.TWO_WEEKS
        )
        // При быстром развороте жеста не оставляем ленту между неделями.
        // Ручные свайпы ленты и стрелки по-прежнему независимы от списка пар.
        if (needsScroll) pagerState.scrollToPage(targetPage)
    }

    // Active displayed week Monday — первая строка ленты.
    val currentWeekMonday = baseMonday.plus(DatePeriod(days = (pagerState.currentPage - BASE_PAGE) * 7))
    // Видимое окно: вторая строка в TWO_WEEKS тоже на экране, поэтому
    // заголовок и «Сегодня» считают видимой и её — иначе выделенный день во
    // второй строке не попадал бы в окно и заголовок показывал чужую неделю.
    val visibleWeeks = if (expandState == CalendarExpandState.TWO_WEEKS) 2 else 1
    val visibleEnd = currentWeekMonday.plus(DatePeriod(days = 7 * visibleWeeks))
    val todayInCurrentWeek = today >= currentWeekMonday && today < visibleEnd
    // Месяц в заголовке — от ВЫБРАННОГО дня, не от понедельника недели
    // (репорт владельца: пограничная неделя 27 окт–1 ноя показывала
    // «Октябрь», хотя пользователь на Вс=1 ноября). Выбран день другой
    // недели (листнули, но не тапнули) — берём середину видимой недели,
    // чтобы заголовок следовал за листанием.
    val headerDate = if (selectedDate >= currentWeekMonday && selectedDate < visibleEnd) {
        selectedDate
    } else {
        currentWeekMonday.plus(DatePeriod(days = 3))
    }
    val weekInfo = DateUtils.getWeekInfo(headerDate)
    val monthTitle = DateUtils.formatMonthTitle(headerDate.month)
    val year = headerDate.year

    Column(
        modifier = modifier
            .fillMaxWidth()
            .calendarExpandGesture(
                onSwipeDown = {
                    val next = expandState.onSwipeDown()
                    if (next != expandState) onExpandStateChange(next)
                },
                onSwipeUp = {
                    val next = expandState.onSwipeUp()
                    if (next != expandState) {
                        onExpandStateChange(next)
                    } else if (expandState == CalendarExpandState.WEEK && swipeCollapseEnabled) {
                        onCollapse()
                    }
                }
            )
    ) {
        // Month, Year, Week bar with navigation arrows & Сегодня button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    scope.launch {
                        if (pagerState.currentPage > 0) {
                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                        }
                    }
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Предыдущая неделя",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlitchText(
                    text = "$monthTitle $year • ${weekInfo.weekNumber} неделя",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onTitleClick() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )

                if (!todayInCurrentWeek) {
                    Spacer(modifier = Modifier.width(8.dp))
                    androidx.compose.material3.Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.clickable {
                            scope.launch {
                                pagerState.animateScrollToPage(BASE_PAGE)
                            }
                            onDateSelected(today)
                        }
                    ) {
                        GlitchText(
                            text = "Сегодня",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = {
                    scope.launch {
                        if (pagerState.currentPage < 1999) {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Следующая неделя",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Week Days Pager
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().then(
                if (LocalAppMotion.current.effectsAllowed) Modifier.animateContentSize(tween(190))
                else Modifier
            )
        ) { page ->
            val pageMonday = baseMonday.plus(DatePeriod(days = (page - BASE_PAGE) * 7))
            val weekDates = (0..6).map { pageMonday.plus(DatePeriod(days = it)) }

            // Раскрытие в две недели (issue #3): автору важно видеть чётную и
            // нечётную недели рядом. Вторая строка — соседняя неделя, чтобы
            // чётная/нечётная всегда были в паре.
            val secondRowDates = if (expandState == CalendarExpandState.TWO_WEEKS) {
                val secondMonday = pageMonday.plus(DatePeriod(days = 7))
                (0..6).map { secondMonday.plus(DatePeriod(days = it)) }
            } else {
                null
            }

            Column {
                WeekRow(
                    weekDates = weekDates,
                    selectedDate = selectedDate,
                    today = today,
                    lessonSummaries = lessonSummaries,
                    onDateSelected = onDateSelected
                )

                if (secondRowDates != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    WeekRow(
                        weekDates = secondRowDates,
                        selectedDate = selectedDate,
                        today = today,
                        lessonSummaries = lessonSummaries,
                        onDateSelected = onDateSelected,
                        weekParityLabel = parityLabel(secondRowDates.first())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Разделитель — просто разделитель, без зоны жеста.
        androidx.compose.material3.HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    }
}

/**
 * Нужна ли автопрокрутка ленты, чтобы выбранная неделя попала в видимое окно.
 *
 * [weeksAhead] — на сколько недель выбранная неделя впереди понедельника
 * текущей страницы (отрицательно, если позади). [twoWeeksMode] — видны две
 * строки (окно = 2 недели), иначе одна. Чистая функция — покрыта тестами
 * [com.jetbrains.kmpapp.screens.schedule.CalendarStripScrollTest], чтобы
 * окно видимости нельзя было рассинхронизировать с вёрсткой незаметно.
 */
internal fun calendarStripNeedsScroll(weeksAhead: Int, twoWeeksMode: Boolean): Boolean {
    val visibleWeeks = if (twoWeeksMode) 2 else 1
    return weeksAhead !in 0 until visibleWeeks
}

/** Подпись чётности недели для второй строки двухнедельного режима. */
private fun parityLabel(monday: LocalDate): String {
    val info = DateUtils.getWeekInfo(monday)
    return if (info.isEven) "чётная" else "нечётная"
}

/** Одна строка дней недели (общая для одно- и двухнедельного режимов). */
@Composable
private fun WeekRow(
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    today: LocalDate,
    lessonSummaries: Map<LocalDate, DayLessonSummary>,
    onDateSelected: (LocalDate) -> Unit,
    weekParityLabel: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val isDark = androidx.compose.foundation.isSystemInDarkTheme()

        weekDates.forEach { date ->
            val isSelected = date == selectedDate
            val isToday = date == today
            val summary = lessonSummaries[date]
            val lessonTypes = summary?.lessonTypes ?: emptyList()
            val row1 = lessonTypes.take(5)
            val row2 = lessonTypes.drop(5).take(5)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onDateSelected(date) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                GlitchText(
                    text = DateUtils.formatDayOfWeekShort(date.dayOfWeek),
                    fontSize = 11.5.sp,
                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Medium,
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isToday -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                Spacer(modifier = Modifier.height(3.dp))

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .then(
                            when {
                                isSelected -> Modifier.background(MaterialTheme.colorScheme.primary)
                                isToday -> Modifier
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                else -> Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    GlitchText(
                        text = date.day.toString(),
                        fontSize = 14.5.sp,
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.SemiBold,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))

                // Colored indicator dots matching lesson cards (1 dot per lesson)
                // Centered horizontally, wrap to row 2 if > 5 dots
                Column(
                    modifier = Modifier.height(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (row1.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.5.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row1.forEach { lessonType ->
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(getLessonDotColor(lessonType, isDark))
                                )
                            }
                        }
                    }
                    if (row2.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.5.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.5.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row2.forEach { lessonType ->
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(getLessonDotColor(lessonType, isDark))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
