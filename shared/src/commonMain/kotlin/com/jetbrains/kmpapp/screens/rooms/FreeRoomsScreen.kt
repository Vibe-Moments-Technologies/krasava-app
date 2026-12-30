package com.jetbrains.kmpapp.screens.rooms

import com.jetbrains.kmpapp.screens.components.PickerShape
import com.jetbrains.kmpapp.screens.components.ServiceBackButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.FreeRoomBellSlot
import com.jetbrains.kmpapp.data.model.FreeRoomItem
import com.jetbrains.kmpapp.screens.components.SyncStatusBadge
import com.jetbrains.kmpapp.screens.components.SyncStatusState
import com.jetbrains.kmpapp.theme.GlitchText
import kotlinx.datetime.DayOfWeek
import com.jetbrains.kmpapp.screens.services.ServiceTours
import com.jetbrains.kmpapp.screens.tour.PageTour
import com.jetbrains.kmpapp.screens.tour.tourTarget

private val DEFAULT_BELL_SLOTS = listOf(
    FreeRoomBellSlot(1, "09:00", "10:30"),
    FreeRoomBellSlot(2, "10:40", "12:10"),
    FreeRoomBellSlot(3, "12:40", "14:10"),
    FreeRoomBellSlot(4, "14:20", "15:50"),
    FreeRoomBellSlot(5, "16:20", "17:50"),
    FreeRoomBellSlot(6, "18:00", "19:30"),
    FreeRoomBellSlot(7, "19:40", "21:10")
)

/**
 * «Свободные аудитории» — переработка 26.4.2:
 *  - один заголовок + дата-капсула + обновление;
 *  - фильтры — переносимые чипы (не обрезанные 3 колонки);
 *  - крупный читаемый счётчик и карточки аудиторий;
 *  - воскресный баннер компактнее; диалоги и логика не тронуты.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreeRoomsScreen(
    viewModel: FreeRoomsViewModel,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = com.jetbrains.kmpapp.screens.components.LocalBackHandlerEnabled.current
    androidx.compose.runtime.DisposableEffect(viewModel, visible) {
        if (visible) viewModel.enter()
        onDispose { if (visible) viewModel.leave() }
    }
    val data by viewModel.freeRoomsData.collectAsState()
    val selectedCampus by viewModel.selectedCampus.collectAsState()
    val selectedBell by viewModel.selectedBell.collectAsState()
    val searchInput = rememberTextFieldState(viewModel.searchQuery.value)
    val searchQuery = searchInput.text.toString()
    androidx.compose.runtime.LaunchedEffect(searchQuery) { viewModel.setSearchQuery(searchQuery) }
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val filteredRooms by viewModel.filteredRooms.collectAsState()
    val availableCampuses by viewModel.availableCampuses.collectAsState()
    val selectedRoom by viewModel.selectedRoomForDetail.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()

    var showDatePicker by remember { mutableStateOf(false) }
    var showCampusDialog by remember { mutableStateOf(false) }
    var showBellDialog by remember { mutableStateOf(false) }
    var searchActive by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val bellSlots = data.bellSlots.ifEmpty { DEFAULT_BELL_SLOTS }
    val currentSlot = bellSlots.firstOrNull { it.bell == selectedBell }

    PageTour(
        ServiceTours.rooms,
        ready = !isLoading && !isRefreshing &&
            (selectedDate.dayOfWeek == DayOfWeek.SUNDAY || data.rooms.isNotEmpty() || syncStatus != null) &&
            !showDatePicker && !showCampusDialog && !showBellDialog && selectedRoom == null
    )
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ServiceBackButton()
                    GlitchText(
                        text = "Свободные аудитории",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.loadFreeRooms(forceRefresh = true) },
                        enabled = !isRefreshing && !isLoading
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Обновить")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tourTarget("rooms.date")
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    GlitchText(
                        text = "${selectedDate.day} ${DateUtils.formatMonthRu(selectedDate.month)}" +
                            when (selectedBell) {
                                null -> " · все пары"
                                com.jetbrains.kmpapp.data.model.FREE_ROOMS_ALL_DAY_BELL -> " · весь день"
                                else -> " · $selectedBell пара"
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Выбрать дату",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Одна компактная строка: корпус · пара · счётчик · поиск.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipButton(
                    icon = Icons.Default.LocationOn,
                    label = "Корпус",
                    value = selectedCampus,
                    modifier = Modifier.weight(1f).tourTarget("rooms.campus"),
                    onClick = { showCampusDialog = true }
                )
                FilterChipButton(
                    icon = Icons.Default.AccessTime,
                    label = "Пара",
                    value = when (selectedBell) {
                        null -> "Все"
                        com.jetbrains.kmpapp.data.model.FREE_ROOMS_ALL_DAY_BELL -> "Весь день"
                        else -> "$selectedBell · ${currentSlot?.start ?: ""}"
                    },
                    modifier = Modifier.weight(1f).tourTarget("rooms.bell"),
                    onClick = { showBellDialog = true }
                )
                // Счётчик в таком же небольшом блоке, как фильтры.
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(0.8f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        GlitchText(
                            text = "Свободно",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        GlitchText(
                            text = if (data.rooms.isEmpty() && (isLoading || syncStatus != null)) "—" else "${filteredRooms.size}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                AnimatedVisibility(visible = !searchActive && searchQuery.isEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(44.dp).tourTarget("rooms.search").clickable {
                            searchActive = true
                            focusManager.clearFocus()
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "Поиск аудитории",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = searchActive || searchQuery.isNotEmpty()) {
                OutlinedTextField(
                    state = searchInput,
                    label = { GlitchText("Номер аудитории") },
                    placeholder = { GlitchText("349, А-1") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        IconButton(onClick = {
                            if (searchQuery.isNotEmpty()) searchInput.clearText()
                            else searchActive = false
                            focusManager.clearFocus()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть поиск")
                        }
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    shape = PickerShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { focusManager.clearFocus() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (showCampusDialog) {
                CampusPickerDialog(
                    campuses = availableCampuses,
                    selectedCampus = selectedCampus,
                    onSelect = { viewModel.selectCampus(it); showCampusDialog = false },
                    onDismiss = { showCampusDialog = false }
                )
            }
            if (showBellDialog) {
                BellPickerDialog(
                    bellSlots = bellSlots,
                    selectedBell = selectedBell,
                    onSelect = { viewModel.selectBell(it); showBellDialog = false },
                    onDismiss = { showBellDialog = false }
                )
            }
            if (data.rooms.isNotEmpty() && selectedDate.dayOfWeek != DayOfWeek.SUNDAY) {
                val stamp = remember(data.updatedAt) {
                    runCatching {
                        val time = kotlin.time.Instant.parse(data.updatedAt)
                        com.jetbrains.kmpapp.data.model.DateUtils.formatDateTime(time.toEpochMilliseconds())
                    }.getOrNull()
                }
                val stale = syncStatus is SyncStatusState.Error
                if (stamp != null || stale) GlitchText(
                    text = when {
                        !stale -> "Данные на $stamp"
                        stamp == null -> "Не удалось обновить. Показываю сохранённый список."
                        else -> "Не удалось обновить. Данные на $stamp"
                    },
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            when {
                // Воскресенье: пар нет, список свободных аудиторий не показываем.
                selectedDate.dayOfWeek == DayOfWeek.SUNDAY -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(80.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    GlitchText("☀️", fontSize = 34.sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                            GlitchText(
                                text = "Сегодня воскресенье",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            GlitchText(
                                text = "Учебные пары не проводятся — список свободных аудиторий не нужен. Выберите другой день, чтобы посмотреть расписание.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                data.rooms.isEmpty() -> {
                    val pending = isLoading || syncStatus == null
                    com.jetbrains.kmpapp.screens.components.Situation(
                        if (pending) "Ищу свободные аудитории" else "Не удалось получить список",
                        Modifier.fillMaxSize().padding(bottom = 62.dp),
                        error = if (pending) null else "Проверь интернет или попробуй другую дату.",
                        onRetry = { viewModel.loadFreeRooms(true) },
                        onCancel = { viewModel.leave(); onExit() }
                    )
                }
                filteredRooms.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.MeetingRoom,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            GlitchText(
                                text = "Аудитории не найдены",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            GlitchText(
                                text = "Попробуйте другую пару, корпус или сбросьте поиск",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 160.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredRooms, key = { it.id to it.name }) { room ->
                            RoomCard(
                                room = room,
                                dateIso = selectedDate.toString(),
                                currentBell = selectedBell,
                                bellSlots = bellSlots,
                                onClick = { viewModel.selectRoomForDetail(room) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (selectedRoom != null) {
        RoomDetailDialog(
            room = selectedRoom!!,
            dateIso = selectedDate.toString(),
            bellSlots = bellSlots,
            onDismiss = { viewModel.selectRoomForDetail(null) }
        )
    }
    if (showDatePicker) {
        com.jetbrains.kmpapp.screens.components.MonthPickerOverlay(
            initialDate = selectedDate,
            onDatePicked = { viewModel.selectDate(it) },
            onDismiss = { showDatePicker = false }
        )
    }
    SyncStatusBadge(status = syncStatus as? SyncStatusState.Success, onDismiss = viewModel::dismissStatusBadge)
}

@Composable
private fun FilterChipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                GlitchText(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GlitchText(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun RoomCard(
    room: FreeRoomItem,
    dateIso: String,
    currentBell: Int?,
    bellSlots: List<FreeRoomBellSlot>,
    onClick: () -> Unit
) {
    val status = if (currentBell != null && currentBell != com.jetbrains.kmpapp.data.model.FREE_ROOMS_ALL_DAY_BELL) {
        room.getFreeUntilDescription(dateIso, currentBell, bellSlots)
    } else {
        room.getFreeSummaryDescription(dateIso, bellSlots.size.coerceAtLeast(7))
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlitchText(
                    text = room.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    GlitchText(
                        text = room.floor?.let { "$it эт" } ?: room.campus,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    modifier = Modifier.size(8.dp)
                ) {}
                Spacer(modifier = Modifier.width(6.dp))
                GlitchText(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
