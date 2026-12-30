package com.jetbrains.kmpapp.screens.compare
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.screens.components.AppDropdownMenu
import com.jetbrains.kmpapp.screens.components.LayeredNavHost
import com.jetbrains.kmpapp.screens.components.PickerShape
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler
import com.jetbrains.kmpapp.screens.components.ServiceBackButton
import com.jetbrains.kmpapp.screens.schedule.abbreviateSubjectName
import com.jetbrains.kmpapp.theme.GlitchText
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import com.jetbrains.kmpapp.screens.services.ServiceTours
import com.jetbrains.kmpapp.screens.tour.PageTour
import com.jetbrains.kmpapp.screens.tour.tourTarget

private val TimeColumnWidth = 62.dp
private val TargetColumnWidth = 178.dp
private val CompactColumnWidth = 126.dp

@Composable
fun CompareScheduleScreen(
    viewModel: CompareScheduleViewModel,
    modifier: Modifier = Modifier
) {
    var showing by rememberSaveable { mutableStateOf(false) }
    var compact by rememberSaveable { mutableStateOf(false) }
    var windows by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val search = rememberTextFieldState()
    val focus = LocalFocusManager.current
    val selected by viewModel.selectedTargets.collectAsState()
    val saved by viewModel.savedTargets.collectAsState()
    LayeredNavHost(
        screen = if (showing) "result" else null,
        parentScreen = null,
        onBackToParent = { showing = false },
        modifier = modifier,
        rootContent = {
            PageTour(ServiceTours.compare)
            val query = search.text.toString().trim()
            val filtered = remember(query, saved) {
                saved.filter { it.targetTitle.contains(query, true) || it.fullTitle.contains(query, true) }
            }
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .statusBarsPadding().padding(horizontal = 16.dp)) {
                LazyColumn(Modifier.weight(1f), state = list,
                    contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ServiceBackButton()
                            GlitchText("Сравнение", style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        Surface(shape = PickerShape, color = MaterialTheme.colorScheme.surfaceContainer) {
                            Column(Modifier.tourTarget("compare.week").padding(8.dp)) {
                                ComparisonWeek(viewModel)
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth().toggleable(compact, role = Role.Switch,
                                    onValueChange = { compact = it }).padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text("Компактные столбцы", Modifier.weight(1f))
                                    Switch(checked = compact, onCheckedChange = null)
                                }
                            }
                        }
                    }
                    item {
                        CompareSelection(viewModel, selected, saved) { search.clearText(); focus.clearFocus() }
                        if (saved.size < 2) {
                            Text("Добавьте хотя бы два расписания групп, преподавателей или аудиторий на вкладке «Расписание».",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        if (saved.size > 4 || search.text.isNotEmpty()) {
                            OutlinedTextField(state = search, placeholder = { Text("Поиск по расписаниям") },
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                trailingIcon = {
                                    if (query.isNotEmpty()) IconButton(onClick = { search.clearText() }) {
                                        Icon(Icons.Default.Close, "Очистить поиск")
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                                onKeyboardAction = { focus.clearFocus() }, lineLimits = TextFieldLineLimits.SingleLine,
                                shape = PickerShape, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (filtered.isEmpty() && query.isNotEmpty()) item { Text("Ничего не найдено") }
                    items(filtered, key = { it.id }) { target ->
                        val checked = target in selected
                        Surface(shape = PickerShape, color = if (checked) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer) {
                            Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox,
                                onValueChange = { viewModel.toggleTarget(target.id) }).padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(target.targetTitle, fontWeight = FontWeight.SemiBold)
                                    Text(target.displayTypeName, style = MaterialTheme.typography.bodySmall)
                                }
                                Checkbox(checked, onCheckedChange = null)
                            }
                        }
                    }
                }
                Button(onClick = { focus.clearFocus(); search.clearText(); showing = true }, enabled = selected.size >= 2,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 106.dp).heightIn(min = 50.dp)
                        .tourTarget("compare.open")) {
                    Text(if (selected.size >= 2) "Открыть сравнение · ${selected.size}" else "Выберите минимум два расписания")
                }
            }
        },
        screenContent = { _, back ->
            PlatformBackHandler(onBack = back)
            ComparisonResults(viewModel, selected, compact, windows, { windows = it }, back)
        }
    )
}

@Composable
private fun ComparisonWeek(model: CompareScheduleViewModel) {
    val week by model.selectedWeekStart.collectAsState()
    WeekNavBar(week, week == DateUtils.getWeekDates(DateUtils.today()).first(),
        model::previousWeek, model::nextWeek, model::goToCurrentWeek)
}

@Composable
private fun ComparisonResults(
    model: CompareScheduleViewModel, selected: List<ScheduleTarget>, compact: Boolean,
    windows: Boolean, switch: (Boolean) -> Unit, back: () -> Unit
) {
    val comparison by model.comparison.collectAsState()
    val week by model.selectedWeekStart.collectAsState()
    val cached by model.cachedLessons.collectAsState()
    var filter by remember { mutableStateOf(ComparisonFilter.ALL) }
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
        .padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "К настройке сравнения") }
            PrimaryTabRow(selectedTabIndex = if (windows) 1 else 0, modifier = Modifier.weight(1f)) {
                Tab(modifier = Modifier.tourTarget("compare.results.table"), selected = !windows, onClick = { switch(false) }, text = { Text("Таблица") })
                Tab(modifier = Modifier.tourTarget("compare.results.windows"), selected = windows, onClick = { switch(true) }, text = { Text("Окна") })
            }
            Box {
                IconButton(modifier = Modifier.tourTarget("compare.results.menu"), onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, "Фильтры и обновление")
                }
                AppDropdownMenu(menu, { menu = false }) {
                    if (!windows) {
                        ComparisonFilter.entries.forEach { option ->
                            if (option != ComparisonFilter.PARTIAL || selected.size > 2) {
                                val count = comparison.days.sumOf { it.rows.count(option::includes) }
                                DropdownMenuItem(text = { Text("${option.label} · $count") },
                                    trailingIcon = { if (filter == option) Icon(Icons.Default.Check, null) },
                                    onClick = { filter = option; menu = false })
                            }
                        }
                        HorizontalDivider()
                    }
                    DropdownMenuItem(text = { Text("Обновить расписания") },
                        onClick = { menu = false; model.refreshAll() })
                }
            }
        }
        if (selected.size < 2) {
            Text("Вернитесь к выбору расписаний")
            return@Column
        }
        if (comparison.targets != selected || comparison.days.firstOrNull()?.date != week) {
            com.jetbrains.kmpapp.screens.components.Situation("Сравниваю расписания", Modifier.fillMaxSize(), onCancel = back)
            return@Column
        }
        PageTour(ServiceTours.results, ready = !menu)
        val header: @Composable () -> Unit = {
            Column {
                ComparisonWeek(model)
                if (comparison.missing.isNotEmpty()) {
                    Text("Нет данных за неделю · " + comparison.missing.joinToString(),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (windows && comparison.missing.isEmpty()) {
                    val count = comparison.days.sumOf { day -> day.rows.count { it.freeForAll } }
                    Text("Общих окон за неделю · $count", style = MaterialTheme.typography.titleSmall)
                } else if (!windows) {
                    Text(filter.description ?: "Совпадений ${comparison.matchesCount} · Различий ${comparison.differencesCount}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (windows) {
            CommonWindows(comparison, header)
        } else {
            val days = remember(comparison, filter) {
                comparison.days.map { day -> day.copy(rows = day.rows.filter(filter::includes)) }
                    .filter { it.rows.isNotEmpty() }
            }
            key(filter, week) {
                CompareGrid(selected, comparison.copy(days = days), cached, compact, header)
            }
        }
    }
}

@Composable
private fun WeekNavBar(
    weekStart: kotlinx.datetime.LocalDate,
    isCurrentWeek: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit
) {
    val weekEnd = weekStart.plus(DatePeriod(days = 6))
    val weekInfo = DateUtils.getWeekInfo(weekStart)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Предыдущая неделя"
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            GlitchText(
                text = "Неделя №${weekInfo.weekNumber} · ${DateUtils.formatDayOfWeekShort(weekStart.dayOfWeek)}, " +
                    "${weekStart.dayOfMonth} ${DateUtils.formatMonthRu(weekStart.month)} — " +
                    "${DateUtils.formatDayOfWeekShort(weekEnd.dayOfWeek)}, ${weekEnd.dayOfMonth} ${DateUtils.formatMonthRu(weekEnd.month)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            GlitchText(
                text = if (weekInfo.isEven) "чётная неделя" else "нечётная неделя",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Следующая неделя"
            )
        }
        if (!isCurrentWeek) {
            Button(
                onClick = onToday,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                GlitchText("Сегодня", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CompareGrid(
    targets: List<ScheduleTarget>,
    comparison: ScheduleComparison,
    cachedLessons: Map<Int, List<Lesson>>,
    abbreviateNames: Boolean,
    header: @Composable () -> Unit
) {
    val horizontalScrollState = rememberScrollState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        item { header() }
        if (comparison.days.isEmpty()) {
            item { Text("Нет занятий для этого фильтра") }
            return@LazyColumn
        }
        stickyHeader(key = "column_headers") {
            Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TimeHeaderCell()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(horizontalScrollState)
                ) {
                    targets.forEach { target ->
                        TargetHeaderCell(
                            target = target,
                            compact = abbreviateNames,
                            hasData = !(cachedLessons[target.id] ?: emptyList()).isNullOrEmpty()
                        )
                    }
                }
            }
        }

        comparison.days.forEach { day ->
            item(key = "day_${day.date}") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GlitchText(
                            text = "${DateUtils.formatDayOfWeekShort(day.date.dayOfWeek)}, " +
                                "${day.date.dayOfMonth} ${DateUtils.formatMonthRu(day.date.month)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }

                    day.rows.forEach { row ->
                        CompareRowView(
                            row = row,
                            scrollState = horizontalScrollState,
                            abbreviateNames = abbreviateNames
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeHeaderCell() {
    Box(
        modifier = Modifier
            .width(TimeColumnWidth)
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center
    ) {
        GlitchText(
            text = "Пара",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TargetHeaderCell(
    target: ScheduleTarget,
    compact: Boolean,
    hasData: Boolean
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .width(if (compact) CompactColumnWidth else TargetColumnWidth)
            .height(48.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            GlitchText(
                text = target.targetTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            GlitchText(
                text = if (hasData) target.type.displayName else "нет данных",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompareRowView(
    row: CompareRow,
    scrollState: androidx.compose.foundation.ScrollState,
    abbreviateNames: Boolean
) {
    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .width(TimeColumnWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${row.bellNumber} пара", style = MaterialTheme.typography.labelSmall)
                GlitchText(
                    text = row.startTime,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                GlitchText(
                    text = "– ${row.endTime}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxHeight().horizontalScroll(scrollState)
        ) {
            row.cells.forEach { cell ->
                CompareCellView(cell = cell, abbreviateNames = abbreviateNames)
            }
        }
    }
}

@Composable
private fun CompareCellView(cell: CompareCell, abbreviateNames: Boolean) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = when {
            cell.isEmpty -> MaterialTheme.colorScheme.surfaceContainerLow
            cell.matchGroup != null -> MaterialTheme.colorScheme.secondaryContainer
            cell.isDifferent -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        },
        modifier = Modifier
            .width(if (abbreviateNames) CompactColumnWidth else TargetColumnWidth)
            .fillMaxHeight()
    ) {
        Box(modifier = Modifier.padding(horizontal = 8.dp)) {
            if (cell.isEmpty) {
                GlitchText(
                    text = "—",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.CenterStart)
                        .padding(vertical = 6.dp)
                ) {
                    cell.matchGroup?.let { Text("Совпадение №$it", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer) }
                    cell.lessons.forEach { lesson ->
                        LessonMiniCard(lesson = lesson, abbreviateNames = abbreviateNames)
                        if (lesson != cell.lessons.last()) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonMiniCard(lesson: Lesson, abbreviateNames: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        GlitchText(
            text = if (abbreviateNames) abbreviateSubjectName(lesson.subject) else lesson.subject,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        GlitchText(
            text = lesson.lessonType.shortName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (lesson.isRemote) {
            GlitchText(
                text = "Дистанционно · СДО",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        } else if (lesson.classrooms.isNotEmpty()) {
            GlitchText(
                text = "Ауд. ${lesson.classrooms.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
        if (lesson.teachers.isNotEmpty()) {
            GlitchText(
                text = lesson.teachers.joinToString(", "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
