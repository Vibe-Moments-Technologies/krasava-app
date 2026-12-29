package com.jetbrains.kmpapp.screens.rooms

import com.jetbrains.kmpapp.screens.components.SyncStatusState
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetbrains.kmpapp.data.FreeRoomsRepository
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.FreeRoomItem
import com.jetbrains.kmpapp.data.model.FreeRoomsData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class FreeRoomsViewModel(
    private val repository: FreeRoomsRepository
) : ViewModel() {

    private val _freeRoomsData = MutableStateFlow(FreeRoomsData())
    val freeRoomsData: StateFlow<FreeRoomsData> = _freeRoomsData.asStateFlow()

    // По решению владельца корпус по умолчанию — С-20.
    private val _selectedCampus = MutableStateFlow("С-20")
    val selectedCampus: StateFlow<String> = _selectedCampus.asStateFlow()

    private val _selectedFloor = MutableStateFlow<Int?>(null)
    val selectedFloor: StateFlow<Int?> = _selectedFloor.asStateFlow()

    private val _selectedBell = MutableStateFlow<Int?>(calculateCurrentBell())
    val selectedBell: StateFlow<Int?> = _selectedBell.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedDate = MutableStateFlow(DateUtils.today())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _selectedRoomForDetail = MutableStateFlow<FreeRoomItem?>(null)
    val selectedRoomForDetail: StateFlow<FreeRoomItem?> = _selectedRoomForDetail.asStateFlow()

    private var usingAlternative = false

    val currentDateIso: String
        get() = _selectedDate.value.toString()

    val availableCampuses: StateFlow<List<String>> = combine(_freeRoomsData) { data ->
        val list = data[0].campuses
        if (list.isNotEmpty()) list else listOf("С-20", "В-78", "В-86", "МП-1")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("С-20", "В-78", "В-86", "МП-1"))

    val availableFloors: StateFlow<List<Int>> = combine(_freeRoomsData, _selectedCampus) { data, campus ->
        data.rooms
            .filter { it.campus.equals(campus, ignoreCase = true) }
            .mapNotNull { it.floor }
            .distinct()
            .sorted()
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredRooms: StateFlow<List<FreeRoomItem>> = combine(
        _freeRoomsData,
        _selectedCampus,
        _selectedFloor,
        _selectedBell,
        combine(_searchQuery, _selectedDate) { query, date -> query to date }
    ) { data, campus, floor, bell, queryDate ->
        val (query, date) = queryDate
        repository.filterFreeRooms(
            allRooms = data.rooms,
            campus = campus,
            floor = floor,
            dateIso = date.toString(),
            bellNumber = bell,
            searchQuery = query,
            dateRange = data.dateRange
        )
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _syncStatus = MutableStateFlow<SyncStatusState?>(null)
    val syncStatus: StateFlow<SyncStatusState?> = _syncStatus.asStateFlow()

    private var loadedAt: kotlin.time.TimeMark? = null
    private var manualInterval = false

    fun enter() {
        if (!manualInterval) {
            val today = DateUtils.today()
            val bell = calculateCurrentBell()
            if (today != _selectedDate.value || bell != _selectedBell.value) {
                _selectedDate.value = today
                _selectedBell.value = bell
                _freeRoomsData.value = FreeRoomsData()
                loadedAt = null
            }
        }
        if (loadedAt?.elapsedNow()?.inWholeSeconds?.let { it < 300 } != true) loadFreeRooms()
    }

    fun leave() {
        loadJob?.cancel()
        _isLoading.value = false
        _isRefreshing.value = false
        _selectedRoomForDetail.value = null
    }

    fun dismissStatusBadge() {
        _syncStatus.value = null
    }

    /**
     * После смены набора данных выбранный kamпус/этаж могут больше не
     * существовать (у резервного источника этажей нет вовсе). Иначе UI
     * показывает «обновлено», но фильтр вырезает все строки.
     */
    private fun normalizeSelection(data: FreeRoomsData) {
        if (data.campuses.isNotEmpty() && _selectedCampus.value !in data.campuses) {
            _selectedCampus.value = data.campuses.first()
        }
        val floors = data.rooms.mapNotNull { it.floor }.distinct()
        val selected = _selectedFloor.value
        if (selected != null && selected !in floors) {
            _selectedFloor.value = null
        }
    }

    private fun isUsable(data: FreeRoomsData, dateIso: String): Boolean {
        if (data.rooms.isEmpty()) return false
        val range = data.dateRange ?: return true // нет метаданных — не блокируем
        return dateIso >= range.start && dateIso <= range.end
    }

    /**
     * Основной источник — публичный API Mirea Ninja. Отдаёт список аудиторий,
     * свободных на выбранный интервал (дата + пара). gh-pages остаётся
     * резервом, если этот источник недоступен.
     */
    private suspend fun loadPrimary(): FreeRoomsData? = try {
        val data = repository.getAlternativeFreeRooms(
            dateIso = _selectedDate.value.toString(),
            bellNumber = _selectedBell.value
        )
        if (data.isNullOrEmpty()) null else data
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
        println("Primary free rooms API failed: ${e.message}")
        null
    }

    private fun FreeRoomsData?.isNullOrEmpty(): Boolean = this?.rooms?.isEmpty() ?: true

    private var loadJob: Job? = null

    private fun showRefreshSuccess() {
        val success = SyncStatusState.Success("Список аудиторий обновлён")
        _syncStatus.value = success
        // Таймер продолжает идти, даже если пользователь уже ушёл с экрана.
        viewModelScope.launch {
            delay(1_100)
            if (_syncStatus.value === success) dismissStatusBadge()
        }
    }

    fun loadFreeRooms(forceRefresh: Boolean = false) {
        loadJob?.cancel()
        loadedAt = null
        if (_selectedDate.value.dayOfWeek == kotlinx.datetime.DayOfWeek.SUNDAY) {
            leave()
            _syncStatus.value = null
            return
        }
        loadJob = viewModelScope.launch {
            _syncStatus.value = null
            _isRefreshing.value = _freeRoomsData.value.rooms.isNotEmpty()
            _isLoading.value = !_isRefreshing.value
            try {
                val primary = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { loadPrimary() }
                ensureActive()
                if (primary != null) {
                    usingAlternative = true
                    normalizeSelection(primary)
                    _freeRoomsData.value = primary
                    if (forceRefresh) showRefreshSuccess()
                    return@launch
                }

                // Резерв: наш gh-pages фид (может быть устаревшим — проверяем dateRange).
                val selectedDateIso = _selectedDate.value.toString()
                val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { repository.getFreeRooms(forceRefresh = forceRefresh) }
                ensureActive()
                when (result) {
                    is com.jetbrains.kmpapp.data.sync.SyncResult.Success -> {
                        if (isUsable(result.data, selectedDateIso)) {
                            usingAlternative = false
                            normalizeSelection(result.data)
                            _freeRoomsData.value = result.data
                            if (forceRefresh) showRefreshSuccess()
                        } else {
                            _syncStatus.value = SyncStatusState.Error(
                                com.jetbrains.kmpapp.data.model.AppErrorCode.ERR_STORAGE_READ,
                                "Оба источника свободных аудиторий недоступны"
                            )
                        }
                    }
                    is com.jetbrains.kmpapp.data.sync.SyncResult.Error -> {
                        if (result.cachedData != null && isUsable(result.cachedData, selectedDateIso)) {
                            usingAlternative = false
                            normalizeSelection(result.cachedData)
                            _freeRoomsData.value = result.cachedData
                        }
                        _syncStatus.value = SyncStatusState.Error(
                            result.code,
                            result.message
                        )
                    }
                }
            } finally {
                if (isActive) {
                    if (_freeRoomsData.value.rooms.isNotEmpty() && _syncStatus.value !is SyncStatusState.Error)
                        loadedAt = kotlin.time.TimeSource.Monotonic.markNow()
                    _isLoading.value = false
                    _isRefreshing.value = false
                }
            }
        }
    }

    fun selectCampus(campus: String) {
        _selectedCampus.value = campus
        _selectedFloor.value = null // reset floor filter when campus changes
    }

    fun selectFloor(floor: Int?) {
        _selectedFloor.value = floor
    }

    fun selectBell(bell: Int?) {
        manualInterval = true
        if (_selectedBell.value == bell) return
        _selectedBell.value = bell
        reloadSelection()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectRoomForDetail(room: FreeRoomItem?) {
        _selectedRoomForDetail.value = room
    }

    fun selectDate(date: LocalDate) {
        manualInterval = true
        if (_selectedDate.value == date) return
        _selectedDate.value = date
        // If switched to Sunday, auto-switch bell to null (all pairs)
        if (date.dayOfWeek == kotlinx.datetime.DayOfWeek.SUNDAY) {
            _selectedBell.value = null
        }
        reloadSelection()
    }

    private fun reloadSelection() {
        if (usingAlternative || !isUsable(_freeRoomsData.value, currentDateIso) || loadJob?.isActive == true) {
            _freeRoomsData.value = FreeRoomsData()
            loadFreeRooms()
        }
    }

    private companion object {
        fun calculateCurrentBell(): Int? {
            val now = kotlin.time.Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
            if (now.date.dayOfWeek == kotlinx.datetime.DayOfWeek.SUNDAY) {
                return null // On Sunday no pairs are held
            }
            val hhmm = "${now.hour.toString().padStart(2, '0')}:${now.minute.toString().padStart(2, '0')}"
            return when {
                hhmm < "10:35" -> 1 // 09:00 - 10:30
                hhmm < "12:20" -> 2 // 10:40 - 12:10
                hhmm < "14:15" -> 3 // 12:40 - 14:10
                hhmm < "16:00" -> 4 // 14:20 - 15:50
                hhmm < "18:00" -> 5 // 16:20 - 17:50
                hhmm < "19:35" -> 6 // 18:00 - 19:30
                hhmm < "21:15" -> 7 // 19:40 - 21:10
                else -> null // Late evening -> all pairs
            }
        }
    }
}
