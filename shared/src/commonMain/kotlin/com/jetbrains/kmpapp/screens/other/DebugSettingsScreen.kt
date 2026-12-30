package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.components.AppAlertDialog
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.jetbrains.kmpapp.screens.tour.tourTarget
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.DebugConfig
import com.jetbrains.kmpapp.data.analytics.AppDiagnostics
import com.jetbrains.kmpapp.data.model.AppVersion
import com.jetbrains.kmpapp.data.notifications.NotificationsManager
import com.jetbrains.kmpapp.data.widget.AppRuntimeInfo

import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Storage

@Composable
internal fun DebugSettingsScreen(onBack: () -> Unit, onOpen: (OtherSubScreen) -> Unit) {
    SettingsPageScaffold(title = "Отладка", onBack = onBack, scrollKey = "debug") {
        SettingsGroup("Параметры", Modifier.tourTarget("debug.options")) {
            SettingsNavigationRow(
                title = "Режимы и темы",
                subtitle = "Ресурсы, сеть, карты и сезонные темы",
                onClick = { onOpen(OtherSubScreen.DEBUG_MODES) },
                icon = Icons.Default.Tune
            )
            SettingsRowDivider()
            SettingsNavigationRow(
                title = "Диагностика",
                subtitle = "Версии, отчёты и сведения о приложении",
                onClick = { onOpen(OtherSubScreen.DEBUG_INFO) },
                icon = Icons.Default.Info
            )
        }
        SettingsGroup("Действия", Modifier.tourTarget("debug.actions")) {
            SettingsNavigationRow(
                title = "Тестовые действия",
                subtitle = "Проверка связи, уведомления и отзыв",
                onClick = { onOpen(OtherSubScreen.DEBUG_TESTS) },
                icon = Icons.Default.Science
            )
            SettingsRowDivider()
            SettingsNavigationRow(
                title = "Хранилище",
                subtitle = "Размер данных, очистка кеша и сброс",
                onClick = { onOpen(OtherSubScreen.DEBUG_STORAGE) },
                icon = Icons.Default.Storage
            )
        }
    }
}

@Composable
internal fun DebugModesScreen(viewModel: OtherViewModel, onBack: () -> Unit) {
    val simulateOffline by DebugConfig.isOfflineSimulated.collectAsState()
    val mapCoordinatePlane by DebugConfig.isMapCoordinatePlaneEnabled.collectAsState()
    val fullResourcesEnabled by viewModel.fullResourcesEnabled.collectAsState()
    val isHalloweenTheme by viewModel.isHalloweenActive.collectAsState()
    val isNewYearTheme by viewModel.isNewYearActive.collectAsState()

    SettingsPageScaffold(title = "Режимы и темы", onBack = onBack, scrollKey = "debug_modes") {
        SectionTitle("Режимы")
        DebugSwitchCard(
            title = "Полные ресурсы",
            subtitle = "Показывать содержимое папки «Студенческие организации»",
            checked = fullResourcesEnabled,
            onCheckedChange = viewModel::setFullResourcesEnabled
        )
        DebugSwitchCard(
            title = "Имитировать оффлайн",
            modifier = Modifier.tourTarget("debug.offline"),
            subtitle = "Использовать сохранённые данные без сети",
            checked = simulateOffline,
            onCheckedChange = DebugConfig::setOfflineSimulated
        )
        DebugSwitchCard(
            title = "Координатная плоскость на картах",
            modifier = Modifier.tourTarget("debug.coordinates"),
            subtitle = "Коснитесь карты, чтобы закрепить точку в координатах SVG. X растёт вправо, Y — вниз.",
            checked = mapCoordinatePlane,
            onCheckedChange = DebugConfig::setMapCoordinatePlaneEnabled
        )
        SectionTitle("Сезонные темы")
        DebugSwitchCard(
            title = "Хэллоуин",
            subtitle = "Проверить оформление вне сезона",
            checked = isHalloweenTheme,
            onCheckedChange = viewModel::setHalloweenTheme
        )
        DebugSwitchCard(
            title = "Новый год",
            subtitle = "Проверить оформление вне сезона",
            checked = isNewYearTheme,
            onCheckedChange = viewModel::setNewYearTheme
        )
    }
}

@Composable
internal fun DebugInfoScreen(viewModel: OtherViewModel, onBack: () -> Unit) {
    val testVersionFeed by DebugConfig.isTestVersionFeed.collectAsState()
    val diagnosticsEnabled by viewModel.diagnosticsEnabled.collectAsState()

    SettingsPageScaffold(title = "Диагностика", onBack = onBack, scrollKey = "debug_info") {
        SectionTitle("Версионирование")
        DebugSwitchCard(
            title = "Тестовый фид версий",
            modifier = Modifier.tourTarget("debug.feed"),
            subtitle = if (AppVersion.BUILD_CHANNEL in setOf("stable", "rc")) {
                "Недоступно в стабильном релизе: приложение всегда проверяет официальный version.json."
            } else {
                "Проверка обновлений читает version-test.json на gh-pages " +
                    "(меняйте версии в файле как угодно). Перезапуск не нужен: " +
                    "выключите — вернётся официальный фид."
            },
            checked = testVersionFeed,
            enabled = AppVersion.BUILD_CHANNEL !in setOf("stable", "rc"),
            onCheckedChange = DebugConfig::setTestVersionFeed
        )
        SectionTitle("Диагностика")
        DebugSwitchCard(
            title = "Отправка диагностики",
            modifier = Modifier.tourTarget("debug.diagnostics"),
            subtitle = if (AppDiagnostics.isForced) {
                "Тестовая сборка (канал ${AppVersion.BUILD_CHANNEL}): диагностика включена всегда."
            } else {
                "Отчёты об ошибках уходят в Better Stack через SDK Sentry. Только для тестировщиков: " +
                    "включайте на время отладки, данные покидают устройство."
            },
            checked = diagnosticsEnabled || AppDiagnostics.isForced,
            enabled = !AppDiagnostics.isForced,
            onCheckedChange = viewModel::setDiagnosticsEnabled
        )
        DebugCard {
            GlitchText(
                "Сведения о приложении",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            GlitchText(
                "bundle id, профиль подписи, App Group виджета и доступность контейнеров.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            GlitchText(
                AppRuntimeInfo.debugInfo(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun DebugTestsScreen(viewModel: OtherViewModel, onBack: () -> Unit) {
    val page by viewModel.activeSubScreen.collectAsState()
    var unlocked by remember(page) { mutableStateOf(false) }
    var prompt by remember(page) { mutableStateOf(false) }
    if (prompt) {
        var pin by remember { mutableStateOf("") }
        var invalid by remember { mutableStateOf(false) }
        AppAlertDialog(
            onDismissRequest = { prompt = false },
            title = { GlitchText("Разблокировать тестовые действия") },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(4); invalid = false },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    label = { GlitchText(if (invalid) "Неверный код" else "Код из четырёх цифр") },
                    isError = invalid
                )
            },
            confirmButton = {
                Button(enabled = pin.length == 4, onClick = {
                    if (pin == "4319") {
                        unlocked = true
                        prompt = false
                    } else {
                        pin = ""
                        invalid = true
                    }
                }) { GlitchText("Разблокировать") }
            },
            dismissButton = { OutlinedButton(onClick = { prompt = false }) { GlitchText("Отмена") } }
        )
    }
    var testEventSent by remember { mutableStateOf(false) }
    val launchCount by viewModel.launchCount.collectAsState()
    val reviewResolved by viewModel.reviewPromptResolved.collectAsState()
    val installSourceLabel = remember {
        when (com.jetbrains.kmpapp.data.review.detectInstallSource()) {
            com.jetbrains.kmpapp.data.review.InstallSource.RU_STORE -> "RuStore (отзыв доступен)"
            com.jetbrains.kmpapp.data.review.InstallSource.GOOGLE_PLAY -> "Google Play (листинга нет)"
            com.jetbrains.kmpapp.data.review.InstallSource.APP_STORE -> "App Store (листинга нет)"
            com.jetbrains.kmpapp.data.review.InstallSource.SIDELOAD -> "вручную/APK (магазина нет)"
        }
    }

    SettingsPageScaffold(title = "Тестовые действия", onBack = onBack, scrollKey = "debug_tests") {
        DebugCard(Modifier.tourTarget("debug.connection")) {
            GlitchText(
                "Проверка связи",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            GlitchText(
                "Отправляет тестовое событие в Better Stack через Sentry. Если оно появилось в проекте, " +
                    "значит, канал диагностики живой.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!unlocked) LockedTestButton { prompt = true } else OutlinedButton(
                onClick = {
                    AppDiagnostics.sendTestEvent()
                    testEventSent = true
                },
                enabled = !testEventSent,
                modifier = Modifier.fillMaxWidth()
            ) {
                GlitchText(if (testEventSent) "Отправлено ✓" else "Отправить тестовое событие")
            }
        }
        if (NotificationsManager.supportsNotifications) {
            SectionTitle("Уведомления")
            DebugCard {
                GlitchText(
                    "Мгновенная доставка или будильник через минуту.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!unlocked) LockedTestButton { prompt = true } else OutlinedButton(
                    onClick = { NotificationsManager.sendTest(1_500L) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlitchText("Отправить сейчас")
                }
                if (unlocked) OutlinedButton(
                    onClick = { NotificationsManager.sendTest(60_000L) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlitchText("Запланировать через 1 минуту")
                }
            }
        }
        SectionTitle("Просьба об отзыве")
        DebugCard(Modifier.tourTarget("debug.review")) {
            GlitchText(
                "Запусков: $launchCount · просьба на ${com.jetbrains.kmpapp.data.review.ReviewPromptPolicy.SHOW_ON_LAUNCH}-м" +
                    if (reviewResolved) " · закрыта ответом" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            GlitchText(
                "Источник установки: $installSourceLabel. Отзыв в магазине просим " +
                    "только при установке из RuStore — иначе оставить его негде.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!unlocked) LockedTestButton { prompt = true } else OutlinedButton(
                onClick = viewModel::forceReviewPrompt,
                modifier = Modifier.fillMaxWidth()
            ) {
                GlitchText("Показать просьбу сейчас")
            }
            GlitchText(
                "Только флаг в памяти: счётчик и ответы не меняются, после " +
                    "перезапуска всё как было.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun DebugStorageScreen(viewModel: OtherViewModel, onBack: () -> Unit) {
    val storageStats by viewModel.storageStats.collectAsState()
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        viewModel.refreshStorageStats()
    }

    SettingsPageScaffold(title = "Хранилище", onBack = onBack, scrollKey = "debug_storage") {
        SectionTitle("Хранилище")
        DebugCard(Modifier.tourTarget("debug.cache")) {
            GlitchText(
                "Расписаний: ${storageStats.schedulesCount} · пар: ${storageStats.lessonsCount} · размер: ${storageStats.formatBytes(storageStats.totalSizeBytes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = { showClearCacheDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                GlitchText("Очистить кеш расписаний")
            }
            GlitchText(
                "Сохранённые группы и настройки останутся.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SectionTitle("Опасная зона")
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth().tourTarget("debug.reset")
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(10.dp))
                    GlitchText("Полный сброс", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                GlitchText(
                    "Удалит расписания, задачи, конспекты и кеши. Часть настроек сохранится.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Button(onClick = { showResetDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    GlitchText("Сбросить всё")
                }
            }
        }
    }

    if (showClearCacheDialog) {
        AppAlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { GlitchText("Очистить кеш расписаний?") },
            text = { GlitchText("Сохранённые расписания будут загружены заново при следующем обновлении.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.clearCache()
                    showClearCacheDialog = false
                }) { GlitchText("Очистить") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearCacheDialog = false }) { GlitchText("Отмена") }
            }
        )
    }

    if (showResetDialog) {
        AppAlertDialog(
            onDismissRequest = { if (!resetting) showResetDialog = false },
            title = { GlitchText("Сбросить все данные?") },
            text = { GlitchText("Расписания, задачи и конспекты будут удалены. Пометки к парам и предметам, настройки диагностики и уведомлений сохранятся. После сброса перезапустите приложение.") },
            confirmButton = {
                Button(enabled = !resetting, onClick = {
                    resetting = true
                    viewModel.resetAllData {
                        resetting = false
                        showResetDialog = false
                        onBack()
                    }
                }) { GlitchText("Сбросить всё") }
            },
            dismissButton = {
                OutlinedButton(enabled = !resetting, onClick = { showResetDialog = false }) { GlitchText("Отмена") }
            }
        )
    }

}

@Composable
private fun LockedTestButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Lock, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        GlitchText("Разблокировать")
    }
}

@Composable
private fun SectionTitle(text: String) {
    GlitchText(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
    )
}

@Composable
private fun DebugCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun DebugSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    DebugCard(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                GlitchText(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                GlitchText(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}
