package com.jetbrains.kmpapp.screens.other

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetbrains.kmpapp.data.ScheduleRepository
import com.jetbrains.kmpapp.data.power.PowerMode
import com.jetbrains.kmpapp.data.TaskRepository
import com.jetbrains.kmpapp.data.DebugConfig
import com.jetbrains.kmpapp.data.model.LessonColor
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleFilter
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.presentation.LessonCardSize
import com.jetbrains.kmpapp.data.model.StorageStats
import com.jetbrains.kmpapp.data.model.matchesFilter
import com.jetbrains.kmpapp.data.model.ThemeMode
import com.jetbrains.kmpapp.theme.CyberpunkVariant
import com.jetbrains.kmpapp.theme.ThemeEffect
import com.jetbrains.kmpapp.theme.ThemeOverlay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

import com.jetbrains.kmpapp.data.update.AppUpdateChecker
import com.jetbrains.kmpapp.data.update.UpdateCheckResult
import com.jetbrains.kmpapp.screens.components.AppTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch

enum class TargetSortOrder(val displayName: String) {
    TITLE_ASC("По названию (А → Я / 0 → 9)"),
    TITLE_DESC("По названию (Я → А / 9 → 0)"),
    RECENT("Сначала новые"),
    OLDEST("Сначала старые")
}

enum class OtherSubScreen(val depth: Int) {
    ROOT(0),
    MANAGE_SCHEDULES(1),
    SETTINGS(1),
    DATA_AND_CACHE(2),
    TASK_SETTINGS(2),
    ICON_PICKER(2),
    // ── Страницы-разделы настроек (переработка: максимум 2 уровня) ──
    // Внутри каждой — группы настроек, а не ссылки на подстраницы.
    SCHEDULE_SETTINGS(2),
    NOTIFICATION_SETTINGS(2),
    INTERFACE_SETTINGS(2),
    POWER_SETTINGS(2),
    SERVICES_SETTINGS(2),
    ADVANCED_SETTINGS(2),
    // Исключения из «без подстраниц» (решение владельца):
    // палитра типов занятий слишком крупная, выбор кнопок шапки — отдельный экран.
    LESSON_COLORS(3),
    HEADER_BUTTONS(3),
    THEMED_THEMES(2),
    THEME_EFFECTS(3),
    RESOURCES(1),
    ABOUT(1),
    TEAM(2),
    LICENSES(2),
    DEBUG_SETTINGS(2),
    DEBUG_MODES(3),
    DEBUG_INFO(3),
    DEBUG_TESTS(3),
    DEBUG_STORAGE(3),
    EXPERIMENTAL_SETTINGS(3),
    // Сервисы, открытые через блок «Сервисы» на главной «Другого».
    SERVICE_ROOMS(1),
    SERVICE_TASKS(1),
    SERVICE_MAP(1),
    SERVICE_NOTES(1),
    SERVICE_COMPARE(1),
    SERVICE_GAMES(1),
    SERVICE_NEWS(1),
    SERVICE_QR_SCANNER(1)
}

/** Родитель подстраницы для послойной навигации (null = корень). */
private val SUB_SCREEN_PARENT = mapOf(
    OtherSubScreen.MANAGE_SCHEDULES to OtherSubScreen.ROOT,
    OtherSubScreen.SETTINGS to OtherSubScreen.ROOT,
    OtherSubScreen.DATA_AND_CACHE to OtherSubScreen.SETTINGS,
    // Заглушка задач открывается из «Сервисов».
    OtherSubScreen.TASK_SETTINGS to OtherSubScreen.SERVICES_SETTINGS,
    OtherSubScreen.ICON_PICKER to OtherSubScreen.SETTINGS,
    // Страницы-разделы: все прямые дети «Настроек».
    OtherSubScreen.SCHEDULE_SETTINGS to OtherSubScreen.SETTINGS,
    OtherSubScreen.NOTIFICATION_SETTINGS to OtherSubScreen.SETTINGS,
    OtherSubScreen.INTERFACE_SETTINGS to OtherSubScreen.SETTINGS,
    OtherSubScreen.POWER_SETTINGS to OtherSubScreen.SETTINGS,
    OtherSubScreen.SERVICES_SETTINGS to OtherSubScreen.SETTINGS,
    OtherSubScreen.ADVANCED_SETTINGS to OtherSubScreen.SETTINGS,
    // «Внешний вид» остаётся инлайн в корне: его подстраницы — дети корня.
    OtherSubScreen.THEMED_THEMES to OtherSubScreen.SETTINGS,
    OtherSubScreen.THEME_EFFECTS to OtherSubScreen.THEMED_THEMES,
    // Вложенные подстраницы расписания: цвета и кнопки шапки.
    OtherSubScreen.LESSON_COLORS to OtherSubScreen.SCHEDULE_SETTINGS,
    OtherSubScreen.HEADER_BUTTONS to OtherSubScreen.SCHEDULE_SETTINGS,
    OtherSubScreen.RESOURCES to OtherSubScreen.ROOT,
    OtherSubScreen.ABOUT to OtherSubScreen.ROOT,
    OtherSubScreen.TEAM to OtherSubScreen.ABOUT,
    OtherSubScreen.LICENSES to OtherSubScreen.ABOUT,
    OtherSubScreen.DEBUG_SETTINGS to OtherSubScreen.ABOUT,
    OtherSubScreen.DEBUG_MODES to OtherSubScreen.DEBUG_SETTINGS,
    OtherSubScreen.DEBUG_INFO to OtherSubScreen.DEBUG_SETTINGS,
    OtherSubScreen.DEBUG_TESTS to OtherSubScreen.DEBUG_SETTINGS,
    OtherSubScreen.DEBUG_STORAGE to OtherSubScreen.DEBUG_SETTINGS,
    // Решение владельца: experimental — отдельная кнопка в корне настроек.
    OtherSubScreen.EXPERIMENTAL_SETTINGS to OtherSubScreen.SETTINGS,
    OtherSubScreen.SERVICE_ROOMS to OtherSubScreen.ROOT,
    OtherSubScreen.SERVICE_TASKS to OtherSubScreen.ROOT,
    OtherSubScreen.SERVICE_MAP to OtherSubScreen.ROOT,
    OtherSubScreen.SERVICE_NOTES to OtherSubScreen.ROOT,
    OtherSubScreen.SERVICE_COMPARE to OtherSubScreen.ROOT,
    OtherSubScreen.SERVICE_GAMES to OtherSubScreen.ROOT,
    OtherSubScreen.SERVICE_NEWS to OtherSubScreen.ROOT,
    OtherSubScreen.SERVICE_QR_SCANNER to OtherSubScreen.ROOT
)

fun OtherSubScreen.parent(): OtherSubScreen? =
    if (this == OtherSubScreen.ROOT) null else SUB_SCREEN_PARENT[this]

/** Сервисная подстраница для вкладки дока (null — не сервис). */
fun AppTab.toServiceSubScreen(): OtherSubScreen? = when (this) {
    AppTab.FREE_ROOMS -> OtherSubScreen.SERVICE_ROOMS
    AppTab.TASKS -> OtherSubScreen.SERVICE_TASKS
    AppTab.MAP -> OtherSubScreen.SERVICE_MAP
    AppTab.NOTES -> OtherSubScreen.SERVICE_NOTES
    AppTab.COMPARE -> OtherSubScreen.SERVICE_COMPARE
    AppTab.GAMES -> OtherSubScreen.SERVICE_GAMES
    AppTab.NEWS -> OtherSubScreen.SERVICE_NEWS
    AppTab.QR_SCANNER -> OtherSubScreen.SERVICE_QR_SCANNER
    else -> null
}

class OtherViewModel(
    private val repository: ScheduleRepository,
    private val updateChecker: AppUpdateChecker,
    private val gamesStorage: com.jetbrains.kmpapp.data.storage.GamesStorage,
    private val taskRepository: TaskRepository
) : ViewModel() {

    val savedTargets: StateFlow<List<ScheduleTarget>> = repository.savedTargets
    val selectedTarget: StateFlow<ScheduleTarget?> = repository.selectedTarget
    val isLoading: StateFlow<Boolean> = repository.isLoading
    val showEmptyLessons: StateFlow<Boolean> = repository.showEmptyLessons
    val showLessonProgress: StateFlow<Boolean> = repository.showLessonProgress
    val showEmptyLessonProgress: StateFlow<Boolean> = repository.showEmptyLessonProgress
    val showBreakProgress: StateFlow<Boolean> = repository.showBreakProgress
    val calendarSwipeCollapse: StateFlow<Boolean> = repository.calendarSwipeCollapse
    val hideAdditionalLessons: StateFlow<Boolean> = repository.hideAdditionalLessons
    val autoScrollToCurrentLesson: StateFlow<Boolean> = repository.autoScrollToCurrentLesson
    val showAbbreviatedNames: StateFlow<Boolean> = repository.showAbbreviatedNames
    val lessonCardSize = repository.lessonCardSize
    fun setLessonCardSize(size: LessonCardSize) = repository.setLessonCardSize(size)
    val userLessonsEnabled: StateFlow<Boolean> = repository.userLessonsEnabled
    val themeMode: StateFlow<ThemeMode> = repository.themeMode
    val themeOverlay: StateFlow<ThemeOverlay> = repository.themeOverlay
    val isSakuraTheme: StateFlow<Boolean> = repository.isSakuraTheme
    val isKawaiiTheme: StateFlow<Boolean> = repository.isKawaiiTheme
    val isCyberpunkTheme: StateFlow<Boolean> = repository.isCyberpunkTheme
    val isMatrixTheme: StateFlow<Boolean> = repository.isMatrixTheme
    val isHalloweenTheme: StateFlow<Boolean> = repository.isHalloweenTheme
    /**
     * Хэллоуин действует прямо сейчас: сезон без отказа или включён вручную.
     * Пока это true, строка есть в «Тематических темах» — иначе сезонную тему
     * нельзя было бы выключить. Как только правило её гасит, строка исчезает.
     */
    val isHalloweenActive: StateFlow<Boolean> = repository.isHalloweenActive
    /** Строка Хэллоуина: сезон, текущее включение или хотя бы одно прошлое. */
    val isHalloweenRowVisible: StateFlow<Boolean> = repository.isHalloweenRowVisible
    /** Новый год действует прямо сейчас: сезон без отказа или включён вручную. */
    val isNewYearActive: StateFlow<Boolean> = repository.isNewYearActive
    val activeThemeEffects: StateFlow<Set<ThemeEffect>> = repository.activeThemeEffects
    val isNewYearSnowfallAvailable: StateFlow<Boolean> = repository.isNewYearSnowfallAvailable
    internal val powerMode = repository.powerMode
    internal val bannerAutoplay = repository.bannerAutoplay
    /** Строка Нового года видна после первой активации темы. */
    val isNewYearRowVisible: StateFlow<Boolean> = repository.isNewYearRowVisible
    val isCoffeeTheme: StateFlow<Boolean> = repository.isCoffeeTheme
    val coffeeNotificationPending: StateFlow<Boolean> = repository.coffeeNotificationPending
    /** Темы, найденные квестами: они доступны в списке тем. */
    val unlockedThemes: StateFlow<Set<ThemeOverlay>> = repository.unlockedThemes
    /** Темы, отозванные за нарушение правил: видны, но не активируются. */
    val revokedThemes: StateFlow<Set<ThemeOverlay>> = repository.revokedThemes
    /** Пользовательские цвета типов занятий (только переопределённые). */
    val lessonTypeColors: StateFlow<Map<LessonType, LessonColor>> = repository.lessonTypeColors

    /**
     * Типы занятий, реально присутствующие в ДОБАВЛЕННЫХ расписаниях.
     * Больше не используется меню цветов (запрос тестеров: показывать все
     * типы сразу) — оставлено как источник истины «что есть в расписаниях».
     */
    val presentLessonTypes: StateFlow<List<LessonType>> = repository.cachedLessons
        .map { cache ->
            val present = cache.values
                .asSequence()
                .flatMap { lessons -> lessons.asSequence().map { it.lessonType } }
                .toSet()
            if (present.isEmpty()) LessonType.entries.toList()
            else LessonType.entries.filter { it in present }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LessonType.entries.toList())
    /** Вариант палитры «Киберпанка»: NEON (новая) или CLASSIC (старая). */
    val cyberpunkVariant: StateFlow<CyberpunkVariant> = repository.cyberpunkVariant
    val cheatsAgreed: StateFlow<Boolean?> = repository.cheatsAgreed
    val cheatsBlocked: StateFlow<Boolean> = repository.cheatsBlocked
    val diagnosticsEnabled: StateFlow<Boolean> = repository.diagnosticsEnabled
    val fullResourcesEnabled: StateFlow<Boolean> = repository.fullResourcesEnabled
    val experimentalWarningConfirmed: StateFlow<Boolean> = repository.experimentalWarningConfirmed
    val alternativeScheduleApiEnabled: StateFlow<Boolean> = repository.alternativeScheduleApiEnabled

    fun confirmExperimentalWarning() = repository.confirmExperimentalWarning()
    fun setAlternativeScheduleApiEnabled(enabled: Boolean) =
        repository.setAlternativeScheduleApiEnabled(enabled)

    // Скролл подэкранов «Другое» живёт в VM: LayeredNavHost пересоздаёт экран
    // в другом слое при переходе родитель↔дочка, remember-состояния гибнут.
    // Один общий реестр по ключу вместо простыни отдельных полей.
    private val scrollStates = mutableMapOf<String, androidx.compose.foundation.ScrollState>()
    fun scrollState(key: String): androidx.compose.foundation.ScrollState =
        scrollStates.getOrPut(key) { androidx.compose.foundation.ScrollState(0) }
    val dockTabs: StateFlow<List<AppTab>> = repository.dockTabs
    val appIcon: StateFlow<String> = repository.appIcon
    val notificationsEnabled: StateFlow<Boolean> = repository.notificationsEnabled
    val notifyMinutesBefore: StateFlow<Int> = repository.notifyMinutesBefore
    val notificationsTargetId: StateFlow<Int?> = repository.notificationsTargetId
    val vpnWarningEnabled: StateFlow<Boolean> = repository.vpnWarningEnabled
    val schedulePromosEnabled: StateFlow<Boolean> = repository.schedulePromosEnabled
    val qrButtonEnabled: StateFlow<Boolean> = repository.qrButtonEnabled
    /** Выбранные кнопки шапки расписания (до трёх, включая меню). */
    val headerButtons: StateFlow<List<com.jetbrains.kmpapp.data.model.HeaderButton>> =
        repository.headerButtons

    fun setHeaderButtons(buttons: List<com.jetbrains.kmpapp.data.model.HeaderButton>) {
        repository.setHeaderButtons(buttons)
    }
    val askBeforeNoteDelete: StateFlow<Boolean> = repository.askBeforeNoteDelete

    fun setShowLessonProgress(enabled: Boolean) {
        repository.setShowLessonProgress(enabled)
    }

    fun setShowEmptyLessonProgress(enabled: Boolean) {
        repository.setShowEmptyLessonProgress(enabled)
    }

    fun setShowBreakProgress(enabled: Boolean) {
        repository.setShowBreakProgress(enabled)
    }

    fun setCalendarSwipeCollapse(enabled: Boolean) {
        repository.setCalendarSwipeCollapse(enabled)
    }

    fun setHideAdditionalLessons(enabled: Boolean) {
        repository.setHideAdditionalLessons(enabled)
    }

    fun setAutoScrollToCurrentLesson(enabled: Boolean) {
        repository.setAutoScrollToCurrentLesson(enabled)
    }

    fun setThemeOverlay(overlay: ThemeOverlay) {
        repository.setThemeOverlay(overlay)
    }

    fun setSakuraTheme(enabled: Boolean) {
        repository.setSakuraTheme(enabled)
    }

    fun setKawaiiTheme(enabled: Boolean) {
        repository.setKawaiiTheme(enabled)
    }

    fun setCyberpunkTheme(enabled: Boolean) {
        repository.setCyberpunkTheme(enabled)
    }

    fun setMatrixTheme(enabled: Boolean) = repository.setMatrixTheme(enabled)
    fun setHalloweenTheme(enabled: Boolean) = repository.setHalloweenTheme(enabled)
    fun setNewYearTheme(enabled: Boolean) = repository.setNewYearTheme(enabled)
    fun setThemeEffect(effect: ThemeEffect, enabled: Boolean) = repository.setThemeEffect(effect, enabled)
    fun setNewYearSnowfall(enabled: Boolean) = repository.setNewYearSnowfall(enabled)
    fun setCoffeeTheme(enabled: Boolean) = repository.setCoffeeTheme(enabled)
    fun recordDeveloperRepositoryVisit(url: String) =
        repository.recordDeveloperRepositoryVisit(url)
    fun dismissCoffeeNotification() = repository.dismissCoffeeNotification()

    fun setLessonTypeColor(type: LessonType, color: LessonColor) =
        repository.setLessonTypeColor(type, color)
    fun resetLessonTypeColors() = repository.resetLessonTypeColors()
    fun setCyberpunkVariant(variant: CyberpunkVariant) = repository.setCyberpunkVariant(variant)

    /** Матрица потеряна: выключается и блокируется в списке тем. */
    fun revokeMatrixUnlock() = repository.revokeMatrixUnlock()
    fun setCheatsAgreed(agreed: Boolean?) = repository.setCheatsAgreed(agreed)
    fun setCheatsBlocked(blocked: Boolean) = repository.setCheatsBlocked(blocked)
    fun setDiagnosticsEnabled(enabled: Boolean) = repository.setDiagnosticsEnabled(enabled)
    fun setFullResourcesEnabled(enabled: Boolean) = repository.setFullResourcesEnabled(enabled)
    fun setAppIcon(name: String) = repository.setAppIcon(name)
    fun setNotificationsEnabled(enabled: Boolean) = repository.setNotificationsEnabled(enabled)
    fun setNotifyMinutesBefore(minutes: Int) = repository.setNotifyMinutesBefore(minutes)
    fun setNotificationsTargetId(targetId: Int?) = repository.setNotificationsTargetId(targetId)
    fun setVpnWarningEnabled(enabled: Boolean) = repository.setVpnWarningEnabled(enabled)
    fun setSchedulePromosEnabled(enabled: Boolean) = repository.setSchedulePromosEnabled(enabled)
    internal fun setPowerMode(mode: PowerMode) = repository.setPowerMode(mode)
    internal fun setBannerAutoplay(enabled: Boolean) = repository.setBannerAutoplay(enabled)
    fun setQrButtonEnabled(enabled: Boolean) = repository.setQrButtonEnabled(enabled)
    fun setAskBeforeNoteDelete(ask: Boolean) = repository.setAskBeforeNoteDelete(ask)

    fun setDockTabs(tabs: List<AppTab>) {
        repository.setDockTabs(tabs)
    }

    private val history = mutableListOf<OtherSubScreen>()
    val previousScreen: OtherSubScreen? get() = history.lastOrNull()
    private val _activeSubScreen = MutableStateFlow(OtherSubScreen.ROOT)
    val activeSubScreen: StateFlow<OtherSubScreen> = _activeSubScreen.asStateFlow()

    // Скролл корневого экрана настроек живёт в VM: LayeredNavHost пересоздаёт
    // SettingsScreen в другом слое при переходе в подраздел (родитель под
    // дочерним), remember-состояния там не выживают. Общий ScrollState
    // переживает пересоздание экземпляров без save/restore.
    val settingsScrollState = androidx.compose.foundation.ScrollState(0)

    fun navigateToSubScreen(subScreen: OtherSubScreen) {
        if (subScreen == _activeSubScreen.value) return
        if (subScreen == OtherSubScreen.ROOT) history.clear() else history.add(_activeSubScreen.value)
        _activeSubScreen.value = subScreen
    }

    fun goBack() {
        _activeSubScreen.value = history.removeLastOrNull() ?: _activeSubScreen.value.parent() ?: OtherSubScreen.ROOT
    }

    private val _storageStats = MutableStateFlow(StorageStats())
    private var statsJob: kotlinx.coroutines.Job? = null
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    /** Счётчик запусков — для отладки просьбы о звезде/отзыве. */
    val launchCount: StateFlow<Int> = repository.launchCount
    val reviewPromptResolved: StateFlow<Boolean> = repository.reviewPromptResolved
    /** Показать просьбу принудительно (отладка): не ждём 8 запусков. */
    fun forceReviewPrompt() = repository.forceReviewPromptForDebug()

    fun refreshStorageStats() {
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            _storageStats.value = kotlinx.coroutines.withContext(Dispatchers.IO) { repository.getStorageStats() }
        }
    }

    // Команда проекта показывается из захардкоженного списка TeamMembers
    // (аватарки — в ресурсах); подгрузка контрибьюторов из GitHub удалена,
    // чтобы экран не зависел от сети.

    private val _updateResult = MutableStateFlow<UpdateCheckResult?>(null)
    val updateResult: StateFlow<UpdateCheckResult?> = _updateResult.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    // Запрос показать диалог «Вышла новая версия» вручную (тап по
    // оранжевому/красному мини-виджету, репорт владельца): открывается
    // ДАЖЕ если подавлен чекбоксом — в диалоге галочку можно снять.
    private val _showUpdateDialogRequest = MutableStateFlow(0)
    val showUpdateDialogRequest: StateFlow<Int> = _showUpdateDialogRequest.asStateFlow()

    fun requestShowUpdateDialog() {
        _showUpdateDialogRequest.value += 1
    }

    fun checkForUpdates() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                _isCheckingUpdate.value = true
                _updateResult.value = updateChecker.checkForUpdates()
            } catch (t: Throwable) {
                println("checkForUpdates caught throwable: ${t.message}")
            } finally {
                _isCheckingUpdate.value = false
            }
        }
    }

    // Search, filter, and sort state for ManageSchedulesScreen
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _filterType = MutableStateFlow(ScheduleFilter.ALL)
    val filterType: StateFlow<ScheduleFilter> = _filterType.asStateFlow()

    private val _sortOrder = MutableStateFlow(TargetSortOrder.TITLE_ASC)
    val sortOrder: StateFlow<TargetSortOrder> = _sortOrder.asStateFlow()

    val filteredSavedTargets: StateFlow<List<ScheduleTarget>> = combine(
        repository.savedTargets,
        _searchQuery,
        _filterType,
        _sortOrder
    ) { list, query, filter, sort ->
        var result = list.filter { it.matchesFilter(filter) }
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            result = result.filter {
                it.targetTitle.contains(trimmed, ignoreCase = true) ||
                it.fullTitle.contains(trimmed, ignoreCase = true)
            }
        }
        when (sort) {
            TargetSortOrder.TITLE_ASC -> result.sortedBy { it.targetTitle.lowercase() }
            TargetSortOrder.TITLE_DESC -> result.sortedByDescending { it.targetTitle.lowercase() }
            TargetSortOrder.RECENT -> result
            TargetSortOrder.OLDEST -> result.reversed()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilterType(filter: ScheduleFilter) {
        _filterType.value = filter
    }

    fun setSortOrder(order: TargetSortOrder) {
        _sortOrder.value = order
    }

    fun toggleSortDirection() {
        _sortOrder.value = when (_sortOrder.value) {
            TargetSortOrder.TITLE_ASC -> TargetSortOrder.TITLE_DESC
            TargetSortOrder.TITLE_DESC -> TargetSortOrder.TITLE_ASC
            TargetSortOrder.RECENT -> TargetSortOrder.OLDEST
            TargetSortOrder.OLDEST -> TargetSortOrder.RECENT
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        repository.setThemeMode(mode)
    }

    fun setShowEmptyLessons(enabled: Boolean) {
        repository.setShowEmptyLessons(enabled)
    }

    fun setShowAbbreviatedNames(enabled: Boolean) {
        repository.setShowAbbreviatedNames(enabled)
    }

    fun selectTarget(target: ScheduleTarget) {
        repository.selectTarget(target)
    }

    fun removeTarget(targetId: Int) {
        viewModelScope.launch { repository.removeTarget(targetId) }
    }

    fun refreshSchedule() {
        repository.refreshCurrentSchedule()
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearCache()
            refreshStorageStats()
        }
    }

    fun resetAllData(onComplete: () -> Unit) {
        viewModelScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                gamesStorage.prepareFullReset()
                taskRepository.clearAllData()
                repository.resetAllData()
                DebugConfig.reset()
                statsJob?.cancel()
                _storageStats.value = StorageStats()
            }
            onComplete()
        }
    }

    suspend fun search(query: String): List<ScheduleTarget> {
        return repository.search(query)
    }

    fun addAndSelectTarget(target: ScheduleTarget) {
        repository.addAndSelectTarget(target)
    }

    fun createEmptySchedule(name: String) {
        repository.createEmptySchedule(name)
    }

    fun createComboSchedule(name: String, sourceIds: List<Int>) {
        repository.createComboSchedule(name, sourceIds)
    }

    fun createShareLink(target: ScheduleTarget): String? =
        repository.createShareLink(target)
}
