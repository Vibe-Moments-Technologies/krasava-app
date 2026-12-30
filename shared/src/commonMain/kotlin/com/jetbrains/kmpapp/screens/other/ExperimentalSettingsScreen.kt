package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.components.AppAlertDialog

import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.jetbrains.kmpapp.screens.tour.tourTarget
import com.jetbrains.kmpapp.theme.GlitchText

@Composable
fun ExperimentalSettingsScreen(
    viewModel: OtherViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val warningConfirmed by viewModel.experimentalWarningConfirmed.collectAsState()
    val alternativeApiEnabled by viewModel.alternativeScheduleApiEnabled.collectAsState()

    SettingsPageScaffold(
        title = "Экспериментальные настройки",
        onBack = onBack,
        modifier = modifier,
        scrollKey = "experimental"
    ) {
        SettingsGroup("Расписание", Modifier.tourTarget("experiments.source")) {
            SettingsSwitchRow(
                title = "Резервный источник расписания",
                switchModifier = Modifier.tourTarget("experiments.toggle"),
                subtitle = "Если МИРЭА не отвечает или ничего не находит, искать расписание через Mirea Ninja",
                checked = alternativeApiEnabled,
                enabled = warningConfirmed,
                onCheckedChange = viewModel::setAlternativeScheduleApiEnabled
            )
        }
    }

    if (!warningConfirmed) {
        AppAlertDialog(
            onDismissRequest = onBack,
            title = { GlitchText("Экспериментальные настройки", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
            text = {
                GlitchText(
                    "Здесь можно попробовать новые функции. Они ещё в работе и могут давать сбои или исчезнуть после обновления."
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmExperimentalWarning) {
                    GlitchText("Продолжить")
                }
            },
            dismissButton = {
                TextButton(onClick = onBack) {
                    GlitchText("Отмена")
                }
            }
        )
    }
}
