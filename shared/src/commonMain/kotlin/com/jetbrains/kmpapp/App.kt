package com.jetbrains.kmpapp

import com.jetbrains.kmpapp.screens.components.LocalBackHandlerEnabled
import com.jetbrains.kmpapp.screens.components.BackLayer
import com.jetbrains.kmpapp.screens.components.LocalBackLayer
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.ScheduleRepository
import com.jetbrains.kmpapp.data.share.ScheduleShareInbox
import com.jetbrains.kmpapp.data.share.ScheduleShareRequest
import com.jetbrains.kmpapp.data.model.ThemeMode
import com.jetbrains.kmpapp.screens.components.AppTab
import com.jetbrains.kmpapp.screens.components.FloatingDock
import com.jetbrains.kmpapp.screens.components.GESTURE_BLOCKER_HEIGHT
import com.jetbrains.kmpapp.screens.components.LayeredNavHost
import com.jetbrains.kmpapp.screens.components.systemGestureBlocker
import com.jetbrains.kmpapp.screens.compare.CompareScheduleScreen
import com.jetbrains.kmpapp.screens.compare.CompareScheduleViewModel
import com.jetbrains.kmpapp.screens.map.MapScreen
import com.jetbrains.kmpapp.screens.notes.NotesScreen
import com.jetbrains.kmpapp.screens.notes.NotesViewModel
import com.jetbrains.kmpapp.screens.other.CoffeeThemeUnlockDialog
import com.jetbrains.kmpapp.screens.other.OtherScreen
import com.jetbrains.kmpapp.screens.other.OtherViewModel
import com.jetbrains.kmpapp.screens.rooms.FreeRoomsScreen
import com.jetbrains.kmpapp.screens.rooms.FreeRoomsViewModel
import com.jetbrains.kmpapp.screens.schedule.ScheduleScreen
import com.jetbrains.kmpapp.screens.schedule.ScheduleViewModel
import com.jetbrains.kmpapp.screens.services.ServicesScreen
import com.jetbrains.kmpapp.screens.games.GamesScreen
import com.jetbrains.kmpapp.screens.games.GamesViewModel
import com.jetbrains.kmpapp.screens.services.ServicesViewModel
import com.jetbrains.kmpapp.screens.tasks.TasksScreen
import com.jetbrains.kmpapp.screens.tasks.TasksViewModel
import com.jetbrains.kmpapp.theme.cyberpunkColors
import com.jetbrains.kmpapp.theme.CoffeeDarkColors
import com.jetbrains.kmpapp.theme.CoffeeGlow
import com.jetbrains.kmpapp.theme.CoffeeLightColors
import com.jetbrains.kmpapp.theme.ErrorColors
import com.jetbrains.kmpapp.theme.ErrorScanlines
import com.jetbrains.kmpapp.theme.ErrorTypography
import com.jetbrains.kmpapp.theme.HalloweenDarkColors
import com.jetbrains.kmpapp.theme.KawaiiDarkColors
import com.jetbrains.kmpapp.theme.KawaiiLightColors
import com.jetbrains.kmpapp.theme.LocalGlitchTextEnabled
import com.jetbrains.kmpapp.theme.LocalLessonTypeOverrides
import com.jetbrains.kmpapp.theme.MatrixDarkColors
import com.jetbrains.kmpapp.theme.MatrixLightColors
import com.jetbrains.kmpapp.theme.NewYearDarkColors
import com.jetbrains.kmpapp.theme.NewYearLightColors
import com.jetbrains.kmpapp.theme.NewYearSnowfall
import com.jetbrains.kmpapp.theme.ThemeEffect
import com.jetbrains.kmpapp.theme.SakuraDarkColors
import com.jetbrains.kmpapp.theme.SakuraLightColors
import com.jetbrains.kmpapp.theme.ThemeOverlay
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

internal val LightColors = lightColorScheme(
    primary = Color(0xFF1E5BB0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFF555F71),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E3F8),
    onSecondaryContainer = Color(0xFF121C2B),
    background = Color(0xFFFDFBFF),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFDFBFF),
    onSurface = Color(0xFF1A1C1E),
    surfaceContainer = Color(0xFFF0F3F9),
    surfaceContainerHigh = Color(0xFFE8EDF5)
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF003062),
    primaryContainer = Color(0xFF00468A),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFBDC7DC),
    onSecondary = Color(0xFF273141),
    secondaryContainer = Color(0xFF3D4758),
    onSecondaryContainer = Color(0xFFD9E3F8),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE2E2E9),
    surfaceContainer = Color(0xFF1D2026),
    surfaceContainerHigh = Color(0xFF282A30)
)

/** Отступ между смысловыми блоками диалога обновлений. */
@Composable
private fun Spacer12() {
    Spacer(modifier = Modifier.height(12.dp))
}

/** Ченджлог, состоящий ИЗ ОДНОЙ ссылки (тестовый фид version-test.json). */
private val BARE_URL = Regex("""https?://\S+""")

@Composable
fun App() {
    val repository: ScheduleRepository = koinInject()
    val seasonalOffer by repository.seasonalThemeOffer.collectAsState()
    var pendingSeasonalOffer by remember { mutableStateOf<ThemeOverlay?>(null) }
    LaunchedEffect(seasonalOffer) {
        seasonalOffer?.let {
            pendingSeasonalOffer = it
        }
    }
    val themeMode by repository.themeMode.collectAsState()
    val themeOverlay by repository.themeOverlay.collectAsState()
    val dockTabs by repository.dockTabs.collectAsState()
    // Пользовательские цвета типов занятий: пробрасываются вниз через
    // LocalLessonTypeOverrides, чтобы бейджи и точки календаря перерисовывались
    // сразу после выбора цвета.
    val lessonTypeColors by repository.lessonTypeColors.collectAsState()
    // Вариант палитры «Киберпанка» хранится отдельно от оверлея: тема может
    // быть выключена, но выбранный вариант переживает переключения тем.
    val cyberpunkVariant by repository.cyberpunkVariant.collectAsState()
    val shareRequest by ScheduleShareInbox.request.collectAsState()
    // Предупреждения восстановления настроек: показываем одно за раз.
    val recoveryIssues by com.jetbrains.kmpapp.data.settings.SettingsRecoveryCenter.issues.collectAsState()

    val scheduleViewModel: ScheduleViewModel = koinViewModel()
    val otherViewModel: OtherViewModel = koinViewModel()
    val freeRoomsViewModel: FreeRoomsViewModel = koinViewModel()
    val tasksViewModel: TasksViewModel = koinViewModel()
    val compareViewModel: CompareScheduleViewModel = koinViewModel()
    val notesViewModel: NotesViewModel = koinViewModel()
    val servicesViewModel: ServicesViewModel = koinViewModel()
    val gamesViewModel: GamesViewModel = koinViewModel()

    // Тема Error включается теми же правилами, что и в «Сапере» (сломанный
    // рекорд 0 с), но распространяется на всё приложение: пока существует
    // сломанный рекорд, вся схема и типографика заменяются на красный глюк —
    // как это делают оверлеи Сакуры/Матрицы/Киберпанка. Тема не сбрасывается
    // при возврате из партии в меню, а держится до нажатия «Починить ошибку».
    val errorActive by gamesViewModel.errorActive.collectAsState()

    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Сезонные темы показываем только после согласия; дата управляет доступностью.
    val halloweenActive by repository.isHalloweenActive.collectAsState()

    val newYearPaletteActive by repository.isNewYearActive.collectAsState()
    val snowfallAvailable by repository.isNewYearSnowfallAvailable.collectAsState()
    val halloweenAvailable by repository.isHalloweenRowVisible.collectAsState()
    val activeThemeEffects by repository.activeThemeEffects.collectAsState()
    val lowPowerMode by repository.isLowPowerMode.collectAsState()
    val bannerFeed = koinInject<com.jetbrains.kmpapp.data.config.BannerFeed>()
    val foreground by repository.appForeground.collectAsState()
    val simulatedOffline by com.jetbrains.kmpapp.data.DebugConfig.isOfflineSimulated.collectAsState()
    LaunchedEffect(foreground, lowPowerMode, simulatedOffline) {
        if (!foreground || lowPowerMode) return@LaunchedEffect
        repository.awaitScheduleCache()
        bannerFeed.warmCache()
        while (!simulatedOffline) {
            bannerFeed.refresh()
            kotlinx.coroutines.delay(bannerFeed.delayUntilRefresh().coerceAtLeast(1000L))
        }
    }
    val newYearSnowfallActive = ThemeEffect.NEW_YEAR_SNOWFALL in activeThemeEffects && !lowPowerMode
    val halloweenGlitchActive = ThemeEffect.HALLOWEEN_GLITCH in activeThemeEffects && !lowPowerMode
    val coffeeGlowActive = ThemeEffect.COFFEE_GLOW in activeThemeEffects && !lowPowerMode
    val newYearOfferValid = snowfallAvailable && ThemeEffect.NEW_YEAR_SNOWFALL !in activeThemeEffects
    val halloweenOfferValid = halloweenAvailable && !halloweenActive
    val visibleSeasonalOffer = pendingSeasonalOffer?.takeIf {
        when (it) {
            ThemeOverlay.NEW_YEAR -> newYearOfferValid && !lowPowerMode
            ThemeOverlay.HALLOWEEN -> halloweenOfferValid
            else -> false
        }
    }
    LaunchedEffect(newYearOfferValid, halloweenOfferValid) {
        if ((pendingSeasonalOffer == ThemeOverlay.NEW_YEAR && !newYearOfferValid) ||
            (pendingSeasonalOffer == ThemeOverlay.HALLOWEEN && !halloweenOfferValid)
        ) pendingSeasonalOffer = null
    }
    val isCoffeeTheme by repository.isCoffeeTheme.collectAsState()
    val coffeeNotificationPending by repository.coffeeNotificationPending.collectAsState()

    // Просьба о звезде на GitHub / отзыве в магазине: на 8-м запуске.
    // Источник установки читаем один раз — он не меняется в рантайме.
    val reviewPromptVisible by repository.reviewPromptVisible.collectAsState()
    val installSource = remember { com.jetbrains.kmpapp.data.review.detectInstallSource() }

    val colors = if (newYearPaletteActive) {
        if (isDark) NewYearDarkColors else NewYearLightColors
    } else if (halloweenActive) {
        HalloweenDarkColors
    } else if (errorActive) {
        ErrorColors
    } else {
        when (themeOverlay) {
            ThemeOverlay.SAKURA -> if (isDark) SakuraDarkColors else SakuraLightColors
            // Кавай — пастель из трёх акцентов (голубой, розовый, золотой) на
            // кремово-сиреневых поверхностях; намеренно не похожа ни на
            // тёплую розовую Сакуру, ни на жёлто-циановый Киберпанк.
            ThemeOverlay.KAWAII -> if (isDark) KawaiiDarkColors else KawaiiLightColors
            ThemeOverlay.CYBERPUNK -> cyberpunkColors(cyberpunkVariant, isDark)
            ThemeOverlay.MATRIX -> if (isDark) MatrixDarkColors else MatrixLightColors
            // Перекрыты проверками newYearActive/halloweenActive выше; ветки
            // нужны для исчерпывающего when.
            ThemeOverlay.HALLOWEEN -> HalloweenDarkColors
            ThemeOverlay.NEW_YEAR -> if (isDark) NewYearDarkColors else NewYearLightColors
            ThemeOverlay.COFFEE -> if (isDark) CoffeeDarkColors else CoffeeLightColors
            ThemeOverlay.NONE -> if (isDark) DarkColors else LightColors
        }
    }

    LaunchedEffect(colors, themeMode, lessonTypeColors) {
        com.jetbrains.kmpapp.data.widget.WidgetBridge.themeListener?.themeChanged()
    }

    MaterialTheme(
        colorScheme = colors,
        typography = if (errorActive && !newYearPaletteActive) ErrorTypography else MaterialTheme.typography
    ) {
        // Пока активна тема Error, все светлые (белые) надписи приложения —
        // расписание, сервисы, настройки — рисуются через GlitchText: те
        // Cyan/Red «двойники», что у заголовка ERROR. Тёмные и цветные
        // подписи остаются обычными. На Хэллоуин глитч включается тоже —
        // как «страшный» эффект надписей.
        CompositionLocalProvider(
            LocalGlitchTextEnabled provides
                ((errorActive && !newYearPaletteActive && !lowPowerMode) || halloweenGlitchActive),
            com.jetbrains.kmpapp.theme.LocalHalloweenEnabled provides
                halloweenGlitchActive,
            com.jetbrains.kmpapp.theme.LocalNewYearEnabled provides newYearSnowfallActive,
            LocalLessonTypeOverrides provides lessonTypeColors
        ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            var currentTab by remember { mutableStateOf(AppTab.SCHEDULE) }
            LaunchedEffect(currentTab) {
                if (currentTab != AppTab.SCHEDULE) {
                    com.jetbrains.kmpapp.data.config.ScheduleEntryPoint.leaveSchedule()
                }
            }
            // Сканер открыт значком из шапки расписания (не из дока):
            // тогда у страницы есть «назад» в расписание.
            var qrFromSchedule by remember { mutableStateOf(false) }

            // Предупреждение о новой версии по экрану (репорт владельца:
            // «нет никаких предупреждений о том, что вышла новая версия»):
            // автопроверка на старте нашла NEW_VERSION/CRITICAL →
            // AlertDialog поверх всего, один раз на запуск. MINOR_BUILD
            // (новая сборка того же канала) молчит — это шум для dev.
            // Чекбокс «Не показывать для этой версии» (репорт владельца):
            // подавление пишется в PlatformStorage и живёт до СЛЕДУЮЩЕЙ
            // новой версии — версия в фиде станет больше подавленной, и
            // диалог вернётся.
            // Ручной показ (репорт: «красный виджет не кликается»): тап по
            // оранжевому/красному мини-виджету в шапке «Другого» открывает
            // диалог ДАЖЕ при подавлении — в нём галочку можно снять.
            val updateSuppressedVersion by com.jetbrains.kmpapp.data.update.UpdateDialogPrefs.suppressedVersion.collectAsState()
            var updateDialogShownFor by remember { mutableStateOf<String?>(null) }
            // Чекбокс отражает ТЕКУЩЕЕ состояние (репорт владельца:
            // «при открытии с подавленной версией галочка уже снята»):
            // при каждом открытии диалога синхронизируется с фактом
            // подавления — подавлена → стоит; нет → снята. «Понятно»
            // сохраняет то, что на галочке сейчас.
            var suppressThisVersion by remember { mutableStateOf(false) }
            // Ручной показ: request — счётчик тапов; последний обработанный
            // номер храним тут. НЕТ consume-вызовов из композиции: смена
            // состояния внутри композиции убивала диалог мгновенно
            // (репорт владельца: «открывается и сразу закрывается»).
            var updateDialogRequestHandled by remember { mutableStateOf(0) }
            val updateResult by otherViewModel.updateResult.collectAsState()
            val updateDialogRequest by otherViewModel.showUpdateDialogRequest.collectAsState()
            // Подавление активно, только пока фид показывает ту же версию
            // (или старее): вышла более новая — снова показываем.
            val suppressedNow = updateSuppressedVersion?.let { sup ->
                updateResult?.let { res ->
                    com.jetbrains.kmpapp.data.update.VersionComparator.compare(
                        res.latestVersion, sup
                    ) <= 0
                } == true
            } == true
            val manualRequested = updateDialogRequest > updateDialogRequestHandled
            val showUpdateDialog = updateResult?.let { res ->
                val autoShow = res.hasUpdate &&
                    res.urgency != com.jetbrains.kmpapp.data.update.UpdateUrgency.MINOR_BUILD &&
                    updateDialogShownFor != res.latestVersion + "_" + res.latestBuild &&
                    !suppressedNow
                // Ручной тап по виджету: есть обновление — показать всегда
                // (даже при подавлении — в диалоге галочку можно снять).
                (autoShow) || (manualRequested && res.hasUpdate)
            } == true
            if (showUpdateDialog) {
                val res = updateResult!!
                val isCritical = res.urgency == com.jetbrains.kmpapp.data.update.UpdateUrgency.CRITICAL
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = {
                        updateDialogRequestHandled = updateDialogRequest
                        updateDialogShownFor = res.latestVersion + "_" + res.latestBuild
                    },
                    title = {
                        com.jetbrains.kmpapp.theme.GlitchText(
                            text = if (isCritical) "Важное обновление!" else "Вышла новая версия!",
                            style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                    },
                    text = {
                        androidx.compose.foundation.layout.Column {
                            com.jetbrains.kmpapp.theme.GlitchText(
                                text = buildString {
                                    append("Версия ${res.latestVersion} уже доступна")
                                    if (isCritical) append(" — в ней есть важные исправления")
                                    append(".")
                                },
                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
                            )
                            // Ссылка на подробный ченджлог версии (файл в репо:
                            // changelogs/vX.Y.Z.md) — кликабельная, отдельной строкой.
                            // Приходит полем changelog_url; но тестовый фид кладёт
                            // ссылку прямо в changelog (version-test.json) —
                            // распознаём и этот случай, чтобы кнопка работала
                            // и на тестах владельца.
                            val rawChangelog = res.changelog?.takeIf { it.isNotBlank() }
                            val bareChangelogUrl = rawChangelog?.let {
                                BARE_URL.matchEntire(it.trim())?.value
                            }
                            val changelogUrl = res.changelogUrl?.takeIf { it.isNotBlank() }
                                ?: bareChangelogUrl
                            val changelogText = if (bareChangelogUrl != null) null else rawChangelog
                            if (changelogText != null) {
                                Spacer12()
                                com.jetbrains.kmpapp.theme.GlitchText(
                                    text = "Изменения:\n$changelogText",
                                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (changelogUrl != null) {
                                val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                                androidx.compose.material3.TextButton(
                                    onClick = { runCatching { uriHandler.openUri(changelogUrl) } },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                        start = 0.dp, end = 0.dp, top = 4.dp, bottom = 0.dp
                                    )
                                ) {
                                    com.jetbrains.kmpapp.theme.GlitchText(
                                        text = "Подробный список изменений на GitHub",
                                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                        color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            // Пометка владельца: если приложение ставили из
                            // магазина — новая версия появится там позже
                            // (модерация платформы); сборка с GitHub уже вышла.
                            // Запрос владельца: текст крупнее bodySmall.
                            Spacer12()
                            com.jetbrains.kmpapp.theme.GlitchText(
                                text = "Если вы установили приложение из магазина, обновление появится там чуть позже — после проверки на стороне магазина. Прямо сейчас новую версию можно скачать с GitHub.",
                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            androidx.compose.foundation.layout.Row(
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                androidx.compose.material3.Checkbox(
                                    checked = suppressThisVersion,
                                    onCheckedChange = { suppressThisVersion = it }
                                )
                                com.jetbrains.kmpapp.theme.GlitchText(
                                    text = "Не показывать для этой версии",
                                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    },
                    confirmButton = {
                        androidx.compose.material3.Button(onClick = {
                            updateDialogRequestHandled = updateDialogRequest
                            if (suppressThisVersion) {
                                com.jetbrains.kmpapp.data.update.UpdateDialogPrefs.suppress(res.latestVersion)
                            } else {
                                // Галочка снята: подавление сбрасывается (открыли
                                // вручную при подавлении и передумали) — диалог
                                // снова показывается при следующих запусках.
                                com.jetbrains.kmpapp.data.update.UpdateDialogPrefs.reset()
                            }
                            updateDialogShownFor = res.latestVersion + "_" + res.latestBuild
                        }) {
                            com.jetbrains.kmpapp.theme.GlitchText("Понятно")
                        }
                    }
                )
            }

            if (!showUpdateDialog && coffeeNotificationPending) {
                CoffeeThemeUnlockDialog(
                    themeEnabled = isCoffeeTheme,
                    onThemeEnabledChange = otherViewModel::setCoffeeTheme,
                    onDismiss = otherViewModel::dismissCoffeeNotification
                )
            }

            if (visibleSeasonalOffer != null &&
                !showUpdateDialog && !coffeeNotificationPending && shareRequest == null
            ) {
                val offer = visibleSeasonalOffer
                val newYear = offer == ThemeOverlay.NEW_YEAR
                val closeOffer = {
                    repository.recordSeasonalThemeOffer(offer)
                    pendingSeasonalOffer = null
                }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = closeOffer,
                    title = { com.jetbrains.kmpapp.theme.GlitchText(
                        if (newYear) "Новогоднее настроение?" else "Время Хэллоуина!"
                    ) },
                    text = { com.jetbrains.kmpapp.theme.GlitchText(
                        if (newYear) "Включить новогодний снег до 11 января?"
                        else "Включить хэллоуинское оформление до конца сезона?"
                    ) },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            repository.enableSeasonalTheme(offer)
                            closeOffer()
                        }) { com.jetbrains.kmpapp.theme.GlitchText("Включить") }
                    },
                    dismissButton = {
                        androidx.compose.foundation.layout.Row {
                            androidx.compose.material3.TextButton(onClick = {
                                if (newYear) repository.dismissNewYearSeason()
                                else repository.dismissHalloweenSeason()
                                closeOffer()
                            }) { com.jetbrains.kmpapp.theme.GlitchText("Не предлагать") }
                            androidx.compose.material3.TextButton(onClick = {
                                closeOffer()
                            }) { com.jetbrains.kmpapp.theme.GlitchText("Позже") }
                        }
                    }
                )
            }

            // Восстановление настроек: если ключ пропал/битый и функцию пришлось
            // отключить — объясняем один раз и просим настроить вручную.
            if (recoveryIssues.isNotEmpty() &&
                visibleSeasonalOffer == null &&
                !showUpdateDialog && !coffeeNotificationPending && shareRequest == null
            ) {
                val issue = recoveryIssues.first()
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = {
                        com.jetbrains.kmpapp.data.settings.SettingsRecoveryCenter.dismiss(issue.id)
                    },
                    title = { com.jetbrains.kmpapp.theme.GlitchText(issue.title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
                    text = { com.jetbrains.kmpapp.theme.GlitchText(issue.message) },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            com.jetbrains.kmpapp.data.settings.SettingsRecoveryCenter.dismiss(issue.id)
                        }) { com.jetbrains.kmpapp.theme.GlitchText("Понятно") }
                    }
                )
            }

            // Просьба о звезде/отзыве. Не мешаем более важным диалогам:
            // обновление, разблокировка темы и импорт расписания по ссылке
            // идут первыми — просьба ждёт следующего запуска (счётчик уже
            // вырос, условие сохранится). Особенно важен импорт: человек
            // только что открыл чужую ссылку, и просьба об отзыве поверх
            // подтверждения выглядела бы неуместно.
            if (reviewPromptVisible &&
                !showUpdateDialog &&
                !coffeeNotificationPending &&
                shareRequest == null
            ) {
                com.jetbrains.kmpapp.screens.other.ReviewPromptDialog(
                    installSource = installSource,
                    onStarClicked = { repository.resolveReviewPrompt() },
                    onReviewClicked = { repository.resolveReviewPrompt() },
                    onLater = { repository.snoozeReviewPrompt() },
                    onNeverAsk = { repository.resolveReviewPrompt() }
                )
            }
            when (val request = shareRequest) {
                is ScheduleShareRequest.Confirm -> {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { ScheduleShareInbox.consume() },
                        title = {
                            com.jetbrains.kmpapp.theme.GlitchText(
                                text = "Вы хотите добавить расписание?",
                                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                            )
                        },
                        text = {
                            androidx.compose.foundation.layout.Column {
                                com.jetbrains.kmpapp.theme.GlitchText(
                                    text = "«${request.schedule.name}», пар: ${request.schedule.lessons.size}",
                                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
                                )
                            }
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                repository.importSharedSchedule(request.schedule)
                                ScheduleShareInbox.consume()
                            }) {
                                com.jetbrains.kmpapp.theme.GlitchText("Да")
                            }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                ScheduleShareInbox.consume()
                            }) {
                                com.jetbrains.kmpapp.theme.GlitchText("Нет")
                            }
                        }
                    )
                }
                is ScheduleShareRequest.Error -> {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { ScheduleShareInbox.consume() },
                        title = {
                            com.jetbrains.kmpapp.theme.GlitchText(
                                text = "Ошибка",
                                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                            )
                        },
                        text = {
                            com.jetbrains.kmpapp.theme.GlitchText(
                                text = request.message,
                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
                            )
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                ScheduleShareInbox.consume()
                            }) {
                                com.jetbrains.kmpapp.theme.GlitchText("Понятно")
                            }
                        }
                    )
                }
                null -> Unit
            }

            // Синхронизация чекбокса с фактом подавления при каждом открытии
            // диалога (репорт владельца: «при открытии галочка уже снята» —
            // должна стоять, если версия подавлена). LaunchedEffect, не
            // композиция: запись состояния в композиции закрывала диалог.
            androidx.compose.runtime.LaunchedEffect(
                updateDialogRequest,
                updateDialogShownFor,
                updateSuppressedVersion
            ) {
                // Диалог вот-вот откроется или открыт: галочка = факт подавления.
                if (updateResult?.hasUpdate == true) {
                    suppressThisVersion = suppressedNow
                }
            }

            LaunchedEffect(Unit) {
                // Мост для виджетов: платформенный код забирает снапшот через него.
                com.jetbrains.kmpapp.data.widget.WidgetBridge.attach(repository)
                // Запуск приложения: счётчик для просьбы о звезде/отзыве
                // (показывается на 8-м запуске, см. ReviewPromptPolicy).
                repository.registerAppLaunch()
                kotlinx.coroutines.delay(2000)
                try {
                    if (!repository.isLowPowerMode.value) {
                        otherViewModel.checkForUpdates()
                    }
                } catch (_: Throwable) {}
            }

            Box(modifier = Modifier.fillMaxSize()) {
                val layers = remember { AppTab.entries.associateWith { BackLayer() } }
                Crossfade(targetState = currentTab) { tab ->
                    CompositionLocalProvider(
                        LocalBackLayer provides layers.getValue(tab),
                        LocalBackHandlerEnabled provides (tab == currentTab)
                    ) {
                        when (tab) {
                            AppTab.SCHEDULE -> {
                                ScheduleScreen(
                                    viewModel = scheduleViewModel,
                                    overlayAllowed = tab == currentTab && foreground &&
                                        !showUpdateDialog && !coffeeNotificationPending && shareRequest == null &&
                                        visibleSeasonalOffer == null && recoveryIssues.isEmpty() && !reviewPromptVisible,
                                    // Значок QR в шапке: открывает страницу
                                    // сканера с «назад» в расписание.
                                    onOpenQrScanner = {
                                        qrFromSchedule = true
                                        currentTab = AppTab.QR_SCANNER
                                    }
                                )
                            }
                            AppTab.FREE_ROOMS -> {
                                FreeRoomsScreen(viewModel = freeRoomsViewModel)
                            }
                            AppTab.TASKS -> {
                                TasksScreen(viewModel = tasksViewModel)
                            }
                            AppTab.MAP -> {
                                MapScreen()
                            }
                            AppTab.NOTES -> {
                                NotesScreen(viewModel = notesViewModel)
                            }
                            AppTab.COMPARE -> {
                                CompareScheduleScreen(viewModel = compareViewModel)
                            }
                            AppTab.GAMES -> {
                                GamesScreen(
                                    viewModel = gamesViewModel,
                                    otherViewModel = otherViewModel
                                )
                            }
                            AppTab.NEWS -> com.jetbrains.kmpapp.screens.news.NewsScreen()
                            AppTab.QR_SCANNER -> {
                                com.jetbrains.kmpapp.screens.qr.QrScannerScreen(
                                    // Из дока — чистый раздел; из шапки
                                    // расписания — с «назад» в расписание.
                                    onBack = if (qrFromSchedule) {
                                        {
                                            qrFromSchedule = false
                                            currentTab = AppTab.SCHEDULE
                                        }
                                    } else null
                                )
                            }
                            AppTab.SERVICES -> {
                                ServicesScreen(
                                    viewModel = servicesViewModel,
                                    gamesViewModel = gamesViewModel,
                                    otherViewModel = otherViewModel,
                                    dockTabs = dockTabs
                                )
                            }
                            AppTab.OTHER -> {
                                OtherScreen(
                                    viewModel = otherViewModel,
                                    gamesViewModel = gamesViewModel,
                                    onNavigateToTab = { currentTab = it }
                                )
                            }
                        }
                    }
                }

                val density = LocalDensity.current
                val isImeVisible = WindowInsets.ime.getBottom(density) > 0

                // Невидимый блокер системных жестов (только iOS, решение
                // владельца): от низа экрана до середины дока. Свайп системной
                // шторки больше не перехватывается приложением (расписание
                // не уезжает); сам жест распознаёт система по edge-зоне.
                // Слой над контентом, ПОД доком: клики дока работают.
                // Визуально ничего не меняет — ничего не рисует.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(GESTURE_BLOCKER_HEIGHT)
                        .systemGestureBlocker()
                )

                if (!isImeVisible) {
                    // Стрелка «назад» в доке: у вкладки с открытым сервисом
                    // иконка раздела меняется на «назад» (тап = возврат).
                    val backModeTab = currentTab.takeIf { layers.getValue(it).child != null }
                    FloatingDock(
                        currentTab = currentTab,
                        onTabSelected = {
                            // Переход через док — сканер открывается как
                            // чистый раздел (без «назад»).
                            if (it != AppTab.QR_SCANNER) qrFromSchedule = false
                            currentTab = it
                        },
                        onTabReselected = { tab ->
                            if (tab == AppTab.FREE_ROOMS) freeRoomsViewModel.selectRoomForDetail(null)
                            layers.getValue(tab).pop()
                        },
                        tabs = dockTabs,
                        backModeTab = backModeTab,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                // Однотонные поверхности приложения во время темы Error дают
                // те же «глюковатые полосы», что и поле «Сапёра»: скан-строка
                // и полосы порчи проезжают по всему экрану поверх контента.
                ErrorScanlines(enabled = errorActive && !newYearPaletteActive && !lowPowerMode)

                CoffeeGlow(enabled = coffeeGlowActive)

                // Снегопад — самый верхний слой: он не ловит жесты и не
                // мешает управлению, но заметен на любой поверхности темы.
                NewYearSnowfall(enabled = newYearSnowfallActive)
            }
        }
        }
    }
}
