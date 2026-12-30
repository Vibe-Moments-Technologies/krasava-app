package com.jetbrains.kmpapp.screens.other

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import com.jetbrains.kmpapp.screens.components.AppAlertDialog
import com.jetbrains.kmpapp.screens.tour.LocalTours
import androidx.compose.ui.Modifier

@Composable
fun AdvancedSettingsPage(
    viewModel: OtherViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vpnWarningEnabled by viewModel.vpnWarningEnabled.collectAsState()
    val schedulePromosEnabled by viewModel.schedulePromosEnabled.collectAsState()

    SettingsPageScaffold(title = "Дополнительно", onBack = onBack, modifier = modifier, scrollKey = "advanced") {
        SettingsGroup("На экране расписания") {
            SettingsSwitchRow(
                title = "Предупреждения о VPN",
                subtitle = "Показывать предупреждение, если VPN может помешать обновлению расписания",
                checked = vpnWarningEnabled,
                onCheckedChange = viewModel::setVpnWarningEnabled
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = "Объявления команды VMT",
                subtitle = "Показывать важные сообщения поверх расписания",
                checked = schedulePromosEnabled,
                onCheckedChange = viewModel::setSchedulePromosEnabled
            )
        }
        val tours = LocalTours.current
        val prefs = tours?.preferences
        if (tours != null && prefs != null) {
            var confirmReset by remember { mutableStateOf(false) }
            SettingsGroup("Мини-туры") {
                SettingsSwitchRow(
                    title = "Предлагать мини-туры",
                    subtitle = "При первом знакомстве с расписанием и сервисами",
                    checked = prefs.enabled,
                    onCheckedChange = { tours.update(prefs.copy(enabled = it)) }
                )
                SettingsRowDivider()
                TextButton(onClick = { confirmReset = true }, enabled = prefs.seen.isNotEmpty()) {
                    Text("Сбросить мини-туры")
                }
            }
            if (confirmReset) {
                AppAlertDialog(
                    onDismissRequest = { confirmReset = false },
                    title = { Text("Сбросить мини-туры?") },
                    text = { Text(if (prefs.enabled)
                        "Снова предложим доступные туры при открытии разделов, даже если ты их пропустил."
                    else "История туров очистится. Чтобы пройти их заново, включи предложения мини-туров.") },
                    dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Отмена") } },
                    confirmButton = {
                        TextButton(onClick = {
                            tours.update(prefs.copy(seen = emptySet()))
                            confirmReset = false
                        }) { Text("Сбросить") }
                    }
                )
            }
        }
        SettingsGroup("Ранний доступ") {
            SettingsLinkRow(
                title = "Экспериментальные настройки",
                subtitle = "Попробовать резервный источник расписания",
                onClick = { viewModel.navigateToSubScreen(OtherSubScreen.EXPERIMENTAL_SETTINGS) }
            )
        }
    }
}
