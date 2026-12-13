package com.jetbrains.kmpapp.screens.schedule
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Surface
import com.jetbrains.kmpapp.data.model.CalendarExpandState
import com.jetbrains.kmpapp.data.model.HeaderButton
import com.jetbrains.kmpapp.data.presentation.LessonPresenter
import com.jetbrains.kmpapp.data.model.RefreshStatus
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.screens.components.LayeredNavHost
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlin.math.abs

/**
 * Дата, соответствующая ОСТАНОВИВШЕЙСЯ странице пейджера.
 * Вынесено отдельно, чтобы граница пятницы/понедельника и обратные переходы
 * проверялись тестами, а не зависели от индекса дня недели.
 */
internal fun dateForSettledPage(
    today: LocalDate,
    basePage: Int,
    settledPage: Int
): LocalDate = today.plus(DatePeriod(days = settledPage - basePage))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    modifier: Modifier = Modifier,
    // Значок QR в шапке: переход в раздел сканера (не null, когда
    // настройка «Кнопка сканера QR» включена).
    onOpenQrScanner: (() -> Unit)? = null
) {
    val selectedLessonForDetail by viewModel.selectedLessonForDetail.collectAsState()

    LayeredNavHost(
        screen = selectedLessonForDetail,
        parentScreen = null,
        onBackToParent = { viewModel.selectLessonForDetail(null) },
        // Возврат из другой вкладки с открытым детальным экраном — без въезда.
        initiallyRevealed = remember { selectedLessonForDetail != null },
        rootContent = {
            ScheduleMainContent(
                viewModel = viewModel,
                onOpenQrScanner = onOpenQrScanner
            )
        },
        screenContent = { screen, back ->
            val selection = screen as ScheduleViewModel.LessonSelection
            LessonDetailScreen(
                lesson = selection.lesson,
                targetId = selection.targetId,
                owner = selection.owner,
                onBack = back,
                onDeleteUserLesson = { lessonToDelete, scope ->
                    viewModel.deleteUserLesson(lessonToDelete, scope)
                    back()
                }
            )
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleMainContent(
    viewModel: ScheduleViewModel,
    modifier: Modifier = Modifier,
    onOpenQrScanner: (() -> Unit)? = null
) {
    val savedTargets by viewModel.savedTargets.collectAsState()
    val selectedTarget by viewModel.selectedTarget.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val days by viewModel.days.collectAsState()
    val currentDays = days.takeIf { it.targetId == selectedTarget?.id } ?: ScheduleDays.Empty
    val showEmptyLessons by viewModel.showEmptyLessons.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val activeDiff by viewModel.activeDiff.collectAsState()
    val refreshStatus by viewModel.refreshStatus.collectAsState()
    val dayLessonSummaries = currentDays.summaries
    val showLessonProgress by viewModel.showLessonProgress.collectAsState()
    val showEmptyLessonProgress by viewModel.showEmptyLessonProgress.collectAsState()
    val showBreakProgress by viewModel.showBreakProgress.collectAsState()
    val calendarCollapsed by viewModel.calendarCollapsed.collectAsState()
    val calendarSwipeCollapse by viewModel.calendarSwipeCollapse.collectAsState()
    val calendarExpandState by viewModel.calendarExpandState.collectAsState()
    val autoScrollToCurrentLesson by viewModel.autoScrollToCurrentLesson.collectAsState()
    val showAbbreviatedNames by viewModel.showAbbreviatedNames.collectAsState()
    val cardSize by viewModel.lessonCardSize.collectAsState()
    val notes by viewModel.lessonNotes.collectAsState()
    val presenter = remember(selectedTarget, cardSize, showAbbreviatedNames, savedTargets) {
        LessonPresenter(selectedTarget, cardSize, showAbbreviatedNames,
            if (selectedTarget?.isCombo == true) savedTargets.associateBy { it.id } else emptyMap())
    }
    val cards = remember(presenter, notes) { ScheduleCards(presenter, notes) }
    // Значение НЕ читаем здесь: тик раз в 30 секунд не должен пересобирать
    // всё дерево расписания. State уходит вниз и читается только в карточках
    // «сегодня» (см. LessonCard).
    val currentMinutesState = viewModel.currentMinutes.collectAsState()
    val isVpnActive by viewModel.isVpnActive.collectAsState()
    val vpnWarningEnabled by viewModel.vpnWarningEnabled.collectAsState()
    // Слот доп. кнопки в шапке (одна кнопка + меню): выбор живёт в настройках
    // («Кнопки шапки расписания»), здесь только читаем и рисуем.
    val headerButtons by viewModel.headerButtons.collectAsState()
    // Пузырёк меню кнопок открыт. Состояние экрана (не хранилища): закрылся
    // переходом по табу — и ладно, это не настройка пользователя.
    var headerMenuOpen by remember { mutableStateOf(false) }
    var isVpnBannerDismissed by remember(isVpnActive, vpnWarningEnabled) { mutableStateOf(false) }

    var showAddSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Месячный календарь: по тапу на «Сентябрь 2026 • N неделя» или долгому
    // нажатию на кружок дня в топбаре (когда лента свёрнута).
    var showMonthPicker by remember { mutableStateOf(false) }

    var showDiffSheet by remember { mutableStateOf(false) }
    val diffSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showUserLessonSheet by remember { mutableStateOf(false) }
    var showUserLessonDatePicker by remember { mutableStateOf(false) }
    var userLessonForm by remember { mutableStateOf(UserLessonForm(date = selectedDate)) }
    val userLessonSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val scope = rememberCoroutineScope()
    // Пузырёк не должен висеть поверх шторок и месячного календаря: любое
    // из этих окон закрывает его. Иначе пузырёк оставался бы «сиротой» над
    // открытой шторкой и ловил бы тапы, предназначенные ей.
    LaunchedEffect(showAddSheet, showDiffSheet, showUserLessonSheet, showMonthPicker) {
        if (showAddSheet || showDiffSheet || showUserLessonSheet || showMonthPicker) {
            headerMenuOpen = false
        }
    }
    // НЕ закрываем пузырёк здесь: при смене дня/расписания этот эффект
    // срабатывал сразу после тапа по кнопке меню и мгновенно отменял его —
    // кнопка выглядела неработающей. Закрытие происходит только по явному
    // действию: выбор пункта, повторный тап по меню или открытие шторки ниже.
    val isToday = selectedDate == com.jetbrains.kmpapp.data.model.DateUtils.today()
    val basePage = 1000
    val today = com.jetbrains.kmpapp.data.model.DateUtils.today()
    val selectedPage = basePage + today.daysUntil(selectedDate)
    val pagerState = rememberPagerState(initialPage = selectedPage, pageCount = { 2001 })

    LaunchedEffect(selectedDate) {
        val targetPage = basePage + today.daysUntil(selectedDate)
        if (pagerState.currentPage != targetPage && !pagerState.isScrollInProgress) {
            // Дальние дни — мгновенно (иначе долгий «полёт» через страницы),
            // соседний день — обычная анимация.
            if (abs(targetPage - pagerState.currentPage) > 1) {
                pagerState.scrollToPage(targetPage)
            } else {
                pagerState.animateScrollToPage(targetPage)
            }
        }
    }

    LaunchedEffect(pagerState) {
        // Дату берём ТОЛЬКО с фактически остановившейся страницы.
        //
        // Регрессия: когда здесь был currentPage, он менялся ещё во время
        // свайпа/анимации. selectDate запускал LaunchedEffect(selectedDate),
        // который начинал animateScrollToPage заново. На границе пятницы и
        // понедельника два эффекта могли гонять пейджер туда-сюда между
        // текущей и следующей неделей и уходить в прошлое.
        // settledPage меняется один раз после остановки — обратный вызов
        // selectDate уже не мешает остановившейся анимации.
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val date = dateForSettledPage(today, basePage, page)
            if (date != selectedDate) viewModel.selectDate(date)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ScheduleTopBar(
                selectedTarget = selectedTarget,
                savedTargets = savedTargets,
                isLoading = isLoading,
                activeDiff = activeDiff,
                onSelectTarget = { viewModel.selectTarget(it) },
                onDiffClick = { showDiffSheet = true },
                onAddClick = { showAddSheet = true },
                // «Своя пара» доступна всегда: если расписание ещё не выбрано,
                // открываем выбор расписания, а не молча глотаем нажатие.
                onAddUserLessonClick = {
                    if (selectedTarget != null) {
                        userLessonForm = UserLessonForm(date = selectedDate)
                        showUserLessonSheet = true
                    } else {
                        showAddSheet = true
                    }
                },
                calendarBadgeDay = if (selectedTarget != null && calendarCollapsed) selectedDate.day else null,
                onCalendarBadgeClick = { viewModel.setCalendarCollapsed(false) },
                onCalendarBadgeLongClick = { showMonthPicker = true },
                // QR — обычная кнопка шапки, отдельного тумблера больше нет.
                onQrScannerClick = onOpenQrScanner,
                headerButtons = headerButtons,
                menuOpen = headerMenuOpen,
                onMenuToggle = { headerMenuOpen = !headerMenuOpen }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
            if (selectedTarget == null) {
                // No schedule selected yet
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        GlitchText(
                            text = "Расписание не выбрано",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        GlitchText(
                            text = "Добавьте группу, преподавателя или аудиторию, чтобы просматривать расписание занятий",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { showAddSheet = true },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            GlitchText("Добавить расписание", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // Week calendar strip with navigation bar
                androidx.compose.animation.AnimatedVisibility(
                    visible = !calendarCollapsed,
                    enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
                ) {
                    WeekCalendarStrip(
                        selectedDate = selectedDate,
                        onDateSelected = { viewModel.selectDate(it) },
                        lessonSummaries = dayLessonSummaries,
                        onTitleClick = { showMonthPicker = true },
                        onCollapse = { viewModel.setCalendarCollapsed(true) },
                        swipeCollapseEnabled = calendarSwipeCollapse,
                        expandState = calendarExpandState,
                        onExpandStateChange = { state ->
                            if (state == CalendarExpandState.MONTH) {
                                // Третья ступень — не вёрстка в ленте, а
                                // месячный оверлей: он уже показывает точки
                                // пар по всему месяцу. Состояние ленты
                                // остаётся TWO_WEEKS: после закрытия оверлея
                                // свайп вниз снова его откроет.
                                showMonthPicker = true
                            } else {
                                viewModel.setCalendarExpandState(state)
                            }
                        },
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }

                // Серверы МИРЭА доступны только с IP России: при включённом
                // VPN расписание не обновится — предупреждаем заранее.
                if (isVpnActive && vpnWarningEnabled && !isVpnBannerDismissed) {
                    LaunchedEffect(Unit) {
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFE0B2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = null,
                                tint = Color(0xFF8A4B08),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            GlitchText(
                                text = "Включён VPN — расписание может не обновиться",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF5D3508),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { isVpnBannerDismissed = true },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Скрыть предупреждение",
                                    tint = Color(0xFF8A4B08),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                PullToRefreshBox(
                    isRefreshing = isLoading,
                    onRefresh = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val pageDate = today.plus(DatePeriod(days = page - basePage))
                        val pageSlots = remember(pageDate, currentDays, showEmptyLessons) {
                            currentDays.slots(pageDate, showEmptyLessons)
                        }
                        key(pageDate) {
                            // Стартуем с сохранённой позиции дня и пишем её
                            // обратно: открытие подстраницы больше не сбрасывает
                            // день к первой паре.
                            val pageListState = remember(pageDate) {
                                LazyListState(
                                    firstVisibleItemIndex = viewModel.scrollPositionFor(pageDate)
                                )
                            }
                            LaunchedEffect(pageListState) {
                                snapshotFlow { pageListState.firstVisibleItemIndex }
                                    .collect { viewModel.saveScrollPosition(pageDate, it) }
                            }
                            DaySchedulePage(
                                date = pageDate,
                                slots = pageSlots,
                                listState = pageListState,
                                errorMessage = errorMessage,
                                currentMinutesState = currentMinutesState,
                                showLessonProgress = showLessonProgress,
                                showEmptyLessonProgress = showEmptyLessonProgress,
                                showBreakProgress = showBreakProgress,
                                cards = cards,
                                autoScrollToCurrentLesson = autoScrollToCurrentLesson,
                                canAutoScroll = { viewModel.canAutoScroll(it, selectedTarget?.id) },
                                markAutoScrolled = { viewModel.markAutoScrolled(it, selectedTarget?.id) },
                                onRetry = { viewModel.refresh() },
                                onLessonClick = { viewModel.selectLessonForDetail(it, presenter.ownerOf(it)) },
                                hiddenLessonIds = currentDays.hiddenIds,
                                onHideLesson = { viewModel.hideLesson(it) },
                                onShowLesson = { viewModel.showLesson(it) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Пузырёк меню кнопок шапки — НАД областью «Ноябрь 2026 • 12 неделя».
        //
        // Оверлей, а не элемент Column (как бейдж обновления ниже): пузырёк
        // НАКРЫВАЕТ заголовок календаря и ничего не сдвигает. Если бы он лежал
        // в Column, лента и весь список прыгали бы вниз при каждом открытии.
        // Показан и без выбранного расписания: кнопка меню есть всегда,
        // значит до неё должно быть можно добраться в любом состоянии.
        val bubbleButtons = rememberBubbleHeaderButtons(
            hasTarget = selectedTarget != null,
            calendarCollapsed = calendarCollapsed,
            selectedButtons = headerButtons
        )
        HeaderButtonBubble(
            buttons = bubbleButtons,
            // Пузырёк имеет смысл только если кнопка меню выбрана.
            visible = headerMenuOpen && HeaderButton.MENU in headerButtons,
            calendarBadgeDay = if (calendarCollapsed) selectedDate.day else null,
            onButtonClick = { button ->
                headerMenuOpen = false
                when (button) {
                    HeaderButton.ADD -> showAddSheet = true
                    HeaderButton.USER_LESSON -> {
                        userLessonForm = UserLessonForm(date = selectedDate)
                        showUserLessonSheet = true
                    }
                    HeaderButton.QR -> onOpenQrScanner?.invoke()
                    HeaderButton.DAY_BADGE -> viewModel.setCalendarCollapsed(false)
                    HeaderButton.MENU -> Unit // в пузырьке меню не показываем
                }
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, start = 16.dp, end = 16.dp)
        )

        // Floating update badge overlay (appears OVER the calendar and cards without shifting anything)
        androidx.compose.animation.AnimatedVisibility(
            visible = refreshStatus != null,
            enter = slideInVertically { -it } + androidx.compose.animation.fadeIn(),
            exit = slideOutVertically { -it } + androidx.compose.animation.fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
        ) {
                val status = refreshStatus
                if (status != null) {
                    val isSuccess = status is RefreshStatus.Success
                    val bgColor = if (isSuccess) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                    val textColor = if (isSuccess) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                    val text = when (status) {
                        is RefreshStatus.Success -> status.message
                        is RefreshStatus.Error -> "Ошибка (${status.code.code}): ${status.code.shortTitle}"
                    }
                    val icon = if (isSuccess) Icons.Default.Check else Icons.Default.Warning

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = bgColor,
                        shadowElevation = 8.dp,
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .clickable { viewModel.dismissStatusBadge() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = textColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            GlitchText(
                                text = text,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                        }
                    }
                }
            }

        // Месячный календарь — оверлей поверх всего экрана (НЕ Dialog:
        // диалоговые окна Compose на iOS падали при смене месяца).
        if (showMonthPicker) {
            com.jetbrains.kmpapp.screens.components.MonthPickerOverlay(
                initialDate = selectedDate,
                lessonSummaries = dayLessonSummaries,
                onDatePicked = { viewModel.selectDate(it) },
                onDismiss = { showMonthPicker = false }
            )
        }

        // Выбор даты для «Своей пары»: шторка на время прячется, чтобы
        // полноэкранный календарь не оказался под ней.
        if (showUserLessonDatePicker) {
            com.jetbrains.kmpapp.screens.components.MonthPickerOverlay(
                initialDate = userLessonForm.date,
                lessonSummaries = dayLessonSummaries,
                onDatePicked = {
                    userLessonForm = userLessonForm.copy(date = it)
                    showUserLessonDatePicker = false
                },
                onDismiss = { showUserLessonDatePicker = false }
            )
        }
        }
    }

    if (showAddSheet) {
        AddScheduleBottomSheet(
            sheetState = sheetState,
            onDismiss = {
                scope.launch { sheetState.hide() }.invokeOnCompletion {
                    showAddSheet = false
                }
            },
            onSearch = { viewModel.search(it) },
            onSelectTarget = { target ->
                viewModel.addAndSelectTarget(target)
            }
        )
    }

    if (showDiffSheet && activeDiff != null) {
        ScheduleDiffBottomSheet(
            diff = activeDiff!!,
            sheetState = diffSheetState,
            onDismiss = {
                scope.launch { diffSheetState.hide() }.invokeOnCompletion {
                    showDiffSheet = false
                }
            },
            onAccept = {
                viewModel.dismissDiff()
                scope.launch { diffSheetState.hide() }.invokeOnCompletion {
                    showDiffSheet = false
                }
            }
        )
    }

    if (showUserLessonSheet && !showUserLessonDatePicker) {
        UserLessonBottomSheet(
            sheetState = userLessonSheetState,
            form = userLessonForm,
            onFormChange = { userLessonForm = it },
            onPickDate = { showUserLessonDatePicker = true },
            onDismiss = {
                scope.launch { userLessonSheetState.hide() }.invokeOnCompletion {
                    showUserLessonSheet = false
                }
            },
            onSubmit = {
                val form = userLessonForm
                val bell = form.bellNumber
                if (bell != null) {
                    viewModel.addUserLesson(
                        subject = form.subject,
                        date = form.date,
                        bellNumber = bell,
                        teacher = form.teacher,
                        auditorium = form.auditorium,
                        groups = form.groups,
                        repeatEven = form.repeatEven,
                        repeatOdd = form.repeatOdd
                    )
                    scope.launch { userLessonSheetState.hide() }.invokeOnCompletion {
                        showUserLessonSheet = false
                        userLessonForm = UserLessonForm(date = form.date)
                    }
                }
            }
        )
    }
}
