package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.components.AppAlertDialog
import com.jetbrains.kmpapp.screens.components.ChoiceShape
import com.jetbrains.kmpapp.screens.components.LocalAppMotion
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.jetbrains.kmpapp.screens.tour.tourTarget
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.appicon.AppIconManager
import com.jetbrains.kmpapp.data.model.ThemeMode
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler

private const val APPEARANCE_TITLE = "Интерфейс и производительность"

@Composable
fun SettingsScreen(
    viewModel: OtherViewModel,
    onBack: () -> Unit,
    widgetsSupported: Boolean,
    onOpenScheduleSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenServicesSettings: () -> Unit,
    onOpenDataAndCache: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    PlatformBackHandler(onBack = onBack)

    // Скролл живёт в ViewModel: LayeredNavHost пересоздаёт экран в другом
    // слое при переходе в раздел — общий ScrollState переживает пересоздание.
    val scrollState = viewModel.settingsScrollState

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
            }
            Spacer(modifier = Modifier.width(4.dp))
            GlitchText(
                text = "Настройки",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsSectionCard {
                SettingsNavigationRow(
                    title = APPEARANCE_TITLE,
                    modifier = Modifier.tourTarget("settings.appearance"),
                    subtitle = "Темы, эффекты, панель и экономия заряда",
                    onClick = onOpenAppearance,
                    icon = Icons.Default.Palette
                )
                SettingsSectionDivider()
                SettingsNavigationRow(
                    title = "Настройки расписания",
                    modifier = Modifier.tourTarget("settings.schedule"),
                    subtitle = "Карточки пар, календарь, шапка и цвета",
                    onClick = onOpenScheduleSettings,
                    icon = Icons.Default.CalendarMonth
                )
                SettingsSectionDivider()
                SettingsNavigationRow(
                    title = notificationSettingsTitle(widgetsSupported),
                    modifier = Modifier.tourTarget("settings.notifications"),
                    subtitle = if (widgetsSupported) "Напоминания о парах и добавление виджета"
                        else "Напоминания о парах и время до начала",
                    onClick = onOpenNotificationSettings,
                    icon = Icons.Default.Notifications
                )
                SettingsSectionDivider()
                SettingsNavigationRow(
                    title = "Сервисы",
                    subtitle = "Конспекты, планировщик и данные задач",
                    onClick = onOpenServicesSettings,
                    icon = Icons.Default.Extension
                )
                SettingsSectionDivider()
                SettingsNavigationRow(
                    title = "Данные и память",
                    subtitle = "Занятое место и удаление старых пометок",
                    onClick = onOpenDataAndCache,
                    icon = Icons.Default.Storage
                )
                SettingsSectionDivider()
                SettingsNavigationRow(
                    title = "Дополнительно",
                    subtitle = "VPN, объявления и эксперименты",
                    onClick = onOpenAdvancedSettings,
                    icon = Icons.Default.Tune
                )
            }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

@Composable
internal fun AppearanceSettingsPage(viewModel: OtherViewModel, onBack: () -> Unit) {
    val themeMode by viewModel.themeMode.collectAsState()

    var paletteTapCount by remember { mutableIntStateOf(0) }
    var lastPaletteTap by remember { mutableStateOf<kotlin.time.TimeMark?>(null) }
    var showKawaiiDialog by remember { mutableStateOf(false) }

    SettingsPageScaffold(APPEARANCE_TITLE, onBack, scrollKey = "appearance") {
        SettingsSectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp).clickable {
                        val mark = lastPaletteTap
                        if (mark != null && mark.elapsedNow().inWholeMilliseconds < 1500L) {
                            paletteTapCount++
                        } else {
                            paletteTapCount = 1
                        }
                        lastPaletteTap = kotlin.time.TimeSource.Monotonic.markNow()
                        if (paletteTapCount >= 8) {
                            paletteTapCount = 0
                            showKawaiiDialog = true
                        }
                    }
                )
                Spacer(Modifier.width(10.dp))
                GlitchText("Внешний вид", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().tourTarget("appearance.mode").selectableGroup()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, ChoiceShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val active = mode == themeMode
                    GlitchText(
                        text = mode.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 13.sp,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(ChoiceShape)
                            .then(if (active) Modifier.background(MaterialTheme.colorScheme.primaryContainer) else Modifier)
                            .selectable(selected = active, role = Role.RadioButton) { viewModel.setThemeMode(mode) }
                            .padding(vertical = 10.dp)
                    )
                }
            }

            SettingsSectionDivider()
            SettingsNavigationRow(
                title = "Темы и эффекты",
                modifier = Modifier.tourTarget("appearance.themes"),
                subtitle = "Палитры, сезонные темы и анимации",
                onClick = { viewModel.navigateToSubScreen(OtherSubScreen.THEMED_THEMES) }
            )
            if (AppIconManager.supportsSwitching) {
                SettingsSectionDivider()
                SettingsNavigationRow(
                    title = "Иконка приложения",
                    subtitle = "Значок на главном экране устройства",
                    onClick = { viewModel.navigateToSubScreen(OtherSubScreen.ICON_PICKER) }
                )
            }
        }

        SettingsSectionCard {
            SettingsNavigationRow(
                title = "Нижняя панель",
                modifier = Modifier.tourTarget("appearance.dock"),
                subtitle = "Состав и порядок разделов",
                onClick = { viewModel.navigateToSubScreen(OtherSubScreen.INTERFACE_SETTINGS) },
                icon = Icons.Default.ViewAgenda
            )
            SettingsSectionDivider()
            ScheduleSettingsShortcut(viewModel, ScheduleSetting.HEADER_BUTTONS)
            SettingsSectionDivider()
            ScheduleSettingsShortcut(viewModel, ScheduleSetting.FLOATING_QR)
            SettingsSectionDivider()
            SettingsNavigationRow(
                title = "Энергосбережение",
                subtitle = viewModel.powerMode.collectAsState().value.title +
                    if (LocalAppMotion.current.saving) " · экономия включена" else " · обычный режим",
                onClick = { viewModel.navigateToSubScreen(OtherSubScreen.POWER_SETTINGS) },
                icon = Icons.Default.BatterySaver
            )
        }
    }

    if (showKawaiiDialog) {
        val isKawaiiTheme by viewModel.isKawaiiTheme.collectAsState()
        AppAlertDialog(
            onDismissRequest = { showKawaiiDialog = false },
            title = { GlitchText("Кавай 🎀", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    GlitchText(
                        text = "Очередной тыкальщик? 😏\n\nРаз уж ты нашёл этот секрет — держи эксклюзивную тему «Кавай»: полностью анимешная, милая, в бело-розовых тонах!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlitchText(
                            text = "Кавай",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Switch(
                            checked = isKawaiiTheme,
                            onCheckedChange = { viewModel.setKawaiiTheme(it) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKawaiiDialog = false }) { GlitchText("Готово") }
            }
        )
    }
}

@Composable
private fun SettingsSectionDivider() {
    androidx.compose.material3.HorizontalDivider(
        modifier = Modifier.padding(vertical = 12.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
internal fun SettingsNavigationRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            GlitchText(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            GlitchText(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Открыть",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSectionCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        content()
    }
}
