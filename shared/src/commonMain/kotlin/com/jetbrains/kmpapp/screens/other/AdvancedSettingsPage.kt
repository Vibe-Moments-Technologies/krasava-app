package com.jetbrains.kmpapp.screens.other

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
        SettingsGroup(title = "На экране расписания") {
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
        SettingsGroup(title = "Ранний доступ") {
            SettingsLinkRow(
                title = "Экспериментальные настройки",
                subtitle = "Попробовать резервный источник расписания",
                onClick = { viewModel.navigateToSubScreen(OtherSubScreen.EXPERIMENTAL_SETTINGS) }
            )
        }
    }
}
