package com.jetbrains.kmpapp.data.storage

import com.jetbrains.kmpapp.data.analytics.AppDiagnostics
import com.jetbrains.kmpapp.data.appicon.AppIconManager
import com.jetbrains.kmpapp.data.theme.isSystemDarkTheme
import com.jetbrains.kmpapp.data.notifications.NotificationsManager
import com.jetbrains.kmpapp.data.power.PlatformPowerManager
import com.jetbrains.kmpapp.data.power.PowerMode
import com.jetbrains.kmpapp.data.widget.scheduleTimeZone
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.CalendarExpandState
import com.jetbrains.kmpapp.data.model.HeaderButton
import com.jetbrains.kmpapp.data.model.QrButtonPosition
import com.jetbrains.kmpapp.data.model.LessonColor
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.presentation.LessonCardSize
import com.jetbrains.kmpapp.data.model.ThemeMode
import com.jetbrains.kmpapp.data.model.UserLesson
import com.jetbrains.kmpapp.data.model.UserLessonDeleteScope
import com.jetbrains.kmpapp.data.review.ReviewPromptPolicy
import com.jetbrains.kmpapp.data.settings.RecoveryIssue
import com.jetbrains.kmpapp.data.settings.SettingsRecoveryCenter
import com.jetbrains.kmpapp.screens.components.AppTab
import com.jetbrains.kmpapp.theme.CyberpunkVariant
import com.jetbrains.kmpapp.theme.ThemeEffect
import com.jetbrains.kmpapp.theme.SEASONAL_PROMPT_RESET_MS
import com.jetbrains.kmpapp.theme.ThemeOverlay
import com.jetbrains.kmpapp.theme.resolveThemeEffects
import com.jetbrains.kmpapp.theme.shouldOfferSeasonalTheme
import com.jetbrains.kmpapp.theme.isThemeAvailable
import com.jetbrains.kmpapp.theme.isAvailableOn
import com.jetbrains.kmpapp.theme.afterManualDisable
import com.jetbrains.kmpapp.theme.themeReturnTarget
import com.jetbrains.kmpapp.theme.addCoffeeRepositoryVisit
import com.jetbrains.kmpapp.theme.isCoffeeQuestComplete
import com.jetbrains.kmpapp.theme.normalizeCoffeeRepositoryUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromJsonElement

class ScheduleStorage(
    private val platformStorage: PlatformStorage,
    private val lessonNotes: LessonNotesStorage,
    power: PlatformPowerManager
) {
    private val scope = CoroutineScope(Dispatchers.Default.limitedParallelism(1) + SupervisorJob())
    internal val scheduleMutationMutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val _savedTargets = MutableStateFlow<List<ScheduleTarget>>(emptyList())
    val savedTargets: StateFlow<List<ScheduleTarget>> = _savedTargets.asStateFlow()

    private val _selectedTarget = MutableStateFlow<ScheduleTarget?>(null)
    val selectedTarget: StateFlow<ScheduleTarget?> = _selectedTarget.asStateFlow()

    private val _cachedLessons = MutableStateFlow<Map<Int, List<Lesson>>>(emptyMap())
    val cachedLessons: StateFlow<Map<Int, List<Lesson>>> = _cachedLessons.asStateFlow()

    /**
     * Пользовательские пары, отдельно от кэша фида. Ключ — тип и id
     * расписания ("1:123"), чтобы пара была привязана к конкретной группе,
     * преподавателю или аудитории и не пропадала при обновлении.
     */
    private val _userLessons = MutableStateFlow<Map<String, List<UserLesson>>>(emptyMap())
    val userLessons: StateFlow<Map<String, List<UserLesson>>> = _userLessons.asStateFlow()

    /**
     * Hidden lesson occurrences per schedule target. Key is target type + id
     * ("1:123"); values are Lesson.id strings.
     */
    private val _hiddenLessons = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val hiddenLessons: StateFlow<Map<String, Set<String>>> = _hiddenLessons.asStateFlow()

    private val _showEmptyLessons = MutableStateFlow<Boolean>(true)
    val showEmptyLessons: StateFlow<Boolean> = _showEmptyLessons.asStateFlow()

    private val _showLessonProgress = MutableStateFlow<Boolean>(true)
    val showLessonProgress: StateFlow<Boolean> = _showLessonProgress.asStateFlow()

    private val _showEmptyLessonProgress = MutableStateFlow<Boolean>(true)
    val showEmptyLessonProgress: StateFlow<Boolean> = _showEmptyLessonProgress.asStateFlow()

    private val _showBreakProgress = MutableStateFlow<Boolean>(true)
    val showBreakProgress: StateFlow<Boolean> = _showBreakProgress.asStateFlow()

    private val _calendarCollapsed = MutableStateFlow(false)
    val calendarCollapsed: StateFlow<Boolean> = _calendarCollapsed.asStateFlow()

    private val _calendarSwipeCollapse = MutableStateFlow(false)
    val calendarSwipeCollapse: StateFlow<Boolean> = _calendarSwipeCollapse.asStateFlow()

    /**
     * Ступень раскрытия ленты календаря (issue #3): неделя → две недели →
     * месяц. Свайп вниз по календарику раскрывает, вверх — сворачивает.
     *
     * Свёрнутость ([calendarCollapsed]) и раскрытие — независимые оси:
     * свернуть можно из любой ступени, а раскрывать — из свёрнутого тоже
     * (жест живёт на бейджe дня в шапке не для всех, поэтому разворот из
     * свёрнутого состояния возвращает ленту на последнюю ступень).
     */
    private val _calendarExpandState = MutableStateFlow(CalendarExpandState.WEEK)
    val calendarExpandState: StateFlow<CalendarExpandState> = _calendarExpandState.asStateFlow()

    private val _hideAdditionalLessons = MutableStateFlow(false)
    val hideAdditionalLessons: StateFlow<Boolean> = _hideAdditionalLessons.asStateFlow()

    private val _autoScrollToCurrentLesson = MutableStateFlow<Boolean>(true)
    val autoScrollToCurrentLesson: StateFlow<Boolean> = _autoScrollToCurrentLesson.asStateFlow()

    private val _showAbbreviatedNames = MutableStateFlow<Boolean>(false)
    val showAbbreviatedNames: StateFlow<Boolean> = _showAbbreviatedNames.asStateFlow()
    private val _lessonCardSize = MutableStateFlow(LessonCardSize.NORMAL)
    val lessonCardSize = _lessonCardSize.asStateFlow()

    /**
     * Разрешено ли редактирование расписания — свои пары (кнопка «Своя пара»
     * в шапке и сами пары в списке). По умолчанию ВКЛЮЧЕНО (решение
     * владельца); выключается в настройках для тех, кому нужен только фид.
     */
    private val _userLessonsEnabled = MutableStateFlow<Boolean>(true)
    val userLessonsEnabled: StateFlow<Boolean> = _userLessonsEnabled.asStateFlow()

    private val _themeMode = MutableStateFlow<ThemeMode>(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dockTabs = MutableStateFlow<List<AppTab>>(DEFAULT_DOCK_TABS)
    val dockTabs: StateFlow<List<AppTab>> = _dockTabs.asStateFlow()

    private val _themeOverlay = MutableStateFlow(ThemeOverlay.NONE)
    val themeOverlay: StateFlow<ThemeOverlay> = _themeOverlay.asStateFlow()

    /**
     * Последняя явно выбранная тема (решение владельца о «возврате на
     * предыдущую»): сюда пишется каждый осознанный выбор тумблером, кроме
     * выключения. Выключение любой темы возвращает сюда, а не на дефолт;
     * если до неё ничего не выбирали — NONE. Сезонная тема здесь не живёт:
     * она включается правилом, а не выбором, и в конце сезона гаснет сама.
     */
    private val _previousTheme = MutableStateFlow(ThemeOverlay.NONE)
    val previousTheme: StateFlow<ThemeOverlay> = _previousTheme.asStateFlow()

    val isSakuraTheme: StateFlow<Boolean> = themeOverlay.map { it == ThemeOverlay.SAKURA }
        .stateIn(scope, SharingStarted.Eagerly, false)
    val isKawaiiTheme: StateFlow<Boolean> = themeOverlay.map { it == ThemeOverlay.KAWAII }
        .stateIn(scope, SharingStarted.Eagerly, false)
    val isCyberpunkTheme: StateFlow<Boolean> = themeOverlay.map { it == ThemeOverlay.CYBERPUNK }
        .stateIn(scope, SharingStarted.Eagerly, false)
    val isMatrixTheme: StateFlow<Boolean> = themeOverlay.map { it == ThemeOverlay.MATRIX }
        .stateIn(scope, SharingStarted.Eagerly, false)
    val isHalloweenTheme: StateFlow<Boolean> = themeOverlay.map { it == ThemeOverlay.HALLOWEEN }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** Новогодняя тема включена пользователем. */
    val isNewYearTheme: StateFlow<Boolean> = themeOverlay.map { it == ThemeOverlay.NEW_YEAR }
        .stateIn(scope, SharingStarted.Eagerly, false)
    val isCoffeeTheme: StateFlow<Boolean> = themeOverlay.map { it == ThemeOverlay.COFFEE }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val _coffeeVisitedRepositories = MutableStateFlow<Set<String>>(emptySet())
    private val _coffeeNotificationPending = MutableStateFlow(false)
    val coffeeNotificationPending: StateFlow<Boolean> = _coffeeNotificationPending.asStateFlow()

    /**
     * Темы, доступные в списке «Темы и эффекты»: найденные квестовые
     * (Кавай, Киберпанк, Матрица) и Новый год после первой активации.
     * Сакура там всегда, Хэллоуин — сезонный и управляется отдельно.
     *
     * Разблокировка сохраняется навсегда: повторно проходить квест не нужно.
     * Исключение — Матрица: при потере (нарушение договора о читах) тема
     * остаётся в списке, но блокируется и больше не активируется.
     */
    private val _unlockedThemes = MutableStateFlow(setOf<ThemeOverlay>())
    val unlockedThemes: StateFlow<Set<ThemeOverlay>> = _unlockedThemes.asStateFlow()

    /**
     * Темы, отозванные у пользователя за нарушение правил. В отличие от
     * ненайденных тем, они показываются в списке с отдельным сообщением и
     * не могут быть разблокированы повторно.
     */
    private val _revokedThemes = MutableStateFlow(setOf<ThemeOverlay>())
    val revokedThemes: StateFlow<Set<ThemeOverlay>> = _revokedThemes.asStateFlow()

    /**
     * Пользовательские цвета типов занятий: только переопределённые типы.
     * Пустая карта — все цвета стандартные. Одинаковые цвета для разных типов
     * разрешены: это осознанный выбор пользователя, а не ошибка.
     */
    private val _lessonTypeColors = MutableStateFlow(emptyMap<LessonType, LessonColor>())
    val lessonTypeColors: StateFlow<Map<LessonType, LessonColor>> = _lessonTypeColors.asStateFlow()

    /**
     * Вариант палитры темы «Киберпанк»: новая (жёлтый/циан) или старая
     * (маджента/циан).
     *
     * Хранится отдельно от [themeOverlay] нарочно: это свойство самой темы,
     * а не состояния «включена сейчас». Пользователь выбирает вариант один раз,
     * потом переключается на Матрицу и обратно — выбор остаётся его.
     */
    private val _cyberpunkVariant = MutableStateFlow(CyberpunkVariant.DEFAULT)
    val cyberpunkVariant: StateFlow<CyberpunkVariant> = _cyberpunkVariant.asStateFlow()

    /**
     * Год сезона, от которого пользователь отказался вручную.
     *
     * «Не предлагать» запоминается на весь сезон, а «Позже» получает редкие
     * повторные предложения. Отказ не мешает ручному включению темы.
     * Смена года сбрасывает отказ естественным образом, отдельной чистки не
     * нужно.
     */
    private val _halloweenDismissedYear = MutableStateFlow<Int?>(null)

    /**
     * Отказ от новогоднего сезона. Храним не календарный год, а «год сезона»
     * из [DateUtils.newYearSeasonYear]: декабрь и следующий январь — один
     * сезон, поэтому отказ 23 декабря не должен сбрасываться 1 января.
     */
    private val _newYearDismissedYear = MutableStateFlow<Int?>(null)
    private val _halloweenPromptCount = MutableStateFlow(0)
    private val _halloweenPromptAt = MutableStateFlow<Long?>(null)
    private val _newYearPromptCount = MutableStateFlow(0)
    private val _newYearPromptAt = MutableStateFlow<Long?>(null)
    private val _disabledThemeEffects = MutableStateFlow<Set<ThemeEffect>>(emptySet())
    private val _seasonalThemeEffectYears = MutableStateFlow<Map<ThemeEffect, Int>>(emptyMap())

    private val todayState = MutableStateFlow(DateUtils.today())
    internal val todayFlow = todayState.asStateFlow()

    val activeThemeEffects: StateFlow<Set<ThemeEffect>> = combine(
        themeOverlay, _disabledThemeEffects, _seasonalThemeEffectYears, todayFlow
    ) { theme, disabled, seasonalYears, today ->
        resolveThemeEffects(theme, disabled, seasonalYears, today)
    }.stateIn(scope, SharingStarted.Eagerly, emptySet())

    val isNewYearSnowfallAvailable: StateFlow<Boolean> = todayFlow
        .map(DateUtils::isNewYearSeason)
        .stateIn(scope, SharingStarted.Eagerly, DateUtils.isNewYearSeason(DateUtils.today()))

    val isHalloweenActive: StateFlow<Boolean> =
        themeOverlay.map { it == ThemeOverlay.HALLOWEEN }
            .stateIn(scope, SharingStarted.Eagerly, false)

    private val halloweenOffer = combine(
        themeOverlay, _halloweenDismissedYear, _halloweenPromptCount, _halloweenPromptAt, todayFlow
    ) { overlay, dismissedYear, count, lastAt, today ->
        shouldOfferSeasonalTheme(
            DateUtils.isHalloweenSeason(today), dismissedYear == today.year,
            overlay == ThemeOverlay.HALLOWEEN, count, lastAt,
            kotlin.time.Clock.System.now().toEpochMilliseconds()
        )
    }
    private val newYearOffer = combine(
        themeOverlay, _newYearDismissedYear, _newYearPromptCount, _newYearPromptAt, todayFlow
    ) { overlay, dismissedYear, count, lastAt, today ->
        shouldOfferSeasonalTheme(
            DateUtils.isNewYearSeason(today), dismissedYear == DateUtils.newYearSeasonYear(today),
            overlay == ThemeOverlay.NEW_YEAR, count, lastAt,
            kotlin.time.Clock.System.now().toEpochMilliseconds()
        )
    }
    // Подписываемся после чтения сохранённых отказов и дат показов.
    val seasonalThemeOffer: StateFlow<ThemeOverlay?> = combine(newYearOffer, halloweenOffer) { newYear, halloween ->
        when {
            newYear -> ThemeOverlay.NEW_YEAR
            halloween -> ThemeOverlay.HALLOWEEN
            else -> null
        }
    }.stateIn(scope, SharingStarted.Lazily, null)

    /**
     * Есть ли строка Хэллоуина в списке тем.
     *
     * Строка живёт, пока сезон идёт или тема включена вручную. Как только
     * сезон кончился и тему выключили, строка исчезает целиком (решение
     * владельца) — праздничные темы не «копятся» в списке навсегда.
     */
    val isHalloweenRowVisible: StateFlow<Boolean> =
        combine(themeOverlay, todayFlow) { overlay, today ->
            overlay == ThemeOverlay.HALLOWEEN || DateUtils.isHalloweenSeason(today)
        }.stateIn(scope, SharingStarted.Eagerly, false)

    /** Whether the New Year palette is the selected palette. */
    val isNewYearActive: StateFlow<Boolean> =
        themeOverlay.map { it == ThemeOverlay.NEW_YEAR }
            .stateIn(scope, SharingStarted.Eagerly, false)

    /**
     * The New Year palette row is available in its season or while selected.
     */
    val isNewYearRowVisible: StateFlow<Boolean> =
        combine(themeOverlay, todayFlow) { overlay, today ->
            overlay == ThemeOverlay.NEW_YEAR || DateUtils.isNewYearSeason(today)
        }.stateIn(scope, SharingStarted.Eagerly, false)

    private val _cheatsAgreed = MutableStateFlow<Boolean?>(null)
    val cheatsAgreed: StateFlow<Boolean?> = _cheatsAgreed.asStateFlow()
    private val _cheatsBlocked = MutableStateFlow(false)
    val cheatsBlocked: StateFlow<Boolean> = _cheatsBlocked.asStateFlow()

    // Диагностика (Sentry) — opt-in из скрытого меню отладки, по умолчанию выключена.
    private val _diagnosticsEnabled = MutableStateFlow(false)
    val diagnosticsEnabled: StateFlow<Boolean> = _diagnosticsEnabled.asStateFlow()

    private val _fullResourcesEnabled = MutableStateFlow(false)
    val fullResourcesEnabled: StateFlow<Boolean> = _fullResourcesEnabled.asStateFlow()

    // Экспериментальные настройки в разделе «Дополнительно».
    /** Показывать предупреждение при первом открытии experimental-раздела. */
    private val _experimentalWarningConfirmed = MutableStateFlow(false)
    val experimentalWarningConfirmed: StateFlow<Boolean> = _experimentalWarningConfirmed.asStateFlow()

    /** Альтернативный API расписания (Mirea Ninja) — fallback, если основной недоступен. */
    private val _alternativeScheduleApiEnabled = MutableStateFlow(false)
    val alternativeScheduleApiEnabled: StateFlow<Boolean> = _alternativeScheduleApiEnabled.asStateFlow()

    private val _appIcon = MutableStateFlow(AppIconManager.ICON_DEFAULT)
    val appIcon: StateFlow<String> = _appIcon.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(false)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _notificationsTargetId = MutableStateFlow<Int?>(null)
    val notificationsTargetId: StateFlow<Int?> = _notificationsTargetId.asStateFlow()

    private val _vpnWarningEnabled = MutableStateFlow(true)
    val vpnWarningEnabled: StateFlow<Boolean> = _vpnWarningEnabled.asStateFlow()
    private val _schedulePromosEnabled = MutableStateFlow(true)
    val schedulePromosEnabled: StateFlow<Boolean> = _schedulePromosEnabled.asStateFlow()
    private val _powerMode = MutableStateFlow(PowerMode.SYSTEM)
    internal val powerMode = _powerMode.asStateFlow()
    private val _bannerAutoplay = MutableStateFlow(true)
    internal val bannerAutoplay = _bannerAutoplay.asStateFlow()

    private val _qrButtonEnabled = MutableStateFlow(false)
    val qrButtonEnabled: StateFlow<Boolean> = _qrButtonEnabled.asStateFlow()
    private val _qrButtonPosition = MutableStateFlow(QrButtonPosition())
    internal val qrButtonPosition = _qrButtonPosition.asStateFlow()

    /**
     * Кнопки шапки расписания (до 3 любых, включая меню).
     *
     * Владелец: «можно три любые или две и меню или только меню…» — поэтому
     * список, а не один слот. В пузырьке показываются все НЕ выбранные кнопки.
     * Старый одиночный слот мигрирует в список из одной кнопки.
     */
    private val _headerButtons = MutableStateFlow(HeaderButton.DEFAULT_SELECTION)
    val headerButtons: StateFlow<List<HeaderButton>> = _headerButtons.asStateFlow()

    private val _notifyMinutesBefore = MutableStateFlow(15)
    val notifyMinutesBefore: StateFlow<Int> = _notifyMinutesBefore.asStateFlow()

    // ── Просьба о звезде на GitHub и отзыве в магазине ──────────────
    //
    // Запрос владельца: «если человек заходит 7 раз, то на 8-й откроется
    // предложение». Счётчик запусков живёт в хранилище и переживает
    // перезапуски; политика показа — в ReviewPromptPolicy (чистая, с тестами).

    private val _launchCount = MutableStateFlow(0)
    val launchCount: StateFlow<Int> = _launchCount.asStateFlow()

    /** Пользователь ответил на просьбу (звезда/отзыв/«не надо») — больше не показываем. */
    private val _reviewPromptResolved = MutableStateFlow(false)
    val reviewPromptResolved: StateFlow<Boolean> = _reviewPromptResolved.asStateFlow()

    /** Запуск, начиная с которого просьбу можно показать после «позже». */
    private val _reviewSnoozeUntilLaunch = MutableStateFlow<Int?>(null)

    /** Сколько раз уже откладывали просьбу. */
    private val _reviewSnoozeCount = MutableStateFlow(0)

    /**
     * Просьбу пора показать. Пересчитывается при загрузке и после каждого
     * ответа; UI только читает и рисует диалог.
     */
    private val _reviewPromptVisible = MutableStateFlow(false)
    val reviewPromptVisible: StateFlow<Boolean> = _reviewPromptVisible.asStateFlow()

    private val _askBeforeNoteDelete = MutableStateFlow(true)
    val askBeforeNoteDelete: StateFlow<Boolean> = _askBeforeNoteDelete.asStateFlow()

    private val _notePages = MutableStateFlow<List<com.jetbrains.kmpapp.data.model.NotePage>>(
        com.jetbrains.kmpapp.data.model.defaultNotePages()
    )
    val notePages: StateFlow<List<com.jetbrains.kmpapp.data.model.NotePage>> = _notePages.asStateFlow()

    private val _noteGroups = MutableStateFlow<List<com.jetbrains.kmpapp.data.model.NoteGroup>>(
        com.jetbrains.kmpapp.data.model.defaultNoteGroups()
    )
    val noteGroups: StateFlow<List<com.jetbrains.kmpapp.data.model.NoteGroup>> = _noteGroups.asStateFlow()

    private var remainingCacheRestore: Job? = null
    private var cacheGeneration = 0

    internal var targetsReadFailed = false
        private set
    private var targetWritesBlocked = false
    private val failedCache = MutableStateFlow<Set<Int>>(emptySet())
    internal fun cacheReadFailed(id: Int) = id in failedCache.value && getLessons(id) == null

    private val lastSyncTimes = MutableStateFlow<Map<Int, Long>>(emptyMap())
    internal val syncTimes = lastSyncTimes.asStateFlow()

    init {
        loadPersistedState()
        // Check season boundaries at resume and local schedule midnight. No polling in background.
        scope.launch {
            power.isAppInForeground.collectLatest { visible ->
                while (visible) {
                    val today = DateUtils.today()
                    todayState.value = today
                    val midnight = today.plus(1, kotlinx.datetime.DateTimeUnit.DAY).atStartOfDayIn(scheduleTimeZone())
                    delay((midnight - kotlin.time.Clock.System.now()).inWholeMilliseconds.coerceAtLeast(1L))
                }
            }
        }
        scope.launch {
            todayFlow.collect { today ->
                val overlay = _themeOverlay.value
                if (!overlay.isAvailableOn(today)) restoreThemeAfterSeason(overlay, today)
            }
        }
        // Новогодняя «разблокировка» больше не нужна: строка видна только в
        // сезон или при ручном включении (см. [isNewYearRowVisible]), поэтому
        // авто-коллектор, писавший NEW_YEAR в unlocked, убран вместе с этим
        // правилом — праздничные темы не копятся в списке навсегда.
    }

    private fun loadPersistedState() {
        try {
            loadPreferenceFlags()
            loadDockTabsSetting()
            restoreScheduleData()
            loadNotePages()
        } catch (t: Throwable) {
            println("ScheduleStorage: failed to load persisted state: ${t.message}")
        }
        // Восстанавливаем «желаемую» иконку из сохранённых настроек. Реальное
        // переключение alias остаётся отложенным (MainActivity.onStop).
        syncAppIconWanted()
    }

    /** Пересчитать желаемую иконку без переключения activity-alias. */
    fun syncAppIconWanted() {
        runCatching { AppIconManager.apply(_appIcon.value, resolveIconDark(_themeMode.value)) }
    }

    /** Тумблеры и скалярные настройки; отсутствующий или битый ключ = дефолт. */
    private fun loadPreferenceFlags() {
        _themeMode.value = loadThemeModeSetting()
        _showEmptyLessons.value = loadBooleanFlag(KEY_SHOW_EMPTY_LESSONS, true)
        _showLessonProgress.value = loadBooleanFlag(KEY_SHOW_LESSON_PROGRESS, true)
        _showEmptyLessonProgress.value = loadBooleanFlag(KEY_SHOW_EMPTY_LESSON_PROGRESS, true)
        _showBreakProgress.value = loadBooleanFlag(KEY_SHOW_BREAK_PROGRESS, true)
        _calendarCollapsed.value = loadBooleanFlag(KEY_CALENDAR_COLLAPSED, false)
        _calendarSwipeCollapse.value = loadBooleanFlag(KEY_CALENDAR_SWIPE_COLLAPSE, false)
        _calendarExpandState.value =
            CalendarExpandState.fromName(platformStorage.getString(KEY_CALENDAR_EXPAND_STATE))
        _hideAdditionalLessons.value = loadBooleanFlag(KEY_HIDE_ADDITIONAL_LESSONS, false)
        _autoScrollToCurrentLesson.value = loadBooleanFlag(KEY_AUTO_SCROLL_CURRENT_LESSON, true)
        _showAbbreviatedNames.value = loadBooleanFlag(KEY_SHOW_ABBREVIATED_NAMES, false)
        val savedSize = runCatching { platformStorage.getString(KEY_LESSON_CARD_SIZE) }.getOrNull()
        _lessonCardSize.value = LessonCardSize.entries.firstOrNull { it.name == savedSize } ?: LessonCardSize.NORMAL
        // «Свои пары» всегда активны: тумблер убран, старое сохранённое
        // значение намеренно игнорируется (иначе функция пропадала у части
        // пользователей и кнопки не было ни в шапке, ни в меню).
        _userLessonsEnabled.value = true
        _themeOverlay.value = loadThemeOverlay()
        _unlockedThemes.value = loadUnlockedThemes()
        _revokedThemes.value = loadRevokedThemes()
        _lessonTypeColors.value = loadLessonTypeColors()
        _cyberpunkVariant.value =
            CyberpunkVariant.fromName(platformStorage.getString(KEY_CYBERPUNK_VARIANT))
        _halloweenDismissedYear.value =
            platformStorage.getString(KEY_HALLOWEEN_DISMISSED_YEAR)?.toIntOrNull()
        _newYearDismissedYear.value =
            platformStorage.getString(KEY_NEW_YEAR_DISMISSED_YEAR)?.toIntOrNull()
        _halloweenPromptCount.value = platformStorage.getString(KEY_HALLOWEEN_PROMPT_COUNT)?.toIntOrNull() ?: 0
        _halloweenPromptAt.value = platformStorage.getString(KEY_HALLOWEEN_PROMPT_AT)?.toLongOrNull()
        _newYearPromptCount.value = platformStorage.getString(KEY_NEW_YEAR_PROMPT_COUNT)?.toIntOrNull() ?: 0
        _newYearPromptAt.value = platformStorage.getString(KEY_NEW_YEAR_PROMPT_AT)?.toLongOrNull()
        _disabledThemeEffects.value = platformStorage.getString(KEY_DISABLED_THEME_EFFECTS)
            .orEmpty().split(',').mapNotNull { name ->
                name.takeIf(String::isNotBlank)?.let { runCatching { ThemeEffect.valueOf(it) }.getOrNull() }
            }.toSet()
        _seasonalThemeEffectYears.value = platformStorage.getString(KEY_SEASONAL_THEME_EFFECT_YEARS)
            .orEmpty().split(',').mapNotNull { entry ->
                val parts = entry.split(':', limit = 2)
                val effect = parts.firstOrNull()?.let { runCatching { ThemeEffect.valueOf(it) }.getOrNull() }
                val year = parts.getOrNull(1)?.toIntOrNull()
                if (effect != null && year != null) effect to year else null
            }.toMap()
        _coffeeVisitedRepositories.value = loadCoffeeRepositoryVisits()
        _coffeeNotificationPending.value =
            loadBooleanFlag(KEY_COFFEE_NOTIFICATION_PENDING, false)
        // Миграция: ключ «halloween ever activated» больше не используется
        // (строка Хэллоуина живёт только по сезону/ручному включению) —
        // дочищаем, чтобы не тянулся в бэкапах.
        platformStorage.remove(KEY_HALLOWEEN_EVER_ACTIVATED)
        _previousTheme.value = loadPreviousTheme().let { stored ->
            // design_fix: кофе больше не «находится» сама, а сохранённая
            // «предыдущая» могла остаться COFFEE без разблокировки. Такая цель
            // возврата недоступна — гасим её сразу, чтобы не ждать выключения
            // другой темы. Найденные темы при этом не теряются.
            if (isThemeAvailable(stored, _unlockedThemes.value, _revokedThemes.value)) {
                stored
            } else {
                ThemeOverlay.NONE
            }
        }
        _cheatsAgreed.value = nullableFlag(KEY_CHEATS_AGREED)
        _cheatsBlocked.value = loadBooleanFlag(KEY_CHEATS_BLOCKED, false)
        _diagnosticsEnabled.value = loadBooleanFlag(KEY_DIAGNOSTICS_ENABLED, false)
        _fullResourcesEnabled.value = loadBooleanFlag(KEY_FULL_RESOURCES_ENABLED, false)
        _experimentalWarningConfirmed.value =
            loadBooleanFlag(KEY_EXPERIMENTAL_WARNING_CONFIRMED, false)
        _alternativeScheduleApiEnabled.value =
            loadBooleanFlag(KEY_ALTERNATIVE_SCHEDULE_API_ENABLED, false)
        AppDiagnostics.setEnabled(_diagnosticsEnabled.value)
        // Миграция иконки: прошлые «Новая светлая/тёмная» и «Старая»
        // (AppIconClassic) слились в дефолт; неизвестные значения → дефолт.
        _appIcon.value = when (val saved = platformStorage.getString(KEY_APP_ICON)) {
            null -> AppIconManager.ICON_DEFAULT
            "AppIconNewLight", "AppIconNewDark", "AppIconClassic" -> AppIconManager.ICON_DEFAULT
            AppIconManager.ICON_DEFAULT, AppIconManager.ICON_ALT -> saved
            else -> AppIconManager.ICON_DEFAULT
        }
        _notificationsEnabled.value = loadBooleanFlag(KEY_NOTIFICATIONS_ENABLED, false)
        val storedNotificationTarget = platformStorage.getString(KEY_NOTIFICATIONS_TARGET_ID)?.toIntOrNull()
        _notificationsTargetId.value = storedNotificationTarget
        if (_notificationsEnabled.value && storedNotificationTarget == null) {
            // Универсальное правило: нет цели — функцию отключаем и просим
            // пользователя выбрать расписание. Раньше здесь угадывали первый
            // target и молча писали неверную цель в ключ.
            _notificationsEnabled.value = false
            scope.launch { platformStorage.saveString(KEY_NOTIFICATIONS_ENABLED, false.toString()) }
            SettingsRecoveryCenter.report(
                RecoveryIssue(
                    id = "notifications-target",
                    title = "Уведомления отключены",
                    message = "Не удалось определить расписание для уведомлений после обновления. Откройте «Уведомления» и выберите нужное расписание, затем включите уведомления снова."
                )
            )
        }
        _vpnWarningEnabled.value = loadBooleanFlag(KEY_VPN_WARNING_ENABLED, true)
        _schedulePromosEnabled.value = loadBooleanFlag(KEY_SCHEDULE_PROMOS_ENABLED, true)
        _powerMode.value = PowerMode.restored(platformStorage.getString(KEY_POWER_MODE))
        _bannerAutoplay.value = loadBooleanFlag(KEY_BANNER_AUTOPLAY, true)
        _qrButtonEnabled.value = loadBooleanFlag(KEY_QR_BUTTON_ENABLED, false)
        _qrButtonPosition.value = QrButtonPosition.restore(platformStorage.getString(KEY_QR_BUTTON_POSITION))
        val restored = HeaderButton.decodeSelection(
            platformStorage.getString(KEY_HEADER_BUTTONS),
            platformStorage.getString(KEY_HEADER_SLOT_BUTTON)
        )
        // Переносим только явно закреплённый QR. Доступ через меню не считается согласием.
        if (restored.qrWasPinned) {
            setQrButtonEnabled(true)
            setHeaderButtons(restored.buttons)
        } else {
            _headerButtons.value = restored.buttons
        }
        _notifyMinutesBefore.value =
            platformStorage.getString(KEY_NOTIFY_MINUTES_BEFORE)?.toIntOrNull() ?: 15
        _askBeforeNoteDelete.value = loadBooleanFlag(KEY_ASK_BEFORE_NOTE_DELETE, true)
        // Просьба о звезде/отзыве: счётчик запусков и ответы пользователя.
        _launchCount.value = platformStorage.getString(KEY_LAUNCH_COUNT)?.toIntOrNull() ?: 0
        _reviewPromptResolved.value = loadBooleanFlag(KEY_REVIEW_PROMPT_RESOLVED, false)
        _reviewSnoozeUntilLaunch.value =
            platformStorage.getString(KEY_REVIEW_SNOOZE_UNTIL)?.toIntOrNull()
        _reviewSnoozeCount.value = platformStorage.getString(KEY_REVIEW_SNOOZE_COUNT)?.toIntOrNull() ?: 0
        recalcReviewPromptVisible()
        // Миграция: раньше панель навигации можно было скрыть, и «Другое»
        // открывалось шестерёнкой. Функцию убрали — дочищаем оставшийся
        // ключ, чтобы он не тянулся в бэкапах и статистике.
        platformStorage.remove(KEY_DOCK_HIDDEN)
    }

    private fun loadBooleanFlag(key: String, default: Boolean): Boolean = try {
        val s = platformStorage.getString(key)
        if (s.isNullOrBlank()) default else s.toBooleanStrictOrNull() ?: default
    } catch (_: Throwable) {
        default
    }

    /** null = ключа нет (решение ещё не принимали); битое значение тоже null. */
    private fun nullableFlag(key: String): Boolean? = try {
        platformStorage.getString(key)?.toBooleanStrictOrNull()
    } catch (_: Throwable) {
        null
    }

    private fun loadThemeModeSetting(): ThemeMode = try {
        val s = platformStorage.getString(KEY_APP_THEME)
        if (s.isNullOrBlank()) ThemeMode.SYSTEM else try {
            ThemeMode.valueOf(s)
        } catch (_: Throwable) {
            ThemeMode.SYSTEM
        }
    } catch (_: Throwable) {
        ThemeMode.SYSTEM
    }

    private fun loadDockTabsSetting() {
        try {
            val dockTabsStr = platformStorage.getString(KEY_DOCK_TABS)
            if (!dockTabsStr.isNullOrBlank()) {
                val loaded = dockTabsStr.split(",").mapNotNull { name ->
                    try { AppTab.valueOf(name.trim()) } catch (_: Throwable) { null }
                }
                // ponytail: раньше совпадение со старыми дефолтами принудительно
                // сбрасывалось на новый дефолт — это стирало живой выбор
                // (дока без «Аудиторий» == старый дефолт). Сохранённое доверяем.
                _dockTabs.value = sanitizeDockTabs(loaded)
            } else {
                _dockTabs.value = DEFAULT_DOCK_TABS
            }
        } catch (_: Throwable) {
            _dockTabs.value = DEFAULT_DOCK_TABS
        }
    }

    /** Цели, кэш уроков и выбранная цель. Порядок важен: кэш ДО выбранной цели. */
    private fun restoreScheduleData() {
        _userLessons.value = loadUserLessons()
        _hiddenLessons.value = loadHiddenLessons()

        // Restore saved targets
        val targets = readScheduleTargets(json, platformStorage::getString, platformStorage::saveString) { backedUp ->
            targetsReadFailed = true
            targetWritesBlocked = !backedUp
            SettingsRecoveryCenter.report(RecoveryIssue(
                id = "saved-targets", title = "Не удалось прочитать все расписания",
                message = if (backedUp) "Сохранили исходный список отдельно и восстановили доступные расписания. Не сбрасывайте данные."
                    else "Изменения списка не сохранятся. Проверьте свободное место и перезапустите приложение."
            ))
        }
        val restoredTargets = targets.map { target ->
            if (target.isLocal &&
                !target.isDemo &&
                !target.isCombo &&
                !target.isImported &&
                !target.targetTitle.contains('*') &&
                userLessonsKey(target) in _userLessons.value
            ) {
                target.copy(isImported = true)
            } else {
                target
            }
        }
        _savedTargets.value = restoredTargets
        if (restoredTargets != targets) persistTargets()

        // Универсальное восстановление: цель уведомлений должна существовать
        // среди сохранённых расписаний. Иначе отключаем уведомления и просим
        // выбрать цель вручную — вместо тихой работы с несуществующим targetId.
        val notificationTarget = _notificationsTargetId.value
        if (!targetsReadFailed && _notificationsEnabled.value &&
            notificationTarget != null &&
            restoredTargets.none { it.id == notificationTarget }
        ) {
            _notificationsEnabled.value = false
            _notificationsTargetId.value = null
            scope.launch {
                platformStorage.saveString(KEY_NOTIFICATIONS_ENABLED, false.toString())
                platformStorage.remove(KEY_NOTIFICATIONS_TARGET_ID)
            }
            SettingsRecoveryCenter.report(
                RecoveryIssue(
                    id = "notifications-target",
                    title = "Уведомления отключены",
                    message = "Расписание, на которое были настроены уведомления, больше не существует. Выберите другое расписание в разделе «Уведомления» и включите уведомления снова."
                )
            )
        }

        val activeId = platformStorage.getString(KEY_SELECTED_TARGET_ID)?.toIntOrNull()
        val selected = restoredTargets.firstOrNull { it.id == activeId } ?: restoredTargets.firstOrNull()
        val reminderTarget = if (_notificationsEnabled.value) {
            restoredTargets.firstOrNull { it.id == _notificationsTargetId.value } ?: selected
        } else null
        val priorityIds = listOfNotNull(selected, reminderTarget).flatMap {
            if (it.isCombo) it.comboSourceIds else listOf(it.id)
        }.toSet()
        val (priority, remaining) = restoredTargets.filterNot { it.isLocal || it.isCombo }
            .partition { it.id in priorityIds }

        _cachedLessons.value = restoreLessons(priority)
        _selectedTarget.value = selected
        selected?.let { com.jetbrains.kmpapp.data.model.SemesterWeeks.set(loadWeekMarkers(it.id)) }

        if (remaining.isNotEmpty()) {
            val generation = cacheGeneration
            remainingCacheRestore = scope.launch {
                val restored = restoreLessons(remaining)
                scheduleMutationMutex.withLock {
                    if (generation != cacheGeneration) return@withLock
                    val currentTargets = _savedTargets.value
                    val validIds = remaining.filter { target -> currentTargets.any { it === target } }
                        .mapTo(mutableSetOf()) { it.id }
                    _cachedLessons.update { current -> restored.filterKeys { it in validIds } + current }
                }
            }
        }
    }

    private fun restoreLessons(targets: List<ScheduleTarget>): Map<Int, List<Lesson>> = buildMap {
        for (target in targets) {
            try {
                val data = platformStorage.getString(KEY_LESSONS_PREFIX + target.id)
                if (data != null) put(target.id, json.decodeFromString<List<Lesson>>(data))
            } catch (_: Exception) {
                failedCache.update { it + target.id }
            }
        }
    }

    suspend fun awaitCachedLessons(targetId: Int) {
        if (getLessons(targetId) == null) awaitScheduleCache()
    }

    val isScheduleCacheReady: Boolean get() = remainingCacheRestore?.isCompleted != false

    suspend fun awaitScheduleCache() {
        remainingCacheRestore?.join()
    }

    private fun loadNotePages() {
        try {
            val pagesJson = platformStorage.getString(KEY_NOTES)
            val loaded: List<com.jetbrains.kmpapp.data.model.NotePage> = if (!pagesJson.isNullOrBlank()) {
                try {
                    json.decodeFromString(pagesJson)
                } catch (_: Exception) {
                    platformStorage.saveString(KEY_NOTES + "_recovery", pagesJson)
                    SettingsRecoveryCenter.report(RecoveryIssue(
                        id = "note-pages", title = "Не удалось прочитать конспекты",
                        message = "Исходные данные сохранены отдельно. Не сбрасывайте приложение."
                    ))
                    com.jetbrains.kmpapp.data.model.defaultNotePages()
                }
            } else {
                com.jetbrains.kmpapp.data.model.defaultNotePages()
            }
            val groupsJson = platformStorage.getString(KEY_NOTE_GROUPS)
            val decodedGroups: List<com.jetbrains.kmpapp.data.model.NoteGroup>? = if (!groupsJson.isNullOrBlank()) {
                try {
                    json.decodeFromString(groupsJson)
                } catch (_: Throwable) {
                    SettingsRecoveryCenter.report(
                        RecoveryIssue(
                            id = "note-groups",
                            title = "Группы конспектов восстановлены",
                            message = "Список предметов был повреждён. Мы восстановили базовую группу «Мои заметки»; проверьте свои конспекты."
                        )
                    )
                    null
                }
            } else null
            val groups = decodedGroups ?: com.jetbrains.kmpapp.data.model.defaultNoteGroups()
            val defaultId = com.jetbrains.kmpapp.data.model.DEFAULT_NOTE_GROUP_ID
            val ids = groups.mapTo(mutableSetOf()) { it.id }
            _notePages.value = loaded.map { page ->
                if (page.groupId in ids) page else page.copy(groupId = defaultId)
            }
            _noteGroups.value = if (loaded.isNotEmpty() && defaultId !in ids) {
                com.jetbrains.kmpapp.data.model.defaultNoteGroups() + groups
            } else groups
        } catch (_: Throwable) {
            _notePages.value = com.jetbrains.kmpapp.data.model.defaultNotePages()
            _noteGroups.value = com.jetbrains.kmpapp.data.model.defaultNoteGroups()
        }
    }

    // Один писатель: последовательные правки не могут перезаписать новые данные старыми.
    private val noteWrites = kotlinx.coroutines.channels.Channel<Unit>(
        kotlinx.coroutines.channels.Channel.CONFLATED
    ).also { requests ->
        scope.launch {
            for (request in requests) {
                writeNotePages()
            }
        }
    }

    fun flushNotePages() {
        scope.launch { writeNotePages() }
    }

    private fun writeNotePages() {
        try {
            platformStorage.saveString(KEY_NOTES, json.encodeToString(_notePages.value))
        } catch (e: Exception) {
            SettingsRecoveryCenter.report(RecoveryIssue(
                "notes-write", "Не удалось записать конспекты", "Скопируйте изменения перед выходом."
            ))
        }
    }

    fun saveNotePages(pages: List<com.jetbrains.kmpapp.data.model.NotePage>) {
        _notePages.value = pages
        noteWrites.trySend(Unit)
    }

    fun saveNoteGroups(groups: List<com.jetbrains.kmpapp.data.model.NoteGroup>) {
        _noteGroups.value = groups
        scope.launch {
            try {
                platformStorage.saveString(KEY_NOTE_GROUPS, json.encodeToString(groups))
            } catch (e: Exception) {
                println("Failed to persist note groups: ${e.message}")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        syncAppIconWanted()
        scope.launch {
            try {
                platformStorage.saveString(KEY_APP_THEME, mode.name)
            } catch (e: Exception) {
                println("Failed to persist themeMode: ${e.message}")
            }
        }
    }

    private fun resolveIconDark(mode: ThemeMode): Boolean = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemDarkTheme()
    }

    fun setShowEmptyLessons(enabled: Boolean) {
        _showEmptyLessons.value = enabled
        scope.launch {
            try {
                platformStorage.saveString(KEY_SHOW_EMPTY_LESSONS, enabled.toString())
            } catch (e: Exception) {
                println("Failed to persist showEmptyLessons: ${e.message}")
            }
        }
    }

    fun setShowLessonProgress(enabled: Boolean) {
        _showLessonProgress.value = enabled
        scope.launch {
            try {
                platformStorage.saveString(KEY_SHOW_LESSON_PROGRESS, enabled.toString())
            } catch (e: Exception) {
                println("Failed to persist showLessonProgress: ${e.message}")
            }
        }
    }

    fun setShowEmptyLessonProgress(enabled: Boolean) {
        _showEmptyLessonProgress.value = enabled
        scope.launch {
            try {
                platformStorage.saveString(KEY_SHOW_EMPTY_LESSON_PROGRESS, enabled.toString())
            } catch (e: Exception) {
                println("Failed to persist showEmptyLessonProgress: ${e.message}")
            }
        }
    }

    fun setShowBreakProgress(enabled: Boolean) {
        _showBreakProgress.value = enabled
        scope.launch {
            try {
                platformStorage.saveString(KEY_SHOW_BREAK_PROGRESS, enabled.toString())
            } catch (e: Exception) {
                println("Failed to persist showBreakProgress: ${e.message}")
            }
        }
    }

    /** Свёрнута ли лента календаря на экране расписания. */
    fun setCalendarCollapsed(collapsed: Boolean) {
        _calendarCollapsed.value = collapsed
        scope.launch {
            try {
                platformStorage.saveString(KEY_CALENDAR_COLLAPSED, collapsed.toString())
            } catch (e: Exception) {
                println("Failed to persist calendarCollapsed: ${e.message}")
            }
        }
    }

    /**
     * Разрешено ли сворачивать ленту календаря свайпом. Жест теперь живёт
     * на всей области календарика (не на отдельной полосе), свайп вверх
     * в ступени WEEK сворачивает ленту — если это разрешено настройкой.
     */
    fun setCalendarSwipeCollapse(enabled: Boolean) {
        _calendarSwipeCollapse.value = enabled
        scope.launch {
            try {
                platformStorage.saveString(KEY_CALENDAR_SWIPE_COLLAPSE, enabled.toString())
            } catch (e: Exception) {
                println("Failed to persist calendarSwipeCollapse: ${e.message}")
            }
        }
    }

    /** Установить ступень раскрытия ленты календаря. */
    fun setCalendarExpandState(state: CalendarExpandState) {
        _calendarExpandState.value = state
        scope.launch {
            try {
                platformStorage.saveString(KEY_CALENDAR_EXPAND_STATE, state.name)
            } catch (e: Exception) {
                println("Failed to persist calendarExpandState: ${e.message}")
            }
        }
    }

    /** Скрывать ли доп. занятия (ДОП) в расписании и уведомлениях. */
    fun setHideAdditionalLessons(enabled: Boolean) {
        _hideAdditionalLessons.value = enabled
        scope.launch {
            try {
                platformStorage.saveString(KEY_HIDE_ADDITIONAL_LESSONS, enabled.toString())
            } catch (e: Exception) {
                println("Failed to persist hideAdditionalLessons: ${e.message}")
            }
        }
    }

    fun setAutoScrollToCurrentLesson(enabled: Boolean) {
        _autoScrollToCurrentLesson.value = enabled
        scope.launch {
            try {
                platformStorage.saveString(KEY_AUTO_SCROLL_CURRENT_LESSON, enabled.toString())
            } catch (e: Exception) {
                println("Failed to persist autoScrollToCurrentLesson: ${e.message}")
            }
        }
    }

    fun setLessonCardSize(size: LessonCardSize) {
        _lessonCardSize.value = size
        try {
            platformStorage.saveString(KEY_LESSON_CARD_SIZE, size.name)
        } catch (e: Exception) {
            println("Failed to persist lessonCardSize: ${e.message}")
        }
    }

    fun setShowAbbreviatedNames(enabled: Boolean) {
        _showAbbreviatedNames.value = enabled
        scope.launch {
            try {
                platformStorage.saveString(KEY_SHOW_ABBREVIATED_NAMES, enabled.toString())
            } catch (e: Exception) {
                println("Failed to persist showAbbreviatedNames: ${e.message}")
            }
        }
    }

    fun setThemeOverlay(overlay: ThemeOverlay) {
        applyThemeOverlay(overlay)
    }

    /** Одна предыдущая обычная палитра. Сезонные переходы управляют возвратом отдельно. */
    private fun applyThemeOverlay(overlay: ThemeOverlay, rememberAsPrevious: Boolean = true) {
        val outgoing = _themeOverlay.value
        if (overlay != ThemeOverlay.NONE && rememberAsPrevious && outgoing != overlay &&
            outgoing != ThemeOverlay.NEW_YEAR && outgoing != ThemeOverlay.HALLOWEEN) {
            _previousTheme.value = outgoing
            persistPreviousTheme(outgoing)
        }
        _themeOverlay.value = overlay
        scope.launch {
            try {
                platformStorage.saveString(KEY_THEME_OVERLAY, overlay.name)
                platformStorage.saveString(KEY_SAKURA_THEME, (overlay == ThemeOverlay.SAKURA).toString())
                platformStorage.saveString(KEY_KAWAII_THEME, (overlay == ThemeOverlay.KAWAII).toString())
                platformStorage.saveString(KEY_CYBERPUNK_THEME, (overlay == ThemeOverlay.CYBERPUNK).toString())
                platformStorage.saveString(KEY_MATRIX_THEME, (overlay == ThemeOverlay.MATRIX).toString())
                platformStorage.saveString(KEY_HALLOWEEN_THEME, (overlay == ThemeOverlay.HALLOWEEN).toString())
                platformStorage.saveString(KEY_NEW_YEAR_THEME, (overlay == ThemeOverlay.NEW_YEAR).toString())
                platformStorage.saveString(KEY_COFFEE_THEME, (overlay == ThemeOverlay.COFFEE).toString())
            } catch (e: Exception) {
                println("Failed to persist theme overlay: ${e.message}")
            }
        }
        // Тема изменилась — обновляем желаемую иконку; alias переключится
        // только когда пользователь выйдет из приложения.
        syncAppIconWanted()
    }

    private fun toggleTheme(overlay: ThemeOverlay, enabled: Boolean) {
        val current = _themeOverlay.value
        val next = if (enabled) overlay else current.afterManualDisable(overlay)
        if (next != current) applyThemeOverlay(next)
    }

    fun setCyberpunkTheme(enabled: Boolean) {
        // Активация = разблокировка: тема появляется в списке «Тематические
        // темы», чтобы квест не приходилось проходить повторно.
        if (enabled) setThemeUnlocked(ThemeOverlay.CYBERPUNK, true)
        toggleTheme(ThemeOverlay.CYBERPUNK, enabled)
    }

    fun setMatrixTheme(enabled: Boolean) {
        if (enabled) setThemeUnlocked(ThemeOverlay.MATRIX, true)
        toggleTheme(ThemeOverlay.MATRIX, enabled)
    }

    fun setCoffeeTheme(enabled: Boolean) {
        if (enabled) setThemeUnlocked(ThemeOverlay.COFFEE, true)
        toggleTheme(ThemeOverlay.COFFEE, enabled)
    }

    fun recordDeveloperRepositoryVisit(url: String) {
        val updated = addCoffeeRepositoryVisit(_coffeeVisitedRepositories.value, url) ?: return
        if (isCoffeeQuestComplete(updated)) {
            _coffeeVisitedRepositories.value = emptySet()
            persistCoffeeRepositoryVisits()
            setThemeUnlocked(ThemeOverlay.COFFEE, true)
            setCoffeeNotificationPending(true)
        } else {
            _coffeeVisitedRepositories.value = updated
            persistCoffeeRepositoryVisits()
        }
    }

    fun dismissCoffeeNotification() {
        setCoffeeNotificationPending(false)
    }

    private fun setCoffeeNotificationPending(pending: Boolean) {
        _coffeeNotificationPending.value = pending
        scope.launch {
            try {
                if (pending) {
                    platformStorage.saveString(KEY_COFFEE_NOTIFICATION_PENDING, "true")
                } else {
                    platformStorage.remove(KEY_COFFEE_NOTIFICATION_PENDING)
                }
            } catch (e: Exception) {
                println("Failed to persist coffee notification: ${e.message}")
            }
        }
    }

    private fun persistCoffeeRepositoryVisits() {
        val visited = _coffeeVisitedRepositories.value
        scope.launch {
            try {
                if (visited.isEmpty()) {
                    platformStorage.remove(KEY_COFFEE_VISITED_REPOSITORIES)
                } else {
                    platformStorage.saveString(
                        KEY_COFFEE_VISITED_REPOSITORIES,
                        visited.joinToString("\n")
                    )
                }
            } catch (e: Exception) {
                println("Failed to persist coffee repositories: ${e.message}")
            }
        }
    }

    private fun loadCoffeeRepositoryVisits(): Set<String> = try {
        platformStorage.getString(KEY_COFFEE_VISITED_REPOSITORIES)
            ?.lineSequence()
            ?.mapNotNull { normalizeCoffeeRepositoryUrl(it) }
            ?.toSet()
            .orEmpty()
    } catch (_: Throwable) {
        emptySet()
    }

    fun recordSeasonalThemeOffer(overlay: ThemeOverlay) {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        when (overlay) {
            ThemeOverlay.HALLOWEEN -> {
                _halloweenPromptCount.value = nextSeasonalPromptCount(
                    _halloweenPromptAt.value, _halloweenPromptCount.value, now
                )
                _halloweenPromptAt.value = now
                persistSeasonalPrompt(KEY_HALLOWEEN_PROMPT_AT, KEY_HALLOWEEN_PROMPT_COUNT,
                    _halloweenPromptAt.value!!, _halloweenPromptCount.value)
            }
            ThemeOverlay.NEW_YEAR -> {
                _newYearPromptCount.value = nextSeasonalPromptCount(
                    _newYearPromptAt.value, _newYearPromptCount.value, now
                )
                _newYearPromptAt.value = now
                persistSeasonalPrompt(KEY_NEW_YEAR_PROMPT_AT, KEY_NEW_YEAR_PROMPT_COUNT,
                    _newYearPromptAt.value!!, _newYearPromptCount.value)
            }
            else -> Unit
        }
    }

    private fun persistSeasonalPrompt(atKey: String, countKey: String, at: Long, count: Int) {
        scope.launch {
            platformStorage.saveString(atKey, at.toString())
            platformStorage.saveString(countKey, count.toString())
        }
    }

    private fun nextSeasonalPromptCount(lastAt: Long?, count: Int, now: Long): Int =
        if (lastAt == null || now - lastAt > SEASONAL_PROMPT_RESET_MS) 1 else count + 1

    fun enableSeasonalTheme(overlay: ThemeOverlay) {
        if (overlay != ThemeOverlay.HALLOWEEN && overlay != ThemeOverlay.NEW_YEAR) return
        if (overlay.isAvailableOn(DateUtils.today())) activateSeasonalTheme(overlay)
    }

    private fun activateSeasonalTheme(overlay: ThemeOverlay) {
        val current = _themeOverlay.value
        if (current !in setOf(ThemeOverlay.NEW_YEAR, ThemeOverlay.HALLOWEEN)) {
            _previousTheme.value = current
            persistPreviousTheme(current)
        }
        if (overlay == ThemeOverlay.NEW_YEAR) setThemeUnlocked(ThemeOverlay.NEW_YEAR, true)
        applyThemeOverlay(overlay, rememberAsPrevious = false)
    }

    private fun restoreThemeAfterSeason(overlay: ThemeOverlay, today: kotlinx.datetime.LocalDate = DateUtils.today()) {
        if (_themeOverlay.value != overlay) return
        val previous = themeReturnTarget(overlay, _previousTheme.value, _unlockedThemes.value, _revokedThemes.value)
        applyThemeOverlay(previous.takeIf { it.isAvailableOn(today) } ?: ThemeOverlay.NONE, rememberAsPrevious = false)
    }

    fun setHalloweenTheme(enabled: Boolean) {
        if (enabled) {
            clearHalloweenSeasonDismissal()
            activateSeasonalTheme(ThemeOverlay.HALLOWEEN)
        } else {
            toggleTheme(ThemeOverlay.HALLOWEEN, false)
            if (DateUtils.isHalloweenSeason(DateUtils.today())) dismissHalloweenSeason()
        }
    }

    /** «Больше не надо в этом сезоне»: запоминаем год, правило его уважает. */
    fun dismissHalloweenSeason() {
        val year = DateUtils.today().year
        _halloweenDismissedYear.value = year
        scope.launch {
            try {
                platformStorage.saveString(KEY_HALLOWEEN_DISMISSED_YEAR, year.toString())
            } catch (e: Exception) {
                println("Failed to persist halloween dismissal: ${e.message}")
            }
        }
    }

    /** Отказ отменён: тема снова включается по правилу (и сразу, если сезон). */
    fun clearHalloweenSeasonDismissal() {
        _halloweenDismissedYear.value = null
        scope.launch {
            try {
                platformStorage.remove(KEY_HALLOWEEN_DISMISSED_YEAR)
            } catch (e: Exception) {
                println("Failed to clear halloween dismissal: ${e.message}")
            }
        }
    }

    /** Select the New Year palette without changing the independent effects. */
    fun setNewYearTheme(enabled: Boolean) {
        if (enabled) {
            enableSeasonalTheme(ThemeOverlay.NEW_YEAR)
        } else {
            if (DateUtils.isNewYearSeason(DateUtils.today())) dismissNewYearSeason()
            toggleTheme(ThemeOverlay.NEW_YEAR, false)
        }
    }

    /** Enable or disable a seasonal effect independently from its palette. */
    fun setThemeEffect(effect: ThemeEffect, enabled: Boolean) {
        val today = DateUtils.today()
        if (!effect.isInSeason(today)) return
        val disabled = _disabledThemeEffects.value.toMutableSet()
        val seasonalYears = _seasonalThemeEffectYears.value.toMutableMap()
        if (enabled) {
            disabled.remove(effect)
            if (effect.seasonal) seasonalYears[effect] = effect.seasonYear(today)
            else seasonalYears.remove(effect)
        } else {
            disabled.add(effect)
            seasonalYears.remove(effect)
        }
        _disabledThemeEffects.value = disabled
        _seasonalThemeEffectYears.value = seasonalYears
        persistThemeEffects()
    }

    private fun persistThemeEffects() {
        val disabled = _disabledThemeEffects.value.joinToString(",") { it.name }
        val seasonal = _seasonalThemeEffectYears.value.entries.joinToString(",") {
            "${it.key.name}:${it.value}"
        }
        try {
            platformStorage.saveString(KEY_DISABLED_THEME_EFFECTS, disabled)
            platformStorage.saveString(KEY_SEASONAL_THEME_EFFECT_YEARS, seasonal)
        } catch (e: Exception) {
            println("Failed to persist theme effects: ${e.message}")
        }
    }

    /** «Больше не надо в этом сезоне»: запоминаем год сезона. */
    fun dismissNewYearSeason() {
        val seasonYear = DateUtils.newYearSeasonYear(DateUtils.today())
        _newYearDismissedYear.value = seasonYear
        scope.launch {
            try {
                platformStorage.saveString(KEY_NEW_YEAR_DISMISSED_YEAR, seasonYear.toString())
            } catch (e: Exception) {
                println("Failed to persist New Year dismissal: ${e.message}")
            }
        }
    }

    fun setSakuraThemeExclusive(enabled: Boolean) {
        toggleTheme(ThemeOverlay.SAKURA, enabled)
    }

    fun setKawaiiThemeExclusive(enabled: Boolean) {
        if (enabled) setThemeUnlocked(ThemeOverlay.KAWAII, true)
        toggleTheme(ThemeOverlay.KAWAII, enabled)
    }

    /** Назначает цвет типу занятия; одинаковые цвета для разных типов разрешены. */
    fun setLessonTypeColor(type: LessonType, color: LessonColor) {
        _lessonTypeColors.update { it + (type to color) }
        persistLessonTypeColors()
    }

    /**
     * Выбор палитры «Киберпанка». Пишется всегда, даже когда тема выключена:
     * это настройка темы, а не текущее состояние.
     */
    fun setCyberpunkVariant(variant: CyberpunkVariant) {
        _cyberpunkVariant.value = variant
        scope.launch {
            try {
                platformStorage.saveString(KEY_CYBERPUNK_VARIANT, variant.name)
            } catch (e: Exception) {
                println("Failed to persist cyberpunk variant: ${e.message}")
            }
        }
    }

    /** Возвращает все цвета типов к стандартным. */
    fun resetLessonTypeColors() {
        _lessonTypeColors.value = emptyMap()
        scope.launch {
            try {
                platformStorage.remove(KEY_LESSON_TYPE_COLORS)
            } catch (e: Exception) {
                println("Failed to reset lesson type colors: ${e.message}")
            }
        }
    }

    private fun persistLessonTypeColors() {
        val encoded = _lessonTypeColors.value.entries.joinToString(";") { (type, color) ->
            "${type.name}=${color.name}"
        }
        scope.launch {
            try {
                if (encoded.isEmpty()) platformStorage.remove(KEY_LESSON_TYPE_COLORS)
                else platformStorage.saveString(KEY_LESSON_TYPE_COLORS, encoded)
            } catch (e: Exception) {
                println("Failed to persist lesson type colors: ${e.message}")
            }
        }
    }

    /**
     * Читает переопределения цветов. Формат: "LECTURE=BLUE;LAB=ROSE".
     * Неизвестные имена типов и цветов (после удаления варианта из enum)
     * тихо пропускаются — лучше стандартный цвет, чем падение на старте.
     */
    private fun loadLessonTypeColors(): Map<LessonType, LessonColor> {
        val raw = platformStorage.getString(KEY_LESSON_TYPE_COLORS) ?: return emptyMap()
        val result = mutableMapOf<LessonType, LessonColor>()
        raw.split(';').forEach { entry ->
            val parts = entry.split('=')
            if (parts.size == 2) {
                val type = runCatching { LessonType.valueOf(parts[0]) }.getOrNull()
                val color = runCatching { LessonColor.valueOf(parts[1]) }.getOrNull()
                if (type != null && color != null) result[type] = color
            }
        }
        return result
    }

    /**
     * Разблокировка квестовой темы: открывает или снова закрывает её в
     * списке тем. Сакура и Хэллоуин сюда не входят (первая
     * доступна всегда, второй — сезонный), поэтому их ключей нет.
     */
    fun setThemeUnlocked(overlay: ThemeOverlay, unlocked: Boolean) {
        val key = unlockKey(overlay) ?: return
        val current = _unlockedThemes.value
        _unlockedThemes.value = if (unlocked) current + overlay else current - overlay
        scope.launch {
            try {
                platformStorage.saveString(key, unlocked.toString())
            } catch (e: Exception) {
                println("Failed to persist theme unlock: ${e.message}")
            }
        }
    }

    /**
     * Потеря Матрицы: тема выключается и блокируется навсегда.
     * Вызывается при нарушении договора о читах — второго шанса нет.
     */
    fun revokeMatrixUnlock() {
        setMatrixThemeOff()
        revokeTheme(ThemeOverlay.MATRIX)
    }

    /** Выключить Матрицу, не трогая разблокировку (для обычных тумблеров). */
    private fun setMatrixThemeOff() {
        setThemeOverlay(ThemeOverlay.NONE)
    }

    /**
     * Отзыв темы: снимает разблокировку и запоминает причину блокировки.
     * Отозванная тема остаётся видимой в списке, но не активируется.
     */
    private fun revokeTheme(overlay: ThemeOverlay) {
        if (unlockKey(overlay) == null) return
        _revokedThemes.value = _revokedThemes.value + overlay
        setThemeUnlocked(overlay, false)
        persistRevokedThemes()
        // Тот же риск, что и с кофе: отозванная тема могла остаться «последней
        // выбранной», и возврат на неё привёл бы к недоступной теме. Гасим.
        if (_previousTheme.value == overlay) {
            _previousTheme.value = ThemeOverlay.NONE
            persistPreviousTheme(ThemeOverlay.NONE)
        }
    }

    private fun persistRevokedThemes() {
        val encoded = _revokedThemes.value.joinToString(",") { it.name }
        scope.launch {
            try {
                if (encoded.isEmpty()) platformStorage.remove(KEY_REVOKED_THEMES)
                else platformStorage.saveString(KEY_REVOKED_THEMES, encoded)
            } catch (e: Exception) {
                println("Failed to persist revoked themes: ${e.message}")
            }
        }
    }

    private fun unlockKey(overlay: ThemeOverlay): String? = when (overlay) {
        ThemeOverlay.KAWAII -> KEY_UNLOCKED_KAWAII
        ThemeOverlay.CYBERPUNK -> KEY_UNLOCKED_CYBERPUNK
        ThemeOverlay.MATRIX -> KEY_UNLOCKED_MATRIX
        ThemeOverlay.NEW_YEAR -> KEY_UNLOCKED_NEW_YEAR
        ThemeOverlay.COFFEE -> KEY_UNLOCKED_COFFEE
        else -> null
    }

    private fun persistPreviousTheme(overlay: ThemeOverlay) {
        scope.launch {
            try {
                platformStorage.saveString(KEY_PREVIOUS_THEME, overlay.name)
            } catch (e: Exception) {
                println("Failed to persist previous theme: ${e.message}")
            }
        }
    }

    private fun loadPreviousTheme(): ThemeOverlay = try {
        platformStorage.getString(KEY_PREVIOUS_THEME)
            ?.let { runCatching { ThemeOverlay.valueOf(it) }.getOrNull() }
            ?: ThemeOverlay.NONE
    } catch (_: Throwable) {
        ThemeOverlay.NONE
    }

    /**
     * Найденные темы: сохранённые флаги разблокировок плюс сидирование из
     * легаси-ключей активности. Сид нужен пользователям, которые нашли тему
     * до введения списка: у них флаг активности равен true, и терять
     * найденное из-за обновления несправедливо.
     */
    private fun loadUnlockedThemes(): Set<ThemeOverlay> {
        val set = mutableSetOf<ThemeOverlay>()
        if (loadBooleanFlag(KEY_UNLOCKED_KAWAII, false) ||
            platformStorage.getString(KEY_KAWAII_THEME)?.toBooleanStrictOrNull() == true
        ) {
            set += ThemeOverlay.KAWAII
        }
        if (loadBooleanFlag(KEY_UNLOCKED_CYBERPUNK, false) ||
            platformStorage.getString(KEY_CYBERPUNK_THEME)?.toBooleanStrictOrNull() == true
        ) {
            set += ThemeOverlay.CYBERPUNK
        }
        if (loadBooleanFlag(KEY_UNLOCKED_MATRIX, false) ||
            platformStorage.getString(KEY_MATRIX_THEME)?.toBooleanStrictOrNull() == true
        ) {
            set += ThemeOverlay.MATRIX
        }
        // Новый год попадает сюда после первой активации — вручную или
        // автоматически в сезон. Старый флаг темы нужен для миграции.
        if (loadBooleanFlag(KEY_UNLOCKED_NEW_YEAR, false) ||
            platformStorage.getString(KEY_NEW_YEAR_THEME)?.toBooleanStrictOrNull() == true
        ) {
            set += ThemeOverlay.NEW_YEAR
        }
        if (loadBooleanFlag(KEY_UNLOCKED_COFFEE, false)) {
            set += ThemeOverlay.COFFEE
        }
        return set
    }

    /** Отозванные темы: "MATRIX" или "KAWAII,CYBERPUNK,MATRIX". */
    private fun loadRevokedThemes(): Set<ThemeOverlay> {
        val raw = platformStorage.getString(KEY_REVOKED_THEMES) ?: return emptySet()
        return raw.split(',')
            .mapNotNull { runCatching { ThemeOverlay.valueOf(it) }.getOrNull() }
            .filter { unlockKey(it) != null }
            .toSet()
    }

    fun setCheatsAgreed(agreed: Boolean?) {
        _cheatsAgreed.value = agreed
        scope.launch {
            if (agreed == null) platformStorage.remove(KEY_CHEATS_AGREED)
            else platformStorage.saveString(KEY_CHEATS_AGREED, agreed.toString())
        }
    }

    fun setCheatsBlocked(blocked: Boolean) {
        _cheatsBlocked.value = blocked
        scope.launch { platformStorage.saveString(KEY_CHEATS_BLOCKED, blocked.toString()) }
    }

    /** Диагностика (Sentry): включение запускает SDK, выключение — останавливает. */
    fun setDiagnosticsEnabled(enabled: Boolean) {
        _diagnosticsEnabled.value = enabled
        AppDiagnostics.setEnabled(enabled)
        scope.launch { platformStorage.saveString(KEY_DIAGNOSTICS_ENABLED, enabled.toString()) }
    }

    fun setFullResourcesEnabled(enabled: Boolean) {
        _fullResourcesEnabled.value = enabled
        scope.launch { platformStorage.saveString(KEY_FULL_RESOURCES_ENABLED, enabled.toString()) }
    }

    fun confirmExperimentalWarning() {
        _experimentalWarningConfirmed.value = true
        scope.launch {
            platformStorage.saveString(KEY_EXPERIMENTAL_WARNING_CONFIRMED, true.toString())
        }
    }

    fun setAlternativeScheduleApiEnabled(enabled: Boolean) {
        _alternativeScheduleApiEnabled.value = enabled
        scope.launch {
            platformStorage.saveString(KEY_ALTERNATIVE_SCHEDULE_API_ENABLED, enabled.toString())
        }
    }

    /** Выбор иконки приложения; применяется немедленно (iOS), хранится для UI. */
    fun setAppIcon(name: String) {
        val changed = _appIcon.value != name
        _appIcon.value = name
        syncAppIconWanted()
        scope.launch { platformStorage.saveString(KEY_APP_ICON, name) }
        if (changed) {
        }
    }

    /**
     * Включить напоминания. Тумблер не врёт (решение владельца): включённым
     * он становится только при реально выданном разрешении. Если система
     * его не выдала — запросим, но значение не включим: пользователь увидит
     * пояснение в снекбаре и переключатель вернётся в «выкл», пока не выдаст.
     *
     * Сценарий: отказ дважды → Android навсегда прячет диалог; без этой
     * проверки тумблер включался, будильники ставились, а уведомления
     * молча не показывались.
     */
    fun setNotificationsEnabled(enabled: Boolean) {
        if (enabled && !NotificationsManager.isAuthorized()) {
            // Спрашиваем разрешение (только при ЯВНОЙ попытке включить —
            // параметр true): системный диалог требует resumed-activity,
            // откат из наблюдателя передаёт false и молчит.
            NotificationsManager.requestAuthorization()
            return
        }
        val changed = _notificationsEnabled.value != enabled
        _notificationsEnabled.value = enabled
        if (enabled && _notificationsTargetId.value == null) {
            // Never guess the target: after an upgrade the selected target may
            // simply be the first saved schedule, not the one user expects.
            SettingsRecoveryCenter.report(
                RecoveryIssue(
                    id = "notifications-target",
                    title = "Выберите расписание",
                    message = "Для уведомлений нужно явно выбрать расписание. Откройте раздел «Уведомления» и выберите группу, преподавателя или аудиторию."
                )
            )
            return
        }
        scope.launch { platformStorage.saveString(KEY_NOTIFICATIONS_ENABLED, enabled.toString()) }
        if (changed) {
        }
    }

    fun setNotifyMinutesBefore(minutes: Int) {
        _notifyMinutesBefore.value = minutes.coerceIn(1, 120)
        scope.launch { platformStorage.saveString(KEY_NOTIFY_MINUTES_BEFORE, _notifyMinutesBefore.value.toString()) }
    }

    /**
     * Зарегистрировать запуск приложения и пересчитать, пора ли просить
     * звезду/отзыв. Вызывается один раз на старте (см. App.kt).
     *
     * Счётчик растёт монотонно и переживает перезапуски; политика показа
     * (8-й запуск, откладывания, «больше не показывать») — в ReviewPromptPolicy.
     */
    fun registerAppLaunch() {
        val next = _launchCount.value + 1
        _launchCount.value = next
        recalcReviewPromptVisible()
        scope.launch {
            try {
                platformStorage.saveString(KEY_LAUNCH_COUNT, next.toString())
            } catch (e: Exception) {
                println("Failed to persist launch count: ${e.message}")
            }
        }
    }

    private fun recalcReviewPromptVisible() {
        _reviewPromptVisible.value = ReviewPromptPolicy.shouldShow(
            launchCount = _launchCount.value,
            resolved = _reviewPromptResolved.value,
            snoozeUntilLaunch = _reviewSnoozeUntilLaunch.value,
            snoozeCount = _reviewSnoozeCount.value
        )
    }

    /**
     * Пользователь ответил на просьбу (поставил звезду, оставил отзыв или
     * нажал «не надо»): просьба закрывается навсегда.
     */
    fun resolveReviewPrompt() {
        _reviewPromptResolved.value = true
        _reviewPromptVisible.value = false
        scope.launch {
            try {
                platformStorage.saveString(KEY_REVIEW_PROMPT_RESOLVED, true.toString())
            } catch (e: Exception) {
                println("Failed to persist review prompt resolution: ${e.message}")
            }
        }
    }

    /**
     * «Позже»: просьба вернётся через N запусков, но не больше MAX_SNOOZES раз.
     * После исчерпания откладываний просьба уходит навсегда — иначе «позже»
     * превращается в вечный показ.
     */
    fun snoozeReviewPrompt() {
        val count = _reviewSnoozeCount.value + 1
        val until = ReviewPromptPolicy.snoozeUntil(_launchCount.value)
        _reviewSnoozeCount.value = count
        _reviewSnoozeUntilLaunch.value = until
        _reviewPromptVisible.value = false
        // Откладывания исчерпаны — закрываем просьбу окончательно.
        if (count >= ReviewPromptPolicy.MAX_SNOOZES) {
            _reviewPromptResolved.value = true
        }
        scope.launch {
            try {
                platformStorage.saveString(KEY_REVIEW_SNOOZE_COUNT, count.toString())
                platformStorage.saveString(KEY_REVIEW_SNOOZE_UNTIL, until.toString())
                if (_reviewPromptResolved.value) {
                    platformStorage.saveString(KEY_REVIEW_PROMPT_RESOLVED, true.toString())
                }
            } catch (e: Exception) {
                println("Failed to persist review prompt snooze: ${e.message}")
            }
        }
    }

    /**
     * Отладка: показать просьбу немедленно, не дожидаясь 8-го запуска.
     * Меняет только флаг видимости в памяти — счётчик, ответы и откладывания
     * в хранилище не трогает, поэтому после перезапуска всё как было.
     */
    fun forceReviewPromptForDebug() {
        _reviewPromptVisible.value = true
    }

    fun setNotificationsTargetId(targetId: Int?) {
        _notificationsTargetId.value = targetId
        persistNotificationsTargetId(targetId)
    }

    fun setVpnWarningEnabled(enabled: Boolean) {
        _vpnWarningEnabled.value = enabled
        scope.launch { platformStorage.saveString(KEY_VPN_WARNING_ENABLED, enabled.toString()) }
    }

    fun setSchedulePromosEnabled(enabled: Boolean) {
        _schedulePromosEnabled.value = enabled
        scope.launch { platformStorage.saveString(KEY_SCHEDULE_PROMOS_ENABLED, enabled.toString()) }
    }

    internal fun setPowerMode(mode: PowerMode) {
        _powerMode.value = mode
        scope.launch { platformStorage.saveString(KEY_POWER_MODE, mode.name) }
    }

    internal fun setBannerAutoplay(enabled: Boolean) {
        _bannerAutoplay.value = enabled
        scope.launch { platformStorage.saveString(KEY_BANNER_AUTOPLAY, enabled.toString()) }
    }

    fun setQrButtonEnabled(enabled: Boolean) {
        _qrButtonEnabled.value = enabled
        scope.launch { platformStorage.saveString(KEY_QR_BUTTON_ENABLED, enabled.toString()) }
    }

    internal fun setQrButtonPosition(position: QrButtonPosition) {
        if (_qrButtonPosition.value == position) return
        _qrButtonPosition.value = position
        scope.launch { platformStorage.saveString(KEY_QR_BUTTON_POSITION, position.encode()) }
    }

    /** Сохранить выбранные кнопки шапки (до трёх). */
    fun setHeaderButtons(buttons: List<HeaderButton>) {
        _headerButtons.value = buttons
        scope.launch {
            try {
                platformStorage.saveString(
                    KEY_HEADER_BUTTONS,
                    HeaderButton.encodeSelection(buttons)
                )
            } catch (e: Exception) {
                println("Failed to persist header buttons: ${e.message}")
            }
        }
    }

    private fun persistNotificationsTargetId(targetId: Int?) {
        scope.launch {
            if (targetId == null) platformStorage.remove(KEY_NOTIFICATIONS_TARGET_ID)
            else platformStorage.saveString(KEY_NOTIFICATIONS_TARGET_ID, targetId.toString())
        }
    }

    fun setAskBeforeNoteDelete(ask: Boolean) {
        _askBeforeNoteDelete.value = ask
        scope.launch { platformStorage.saveString(KEY_ASK_BEFORE_NOTE_DELETE, ask.toString()) }
    }

    private fun loadThemeOverlay(): ThemeOverlay {
        val stored = platformStorage.getString(KEY_THEME_OVERLAY)
            ?.let { runCatching { ThemeOverlay.valueOf(it) }.getOrNull() }
        if (stored != null) {
            return if (stored == ThemeOverlay.COFFEE && !loadBooleanFlag(KEY_UNLOCKED_COFFEE, false)) {
                ThemeOverlay.SAKURA
            } else {
                stored
            }
        }
        val legacy = when {
            platformStorage.getString(KEY_MATRIX_THEME)?.toBooleanStrictOrNull() == true -> ThemeOverlay.MATRIX
            platformStorage.getString(KEY_HALLOWEEN_THEME)?.toBooleanStrictOrNull() == true -> ThemeOverlay.HALLOWEEN
            platformStorage.getString(KEY_NEW_YEAR_THEME)?.toBooleanStrictOrNull() == true -> ThemeOverlay.NEW_YEAR
            platformStorage.getString(KEY_CYBERPUNK_THEME)?.toBooleanStrictOrNull() == true -> ThemeOverlay.CYBERPUNK
            platformStorage.getString(KEY_KAWAII_THEME)?.toBooleanStrictOrNull() == true -> ThemeOverlay.KAWAII
            platformStorage.getString(KEY_SAKURA_THEME)?.toBooleanStrictOrNull() == true -> ThemeOverlay.SAKURA
            else -> null
        }
        if (legacy != null) return legacy
        // Свежая установка: ни одного тематического ключа нет вообще.
        // Розовая тема теперь включена сразу (решение владельца), поэтому
        // дефолт — Сакура. Если ключи есть, один из возвратов выше уже
        // сработал: осознанный выбор пользователя уважается.
        return ThemeOverlay.SAKURA
    }

    fun setDockTabs(tabs: List<AppTab>) {
        val sanitized = sanitizeDockTabs(tabs)
        _dockTabs.value = sanitized
        scope.launch {
            try {
                platformStorage.saveString(KEY_DOCK_TABS, sanitized.joinToString(",") { it.name })
            } catch (e: Exception) {
                println("Failed to persist dock tabs: ${e.message}")
            }
        }
    }

    private fun sanitizeDockTabs(tabs: List<AppTab>): List<AppTab> {
        return try {
            var middle = tabs.filter { it.isEnabled && !it.isFixed }.distinct().take(3)
            // Правило владельца: док не может опустеть до двух базовых
            // разделов — «Сервисы» ставятся между ними и «блокируются»,
            // пока в доке не появится другой скрываемый раздел.
            if (middle.none { it != AppTab.SERVICES }) {
                middle = listOf(AppTab.SERVICES)
            }
            listOf(AppTab.SCHEDULE) + middle + listOf(AppTab.OTHER)
        } catch (_: Throwable) {
            DEFAULT_DOCK_TABS
        }
    }



    fun addTarget(target: ScheduleTarget) {
        _savedTargets.update { list ->
            if (list.any { it.id == target.id }) list
            else list + target
        }
        if (!targetWritesBlocked) targetsReadFailed = false
        selectTarget(target)
        if (!target.isDemo && _notificationsEnabled.value && _notificationsTargetId.value == null) {
            _notificationsTargetId.value = target.id
            persistNotificationsTargetId(target.id)
        }
        persistTargets()
    }

    fun createEmptyTarget(name: String): ScheduleTarget? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null

        val title = uniqueStarredLocalTitle(trimmed, existingLocalTitles())
        val target = ScheduleTarget(
            id = nextLocalTargetId(),
            targetTitle = title,
            fullTitle = title,
            isLocal = true
        )
        addTarget(target)
        return target
    }

    fun createComboTarget(name: String, sourceIds: List<Int>): ScheduleTarget? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null

        val sources = selectComboSourceIds(_savedTargets.value, sourceIds)
        if (sources.size < 2) return null

        val title = uniqueStarredLocalTitle(trimmed, existingLocalTitles())
        val target = ScheduleTarget(
            id = nextLocalTargetId(),
            targetTitle = title,
            fullTitle = title,
            isLocal = true,
            isCombo = true,
            comboSourceIds = sources
        )
        addTarget(target)
        return target
    }

    fun importLocalTarget(name: String, lessons: List<UserLesson>): ScheduleTarget? {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || lessons.size > 2000) return null

        val title = uniqueLocalTitle(trimmed)
        val target = ScheduleTarget(
            id = nextLocalTargetId(),
            targetTitle = title,
            fullTitle = title,
            isLocal = true,
            isImported = true
        )
        addTarget(target)
        if (lessons.isNotEmpty()) {
            _userLessons.update { map -> map + (userLessonsKey(target) to lessons) }
            persistUserLessons()
        }
        return target
    }

    private fun existingLocalTitles(): Set<String> =
        _savedTargets.value
            .flatMap { listOf(it.targetTitle, it.fullTitle) }
            .toSet()

    private fun uniqueLocalTitle(base: String): String {
        val existingTitles = existingLocalTitles()
        var title = base
        var index = 1
        while (title in existingTitles) {
            title = "$base$index"
            index++
        }
        return title
    }

    private fun nextLocalTargetId(): Int = availableLocalId(
        _savedTargets.value, lessonNotes.notes.value.map { it.targetId },
        _userLessons.value.keys, _hiddenLessons.value.keys
    )

    fun removeTarget(targetId: Int) {
        val current = _savedTargets.value
        if (current.none { it.id == targetId }) return

        val affectedCombos = current.filter { it.isCombo && targetId in it.comboSourceIds }
        val updatedCombos = affectedCombos.mapNotNull { comboAfterSourceRemoval(it, targetId) }
        val removedComboIds = affectedCombos.map { it.id }.toSet() - updatedCombos.map { it.id }.toSet()
        val idsToRemove = setOf(targetId) + removedComboIds
        val removedTargets = current.filter { it.id in idsToRemove }
        val removedUserLessonKeys = removedTargets.map { userLessonsKey(it) }.toSet()

        _savedTargets.update { list ->
            list.filterNot { it.id in idsToRemove }.map { target ->
                updatedCombos.firstOrNull { it.id == target.id } ?: target
            }
        }
        val selectedId = _selectedTarget.value?.id
        if (selectedId != null) {
            selectTarget(_savedTargets.value.firstOrNull { it.id == selectedId } ?: _savedTargets.value.firstOrNull())
        }
        _cachedLessons.update { map -> map.filterKeys { it !in idsToRemove } }
        val notificationTargetId = _notificationsTargetId.value
        if (notificationTargetId != null && notificationTargetId in idsToRemove) {
            val fallback = _savedTargets.value.firstOrNull { !it.isDemo }?.id
            _notificationsTargetId.value = fallback
            persistNotificationsTargetId(fallback)
        }
        failedCache.update { it - idsToRemove }
        idsToRemove.forEach { id ->
            lastSyncTimes.update { it - id }
            platformStorage.remove(KEY_LESSONS_PREFIX + id)
            platformStorage.remove(KEY_LAST_SYNC_PREFIX + id)
            platformStorage.remove(KEY_WEEK_MARKERS_PREFIX + id)
        }
        if (removedUserLessonKeys.isNotEmpty()) {
            _userLessons.update { map -> map - removedUserLessonKeys }
            persistUserLessons()
            _hiddenLessons.update { map -> map - removedUserLessonKeys }
            persistHiddenLessons()
        }
        persistTargets()
    }

    fun selectTarget(target: ScheduleTarget?) {
        val selected = if (target == null) null else _savedTargets.value.firstOrNull { it.id == target.id } ?: return
        _selectedTarget.value = selected
        persistSelectedTargetId(selected?.id)
        com.jetbrains.kmpapp.data.model.SemesterWeeks.set(
            selected?.let { loadWeekMarkers(it.id) } ?: emptyList()
        )
    }

    fun selectTargetById(targetId: Int) {
        val target = _savedTargets.value.firstOrNull { it.id == targetId }
        if (target != null) {
            selectTarget(target)
        }
    }

    fun saveLessons(targetId: Int, lessons: List<Lesson>) {
        _cachedLessons.update { map ->
            map + (targetId to lessons)
        }
        scope.launch {
            try {
                val encoded = json.encodeToString(lessons)
                scheduleMutationMutex.withLock {
                    if (getLessons(targetId) === lessons) {
                        platformStorage.saveString(KEY_LESSONS_PREFIX + targetId, encoded)
                    }
                }
            } catch (e: Exception) {
                println("Failed to persist lessons for $targetId: ${e.message}")
            }
        }
    }

    /** Пользовательские пары конкретного сохранённого расписания. */
    fun userLessonsFor(
        target: ScheduleTarget,
        map: Map<String, List<UserLesson>> = _userLessons.value
    ): List<UserLesson> = map[userLessonsKey(target)].orEmpty()

    fun addUserLesson(target: ScheduleTarget, lesson: UserLesson) {
        val key = userLessonsKey(target)
        _userLessons.update { map -> map + (key to (map[key].orEmpty() + lesson)) }
        persistUserLessons()
    }

    /**
     * Безвозвратное удаление из меню «О занятии». Возвращает true, если
     * правило исчезло целиком (последнее появление удалено).
     */
    fun deleteUserLesson(
        target: ScheduleTarget,
        ruleId: String,
        date: kotlinx.datetime.LocalDate,
        scope: UserLessonDeleteScope
    ) {
        val key = userLessonsKey(target)
        val rules = _userLessons.value[key].orEmpty()
        val rule = rules.firstOrNull { it.id == ruleId } ?: return
        val updated = when (scope) {
            UserLessonDeleteScope.THIS -> rule.withoutOccurrence(date)
            UserLessonDeleteScope.ODD_WEEKS -> rule.withoutWeekParity(isEven = false)
            UserLessonDeleteScope.EVEN_WEEKS -> rule.withoutWeekParity(isEven = true)
            UserLessonDeleteScope.ALL -> null
        }
        val next = when {
            updated == null || !updated.hasOccurrences() ->
                rules.filterNot { it.id == ruleId }
            else -> rules.map { if (it.id == ruleId) updated else it }
        }
        _userLessons.update { map ->
            if (next.isEmpty()) map - key else map + (key to next)
        }
        persistUserLessons()
    }

    fun hiddenLessonIdsFor(
        target: ScheduleTarget,
        map: Map<String, Set<String>> = _hiddenLessons.value
    ): Set<String> = map[userLessonsKey(target)].orEmpty()

    fun remapHidden(target: ScheduleTarget, old: List<Lesson>, fresh: List<Lesson>) {
        val key = userLessonsKey(target)
        val hidden = hiddenLessonIdsFor(target)
        if (hidden.isEmpty()) return
        val ids = fresh.mapTo(mutableSetOf()) { it.id }
        val replacements = old.filter { it.id in hidden && it.id !in ids }.mapNotNull { previous ->
            val next = fresh.singleOrNull {
                it.date == previous.date && it.bellNumber == previous.bellNumber &&
                    it.subject == previous.subject && it.lessonType == previous.lessonType &&
                    it.teachers.toSet() == previous.teachers.toSet() && it.classrooms.toSet() == previous.classrooms.toSet()
            } ?: return@mapNotNull null
            previous.id to next.id
        }.toMap()
        if (replacements.isEmpty()) return
        _hiddenLessons.update { map ->
            map + (key to map[key].orEmpty().mapTo(mutableSetOf()) { replacements[it] ?: it })
        }
        persistHiddenLessons()
    }

    fun hideLesson(target: ScheduleTarget, lessonId: String) {
        val key = userLessonsKey(target)
        _hiddenLessons.update { map ->
            map + (key to (map[key].orEmpty() + lessonId))
        }
        persistHiddenLessons()
    }

    fun showLesson(target: ScheduleTarget, lessonId: String) {
        val key = userLessonsKey(target)
        _hiddenLessons.update { map ->
            val next = map[key].orEmpty() - lessonId
            if (next.isEmpty()) map - key else map + (key to next)
        }
        persistHiddenLessons()
    }

    private fun loadUserLessons(): Map<String, List<UserLesson>> = try {
        val raw = platformStorage.getString(KEY_USER_LESSONS)
        if (raw.isNullOrBlank()) emptyMap()
        else try {
            json.decodeFromString<Map<String, List<UserLesson>>>(raw)
        } catch (_: Throwable) {
            emptyMap()
        }
    } catch (_: Throwable) {
        emptyMap()
    }

    private fun persistUserLessons() {
        val snapshot = _userLessons.value.filterValues { it.isNotEmpty() }
        scope.launch {
            try {
                if (snapshot.isEmpty()) platformStorage.remove(KEY_USER_LESSONS)
                else platformStorage.saveString(KEY_USER_LESSONS, json.encodeToString(snapshot))
            } catch (e: Exception) {
                println("Failed to persist user lessons: ${e.message}")
            }
        }
    }

    private fun loadHiddenLessons(): Map<String, Set<String>> = try {
        val raw = platformStorage.getString(KEY_HIDDEN_LESSONS)
        if (raw.isNullOrBlank()) emptyMap()
        else try {
            json.decodeFromString<Map<String, Set<String>>>(raw)
        } catch (_: Throwable) {
            emptyMap()
        }
    } catch (_: Throwable) {
        emptyMap()
    }

    private fun persistHiddenLessons() {
        val snapshot = _hiddenLessons.value.filterValues { it.isNotEmpty() }
        scope.launch {
            try {
                if (snapshot.isEmpty()) platformStorage.remove(KEY_HIDDEN_LESSONS)
                else platformStorage.saveString(KEY_HIDDEN_LESSONS, json.encodeToString(snapshot))
            } catch (e: Exception) {
                println("Failed to persist hidden lessons: ${e.message}")
            }
        }
    }

    /** Маркеры недель из iCal-фида: активная цель определяет нумерацию в UI. */
    fun saveWeekMarkers(targetId: Int, markers: List<com.jetbrains.kmpapp.data.model.WeekMarker>) {
        val target = savedTargets.value.firstOrNull { it.id == targetId } ?: return
        val lessons = getLessons(targetId)
        scope.launch {
            try {
                val encoded = json.encodeToString(markers)
                scheduleMutationMutex.withLock {
                    if (getLessons(targetId) === lessons && savedTargets.value.any { it === target }) {
                        if (markers.isEmpty()) platformStorage.remove(KEY_WEEK_MARKERS_PREFIX + targetId)
                        else platformStorage.saveString(KEY_WEEK_MARKERS_PREFIX + targetId, encoded)
                    }
                }
            } catch (e: Exception) {
                println("Failed to persist week markers for $targetId: ${e.message}")
            }
        }
        if (_selectedTarget.value?.id == targetId) {
            com.jetbrains.kmpapp.data.model.SemesterWeeks.set(markers)
        }
    }

    fun loadWeekMarkers(targetId: Int): List<com.jetbrains.kmpapp.data.model.WeekMarker> = try {
        val s = platformStorage.getString(KEY_WEEK_MARKERS_PREFIX + targetId)
        if (s.isNullOrBlank()) emptyList()
        else try { json.decodeFromString(s) } catch (_: Throwable) { emptyList() }
    } catch (_: Throwable) {
        emptyList()
    }

    fun getLessons(targetId: Int): List<Lesson>? {
        return _cachedLessons.value[targetId]
    }

    fun getLastSyncTime(targetId: Int): Long {
        val cached = lastSyncTimes.value[targetId]
        if (cached != null) return cached
        val str = platformStorage.getString(KEY_LAST_SYNC_PREFIX + targetId)
        val time = str?.toLongOrNull() ?: 0L
        lastSyncTimes.update { it + (targetId to time) }
        return time
    }

    fun setLastSyncTime(targetId: Int, time: Long) {
        lastSyncTimes.update { it + (targetId to time) }
        scope.launch {
            try {
                scheduleMutationMutex.withLock {
                    if (lastSyncTimes.value[targetId] == time) {
                        platformStorage.saveString(KEY_LAST_SYNC_PREFIX + targetId, time.toString())
                    }
                }
            } catch (e: Exception) {
                println("Failed to persist lastSyncTime for $targetId: ${e.message}")
            }
        }
    }

    fun clearCache() {
        failedCache.value = emptySet()
        cacheGeneration++
        _cachedLessons.value = emptyMap()
        lastSyncTimes.value = emptyMap()
        for (target in _savedTargets.value) {
            platformStorage.remove(KEY_LESSONS_PREFIX + target.id)
            platformStorage.remove(KEY_LAST_SYNC_PREFIX + target.id)
            platformStorage.remove(KEY_WEEK_MARKERS_PREFIX + target.id)
        }
        com.jetbrains.kmpapp.data.model.SemesterWeeks.set(emptyList())
    }

    fun resetAllData() {
        targetWritesBlocked = false
        targetsReadFailed = false
        failedCache.value = emptySet()
        cacheGeneration++
        val cheatsAgreedBefore = _cheatsAgreed.value
        val cheatsBlockedBefore = _cheatsBlocked.value
        val revokedThemesBefore = _revokedThemes.value
        val diagnosticsEnabledBefore = _diagnosticsEnabled.value
        val fullResourcesEnabledBefore = _fullResourcesEnabled.value
        val notificationsEnabledBefore = _notificationsEnabled.value
        val notifyMinutesBeforeBefore = _notifyMinutesBefore.value
        val askBeforeNoteDeleteBefore = _askBeforeNoteDelete.value
        platformStorage.clearAll()
        _experimentalWarningConfirmed.value = false
        _alternativeScheduleApiEnabled.value = false
        _headerButtons.value = HeaderButton.DEFAULT_SELECTION
        _savedTargets.value = emptyList()
        _selectedTarget.value = null
        _cachedLessons.value = emptyMap()
        _userLessons.value = emptyMap()
        _hiddenLessons.value = emptyMap()
        _showEmptyLessons.value = true
        _showLessonProgress.value = true
        _showEmptyLessonProgress.value = true
        _showBreakProgress.value = true
        _calendarCollapsed.value = false
        _calendarSwipeCollapse.value = false
        _calendarExpandState.value = CalendarExpandState.WEEK
        _hideAdditionalLessons.value = false
        _autoScrollToCurrentLesson.value = true
        _showAbbreviatedNames.value = false
        _lessonCardSize.value = LessonCardSize.NORMAL
        // Свои пары: дефолт — включено (решение владельца).
        _userLessonsEnabled.value = true
        // Пользовательские цвета занятий — тоже настройка, сбрасывается
        // вместе с остальными (в исходной ветке этот ключ забывали).
        _lessonTypeColors.value = emptyMap()
        // Вариант палитры Киберпанка — тоже настройка: сброс возвращает новую
        // палитру, которая стоит по умолчанию.
        _cyberpunkVariant.value = CyberpunkVariant.DEFAULT
        // Найденные темы — часть прогресса: сброс данных возвращает их в
        // «ещё не найдены». Отзыв за нарушение правил — наказание, а не
        // прогресс, поэтому его сохраняем, как и cheats-флаги ниже.
        _unlockedThemes.value = emptySet()
        _revokedThemes.value = revokedThemesBefore
        _themeMode.value = ThemeMode.SYSTEM
        _dockTabs.value = DEFAULT_DOCK_TABS
        // Дефолт после сброса — розовая тема включена (решение владельца).
        // Отказ от сезона тоже стирается: сброс возвращает заводское
        // поведение, а не фиксирует прошлое решение пользователя.
        // rememberAsPrevious=false: сброс НЕ создаёт историю выбора — иначе
        // «выключи Сакуру» возвращал бы на неё же.
        applyThemeOverlay(ThemeOverlay.SAKURA, rememberAsPrevious = false)
        _previousTheme.value = ThemeOverlay.NONE
        persistPreviousTheme(ThemeOverlay.NONE)
        _halloweenDismissedYear.value = null
        _newYearDismissedYear.value = null
        _halloweenPromptCount.value = 0
        _halloweenPromptAt.value = null
        _newYearPromptCount.value = 0
        _newYearPromptAt.value = null
        _disabledThemeEffects.value = emptySet()
        _seasonalThemeEffectYears.value = emptyMap()
        _cheatsAgreed.value = cheatsAgreedBefore
        _cheatsBlocked.value = cheatsBlockedBefore
        _diagnosticsEnabled.value = diagnosticsEnabledBefore
        _fullResourcesEnabled.value = fullResourcesEnabledBefore
        _notificationsEnabled.value = notificationsEnabledBefore
        _notificationsTargetId.value = null
        _vpnWarningEnabled.value = true
        _schedulePromosEnabled.value = true
        _powerMode.value = PowerMode.SYSTEM
        _bannerAutoplay.value = true
        _qrButtonEnabled.value = false
        _qrButtonPosition.value = QrButtonPosition()
        _notifyMinutesBefore.value = notifyMinutesBeforeBefore
        _askBeforeNoteDelete.value = askBeforeNoteDeleteBefore
        // Счётчик запусков и просьба об отзыве — тоже сбрасываются: сброс
        // данных возвращает заводское поведение, а не «восьмой запуск» сразу.
        _launchCount.value = 0
        _reviewPromptResolved.value = false
        _reviewSnoozeUntilLaunch.value = null
        _reviewSnoozeCount.value = 0
        _reviewPromptVisible.value = false
        _notePages.value = com.jetbrains.kmpapp.data.model.defaultNotePages()
        _noteGroups.value = com.jetbrains.kmpapp.data.model.defaultNoteGroups()
        lastSyncTimes.value = emptyMap()
        com.jetbrains.kmpapp.data.model.SemesterWeeks.set(emptyList())
        scope.launch {
            if (cheatsAgreedBefore == null) platformStorage.remove(KEY_CHEATS_AGREED)
            else platformStorage.saveString(KEY_CHEATS_AGREED, cheatsAgreedBefore.toString())
            platformStorage.saveString(KEY_CHEATS_BLOCKED, cheatsBlockedBefore.toString())
            platformStorage.saveString(KEY_DIAGNOSTICS_ENABLED, diagnosticsEnabledBefore.toString())
            platformStorage.saveString(KEY_FULL_RESOURCES_ENABLED, fullResourcesEnabledBefore.toString())
            platformStorage.saveString(KEY_NOTIFICATIONS_ENABLED, notificationsEnabledBefore.toString())
            platformStorage.remove(KEY_NOTIFICATIONS_TARGET_ID)
            platformStorage.remove(KEY_LESSON_TYPE_COLORS)
            platformStorage.remove(KEY_CYBERPUNK_VARIANT)
            platformStorage.saveString(KEY_VPN_WARNING_ENABLED, true.toString())
            platformStorage.saveString(KEY_SCHEDULE_PROMOS_ENABLED, true.toString())
            platformStorage.saveString(KEY_POWER_MODE, PowerMode.SYSTEM.name)
            platformStorage.saveString(KEY_BANNER_AUTOPLAY, true.toString())
            platformStorage.saveString(KEY_NOTIFY_MINUTES_BEFORE, notifyMinutesBeforeBefore.toString())
            platformStorage.saveString(KEY_ASK_BEFORE_NOTE_DELETE, askBeforeNoteDeleteBefore.toString())
            platformStorage.remove(KEY_DOCK_HIDDEN)
            platformStorage.remove(KEY_LAUNCH_COUNT)
            platformStorage.remove(KEY_REVIEW_PROMPT_RESOLVED)
            platformStorage.remove(KEY_REVIEW_SNOOZE_UNTIL)
            platformStorage.remove(KEY_REVIEW_SNOOZE_COUNT)
            platformStorage.saveString(KEY_USER_LESSONS_ENABLED, true.toString())
            platformStorage.saveString(KEY_NOTES, json.encodeToString(_notePages.value))
            if (revokedThemesBefore.isNotEmpty()) {
                platformStorage.saveString(
                    KEY_REVOKED_THEMES,
                    revokedThemesBefore.joinToString(",") { it.name }
                )
            }
        }
    }

    /**
     * Реальная статистика хранилища.
     *
     * Раньше здесь считались только три ключа настроек из восьмидесяти
     * (выбранная цель, пустые пары, тема) — цифра «Настройки» была занижена
     * на порядок, а карты и задачи на экране вообще показывались константами
     * из вёрстки. Теперь платформа отдаёт ВСЕ свои записи, каждая относится
     * к категории, и объём считается по фактическим байтам UTF-8.
     */
    fun getStorageStats(): com.jetbrains.kmpapp.data.model.StorageStats {
        return try {
            val entries = platformStorage.allEntries()
            val totalLessons = _cachedLessons.value.values.sumOf { it.size }
            com.jetbrains.kmpapp.data.model.StorageStats.from(
                entries = entries,
                schedulesCount = _cachedLessons.value.size,
                lessonsCount = totalLessons,
                targetsCount = _savedTargets.value.size
            )
        } catch (_: Throwable) {
            com.jetbrains.kmpapp.data.model.StorageStats()
        }
    }

    private fun persistTargets() {
        if (targetWritesBlocked) return
        scope.launch {
            try {
                platformStorage.saveString(KEY_SAVED_TARGETS, json.encodeToString(_savedTargets.value))
            } catch (e: Exception) {
                println("Failed to persist targets: ${e.message}")
            }
        }
    }

    private fun persistSelectedTargetId(id: Int?) {
        scope.launch {
            if (id != null) {
                platformStorage.saveString(KEY_SELECTED_TARGET_ID, id.toString())
            } else {
                platformStorage.remove(KEY_SELECTED_TARGET_ID)
            }
        }
    }

    companion object {
        private const val KEY_SELECTED_TARGET_ID = "krasava_selected_target_id"
        private const val KEY_LESSONS_PREFIX = "krasava_lessons_"
        private const val KEY_USER_LESSONS = "krasava_user_lessons"
        private const val KEY_HIDDEN_LESSONS = "krasava_hidden_lessons"
        private const val KEY_WEEK_MARKERS_PREFIX = "krasava_week_markers_"
        private const val KEY_LAST_SYNC_PREFIX = "krasava_last_sync_"
        private const val KEY_SHOW_EMPTY_LESSONS = "krasava_show_empty_lessons"
        private const val KEY_SHOW_LESSON_PROGRESS = "krasava_show_lesson_progress"
        private const val KEY_SHOW_EMPTY_LESSON_PROGRESS = "krasava_show_empty_lesson_progress"
        private const val KEY_SHOW_BREAK_PROGRESS = "krasava_show_break_progress"
        private const val KEY_CALENDAR_COLLAPSED = "krasava_calendar_collapsed"
        private const val KEY_CALENDAR_SWIPE_COLLAPSE = "krasava_calendar_swipe_collapse"
        // Ступень раскрытия ленты: WEEK | TWO_WEEKS | MONTH (issue #3).
        private const val KEY_CALENDAR_EXPAND_STATE = "krasava_calendar_expand_state"
        private const val KEY_HIDE_ADDITIONAL_LESSONS = "krasava_hide_additional_lessons"
        private const val KEY_AUTO_SCROLL_CURRENT_LESSON = "krasava_auto_scroll_current_lesson"
        private const val KEY_SHOW_ABBREVIATED_NAMES = "krasava_show_abbreviated_names"
        private const val KEY_LESSON_CARD_SIZE = "krasava_lesson_card_size"
        private const val KEY_USER_LESSONS_ENABLED = "krasava_user_lessons_enabled"
        private const val KEY_APP_THEME = "krasava_app_theme"
        private const val KEY_DOCK_TABS = "krasava_dock_tabs_order"
        private const val KEY_DOCK_HIDDEN = "krasava_dock_hidden"
        private const val KEY_SAKURA_THEME = "krasava_sakura_theme_secret"
        private const val KEY_KAWAII_THEME = "krasava_kawaii_theme_secret"
        private const val KEY_CYBERPUNK_THEME = "krasava_cyberpunk_theme_secret"
        private const val KEY_MATRIX_THEME = "krasava_matrix_theme_secret"
        private const val KEY_HALLOWEEN_THEME = "krasava_halloween_theme_secret"
        private const val KEY_HALLOWEEN_DISMISSED_YEAR = "krasava_halloween_dismissed_year"
        private const val KEY_HALLOWEEN_PROMPT_AT = "krasava_halloween_prompt_at"
        private const val KEY_HALLOWEEN_PROMPT_COUNT = "krasava_halloween_prompt_count"
        private const val KEY_NEW_YEAR_THEME = "krasava_new_year_theme_secret"
        private const val KEY_DISABLED_THEME_EFFECTS = "krasava_disabled_theme_effects"
        private const val KEY_SEASONAL_THEME_EFFECT_YEARS = "krasava_seasonal_theme_effect_years"
        private const val KEY_NEW_YEAR_DISMISSED_YEAR = "krasava_new_year_dismissed_year"
        private const val KEY_NEW_YEAR_PROMPT_AT = "krasava_new_year_prompt_at"
        private const val KEY_NEW_YEAR_PROMPT_COUNT = "krasava_new_year_prompt_count"
        private const val KEY_COFFEE_THEME = "krasava_coffee_theme_secret"
        private const val KEY_COFFEE_VISITED_REPOSITORIES = "krasava_coffee_visited_repositories"
        private const val KEY_COFFEE_NOTIFICATION_PENDING = "krasava_coffee_notification_pending"
        private const val KEY_HALLOWEEN_EVER_ACTIVATED = "krasava_halloween_ever_activated"
        private const val KEY_PREVIOUS_THEME = "krasava_previous_theme"
        private const val KEY_THEME_OVERLAY = "krasava_theme_overlay"
        // Разблокировки квестовых тем для списка «Темы и эффекты».
        private const val KEY_UNLOCKED_KAWAII = "krasava_unlocked_kawaii"
        private const val KEY_UNLOCKED_CYBERPUNK = "krasava_unlocked_cyberpunk"
        private const val KEY_UNLOCKED_MATRIX = "krasava_unlocked_matrix"
        private const val KEY_UNLOCKED_NEW_YEAR = "krasava_unlocked_new_year"
        private const val KEY_UNLOCKED_COFFEE = "krasava_unlocked_coffee"
        private const val KEY_REVOKED_THEMES = "krasava_revoked_themes"
        // Пользовательские цвета типов занятий: "LECTURE=BLUE;LAB=ROSE".
        private const val KEY_LESSON_TYPE_COLORS = "krasava_lesson_type_colors"
        // Вариант палитры Киберпанка: NEON (новая) | CLASSIC (старая).
        private const val KEY_CYBERPUNK_VARIANT = "krasava_cyberpunk_variant"
        private const val KEY_CHEATS_AGREED = "krasava_cheats_agreed"
        private const val KEY_CHEATS_BLOCKED = "krasava_cheats_blocked"
        private const val KEY_DIAGNOSTICS_ENABLED = "krasava_diagnostics_enabled"
        private const val KEY_FULL_RESOURCES_ENABLED = "krasava_full_resources_enabled"
        private const val KEY_EXPERIMENTAL_WARNING_CONFIRMED = "krasava_experimental_warning_confirmed"
        private const val KEY_ALTERNATIVE_SCHEDULE_API_ENABLED = "krasava_alternative_schedule_api_enabled"
        private const val KEY_APP_ICON = "krasava_app_icon"
        private const val KEY_NOTIFICATIONS_ENABLED = "krasava_notifications_enabled"
        private const val KEY_NOTIFICATIONS_TARGET_ID = "krasava_notifications_target_id"
        private const val KEY_VPN_WARNING_ENABLED = "krasava_vpn_warning_enabled"
        private const val KEY_SCHEDULE_PROMOS_ENABLED = "krasava_schedule_promos_enabled"
        private const val KEY_POWER_MODE = "krasava_power_mode"
        private const val KEY_BANNER_AUTOPLAY = "krasava_banner_autoplay"
        private const val KEY_QR_BUTTON_ENABLED = "krasava_qr_button_enabled"
        private const val KEY_QR_BUTTON_POSITION = "krasava_qr_button_position"
        private const val KEY_HEADER_SLOT_BUTTON = "krasava_header_slot_button"
        private const val KEY_HEADER_BUTTONS = "krasava_header_buttons"
        private const val KEY_NOTIFY_MINUTES_BEFORE = "krasava_notify_minutes_before"
        private const val KEY_ASK_BEFORE_NOTE_DELETE = "krasava_ask_before_note_delete"
        // Просьба о звезде на GitHub и отзыве в магазине.
        private const val KEY_LAUNCH_COUNT = "krasava_launch_count"
        private const val KEY_REVIEW_PROMPT_RESOLVED = "krasava_review_prompt_resolved"
        private const val KEY_REVIEW_SNOOZE_UNTIL = "krasava_review_snooze_until"
        private const val KEY_REVIEW_SNOOZE_COUNT = "krasava_review_snooze_count"
        private const val KEY_NOTES = "krasava_notes_pages"
        private const val KEY_NOTE_GROUPS = "krasava_note_groups"
        // Дефолт дока для НОВЫХ установок (решение владельца): Существующие
        // пользователи не затрагиваются — их сохранённый док доверяется.
        val DEFAULT_DOCK_TABS = listOf(
            AppTab.SCHEDULE,
            AppTab.MAP,
            AppTab.SERVICES,
            AppTab.OTHER
        )

        /** Ключ пользовательских пар: тип цели + её id ("1:123"). */
        fun userLessonsKey(target: ScheduleTarget): String =
            "${target.scheduleTarget}:${target.id}"
    }
}

private const val KEY_SAVED_TARGETS = "krasava_saved_targets"

internal fun readScheduleTargets(
    json: Json, read: (String) -> String?, write: (String, String) -> Unit,
    onDamage: (backedUp: Boolean) -> Unit
): List<ScheduleTarget> {
    val raw = try {
        read(KEY_SAVED_TARGETS) ?: return emptyList()
    } catch (_: Exception) {
        onDamage(false)
        return emptyList()
    }
    try {
        return json.decodeFromString<List<ScheduleTarget>>(raw)
    } catch (_: IllegalArgumentException) {
        // Never replace an earlier recovery copy with a different damaged list.
        val key = KEY_SAVED_TARGETS + "_recovery"
        val backedUp = try {
            if (read(key) == null) write(key, raw)
            read(key) == raw
        } catch (_: Exception) {
            false
        }
        onDamage(backedUp)
        val entries = try {
            json.parseToJsonElement(raw) as? JsonArray
        } catch (_: IllegalArgumentException) {
            null
        }
        return entries.orEmpty().mapNotNull {
            try { json.decodeFromJsonElement<ScheduleTarget>(it) }
            catch (_: IllegalArgumentException) { null }
        }.distinctBy { it.id }
    }
}

internal fun availableLocalId(
    targets: List<ScheduleTarget>, noteIds: List<Int>, own: Set<String>, hidden: Set<String>
): Int {
    val occupied = targets.mapTo(noteIds.toMutableSet()) { it.id }
    var id = -1
    while (id in occupied || "1:$id" in own || "1:$id" in hidden) id--
    return id
}

internal fun uniqueStarredLocalTitle(base: String, existingTitles: Set<String>): String {
    var title = "$base *"
    while (title in existingTitles) {
        title += "*"
    }
    return title
}

internal fun selectComboSourceIds(
    targets: List<ScheduleTarget>,
    requestedIds: List<Int>
): List<Int> = requestedIds.distinct().filter { id ->
    targets.any { it.id == id && !it.isCombo }
}

internal fun comboAfterSourceRemoval(
    combo: ScheduleTarget,
    sourceId: Int
): ScheduleTarget? {
    val remaining = combo.comboSourceIds.filter { it != sourceId }
    if (remaining.size < 2) return null
    return combo.copy(comboSourceIds = remaining)
}

internal fun combosUsingSource(
    targets: List<ScheduleTarget>,
    sourceId: Int
): List<ScheduleTarget> = targets.filter { it.isCombo && sourceId in it.comboSourceIds }


