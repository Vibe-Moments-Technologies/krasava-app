package com.jetbrains.kmpapp.screens.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.animation.core.tween
import androidx.compose.runtime.collectAsState
import com.jetbrains.kmpapp.data.power.PlatformPowerManager
import com.jetbrains.kmpapp.theme.LocalHalloweenEnabled
import org.koin.compose.koinInject

enum class AppTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isFixed: Boolean = false,
    val isEnabled: Boolean = true
) {
    SCHEDULE("Расписание", Icons.Filled.DateRange, Icons.Outlined.DateRange, isFixed = true),
    FREE_ROOMS("Аудитории", Icons.Filled.MeetingRoom, Icons.Outlined.MeetingRoom, isFixed = false),
    TASKS("Задачи", Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt, isFixed = false),
    MAP("Карта", Icons.Filled.Map, Icons.Filled.Map, isFixed = false),
    NOTES("Конспекты", Icons.Filled.EditNote, Icons.Outlined.EditNote, isFixed = false),
    COMPARE("Сравнение", Icons.Filled.CompareArrows, Icons.Outlined.CompareArrows, isFixed = false),
    GAMES("Игры", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, isFixed = false),
    // Сканер QR — сервис с камерой (отметки на «Пульсе» и др.): как
    // остальные сервисы, добавляется в панель по желанию.
    QR_SCANNER("Сканер", Icons.Filled.QrCodeScanner, Icons.Outlined.QrCodeScanner, isFixed = false),
    NEWS("Новости", Icons.Filled.Newspaper, Icons.Outlined.Newspaper, isEnabled = false),
    // Раздел-концентратор сервисов: сам не экран приложения, а «папка» —
    // по умолчанию скрыт, добавляется в док как обычная вкладка.
    SERVICES("Сервисы", Icons.Filled.Apps, Icons.Outlined.Apps, isFixed = false),
    OTHER("Другое", Icons.Filled.Settings, Icons.Outlined.Settings, isFixed = true)
}

/** Сервисные вкладки, открываемые внутри раздела «Сервисы» / блока в «Другом». */
val AppTab.isService: Boolean
    get() = isEnabled && !isFixed && this != AppTab.SERVICES

@Composable
internal fun FloatingDock(
    currentTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    activeLayer: BackLayer,
    tabs: List<AppTab>,
    modifier: Modifier = Modifier
) {
    val powerManager: PlatformPowerManager = koinInject()
    val isLowPowerMode by powerManager.isLowPowerMode.collectAsState()
    val halloween = LocalHalloweenEnabled.current
    val displayedTabs = remember(tabs) { tabs.take(5) }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Elevated comfortably above bottom: iOS home indicator (34dp) sits at ~20dp offset; Android button bar sits safely above buttons
    val bottomOffset = when {
        navBottom in 30.dp..38.dp -> (navBottom - 14.dp).coerceAtLeast(8.dp)
        navBottom > 38.dp -> navBottom + 4.dp
        navBottom > 0.dp -> navBottom + 4.dp
        else -> 12.dp
    }

    // Responsive horizontal padding based on tab count
    val itemHorizontalPadding = when {
        tabs.size <= 2 -> 26.dp
        tabs.size == 3 -> 18.dp
        else -> 12.dp
    }
    val itemVerticalPadding = if (tabs.size >= 4) 10.dp else 12.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomOffset),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                displayedTabs.forEach { tab ->
                    val isSelected = tab == currentTab
                    val arrow = isSelected && activeLayer.child != null
                    val backgroundColor by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    val contentColor = animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val scaleSpec = if (isLowPowerMode) {
                        tween<Float>(durationMillis = 140)
                    } else {
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    }
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.15f else 1.0f,
                        animationSpec = scaleSpec
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .drawBehind { drawRect(backgroundColor) }
                            .clickable(
                                role = if (arrow) Role.Button else Role.Tab,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (isSelected) {
                                    activeLayer.pop()
                                } else {
                                    onTabSelected(tab)
                                }
                            }
                            .semantics {
                                if (arrow) contentDescription = "Назад"
                                else {
                                    contentDescription = tab.title
                                    selected = isSelected
                                }
                            }
                            .padding(horizontal = itemHorizontalPadding, vertical = itemVerticalPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        if (halloween && !arrow) {
                            androidx.compose.material3.Text(
                                text = tab.halloweenEmoji,
                                modifier = Modifier
                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                    .clearAndSetSemantics {},
                                fontSize = 22.sp
                            )
                        } else {
                            key(arrow, isSelected) {
                                val image = when {
                                    arrow -> Icons.AutoMirrored.Filled.ArrowBack
                                    isSelected -> tab.selectedIcon
                                    else -> tab.unselectedIcon
                                }
                                Icon(
                                    painter = androidx.compose.ui.graphics.vector.rememberVectorPainter(image),
                                    contentDescription = null,
                                    tint = { contentColor.value },
                                    modifier = Modifier.size(24.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
