package com.jetbrains.kmpapp.data

import com.jetbrains.kmpapp.data.api.MireaScheduleApi
import com.jetbrains.kmpapp.data.model.CalendarExpandState
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.RefreshStatus
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonNoteIndex
import com.jetbrains.kmpapp.data.model.LessonColor
import com.jetbrains.kmpapp.data.model.LessonType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import com.jetbrains.kmpapp.data.model.ScheduleDiff
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.presentation.LessonCardSize
import com.jetbrains.kmpapp.data.model.ThemeMode
import com.jetbrains.kmpapp.data.model.UserLesson
import com.jetbrains.kmpapp.data.model.UserLessonDeleteScope
import com.jetbrains.kmpapp.data.model.forComboSource
import com.jetbrains.kmpapp.data.model.orderedForDisplay
import com.jetbrains.kmpapp.data.model.withoutHiddenLessons
import com.jetbrains.kmpapp.data.network.networkAvailable
import kotlinx.coroutines.flow.distinctUntilChanged
import com.jetbrains.kmpapp.data.share.ScheduleShareCodec
import com.jetbrains.kmpapp.data.share.SharedSchedule
import com.jetbrains.kmpapp.data.parser.MireaICalParser
import com.jetbrains.kmpapp.data.storage.ScheduleStorage
import com.jetbrains.kmpapp.theme.CyberpunkVariant
import com.jetbrains.kmpapp.theme.ThemeEffect
import com.jetbrains.kmpapp.theme.ThemeOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.jetbrains.kmpapp.data.notifications.NotificationsManager
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import io.ktor.utils.io.errors.IOException
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.time.Clock

class ScheduleRepository(
    private val api: MireaScheduleApi,
    private val alternativeApi: com.jetbrains.kmpapp.data.api.AlternativeScheduleApi,
    private val storage: ScheduleStorage,
    private val powerManager: com.jetbrains.kmpapp.data.power.PlatformPowerManager,
    private val lessonNotesStorage: com.jetbrains.kmpapp.data.storage.LessonNotesStorage
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val refreshState = ScheduleRefreshState(
        storage.scheduleMutationMutex, { savedTargets.value }, storage::getLessons
    )
    private val notificationRescheduleMutex = Mutex()

    internal val appForeground = powerManager.isAppInForeground
    val isLowPowerMode: StateFlow<Boolean> = powerManager.isLowPowerMode
    val savedTargets: StateFlow<List<ScheduleTarget>> = storage.savedTargets
    val selectedTarget: StateFlow<ScheduleTarget?> = storage.selectedTarget
    internal val lessonNotes = lessonNotesStorage.notes.map(::LessonNoteIndex)
        .stateIn(scope, SharingStarted.Eagerly, LessonNoteIndex(emptyList()))
    // Единая точка скрытия ДОП-пар: отсюда читают экран расписания,
    // сравнение расписаний и все производные StateFlow.
    val cachedLessons: StateFlow<Map<Int, List<Lesson>>> = combine(
        storage.savedTargets,
        storage.cachedLessons,
        storage.hideAdditionalLessons,
        storage.userLessons,
        storage.userLessonsEnabled
    ) { targets, cache, hideAdditional, userLessons, userLessonsOn ->
        val base = if (hideAdditional) {
            cache.mapValues { (_, lessons) -> lessons.filter { it.lessonType != LessonType.ADDITIONAL } }
        } else {
            cache
        }
        val combos = targets.filter { it.isCombo }.associate { target ->
            target.id to comboLessonsFor(
                target = target,
                targets = targets,
                cache = cache,
                hideAdditional = hideAdditional,
                userLessons = userLessons,
                userLessonsOn = userLessonsOn
            )
        }
        base + combos
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val showEmptyLessons: StateFlow<Boolean> = storage.showEmptyLessons
    val themeMode: StateFlow<ThemeMode> = storage.themeMode
    val dockTabs: StateFlow<List<com.jetbrains.kmpapp.screens.components.AppTab>> = storage.dockTabs
    val notePages: StateFlow<List<com.jetbrains.kmpapp.data.model.NotePage>> = storage.notePages
    val noteGroups: StateFlow<List<com.jetbrains.kmpapp.data.model.NoteGroup>> = storage.noteGroups

    fun flushNotePages() = storage.flushNotePages()

    fun updateNotePages(pages: List<com.jetbrains.kmpapp.data.model.NotePage>) {
        storage.saveNotePages(pages)
    }

    fun updateNoteGroups(groups: List<com.jetbrains.kmpapp.data.model.NoteGroup>) {
        storage.saveNoteGroups(groups)
    }

    fun setDockTabs(tabs: List<com.jetbrains.kmpapp.screens.components.AppTab>) {
        storage.setDockTabs(tabs)
    }

    private val pending = MutableStateFlow<Map<Int, PendingChanges>>(emptyMap())
    val activeDiff = combine(selectedTarget, pending) { target, changes ->
        changes.forTarget(target)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    fun dismissDiff(shown: ScheduleDiff) {
        val target = selectedTarget.value ?: return
        pending.update { current ->
            if (current.forTarget(target) != shown) current
            else if (target.isCombo) current - target.comboSourceIds.toSet()
            else current - target.id
        }
    }

    val isLoading: StateFlow<Boolean> = combine(refreshState.active, selectedTarget) { jobs, target ->
        jobs.values.any { it === target }
    }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _refreshStatus = MutableStateFlow<com.jetbrains.kmpapp.data.model.RefreshStatus?>(null)
    val refreshStatus: StateFlow<com.jetbrains.kmpapp.data.model.RefreshStatus?> = _refreshStatus.asStateFlow()

    fun clearRefreshStatus() {
        _refreshStatus.value = null
    }

    fun getStorageStats(): com.jetbrains.kmpapp.data.model.StorageStats = storage.getStorageStats()

    fun setShowEmptyLessons(enabled: Boolean) {
        storage.setShowEmptyLessons(enabled)
    }

    val showAbbreviatedNames: StateFlow<Boolean> = storage.showAbbreviatedNames
    val lessonCardSize = storage.lessonCardSize
    fun setLessonCardSize(size: LessonCardSize) = storage.setLessonCardSize(size)

    fun setShowAbbreviatedNames(enabled: Boolean) {
        storage.setShowAbbreviatedNames(enabled)
    }

    /** «Свои пары» всегда активны; старый тумблер удалён. */
    val userLessonsEnabled: StateFlow<Boolean> = storage.userLessonsEnabled

    val showLessonProgress: StateFlow<Boolean> = storage.showLessonProgress

    fun setShowLessonProgress(enabled: Boolean) {
        storage.setShowLessonProgress(enabled)
    }

    val showEmptyLessonProgress: StateFlow<Boolean> = storage.showEmptyLessonProgress

    fun setShowEmptyLessonProgress(enabled: Boolean) {
        storage.setShowEmptyLessonProgress(enabled)
    }

    val showBreakProgress: StateFlow<Boolean> = storage.showBreakProgress

    fun setShowBreakProgress(enabled: Boolean) {
        storage.setShowBreakProgress(enabled)
    }

    val calendarCollapsed: StateFlow<Boolean> = storage.calendarCollapsed

    fun setCalendarCollapsed(collapsed: Boolean) {
        storage.setCalendarCollapsed(collapsed)
    }

    val calendarSwipeCollapse: StateFlow<Boolean> = storage.calendarSwipeCollapse

    /** Ступень раскрытия ленты календаря: неделя → две недели → месяц. */
    val calendarExpandState: StateFlow<CalendarExpandState> = storage.calendarExpandState
    fun setCalendarExpandState(state: CalendarExpandState) =
        storage.setCalendarExpandState(state)

    fun setCalendarSwipeCollapse(enabled: Boolean) {
        storage.setCalendarSwipeCollapse(enabled)
    }

    val hideAdditionalLessons: StateFlow<Boolean> = storage.hideAdditionalLessons

    fun setHideAdditionalLessons(enabled: Boolean) {
        storage.setHideAdditionalLessons(enabled)
    }

    val autoScrollToCurrentLesson: StateFlow<Boolean> = storage.autoScrollToCurrentLesson

    fun setAutoScrollToCurrentLesson(enabled: Boolean) {
        storage.setAutoScrollToCurrentLesson(enabled)
    }

    fun setThemeMode(mode: ThemeMode) {
        storage.setThemeMode(mode)
    }

    /** Обновить желаемую иконку без foreground-переключения alias (Android). */
    fun syncAppIconWanted() {
        storage.syncAppIconWanted()
    }

    val themeOverlay: StateFlow<ThemeOverlay> = storage.themeOverlay
    val isSakuraTheme: StateFlow<Boolean> = storage.isSakuraTheme
    val isKawaiiTheme: StateFlow<Boolean> = storage.isKawaiiTheme
    val isCyberpunkTheme: StateFlow<Boolean> = storage.isCyberpunkTheme
    val isMatrixTheme: StateFlow<Boolean> = storage.isMatrixTheme
    val isHalloweenTheme: StateFlow<Boolean> = storage.isHalloweenTheme
    /** Хэллоуин сейчас активен: сезон без отказа или ручное включение. */
    val isHalloweenActive: StateFlow<Boolean> = storage.isHalloweenActive
    /** Строка Хэллоуина: сезон, текущее включение или хотя бы одно прошлое. */
    val isHalloweenRowVisible: StateFlow<Boolean> = storage.isHalloweenRowVisible
    val isNewYearTheme: StateFlow<Boolean> = storage.isNewYearTheme
    /** Новый год сейчас активен: сезон без отказа или ручное включение. */
    val isNewYearActive: StateFlow<Boolean> = storage.isNewYearActive
    val activeThemeEffects: StateFlow<Set<ThemeEffect>> = storage.activeThemeEffects
    val isNewYearSnowfallAvailable: StateFlow<Boolean> = storage.isNewYearSnowfallAvailable
    /** Строка Нового года видна после первой активации темы. */
    val isNewYearRowVisible: StateFlow<Boolean> = storage.isNewYearRowVisible
    val seasonalThemeOffer: StateFlow<com.jetbrains.kmpapp.theme.ThemeOverlay?> = storage.seasonalThemeOffer
    val isCoffeeTheme: StateFlow<Boolean> = storage.isCoffeeTheme
    val coffeeNotificationPending: StateFlow<Boolean> = storage.coffeeNotificationPending
    val unlockedThemes: StateFlow<Set<ThemeOverlay>> = storage.unlockedThemes
    val revokedThemes: StateFlow<Set<ThemeOverlay>> = storage.revokedThemes
    /** Пользовательские цвета типов занятий (только переопределённые). */
    val lessonTypeColors: StateFlow<Map<LessonType, LessonColor>> = storage.lessonTypeColors
    /** Вариант палитры «Киберпанка»: новая (жёлтый/циан) или старая (маджента). */
    val cyberpunkVariant: StateFlow<CyberpunkVariant> = storage.cyberpunkVariant
    val cheatsAgreed: StateFlow<Boolean?> = storage.cheatsAgreed
    val cheatsBlocked: StateFlow<Boolean> = storage.cheatsBlocked
    val diagnosticsEnabled: StateFlow<Boolean> = storage.diagnosticsEnabled
    val fullResourcesEnabled: StateFlow<Boolean> = storage.fullResourcesEnabled
    val experimentalWarningConfirmed: StateFlow<Boolean> = storage.experimentalWarningConfirmed
    val alternativeScheduleApiEnabled: StateFlow<Boolean> = storage.alternativeScheduleApiEnabled
    val appIcon: StateFlow<String> = storage.appIcon
    val notificationsEnabled: StateFlow<Boolean> = storage.notificationsEnabled
    val notifyMinutesBefore: StateFlow<Int> = storage.notifyMinutesBefore
    val notificationsTargetId: StateFlow<Int?> = storage.notificationsTargetId
    val vpnWarningEnabled: StateFlow<Boolean> = storage.vpnWarningEnabled
    val schedulePromosEnabled: StateFlow<Boolean> = storage.schedulePromosEnabled
    val qrButtonEnabled: StateFlow<Boolean> = storage.qrButtonEnabled
    /** Выбранные кнопки шапки расписания (до трёх, включая меню). */
    val headerButtons: StateFlow<List<com.jetbrains.kmpapp.data.model.HeaderButton>> =
        storage.headerButtons
    val askBeforeNoteDelete: StateFlow<Boolean> = storage.askBeforeNoteDelete
    /** Пора показать просьбу о звезде на GitHub / отзыве в магазине. */
    val reviewPromptVisible: StateFlow<Boolean> = storage.reviewPromptVisible
    val launchCount: StateFlow<Int> = storage.launchCount
    val reviewPromptResolved: StateFlow<Boolean> = storage.reviewPromptResolved

    val hiddenLessonsByTarget: StateFlow<Map<Int, Set<String>>> = combine(
        storage.savedTargets,
        storage.hiddenLessons
    ) { targets, hidden ->
        targets.associate { target -> target.id to storage.hiddenLessonIdsFor(target, hidden) }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    val displayLessonsByTarget: StateFlow<Map<Int, List<Lesson>>> = combine(
        storage.savedTargets,
        storage.cachedLessons,
        storage.hideAdditionalLessons,
        storage.userLessons,
        storage.userLessonsEnabled
    ) { targets, cache, hideAdditional, userLessons, userLessonsOn ->
        targets.associate { target ->
            target.id to lessonsForTarget(
                target = target,
                targets = targets,
                cache = cache,
                hideAdditional = hideAdditional,
                userLessons = userLessons,
                userLessonsOn = userLessonsOn
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    internal val isScheduleCacheReady: Boolean get() = storage.isScheduleCacheReady

    internal suspend fun awaitScheduleCache() = storage.awaitScheduleCache()

    init {
        // Единая точка перепланирования напоминаний: кэш расписания, выбранная
        // цель, тумблер или минуты — любое изменение (и старт приложения)
        // пересчитывают партию уведомлений. Лишние пересчёты дешёвые: движок
        // начинает с cancelAll.
        scope.launch {
            var scheduledTargetId: Int? = null
            var notificationStateInitialized = false
            // combine принимает максимум 5 потоков — настройки свёрнуты в тройку.
            val notifSettings = combine(
                storage.notificationsEnabled,
                storage.notifyMinutesBefore,
                storage.hideAdditionalLessons
            ) { enabled, minutes, hideAdditional -> Triple(enabled, minutes, hideAdditional) }
            combine(
                displayLessonsByTarget,
                storage.selectedTarget,
                storage.notificationsTargetId,
                notifSettings,
                storage.hiddenLessons
            ) { lessons, activeTarget, notificationTargetId, (enabled, minutes, hideAdditional), hidden ->
                NotificationsPayload(
                    lessons,
                    activeTarget,
                    enabled,
                    minutes,
                    notificationTargetId,
                    hideAdditional,
                    hidden
                )
            }.collect { p ->
                notificationRescheduleMutex.withLock {
                    val target = p.notificationTargetId?.let { id ->
                        p.activeTarget?.takeIf { it.id == id }
                            ?: storage.savedTargets.value.firstOrNull { it.id == id }
                    } ?: p.activeTarget?.also {
                        // Миграция старых установок: раньше отдельной цели не было,
                        // берём активное расписание и фиксируем его явно.
                        storage.setNotificationsTargetId(it.id)
                    }
                    val hiddenIds = target?.let { storage.hiddenLessonIdsFor(it, p.hiddenLessons) }.orEmpty()
                    val targetLessons = target?.let { p.lessons[it.id] }
                        ?.let { list ->
                            val filtered = if (p.hideAdditionalLessons) {
                                list.filter { lesson -> lesson.lessonType != LessonType.ADDITIONAL }
                            } else {
                                list
                            }
                            filtered.withoutHiddenLessons(hiddenIds).orderedForDisplay(hiddenIds)
                                .distinctBy { lesson -> lesson.date to lesson.bellNumber }
                        }
                    when {
                        !p.enabled || target == null -> {
                            NotificationsManager.reschedule(emptyList(), p.minutes) // снимает всё
                            scheduledTargetId = null
                        }
                        targetLessons != null -> {
                            NotificationsManager.reschedule(targetLessons, p.minutes)
                            scheduledTargetId = target.id
                        }
                        scheduledTargetId != target.id -> {
                            // Кэш ещё не загружен: не сносить рабочую партию при
                            // временной ошибке. При смене цели после инициализации
                            // убираем старые напоминания, чтобы не оставить чужую цель.
                            if (notificationStateInitialized) {
                                NotificationsManager.reschedule(emptyList(), p.minutes)
                            }
                            scheduledTargetId = target.id
                        }
                    }
                    notificationStateInitialized = true
                }
            }
        }
    }

    private data class NotificationsPayload(
        val lessons: Map<Int, List<Lesson>>,
        val activeTarget: com.jetbrains.kmpapp.data.model.ScheduleTarget?,
        val enabled: Boolean,
        val minutes: Int,
        val notificationTargetId: Int?,
        val hideAdditionalLessons: Boolean,
        val hiddenLessons: Map<String, Set<String>>
    )

    fun setThemeOverlay(overlay: ThemeOverlay) = storage.setThemeOverlay(overlay)
    fun setMatrixTheme(enabled: Boolean) = storage.setMatrixTheme(enabled)
    fun setHalloweenTheme(enabled: Boolean) = storage.setHalloweenTheme(enabled)
    fun dismissHalloweenSeason() = storage.dismissHalloweenSeason()
    fun clearHalloweenSeasonDismissal() = storage.clearHalloweenSeasonDismissal()
    fun setNewYearTheme(enabled: Boolean) = storage.setNewYearTheme(enabled)
    fun setThemeEffect(effect: ThemeEffect, enabled: Boolean) {
        if (powerManager.isLowPowerMode.value) return
        storage.setThemeEffect(effect, enabled)
    }
    fun setNewYearSnowfall(enabled: Boolean) {
        if (powerManager.isLowPowerMode.value) return
        storage.setNewYearSnowfall(enabled)
    }
    fun enableSeasonalTheme(overlay: com.jetbrains.kmpapp.theme.ThemeOverlay) {
        if (overlay == ThemeOverlay.NEW_YEAR && powerManager.isLowPowerMode.value) return
        storage.enableSeasonalTheme(overlay)
    }
    fun recordSeasonalThemeOffer(overlay: com.jetbrains.kmpapp.theme.ThemeOverlay) =
        storage.recordSeasonalThemeOffer(overlay)
    fun dismissNewYearSeason() = storage.dismissNewYearSeason()
    fun clearNewYearSeasonDismissal() = storage.clearNewYearSeasonDismissal()
    fun setCoffeeTheme(enabled: Boolean) = storage.setCoffeeTheme(enabled)
    fun recordDeveloperRepositoryVisit(url: String) =
        storage.recordDeveloperRepositoryVisit(url)
    fun dismissCoffeeNotification() = storage.dismissCoffeeNotification()
    fun setCheatsAgreed(agreed: Boolean?) = storage.setCheatsAgreed(agreed)
    fun setCheatsBlocked(blocked: Boolean) = storage.setCheatsBlocked(blocked)
    fun setDiagnosticsEnabled(enabled: Boolean) = storage.setDiagnosticsEnabled(enabled)
    fun setFullResourcesEnabled(enabled: Boolean) = storage.setFullResourcesEnabled(enabled)
    fun confirmExperimentalWarning() = storage.confirmExperimentalWarning()
    fun setAlternativeScheduleApiEnabled(enabled: Boolean) =
        storage.setAlternativeScheduleApiEnabled(enabled)
    fun setAppIcon(name: String) = storage.setAppIcon(name)
    fun setNotificationsEnabled(enabled: Boolean) = storage.setNotificationsEnabled(enabled)
    fun setNotifyMinutesBefore(minutes: Int) = storage.setNotifyMinutesBefore(minutes)
    fun setNotificationsTargetId(targetId: Int?) = storage.setNotificationsTargetId(targetId)
    fun setVpnWarningEnabled(enabled: Boolean) = storage.setVpnWarningEnabled(enabled)
    fun setSchedulePromosEnabled(enabled: Boolean) = storage.setSchedulePromosEnabled(enabled)
    fun setQrButtonEnabled(enabled: Boolean) = storage.setQrButtonEnabled(enabled)
    fun setHeaderButtons(buttons: List<com.jetbrains.kmpapp.data.model.HeaderButton>) =
        storage.setHeaderButtons(buttons)
    fun setAskBeforeNoteDelete(ask: Boolean) = storage.setAskBeforeNoteDelete(ask)
    /** Регистрация запуска приложения (счётчик для просьбы об отзыве). */
    fun registerAppLaunch() = storage.registerAppLaunch()
    fun resolveReviewPrompt() = storage.resolveReviewPrompt()
    fun snoozeReviewPrompt() = storage.snoozeReviewPrompt()
    fun forceReviewPromptForDebug() = storage.forceReviewPromptForDebug()
    fun setLessonTypeColor(type: LessonType, color: LessonColor) =
        storage.setLessonTypeColor(type, color)
    fun resetLessonTypeColors() = storage.resetLessonTypeColors()
    fun setCyberpunkVariant(variant: CyberpunkVariant) = storage.setCyberpunkVariant(variant)

    fun setSakuraTheme(enabled: Boolean) {
        storage.setSakuraThemeExclusive(enabled)
    }

    fun setKawaiiTheme(enabled: Boolean) {
        storage.setKawaiiThemeExclusive(enabled)
    }

    fun setCyberpunkTheme(enabled: Boolean) {
        storage.setCyberpunkTheme(enabled)
    }

    /** Матрица потеряна: выключить и заблокировать в списке тем. */
    fun revokeMatrixUnlock() {
        storage.revokeMatrixUnlock()
    }

    fun hideLesson(lesson: Lesson) {
        val target = storage.selectedTarget.value ?: return
        storage.hideLesson(target, lesson.id)
    }

    fun showLesson(lesson: Lesson) {
        val target = storage.selectedTarget.value ?: return
        storage.showLesson(target, lesson.id)
    }

    init {
        scope.launch {
            storage.selectedTarget.collectLatest { target ->
                _errorMessage.value = null
                _refreshStatus.value = null
                if (target == null || target.isLocal && !target.isCombo) return@collectLatest
                appForeground.collectLatest { visible ->
                    if (visible) {
                        combine(networkAvailable(), isLowPowerMode, DebugConfig.isOfflineSimulated) { online, saving, simulated ->
                            (online && !simulated) to saving
                        }.distinctUntilChanged().collect { (online, _) ->
                            if (online) {
                                refreshSchedule(target, automatic = true)
                            } else {
                                val sources = remoteSources(target)
                                sources.forEach { storage.awaitCachedLessons(it.id) }
                                if (sources.isNotEmpty() && sources.all { storage.getLessons(it.id).isNullOrEmpty() }) {
                                    _errorMessage.value = "Проверь подключение к интернету и попробуй снова."
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    suspend fun search(query: String): List<ScheduleTarget> {
        val mainResult = try {
            api.search(query)
        } catch (e: Exception) {
            if (e is CancellationException || !alternativeScheduleApiEnabled.value) throw e
            emptyList()
        }
        if (mainResult.isNotEmpty()) return mainResult
        if (!alternativeScheduleApiEnabled.value) return emptyList()

        // Экспериментальный fallback на публичный API Mirea Ninja.
        // Включение — в «Экспериментальных настройках».
        return alternativeApi.search(query)
    }

    fun addAndSelectTarget(target: ScheduleTarget) {
        // addTarget уже выбирает расписание. Загрузка запускается наблюдателем selectedTarget.
        storage.addTarget(target)
    }

    fun createEmptySchedule(name: String): ScheduleTarget? = storage.createEmptyTarget(name)

    fun createComboSchedule(name: String, sourceIds: List<Int>): ScheduleTarget? =
        storage.createComboTarget(name, sourceIds)

    fun createShareLink(target: ScheduleTarget): String? {
        if (!target.isLocal || target.isCombo) return null
        return runCatching {
            ScheduleShareCodec.encode(
                SharedSchedule(
                    name = target.targetTitle,
                    lessons = storage.userLessonsFor(target)
                )
            )
        }.getOrNull()
    }

    fun importSharedSchedule(schedule: SharedSchedule): ScheduleTarget? =
        storage.importLocalTarget(schedule.name, schedule.lessons)

    fun selectTarget(target: ScheduleTarget) {
        storage.selectTarget(target)
    }

    suspend fun removeTarget(targetId: Int) = storage.scheduleMutationMutex.withLock {
        val before = savedTargets.value
        storage.removeTarget(targetId)
        // При удалении источника может исчезнуть и комбо. Локальные id используются повторно.
        val remaining = savedTargets.value.mapTo(mutableSetOf()) { it.id }
        pending.update { it.filterKeys { id -> id in remaining } }
        before.filterNot { it.id in remaining }.forEach { lessonNotesStorage.removeNotesForTarget(it.id) }
    }

    fun addUserLesson(target: ScheduleTarget, lesson: UserLesson) {
        storage.addUserLesson(target, lesson)
    }

    fun deleteUserLesson(ruleId: String, date: LocalDate, scope: UserLessonDeleteScope) {
        val target = selectedTarget.value ?: return
        storage.deleteUserLesson(target, ruleId, date, scope)
    }

    fun cancelCurrentLoad() {
        val target = selectedTarget.value ?: return
        refreshState.cancel(target)
        _errorMessage.value = "Загрузка остановлена. Можно повторить или выбрать другое расписание."
    }

    fun refreshCurrentSchedule() {
        val current = selectedTarget.value ?: return
        scope.launch {
            refreshSchedule(current)
        }
    }

    fun refreshTarget(target: ScheduleTarget) {
        scope.launch {
            refreshSchedule(target)
        }
    }

    private fun remoteSources(target: ScheduleTarget) = if (target.isCombo) savedTargets.value.filter {
        it.id in target.comboSourceIds && !it.isLocal && !it.isCombo
    } else listOf(target)

    private suspend fun refreshSchedule(target: ScheduleTarget, automatic: Boolean = false) {
        val current = savedTargets.value.firstOrNull { it === target } ?: return
        if (current.isLocal && !current.isCombo) return
        val sources = remoteSources(current)
        val requested = sources.filter { source ->
            storage.awaitCachedLessons(source.id)
            !automatic || needsScheduleFetch(
                hasCache = !storage.getLessons(source.id).isNullOrEmpty(),
                ageMs = Clock.System.now().toEpochMilliseconds() - storage.getLastSyncTime(source.id),
                backgroundSyncAllowed = powerManager.isAppInForeground.value && !powerManager.isLowPowerMode.value
            )
        }
        if (requested.isEmpty()) return
        val silent = automatic && requested.all { !storage.getLessons(it.id).isNullOrEmpty() }
        refreshState.track(current, visible = !silent) {
            if (!silent && selectedTarget.value?.id == current.id) _errorMessage.value = null
            val results = requested.mapNotNull { source ->
                refreshState.refresh(source) { downloadSource(source) }
            }
            refreshState.commit(current) {
                if (selectedTarget.value?.id != current.id) return@commit
                val failure = results.filterIsInstance<RefreshStatus.Error>().firstOrNull()
                if (failure != null) {
                    if (current.isCombo && current.comboSourceIds.all { storage.getLessons(it).isNullOrEmpty() }) {
                        _errorMessage.value = failure.code.description
                    }
                    _refreshStatus.value = if (current.isCombo) {
                        val updated = results.count { it is RefreshStatus.Success }
                        failure.copy(message = "Обновлено расписаний: ${updated} из ${requested.size}")
                    } else failure
                } else if (!silent && results.isNotEmpty()) {
                    _refreshStatus.value = RefreshStatus.Success()
                }
            }
        }
    }

    private suspend fun downloadSource(target: ScheduleTarget): RefreshStatus? {
        return try {
            // Основной источник; при включённом experimental-тумблере
            // автоматически пробуем альтернативный API, если основной упал
            // или вернул пусто.
            var ical: String? = null
            var parsedLessons: List<com.jetbrains.kmpapp.data.model.Lesson> = emptyList()
            try {
                ical = api.getIcal(target.type, target.id)
                parsedLessons = MireaICalParser.parse(ical)
            } catch (e: Exception) {
                if (e is CancellationException || !alternativeScheduleApiEnabled.value) throw e
                println("Main schedule API failed, trying alternative: ${e.message}")
            }
            if (parsedLessons.isEmpty() && alternativeScheduleApiEnabled.value) {
                parsedLessons = alternativeApi.getSchedule(target.type, target.targetTitle)
                ical = null
            }
            // Защита от затирания кэша: пустой результат парсинга
            // (сервер отдал мусор/пустой iCal) не должен стирать
            // сохранённое расписание.
            if (parsedLessons.isEmpty()) {
                throw IOException("Пустой ответ парсера iCal, кэш не затёрт")
            }
            val markers = ical?.let { MireaICalParser.parseWeekMarkers(it) }.orEmpty()
            refreshState.commit(target) {
                val oldLessons = storage.getLessons(target.id)
                val mergedLessons = mergeRefreshedLessons(oldLessons, parsedLessons, DateUtils.today(), markers)
                storage.saveLessons(target.id, mergedLessons)
                storage.saveWeekMarkers(target.id, markers)
                // Заметки к парам переживают обновление: при сдвиге пары
                // (дата/звонок изменились) заметка переезжает за ней
                // (remapLessonNotes), а не «отклеивается» навсегда.
                if (oldLessons != null && oldLessons.isNotEmpty()) {
                    storage.remapHidden(target, oldLessons, mergedLessons)
                    lessonNotesStorage.remapLessonNotes(target.id, oldLessons, mergedLessons)
                    for (combo in savedTargets.value) {
                        if (target.id !in combo.comboSourceIds) continue
                        if (storage.hiddenLessonIdsFor(combo).isNotEmpty()) {
                            storage.remapHidden(combo, oldLessons.map { it.forComboSource(target.id) },
                                mergedLessons.map { it.forComboSource(target.id) })
                        }
                        if (lessonNotesStorage.notes.value.none { it.targetId == combo.id }) continue
                        lessonNotesStorage.remapLessonNotes(
                            combo.id,
                            oldLessons.map { it.forComboSource(target.id) },
                            mergedLessons.map { it.forComboSource(target.id) },
                            sourceOnly = true
                        )
                    }
                }
                val now = Clock.System.now().toEpochMilliseconds()
                storage.setLastSyncTime(target.id, now)
                if (selectedTarget.value?.id == target.id) _errorMessage.value = null

                if (oldLessons != null && oldLessons.isNotEmpty()) {
                    pending.update { current ->
                        // Сравниваем с последним просмотренным состоянием до явного подтверждения.
                        val baseline = current[target.id]?.baseline ?: oldLessons
                        val diff = computeDiff(baseline, mergedLessons, target)
                        if (diff == null || savedTargets.value.none { it.id == target.id }) current - target.id
                        else current + (target.id to PendingChanges(baseline, diff))
                    }
                }
                RefreshStatus.Success()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            println("refreshSchedule error for ${target.targetTitle}: ${e.message}")
            val code = com.jetbrains.kmpapp.data.model.AppErrorCode.fromException(e)
            val failure = RefreshStatus.Error(code)
            refreshState.commit(target) {
                if (storage.getLessons(target.id).isNullOrEmpty() && selectedTarget.value?.id == target.id) {
                    _errorMessage.value = code.description
                }
                failure
            }
        }
    }

    private fun lessonsForTarget(
        target: ScheduleTarget,
        targets: List<ScheduleTarget>,
        cache: Map<Int, List<Lesson>>,
        hideAdditional: Boolean,
        userLessons: Map<String, List<UserLesson>>,
        userLessonsOn: Boolean,
        visiting: Set<Int> = emptySet()
    ): List<Lesson> {
        if (target.isCombo) {
            return comboLessonsFor(
                target = target,
                targets = targets,
                cache = cache,
                hideAdditional = hideAdditional,
                userLessons = userLessons,
                userLessonsOn = userLessonsOn,
                visiting = visiting
            )
        }
        val remote = cache[target.id].orEmpty()
        val userOccurrences = if (userLessonsOn) {
            expandUserLessons(storage.userLessonsFor(target, userLessons))
        } else {
            emptyList()
        }
        val merged = if (userOccurrences.isEmpty()) remote else userOccurrences + remote
        return if (hideAdditional) {
            merged.filter { it.lessonType != LessonType.ADDITIONAL }
        } else {
            merged
        }
    }

    private fun comboLessonsFor(
        target: ScheduleTarget,
        targets: List<ScheduleTarget>,
        cache: Map<Int, List<Lesson>>,
        hideAdditional: Boolean,
        userLessons: Map<String, List<UserLesson>>,
        userLessonsOn: Boolean,
        visiting: Set<Int> = emptySet()
    ): List<Lesson> {
        if (!target.isCombo || target.id in visiting) return emptyList()
        val nextVisiting = visiting + target.id
        val result = mutableListOf<Lesson>()
        target.comboSourceIds.forEach { sourceId ->
            val source = targets.firstOrNull { it.id == sourceId } ?: return@forEach
            val lessons = lessonsForTarget(
                target = source,
                targets = targets,
                cache = cache,
                hideAdditional = hideAdditional,
                userLessons = userLessons,
                userLessonsOn = userLessonsOn,
                visiting = nextVisiting
            )
            result += lessons.map { lesson -> lesson.forComboSource(sourceId) }
        }
        val distinct = result.distinctBy { it.id }
        return if (hideAdditional) {
            distinct.filter { it.lessonType != LessonType.ADDITIONAL }
        } else {
            distinct
        }
    }

    suspend fun clearCache() {
        storage.scheduleMutationMutex.withLock {
            pending.value = emptyMap()
            storage.clearCache()
        }
        selectedTarget.value?.let { current ->
            scope.launch {
                refreshSchedule(current)
            }
        }
    }

    suspend fun resetAllData() = storage.scheduleMutationMutex.withLock {
        pending.value = emptyMap()
        _errorMessage.value = null
        _refreshStatus.value = null
        storage.resetAllData()
    }
}

/**
 * Разворачивает правила повторяющихся пар в карточки на диапазон,
 * покрывающий пейджер дней (±1000 дней от сегодня). Базовая дата
 * добавляется всегда, даже если оказалась за пределами окна.
 */
internal fun expandUserLessons(rules: List<UserLesson>, today: LocalDate = DateUtils.today()): List<Lesson> {
    if (rules.isEmpty()) return emptyList()
    val start = today.minus(DatePeriod(days = 1000))
    val end = today.plus(DatePeriod(days = 1000))
    val result = mutableListOf<Lesson>()
    rules.forEach { rule ->
        if (!rule.repeatEven && !rule.repeatOdd) {
            if (rule.occursOn(rule.date)) result += rule.toLesson(rule.date)
            return@forEach
        }
        var day = start
        while (day.dayOfWeek != rule.date.dayOfWeek) {
            day = day.plus(DatePeriod(days = 1))
        }
        while (day <= end) {
            if (rule.occursOn(day)) result += rule.toLesson(day)
            day = day.plus(DatePeriod(days = 7))
        }
        if (rule.date < start || rule.date > end) {
            if (rule.occursOn(rule.date)) result += rule.toLesson(rule.date)
        }
    }
    return result.sortedWith(compareBy({ it.date }, { it.bellNumber }))
}

internal fun needsScheduleFetch(hasCache: Boolean, ageMs: Long, backgroundSyncAllowed: Boolean): Boolean =
    !hasCache || (backgroundSyncAllowed && ageMs !in 0L until 30 * 60 * 1000L)

internal fun mergeRefreshedLessons(
    old: List<Lesson>?, fresh: List<Lesson>, today: LocalDate,
    markers: List<com.jetbrains.kmpapp.data.model.WeekMarker> = emptyList()
): List<Lesson> {
    if (fresh.isEmpty()) return old.orEmpty()
    if (old.isNullOrEmpty()) return fresh
    val start = fresh.minOf { it.date }
    val coveredWeeks = markers.mapTo(mutableSetOf()) { it.monday }
    // A single unmarked week cannot reliably cancel several weeks of future lessons.
    if (coveredWeeks.isEmpty()) {
        val week = DateUtils.getWeekDates(start)
        if (fresh.all { it.date <= week.last() } &&
            old.any { it.date >= today && it.date.toEpochDays() > week.last().toEpochDays() + 7 }) {
            coveredWeeks.add(week.first())
        }
    }
    val retained = if (coveredWeeks.isEmpty()) {
        old.filter { it.date < start && it.date < today }
    } else {
        val refreshedDates = fresh.mapTo(mutableSetOf()) { it.date }
        old.filter { lesson ->
            lesson.date !in refreshedDates && DateUtils.getWeekDates(lesson.date).first() !in coveredWeeks
        }
    }
    return (retained + fresh).sortedWith(compareBy({ it.date }, { it.bellNumber }))
}
