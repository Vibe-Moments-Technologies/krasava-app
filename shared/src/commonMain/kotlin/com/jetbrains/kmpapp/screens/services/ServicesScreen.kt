package com.jetbrains.kmpapp.screens.services
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.screens.components.AppTab
import com.jetbrains.kmpapp.screens.components.LayeredNavHost
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler
import com.jetbrains.kmpapp.screens.components.halloweenEmoji
import com.jetbrains.kmpapp.screens.components.isService
import com.jetbrains.kmpapp.screens.compare.CompareScheduleScreen
import com.jetbrains.kmpapp.screens.map.MapScreen
import com.jetbrains.kmpapp.screens.notes.NotesScreen
import com.jetbrains.kmpapp.screens.other.OtherViewModel
import com.jetbrains.kmpapp.screens.games.GamesScreen
import com.jetbrains.kmpapp.screens.games.GamesViewModel
import com.jetbrains.kmpapp.screens.rooms.FreeRoomsScreen
import com.jetbrains.kmpapp.screens.tasks.TasksScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.lifecycle.ViewModel
import com.jetbrains.kmpapp.screens.tour.PageTour
import com.jetbrains.kmpapp.screens.tour.tourTarget

/**
 * Раздел «Сервисы»: страница-концентратор страниц, не добавленных на панель.
 * Сервис открывается поверх списка (послойная навигация): назад — свайп,
 * системная кнопка или стрелка на иконке «Сервисы» на панели. Карта — без
 * свайпа (жестами управляет сама).
 */
class ServicesViewModel : ViewModel() {
    private val _activeService = MutableStateFlow<AppTab?>(null)
    val activeService: StateFlow<AppTab?> = _activeService.asStateFlow()

    fun openService(tab: AppTab) {
        _activeService.value = tab
    }

    fun closeService() {
        _activeService.value = null
    }
}

private val SERVICE_DESCRIPTIONS = mapOf(
    AppTab.FREE_ROOMS to "Поиск свободных аудиторий по корпусу и звонку",
    AppTab.TASKS to "Дедлайны и задания по предметам",
    AppTab.MAP to "Интерактивные схемы этажей корпусов",
    AppTab.NOTES to "Предметы, конспекты и подготовка к занятиям",
    AppTab.COMPARE to "Сравнение расписаний нескольких групп",
    AppTab.GAMES to "Раздел игр: сейчас внутри «Сапер», новые игры в будущих обновлениях",
    AppTab.NEWS to "Университет, карьера и поступление в РТУ МИРЭА",
    AppTab.QR_SCANNER to "Отметка на «Пульсе» и другие коды: распознаём даже сложные"
)

// Развёрнутые имена только на этой странице; в доке и блоке — краткие.
private val SERVICE_DISPLAY_TITLES = mapOf(
    AppTab.FREE_ROOMS to "Свободные аудитории"
)

@Composable
fun ServicesScreen(
    viewModel: ServicesViewModel,
    dockTabs: List<AppTab>,
    gamesViewModel: GamesViewModel = org.koin.compose.viewmodel.koinViewModel(),
    otherViewModel: OtherViewModel = org.koin.compose.viewmodel.koinViewModel(),
    modifier: Modifier = Modifier
) {
    val activeService by viewModel.activeService.collectAsState()
    // Показываем сервисы, которых нет на панели (на панели они и так под рукой).
    val services = remember(dockTabs) {
        AppTab.entries.filter { it.isService && it !in dockTabs.take(5) }
    }

    LayeredNavHost(
        screen = activeService,
        parentScreen = null,
        onBackToParent = { viewModel.closeService() },
        // Возврат из другой вкладки с открытым сервисом — показать сразу.
        initiallyRevealed = remember { activeService != null },
        // Карта управляет горизонтальными жестами сама.
        swipeGestureEnabled = { it != AppTab.MAP },
        rootContent = {
            PageTour(ServiceTours.services)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                GlitchText(
                    text = "Сервисы",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp).tourTarget("services.title")
                )
                if (services.isEmpty()) {
                    GlitchText(
                        text = "Все разделы уже добавлены на панель — управляйте ими в «Настройках панели страниц».",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.tourTarget("services.empty")
                    )
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        services.forEach { tab ->
                            ServiceCard(
                                tab = tab,
                                modifier = if (tab == services.first()) Modifier.tourTarget("services.card") else Modifier,
                                onClick = { viewModel.openService(tab) }
                            )
                        }
                    }
                }
            }
        },
        screenContent = { service, back ->
            when (service as AppTab) {
                AppTab.FREE_ROOMS -> {
                    PlatformBackHandler(onBack = back)
                    FreeRoomsScreen(viewModel = org.koin.compose.viewmodel.koinViewModel(), onExit = back)
                }
                AppTab.TASKS -> {
                    PlatformBackHandler(onBack = back)
                    TasksScreen(viewModel = org.koin.compose.viewmodel.koinViewModel())
                }
                AppTab.MAP -> {
                    PlatformBackHandler(onBack = back)
                    MapScreen(onBack = back)
                }
                AppTab.NOTES -> {
                    PlatformBackHandler(onBack = back)
                    NotesScreen(viewModel = org.koin.compose.viewmodel.koinViewModel())
                }
                AppTab.COMPARE -> {
                    PlatformBackHandler(onBack = back)
                    CompareScheduleScreen(viewModel = org.koin.compose.viewmodel.koinViewModel())
                }
                AppTab.GAMES -> {
                    PlatformBackHandler(onBack = back)
                    GamesScreen(
                        viewModel = gamesViewModel,
                        otherViewModel = otherViewModel
                    )
                }
                AppTab.NEWS -> {
                    PlatformBackHandler(onBack = back)
                    com.jetbrains.kmpapp.screens.news.NewsScreen()
                }
                AppTab.QR_SCANNER -> {
                    // Сканер без свайпа-назад: жесты не нужны, но
                    // системная кнопка/стрелка работают.
                    com.jetbrains.kmpapp.screens.qr.QrScannerScreen(onBack = back)
                }
                else -> {}
            }
        },
        modifier = modifier
    )
}

@Composable
private fun ServiceCard(tab: AppTab, modifier: Modifier, onClick: () -> Unit) {
    val halloween = com.jetbrains.kmpapp.theme.LocalHalloweenEnabled.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (halloween) {
                    // Декоративно, как и Icon ниже: название карточки читается
                    // отдельным текстом, эмодзи не должно попадать в скринридер.
                    Text(
                        text = tab.halloweenEmoji,
                        fontSize = 18.sp,
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                } else {
                    Icon(
                        imageVector = tab.selectedIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                GlitchText(
                    text = SERVICE_DISPLAY_TITLES[tab] ?: tab.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                GlitchText(
                    text = SERVICE_DESCRIPTIONS[tab] ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
