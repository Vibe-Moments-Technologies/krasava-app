package com.jetbrains.kmpapp.screens.schedule
import androidx.compose.ui.platform.LocalDensity
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler
import com.jetbrains.kmpapp.screens.components.calendarExpandGesture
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Surface
import com.jetbrains.kmpapp.data.model.CalendarExpandState
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.DemoSchedule
import com.jetbrains.kmpapp.data.model.LessonNoteIndex
import com.jetbrains.kmpapp.data.model.HeaderButton
import com.jetbrains.kmpapp.data.model.availableHeaderButtons
import com.jetbrains.kmpapp.data.model.bubbleHeaderButtons
import com.jetbrains.kmpapp.data.model.normalizeHeaderSelection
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.jetbrains.kmpapp.data.model.ScheduleTargetType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.screens.components.LayeredNavHost
import com.jetbrains.kmpapp.screens.tour.PageTour
import com.jetbrains.kmpapp.screens.tour.LocalTours
import com.jetbrains.kmpapp.screens.tour.tourTarget
import com.jetbrains.kmpapp.screens.map.MapScreen
import com.jetbrains.kmpapp.screens.map.RoomDestination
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

/** Единый расчёт даты для страницы, подсветки календаря и сохранённого выбора. */
internal fun dateForSchedulePage(
    today: LocalDate,
    basePage: Int,
    page: Int
): LocalDate = today.plus(DatePeriod(days = page - basePage))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    overlayAllowed: Boolean = true,
    modifier: Modifier = Modifier,
    onOpenQrScanner: (() -> Unit)? = null
) {
    val visible = com.jetbrains.kmpapp.screens.components.LocalBackHandlerEnabled.current
    val selectedLessonForDetail by viewModel.selectedLessonForDetail.collectAsState()
    val timetableVisible = visible && selectedLessonForDetail == null
    androidx.compose.runtime.DisposableEffect(timetableVisible, viewModel) {
        viewModel.setVisible(timetableVisible)
        onDispose { viewModel.setVisible(false) }
    }

    LayeredNavHost(
        screen = selectedLessonForDetail,
        parentScreen = null,
        onBackToParent = { viewModel.selectLessonForDetail(null) },
        // Возврат из другой вкладки с открытым детальным экраном — без въезда.
        initiallyRevealed = remember { selectedLessonForDetail != null },
        rootContent = {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // Keep the first lesson above the dock when the week title wraps.
                val minCalendarHeight = if (LocalDensity.current.fontScale > 1.2f) 500.dp else 420.dp
                ScheduleMainContent(
                    viewModel = viewModel,
                    tabVisible = visible,
                    overlayAllowed = overlayAllowed && selectedLessonForDetail == null,
                    shortWindow = maxHeight < minCalendarHeight,
                    onOpenQrScanner = onOpenQrScanner
                )
            }
        },
        screenContent = { screen, back ->
            val selection = screen as ScheduleViewModel.LessonSelection
            var search by remember(selection) { mutableStateOf<Pair<String, ScheduleTargetType>?>(null) }
            var destination by remember(selection) { mutableStateOf<RoomDestination?>(null) }
            LayeredNavHost(
                screen = destination,
                parentScreen = null,
                onBackToParent = { destination = null },
                swipeGestureEnabled = { false },
                rootContent = {
                    PageTour(lessonTour, ready = search == null)
                    LessonDetailScreen(
                        onShowMap = { destination = it },
                        onSearch = { query, type -> search = query to type },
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
                screenContent = { room, closeMap ->
                    if (visible) {
                        PlatformBackHandler(onBack = closeMap)
                        MapScreen(destination = room as RoomDestination, onBack = closeMap)
                    }
                }
            )
            search?.let { (query, type) ->
                val savedTargets by viewModel.savedTargets.collectAsState()
                AddScheduleBottomSheet(
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    savedTargets = savedTargets,
                    initialQuery = query,
                    initialType = type,
                    onSearch = viewModel::search,
                    onDismiss = { search = null },
                    onSelectTarget = {
                        viewModel.addAndSelectTarget(it)
                        back()
                    }
                )
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleMainContent(
    viewModel: ScheduleViewModel,
    tabVisible: Boolean,
    overlayAllowed: Boolean,
    shortWindow: Boolean,
    onOpenQrScanner: (() -> Unit)? = null
) {
    val savedTargets by viewModel.savedTargets.collectAsState()
    val actualTarget by viewModel.selectedTarget.collectAsState()
    val basePage = 1000
    val anchor = remember { DateUtils.today() }
    val pagerState = rememberPagerState(
        initialPage = basePage + anchor.daysUntil(viewModel.selectedDate.value),
        pageCount = { 2001 }
    )
    fun pageDate(page: Int) = dateForSchedulePage(anchor, basePage, page)
    val today by viewModel.today.collectAsState()
    val days by viewModel.days.collectAsState()
    val actualDays = days.takeIf { it.targetId == actualTarget?.id } ?: ScheduleDays.Empty
    val session = LocalTours.current?.session
    // Snapshot the choice on Start. A background refresh must not replace the tour's cards mid-step.
    val preview = if (session?.tour === scheduleTour && session.step != null) {
        remember(session, today) { actualDays.demoIfEmpty(pageDate(pagerState.currentPage), today) }
    } else null
    // В туре подменяем только отображение, сохраняя исходную дату в пейджере.
    fun displayDate(page: Int) = if (preview == null) pageDate(page)
        else dateForSchedulePage(preview.date, pagerState.currentPage, page)
    // Изменение страницы обновляет подписанные на дату шапку и календарь, не весь экран.
    val selectedDate by remember(pagerState, preview) {
        derivedStateOf { displayDate(pagerState.currentPage) }
    }
    val selectedTarget = if (preview != null) DemoSchedule.target else actualTarget
    val currentDays = preview?.days ?: actualDays
    val showEmptyLessons by viewModel.showEmptyLessons.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val latestDiff by viewModel.activeDiff.collectAsState()
    val activeDiff = latestDiff?.takeIf { it.targetId == selectedTarget?.id }
    val refreshStatus by viewModel.refreshStatus.collectAsState()
    val dayLessonSummaries = currentDays.summaries
    val showLessonProgress by viewModel.showLessonProgress.collectAsState()
    val showEmptyLessonProgress by viewModel.showEmptyLessonProgress.collectAsState()
    val showBreakProgress by viewModel.showBreakProgress.collectAsState()
    val savedCalendarCollapsed by viewModel.calendarCollapsed.collectAsState()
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
    val cards = remember(presenter, notes, preview) {
        ScheduleCards(presenter, if (preview == null) notes else LessonNoteIndex(emptyList()))
    }
    // Значение НЕ читаем здесь: тик раз в 30 секунд не должен пересобирать
    // всё дерево расписания. State уходит вниз и читается только в карточках
    // «сегодня» (см. LessonCard).
    val currentMinutesState = viewModel.currentMinutes.collectAsState()
    val floatingQr by viewModel.qrButtonEnabled.collectAsState()
    val headerButtons by viewModel.headerButtons.collectAsState()
    // Пузырёк меню кнопок открыт. Состояние экрана (не хранилища): закрылся
    // переходом по табу — и ладно, это не настройка пользователя.
    var headerMenuOpen by remember { mutableStateOf(false) }
    var selectorOpen by remember { mutableStateOf(false) }
    var selectorAnchor by remember { mutableStateOf(Rect.Zero) }
    var selectorBounds by remember { mutableStateOf(Rect.Zero) }
    var menuBounds by remember { mutableStateOf(Rect.Zero) }
    var bubbleBounds by remember { mutableStateOf(Rect.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Месячный календарь: по тапу на «Сентябрь 2026 • N неделя» или долгому
    // нажатию на кружок дня в топбаре (когда лента свёрнута).
    var showMonthPicker by remember { mutableStateOf(false) }
    val scheduleTouched = remember { mutableStateOf(false) }
    LaunchedEffect(tabVisible) {
        if (!tabVisible) {
            selectorOpen = false
            headerMenuOpen = false
            showMonthPicker = false
            scheduleTouched.value = false
        }
    }

    var showAddSheet by remember { mutableStateOf(false) }

    var showDiffSheet by remember(selectedTarget?.id, activeDiff != null) { mutableStateOf(false) }

    var showUserLessonSheet by remember { mutableStateOf(false) }
    var showUserLessonDatePicker by remember { mutableStateOf(false) }
    var userLessonForm by remember { mutableStateOf(UserLessonForm(date = viewModel.selectedDate.value)) }

    val scope = rememberCoroutineScope()
    // Пузырёк закрывается над модальными шторками, но остаётся доступен над
    // календарём, где им можно пользоваться для переключения расписаний.
    LaunchedEffect(showAddSheet, showDiffSheet, showUserLessonSheet) {
        if (showAddSheet || showDiffSheet || showUserLessonSheet) {
            headerMenuOpen = false
            selectorOpen = false
        }
    }
    // Только явный выбор дня управляет прокруткой. Запись даты в VM не запускает её снова.
    fun openDate(date: LocalDate) {
        val target = (basePage + anchor.daysUntil(date)).coerceIn(0, pagerState.pageCount - 1)
        scope.launch {
            if (abs(target - pagerState.currentPage) > 1) pagerState.scrollToPage(target)
            else pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState, viewModel) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            viewModel.selectDate(pageDate(page))
        }
    }
    LaunchedEffect(actualTarget?.id, today) {
        if (actualTarget?.isDemo == true && pageDate(pagerState.currentPage) !in DateUtils.getWeekDates(today)) {
            openDate(today)
        }
    }

    val calendarCollapsed = savedCalendarCollapsed || shortWindow
    val hasTarget = selectedTarget != null
    val noModal = !showMonthPicker && !showAddSheet &&
        !showDiffSheet && !showUserLessonSheet && !showUserLessonDatePicker
    val unobstructed = noModal && !selectorOpen && !headerMenuOpen
    val touring = PageTour(scheduleTour, ready = unobstructed && (!isLoading || !currentDays.isEmpty))
    val (visibleButtons, bubbleButtons) = remember(headerButtons, hasTarget, calendarCollapsed) {
        val available = availableHeaderButtons(hasTarget, calendarCollapsed)
        val visible = normalizeHeaderSelection(headerButtons, available)
        visible to bubbleHeaderButtons(visible, available)
    }
    fun openCalendar() {
        showMonthPicker = shortWindow
        if (!shortWindow) viewModel.setCalendarCollapsed(false)
    }
    fun onHeaderAction(button: HeaderButton) {
        selectorOpen = false
        headerMenuOpen = button == HeaderButton.MENU && !headerMenuOpen
        when (button) {
            HeaderButton.ADD -> showAddSheet = true
            HeaderButton.USER_LESSON -> if (hasTarget) {
                userLessonForm = UserLessonForm(date = selectedDate)
                showUserLessonSheet = true
            } else {
                showAddSheet = true
            }
            HeaderButton.DAY_BADGE -> openCalendar()
            HeaderButton.MENU -> Unit
        }
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ScheduleTopBar(
                selectedTarget = selectedTarget,
                menuExpanded = headerMenuOpen,
                selectorExpanded = selectorOpen,
                modifier = if (hasTarget && calendarCollapsed && calendarSwipeCollapse && unobstructed) {
                    Modifier.calendarExpandGesture(onSwipeDown = ::openCalendar, onSwipeUp = {})
                } else Modifier,
                selectorModifier = Modifier.tourTarget("schedule.selector")
                    .onGloballyPositioned { selectorAnchor = it.boundsInRoot() },
                activeDiff = activeDiff,
                onSelectorClick = {
                    headerMenuOpen = false
                    if (savedTargets.isEmpty()) showAddSheet = true else selectorOpen = !selectorOpen
                },
                onDiffClick = { showDiffSheet = true },
                visibleButtons = visibleButtons,
                onButtonClick = ::onHeaderAction,
                calendarBadgeDay = if (hasTarget && calendarCollapsed) selectedDate.day else null,
                onCalendarBadgeLongClick = {
                    selectorOpen = false
                    headerMenuOpen = false
                    showMonthPicker = true
                },
                menuModifier = Modifier.onGloballyPositioned { menuBounds = it.boundsInRoot() }
            )
        },
        modifier = Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(Unit) {
                // Наблюдаем до дочерних обработчиков, не забирая свайп у календаря и списка.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    scheduleTouched.value = true
                    val point = origin + down.position
                    val dismissSelector = selectorOpen && point !in selectorAnchor && point !in selectorBounds
                    val dismissHeader = headerMenuOpen && point !in menuBounds && point !in bubbleBounds
                    if (dismissSelector) {
                        selectorOpen = false
                    }
                    if (dismissHeader) headerMenuOpen = false
                    // Закрывающий тап не открывает пару под меню. Свайп остаётся у списка.
                    if ((dismissSelector || dismissHeader) && point.y > maxOf(selectorAnchor.bottom, menuBounds.bottom)) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.singleOrNull() ?: break
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                        }
                    }
                }
            }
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
                        onDateSelected = ::openDate,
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
                        modifier = Modifier.tourTarget("schedule.calendar").padding(top = 4.dp, bottom = 2.dp)
                    )
                }

                PullToRefreshBox(
                    isRefreshing = preview == null && isLoading && !currentDays.isEmpty,
                    onRefresh = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    val standardFling = PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapPositionalThreshold = DaySnapThreshold,
                        snapAnimationSpec = daySnapAnimation
                    )
                    val dayFling = remember(pagerState, standardFling) { DayPagerFling(pagerState, standardFling) }
                    HorizontalPager(
                        state = pagerState,
                        flingBehavior = dayFling,
                        modifier = Modifier.fillMaxSize().pointerInput(dayFling) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                dayFling.onDown()
                            }
                        }
                    ) { page ->
                        val pageDate = displayDate(page)
                        val showGaps = showEmptyLessons && !(currentDays.isEmpty && (isLoading || errorMessage != null))
                        val pageSlots = remember(pageDate, currentDays, showGaps) {
                            currentDays.slots(pageDate, showGaps)
                        }
                        key(pageDate, preview) {
                            // Стартуем с сохранённой позиции дня и пишем её
                            // обратно: открытие подстраницы больше не сбрасывает
                            // день к первой паре.
                            val ownerId = selectedTarget?.id
                            val pageListState = remember(pageDate, ownerId) {
                                val (index, offset) = if (preview == null) viewModel.scrollPositionFor(pageDate, ownerId) else 0 to 0
                                LazyListState(index, offset)
                            }
                            if (preview == null) LaunchedEffect(pageListState) {
                                snapshotFlow { pageListState.firstVisibleItemIndex to pageListState.firstVisibleItemScrollOffset }
                                    .collect { viewModel.saveScrollPosition(pageDate, ownerId, it) }
                            }
                            DaySchedulePage(
                                date = pageDate,
                                touring = touring && page == pagerState.settledPage,
                                isToday = pageDate == today,
                                slots = pageSlots,
                                listState = pageListState,
                                errorMessage = errorMessage,
                                loading = isLoading && currentDays.isEmpty,
                                onCancel = viewModel::cancelLoad,
                                currentMinutesState = currentMinutesState,
                                showLessonProgress = showLessonProgress,
                                showEmptyLessonProgress = showEmptyLessonProgress,
                                showBreakProgress = showBreakProgress,
                                cards = cards,
                                autoScrollToCurrentLesson = preview == null && autoScrollToCurrentLesson,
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

        // Floating update badge overlay (appears OVER the calendar and cards without shifting anything)
        androidx.compose.animation.AnimatedVisibility(
            visible = preview == null && refreshStatus != null && errorMessage == null,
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
                        is RefreshStatus.Error -> "${status.message}: ${status.code.shortTitle}"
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

        if (floatingQr && onOpenQrScanner != null && noModal) {
            FloatingQrButton(viewModel, onOpenQrScanner)
        }

        // Месячный календарь — оверлей поверх всего экрана (НЕ Dialog:
        // диалоговые окна Compose на iOS падали при смене месяца).
        if (showMonthPicker) {
            com.jetbrains.kmpapp.screens.components.MonthPickerOverlay(
                initialDate = selectedDate,
                lessonSummaries = dayLessonSummaries,
                onDatePicked = ::openDate,
                onDismiss = { showMonthPicker = false },
                dismissEnabled = !selectorOpen && !headerMenuOpen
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

        PlatformBackHandler(enabled = selectorOpen || headerMenuOpen) {
            selectorOpen = false
            headerMenuOpen = false
        }
        // Keep header actions above the expanded calendar, like the schedule selector.
        HeaderButtonBubble(
            buttons = bubbleButtons,
            visible = headerMenuOpen && HeaderButton.MENU in visibleButtons,
            onButtonClick = ::onHeaderAction,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 4.dp, start = 12.dp, end = 16.dp + 48.dp * visibleButtons
                    .asReversed().indexOf(HeaderButton.MENU).coerceAtLeast(0))
                .onGloballyPositioned { bubbleBounds = it.boundsInRoot() }
        )

        // Schedule selector is the topmost overlay so it stays usable while
        // the expanded month calendar is open.
        val selectorWidth = with(LocalDensity.current) { selectorAnchor.width.toDp() }
        androidx.compose.animation.AnimatedVisibility(
            visible = selectorOpen && savedTargets.isNotEmpty(),
            enter = headerMenuEnter,
            exit = headerMenuExit,
            modifier = Modifier.align(Alignment.TopStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 100.dp)
                .width(selectorWidth.coerceAtLeast(168.dp))
                .onGloballyPositioned { selectorBounds = it.boundsInRoot() }
        ) {
            ScheduleSelector(
                targets = savedTargets,
                selected = selectedTarget,
                onSelect = {
                    selectorOpen = false
                    if (it.id != selectedTarget?.id) viewModel.selectTarget(it)
                }
            )
        }
        }
    }

    if (tabVisible) SchedulePriorityStack(
        viewModel = viewModel,
        allowed = overlayAllowed && unobstructed && !touring,
        compact = shortWindow || calendarCollapsed || selectedTarget == null,
        touched = scheduleTouched
    )

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        AddScheduleBottomSheet(
            savedTargets = savedTargets,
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
        val diffSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        fun closeDiff(after: () -> Unit = {}) {
            scope.launch {
                diffSheetState.hide()
                if (!diffSheetState.isVisible) {
                    showDiffSheet = false
                    after()
                }
            }
        }
        ScheduleDiffBottomSheet(
            diff = activeDiff,
            sheetState = diffSheetState,
            onDismiss = { closeDiff() },
            onOpenDate = { date -> closeDiff { openDate(date) } },
            onAccept = { closeDiff { viewModel.dismissDiff(activeDiff) } }
        )
    }

    if (showUserLessonSheet && !showUserLessonDatePicker) {
        val userLessonSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        UserLessonBottomSheet(
            sheetState = userLessonSheetState,
            form = userLessonForm,
            targetTitle = selectedTarget?.targetTitle.orEmpty(),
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
                        subject = form.subject.text.toString(),
                        date = form.date,
                        bellNumber = bell,
                        teacher = form.teacher.text.toString(),
                        auditorium = form.auditorium.text.toString(),
                        groups = form.groups.text.toString(),
                        repeatEven = form.repeatEven,
                        repeatOdd = form.repeatOdd
                    )
                    openDate(form.date)
                    scope.launch { userLessonSheetState.hide() }.invokeOnCompletion {
                        showUserLessonSheet = false
                        userLessonForm = UserLessonForm(date = form.date)
                    }
                }
            }
        )
    }
}
