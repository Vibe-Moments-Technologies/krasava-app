package com.jetbrains.kmpapp.screens.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetbrains.kmpapp.data.ScheduleRepository
import com.jetbrains.kmpapp.data.config.Banner
import com.jetbrains.kmpapp.data.config.BannerStackCooldownMs
import com.jetbrains.kmpapp.data.config.BannerFeed
import com.jetbrains.kmpapp.data.config.BannerPriorityHistoryStore
import com.jetbrains.kmpapp.data.config.choosePriorityBanners
import com.jetbrains.kmpapp.data.config.recordBannerOpened
import com.jetbrains.kmpapp.data.config.recordBannerSeen
import com.jetbrains.kmpapp.data.config.BannerPriorityHistory
import com.jetbrains.kmpapp.data.model.CalendarExpandState
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.UserLesson
import com.jetbrains.kmpapp.data.model.UserLessonDeleteScope
import com.jetbrains.kmpapp.data.model.newUserLessonId
import com.jetbrains.kmpapp.data.model.parseUserLessonRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

class ScheduleViewModel internal constructor(
    private val repository: ScheduleRepository,
    private val bannerFeed: BannerFeed,
    private val historyStore: BannerPriorityHistoryStore
) : ViewModel() {

    val savedTargets: StateFlow<List<ScheduleTarget>> = repository.savedTargets
    val selectedTarget: StateFlow<ScheduleTarget?> = repository.selectedTarget
    internal val lessonNotes = repository.lessonNotes
    val isLoading: StateFlow<Boolean> = repository.isLoading
    val errorMessage: StateFlow<String?> = repository.errorMessage
    val activeDiff: StateFlow<com.jetbrains.kmpapp.data.model.ScheduleDiff?> = repository.activeDiff
    val refreshStatus: StateFlow<com.jetbrains.kmpapp.data.model.RefreshStatus?> = repository.refreshStatus
    val showLessonProgress: StateFlow<Boolean> = repository.showLessonProgress
    val showEmptyLessonProgress: StateFlow<Boolean> = repository.showEmptyLessonProgress
    val showBreakProgress: StateFlow<Boolean> = repository.showBreakProgress
    val calendarCollapsed: StateFlow<Boolean> = repository.calendarCollapsed
    val calendarSwipeCollapse: StateFlow<Boolean> = repository.calendarSwipeCollapse
    val calendarExpandState: StateFlow<CalendarExpandState> = repository.calendarExpandState
    val autoScrollToCurrentLesson: StateFlow<Boolean> = repository.autoScrollToCurrentLesson
    val showAbbreviatedNames: StateFlow<Boolean> = repository.showAbbreviatedNames
    val lessonCardSize = repository.lessonCardSize
    val vpnWarningEnabled: StateFlow<Boolean> = repository.vpnWarningEnabled
    val schedulePromosEnabled: StateFlow<Boolean> = repository.schedulePromosEnabled
    internal val promoFeed = bannerFeed.banners
    internal val lowPowerMode = repository.isLowPowerMode
    private var priorityHistory = BannerPriorityHistory()
    private val priorityHistoryReady = kotlinx.coroutines.CompletableDeferred<Unit>()
    private val _vpnDismissed = MutableStateFlow(false)
    val vpnDismissed: StateFlow<Boolean> = _vpnDismissed.asStateFlow()
    val qrButtonEnabled: StateFlow<Boolean> = repository.qrButtonEnabled
    /** Кнопки шапки расписания (до трёх, включая меню). */
    val headerButtons: StateFlow<List<com.jetbrains.kmpapp.data.model.HeaderButton>> =
        repository.headerButtons
    /** Редактирование расписания (свои пары): кнопка в шапке и сами пары. */
    val userLessonsEnabled: StateFlow<Boolean> = repository.userLessonsEnabled

    private var lastAutoScrolledDate: LocalDate? = null
    private var lastAutoScrolledTargetId: Int? = null

    /**
     * Позиция скролла дня по дате: живёт в ViewModel, а не в композиции.
     * Страница пейджера и весь экран расписания пересоздаются (в т.ч. когда
     * сверху открывается карточка пары), и позиция дня «прыгала» к первой
     * паре. Здесь она переживает любые пересборки.
     */
    private val dayScrollPositions = mutableMapOf<Pair<Int?, LocalDate>, Pair<Int, Int>>()

    fun scrollPositionFor(date: LocalDate, id: Int?) = dayScrollPositions[id to date] ?: (0 to 0)

    fun saveScrollPosition(date: LocalDate, id: Int?, position: Pair<Int, Int>) {
        dayScrollPositions[id to date] = position
        if (dayScrollPositions.size > 90) dayScrollPositions.remove(dayScrollPositions.keys.first())
    }

    fun canAutoScroll(date: LocalDate, targetId: Int?): Boolean {
        // Автоскролл только один раз на дату: повторные пересборки не должны
        // заново подбрасывать день к текущей паре.
        return lastAutoScrolledDate != date || lastAutoScrolledTargetId != targetId
    }

    fun markAutoScrolled(date: LocalDate, targetId: Int?) {
        lastAutoScrolledDate = date
        lastAutoScrolledTargetId = targetId
    }

    fun resetAutoScroll() {
        lastAutoScrolledDate = null
        lastAutoScrolledTargetId = null
    }

    private val _today = MutableStateFlow(DateUtils.today())
    val today: StateFlow<LocalDate> = _today.asStateFlow()
    private val _currentMinutes = MutableStateFlow(DateUtils.currentTimeMinutes())
    val currentMinutes: StateFlow<Int> = _currentMinutes.asStateFlow()

    // VPN ломает доступ к серверам МИРЭА (только с IP России) —
    // обновляется существующим 30-секундным тиком, UI показывает плашку.
    private val _isVpnActive = MutableStateFlow(false)
    val isVpnActive: StateFlow<Boolean> = _isVpnActive.asStateFlow()

    private val visible = MutableStateFlow(false)
    fun setVisible(value: Boolean) { visible.value = value }

    init {
        viewModelScope.launch {
            vpnWarningEnabled.collectLatest { if (!it) _vpnDismissed.value = false }
        }
        viewModelScope.launch {
            priorityHistory = historyStore.load()
            priorityHistoryReady.complete(Unit)
        }
        viewModelScope.launch {
            repository.refreshStatus.collectLatest { status ->
                if (status != null) {
                    val delayMs = if (status is com.jetbrains.kmpapp.data.model.RefreshStatus.Error) 3500L else 2500L
                    kotlinx.coroutines.delay(delayMs)
                    if (repository.refreshStatus.value === status) repository.clearRefreshStatus()
                }
            }
        }

        viewModelScope.launch {
            combine(repository.appForeground, visible, vpnWarningEnabled) { fg, shown, warn -> (fg && shown) to warn }.collectLatest { (foreground, warn) ->
                while (foreground) {
                    val lowPower = repository.isLowPowerMode.value
                    _today.value = DateUtils.today()
                    _currentMinutes.value = DateUtils.currentTimeMinutes()
                    _isVpnActive.value = warn && com.jetbrains.kmpapp.data.network.detectVpnActive()
                    if (!_isVpnActive.value || !vpnWarningEnabled.value) _vpnDismissed.value = false
                    val interval = if (lowPower) 60_000L else 30_000L
                    val sleepTime = interval - kotlin.time.Clock.System.now().toEpochMilliseconds() % interval
                    kotlinx.coroutines.delay(sleepTime)
                }
            }
        }
    }

    internal suspend fun priorityBanners(vpnVisible: Boolean, interacted: Boolean): List<Banner> {
        priorityHistoryReady.await()
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val checkedAt = bannerFeed.lastSuccess.value
        val target = selectedTarget.value ?: return emptyList()
        val current = days.value
        return choosePriorityBanners(
            banners = promoFeed.value, history = priorityHistory, now = now, vpnActive = vpnVisible,
            enabled = schedulePromosEnabled.value && !lowPowerMode.value,
            launchCount = repository.launchCount.value, hasSchedule = current.targetId == target.id,
            urgentLesson = current.hasImminentLesson(DateUtils.today(), DateUtils.currentTimeMinutes()),
            freshFeed = checkedAt > 0 && now - checkedAt in 0..BannerStackCooldownMs,
            interactedBeforeDelay = interacted
        )
    }

    internal fun recordPromo(id: String, opened: Boolean) {
        val seen = recordBannerSeen(priorityHistory, id, kotlin.time.Clock.System.now().toEpochMilliseconds())
        priorityHistory = if (opened) recordBannerOpened(seen, id) else seen
        viewModelScope.launch { historyStore.save(priorityHistory) }
    }

    internal fun dismissVpnWarning() { _vpnDismissed.value = true }

    fun dismissStatusBadge() {
        repository.clearRefreshStatus()
    }

    fun dismissDiff(shown: com.jetbrains.kmpapp.data.model.ScheduleDiff) {
        repository.dismissDiff(shown)
    }

    private val _selectedDate = MutableStateFlow(DateUtils.today())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    internal data class LessonSelection(val targetId: Int, val lesson: Lesson, val owner: ScheduleTarget?)
    private val _selectedLessonForDetail = MutableStateFlow<LessonSelection?>(null)
    internal val selectedLessonForDetail = _selectedLessonForDetail.asStateFlow()

    internal val days = combine(
        repository.selectedTarget, repository.displayLessonsByTarget, repository.hiddenLessonsByTarget
    ) { target, lessons, hidden ->
        target?.let { Triple(it.id, lessons[it.id].orEmpty(), hidden[it.id].orEmpty()) }
    }.distinctUntilChanged().map { input ->
        input?.let { ScheduleDays(it.first, it.second, it.third) } ?: ScheduleDays.Empty
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduleDays.Empty)

    val showEmptyLessons: StateFlow<Boolean> = repository.showEmptyLessons

    fun hideLesson(lesson: Lesson) {
        repository.hideLesson(lesson)
    }

    fun showLesson(lesson: Lesson) {
        repository.showLesson(lesson)
    }

    fun selectDate(date: LocalDate) {
        if (_selectedDate.value != date) {
            _selectedDate.value = date
            resetAutoScroll()
        }
    }

    fun setCalendarCollapsed(collapsed: Boolean) {
        repository.setCalendarCollapsed(collapsed)
    }

    fun setCalendarExpandState(state: CalendarExpandState) {
        repository.setCalendarExpandState(state)
    }

    fun nextDay() {
        selectDate(_selectedDate.value.plus(DatePeriod(days = 1)))
    }

    fun previousDay() {
        selectDate(_selectedDate.value.minus(DatePeriod(days = 1)))
    }

    fun selectLessonForDetail(lesson: Lesson?, owner: ScheduleTarget? = selectedTarget.value) {
        _selectedLessonForDetail.value = lesson?.let { LessonSelection(selectedTarget.value?.id ?: return, it, owner) }
    }

    fun selectTarget(target: ScheduleTarget) {
        repository.selectTarget(target)
        resetAutoScroll()
    }

    fun addAndSelectTarget(target: ScheduleTarget) {
        repository.addAndSelectTarget(target)
        resetAutoScroll()
    }

    fun createEmptySchedule(name: String) {
        repository.createEmptySchedule(name)
        resetAutoScroll()
    }

    /** Создаёт пользовательскую пару в текущем расписании. */
    fun addUserLesson(
        subject: String,
        date: LocalDate,
        bellNumber: Int,
        teacher: String,
        auditorium: String,
        groups: String,
        repeatEven: Boolean,
        repeatOdd: Boolean
    ) {
        val target = selectedTarget.value ?: return
        repository.addUserLesson(
            target = target,
            lesson = UserLesson(
                id = newUserLessonId(),
                subject = subject.trim(),
                date = date,
                bellNumber = bellNumber,
                teacher = teacher.trim(),
                auditorium = auditorium.trim(),
                groups = groups.trim(),
                repeatEven = repeatEven,
                repeatOdd = repeatOdd
            )
        )
    }

    /** Безвозвратное удаление пользовательской пары из «О занятии». */
    fun deleteUserLesson(lesson: Lesson, scope: UserLessonDeleteScope) {
        val ref = parseUserLessonRef(lesson.id) ?: return
        repository.deleteUserLesson(ref.ruleId, ref.date, scope)
    }

    fun cancelLoad() = repository.cancelCurrentLoad()

    fun refresh() {
        repository.refreshCurrentSchedule()
    }

    suspend fun search(query: String): List<ScheduleTarget> {
        return repository.search(query)
    }
}

